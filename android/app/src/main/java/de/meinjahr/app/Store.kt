package de.meinjahr.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

data class Diary(val good: List<String> = listOf("", "", ""), val learned: String = "") {
    val blank get() = learned.isBlank() && good.all { it.isBlank() }
}

// Einträge aus den entfernten Bereichen (bis 1.5). Sie werden unverändert mitgespeichert, damit ein Update nichts löscht.
private val ARCHIVED = listOf("notes", "tasks", "rounds")

data class AppData(
    val name: String = "",
    val cap: Int = 0,
    val habitNames: List<String> = Habits.DEFAULT,
    val habits: Map<LocalDate, HabitDay> = emptyMap(),
    val reps: Map<LocalDate, Int> = emptyMap(),
    val sportDone: Set<LocalDate> = emptySet(),
    val diary: Map<LocalDate, Diary> = emptyMap(),
    val hiddenCalendars: Set<Long> = emptySet(),
    val jokers: Set<LocalDate> = emptySet(),
    val easy: Set<LocalDate> = emptySet(),
    val reminders: Reminders = Reminders(),
    val archive: Map<String, String> = emptyMap(),
) {
    fun diaryOf(d: LocalDate) = diary[d] ?: Diary()

    /** Leere Einträge werden nicht aufgehoben. */
    fun writeDiary(d: LocalDate, entry: Diary) = copy(diary = if (entry.blank) diary - d else diary + (d to entry))

    fun jokersLeft(d: LocalDate) = JOKERS_PER_MONTH - jokers.count { it.year == d.year && it.month == d.month }

    /** Ein Jokertag erlässt die Übung; ein schon geschaffter Tag braucht keinen. */
    fun useJoker(d: LocalDate) = if (sportComplete(d) || jokersLeft(d) <= 0) this else copy(jokers = jokers + d)

    private fun monday(d: LocalDate) = d.minusDays(d.dayOfWeek.value - 1L)
    fun easyLeft(d: LocalDate) = EASY_PER_WEEK - easy.count { monday(it) == monday(d) }

    /** „Heute reicht wenig“ gibt es nur für heute und gestern. */
    fun canBeEasy(d: LocalDate, today: LocalDate) =
        d !in easy && d <= today && d >= today.minusDays(1) && easyLeft(d) > 0 && !Habits.full(habits[d])

    fun makeEasy(d: LocalDate, today: LocalDate) = if (canBeEasy(d, today)) copy(easy = easy + d) else this

    /** Leichter Tag erfüllt: ein Glas Wasser und ein guter Moment. */
    fun easyDone(d: LocalDate) = d in easy && habitDay(d).water >= 1 && diaryOf(d).good.any { it.isNotBlank() }

    fun streak(today: LocalDate) = Habits.streak(habits, today, ::easyDone)

    fun habitDay(d: LocalDate) = habits[d] ?: HabitDay()

    fun toggleHabit(d: LocalDate, i: Int): AppData {
        val e = habitDay(d)
        return copy(habits = habits + (d to e.copy(done = if (i in e.done) e.done - i else e.done + i)))
    }

    fun addWater(d: LocalDate, delta: Int): AppData {
        val e = habitDay(d)
        return copy(habits = habits + (d to e.copy(water = (e.water + delta).coerceIn(0, 30))))
    }

    fun addReps(d: LocalDate, delta: Int): AppData {
        val target = Challenge.target(d, cap)
        val n = ((reps[d] ?: 0) + delta).coerceIn(0, target)
        return copy(reps = reps + (d to n), sportDone = if (n >= target) sportDone + d else sportDone - d,
            jokers = if (n >= target) jokers - d else jokers)
    }

    fun sportComplete(d: LocalDate) = d in sportDone

    fun toJson(): String = JSONObject().apply {
        put("version", 1)
        put("name", name); put("cap", cap)
        put("habitNames", JSONArray(habitNames))
        put("habits", JSONObject().also { o ->
            habits.forEach { (d, h) -> o.put(d.toString(), JSONObject().put("done", JSONArray(h.done.toList())).put("water", h.water)) }
        })
        put("reps", JSONObject().also { o -> reps.forEach { (d, n) -> o.put(d.toString(), n) } })
        put("sportDone", JSONArray(sportDone.map { it.toString() }))
        put("hiddenCalendars", JSONArray(hiddenCalendars.toList()))
        put("jokers", JSONArray(jokers.map { it.toString() }))
        put("easy", JSONArray(easy.map { it.toString() }))
        put("reminders", JSONObject().put("morningOn", reminders.morningOn).put("morning", reminders.morning)
            .put("eveningOn", reminders.eveningOn).put("evening", reminders.evening))
        put("diary", JSONObject().also { o ->
            diary.forEach { (d, e) -> o.put(d.toString(), JSONObject().put("good", JSONArray(e.good)).put("learned", e.learned)) }
        })
        archive.forEach { (key, json) -> put(key, if (json.startsWith("[")) JSONArray(json) else JSONObject(json)) }
    }.toString()

    companion object {
        /** Wirft bei fremden oder kaputten Dateien, damit ein Import nichts überschreibt. */
        fun fromJson(text: String): AppData {
            val o = JSONObject(text)
            require(o.getInt("version") == 1)
            fun JSONObject.dates() = keys().asSequence().associateBy { LocalDate.parse(it) }
            val h = o.getJSONObject("habits")
            val r = o.getJSONObject("reps")
            val names = o.getJSONArray("habitNames").let { a -> List(a.length()) { a.getString(it) } }
            val diary = o.optJSONObject("diary")
            fun days(key: String) = o.optJSONArray(key)?.let { a -> List(a.length()) { LocalDate.parse(a.getString(it)) }.toSet() }.orEmpty()
            val reminders = o.optJSONObject("reminders")?.let {
                Reminders(it.getBoolean("morningOn"), it.getInt("morning"), it.getBoolean("eveningOn"), it.getInt("evening"))
            } ?: Reminders()
            return AppData(
                jokers = days("jokers"),
                easy = days("easy"),
                reminders = reminders,
                hiddenCalendars = o.optJSONArray("hiddenCalendars")?.let { a -> List(a.length()) { a.getLong(it) }.toSet() }.orEmpty(),
                diary = diary?.dates()?.mapValues { (_, k) ->
                    val e = diary.getJSONObject(k)
                    val good = e.getJSONArray("good")
                    Diary(List(3) { good.optString(it) }, e.getString("learned"))
                }.orEmpty(),
                archive = ARCHIVED.mapNotNull { key -> o.opt(key)?.let { key to it.toString() } }.toMap(),
                name = o.getString("name"),
                cap = o.getInt("cap"),
                habitNames = names.takeIf { it.size == Habits.DEFAULT.size } ?: Habits.DEFAULT,
                habits = h.dates().mapValues { (_, k) ->
                    val e = h.getJSONObject(k)
                    val done = e.getJSONArray("done")
                    HabitDay(List(done.length()) { done.getInt(it) }.toSet(), e.getInt("water"))
                },
                reps = r.dates().mapValues { (_, k) -> r.getInt(k) },
                sportDone = o.getJSONArray("sportDone").let { a -> List(a.length()) { LocalDate.parse(a.getString(it)) }.toSet() },
            )
        }
    }
}

/** Der Speicher der App. */
object Store {
    var data by mutableStateOf(AppData())
        private set
    private var loaded = false

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("meinjahr", Context.MODE_PRIVATE)

    fun load(c: Context) {
        if (loaded) return
        val saved = prefs(c).getString("data", null)
        data = if (saved == null) AppData(name = BuildConfig.OWNER_NAME) else runCatching { AppData.fromJson(saved) }.getOrElse {
            // Unlesbaren Stand beiseitelegen statt beim nächsten Speichern zu überschreiben
            prefs(c).edit().putString("data_defekt", saved).apply()
            AppData(name = BuildConfig.OWNER_NAME)
        }
        loaded = true
    }

    fun update(c: Context, change: (AppData) -> AppData) {
        load(c)
        data = change(data)
        prefs(c).edit().putString("data", data.toJson()).apply()
        Widgets.refresh(c)
    }
}
