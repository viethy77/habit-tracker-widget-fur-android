package de.meinjahr.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

const val FOCUS_SEC = 25 * 60
const val BREAK_SEC = 5 * 60

data class Timer(
    val isBreak: Boolean = false,
    val endAt: Long = 0,            // 0 = läuft nicht
    val left: Int = FOCUS_SEC,
    val task: String = "",
    val area: String = "Privat",
) {
    val running get() = endAt > 0
    val total get() = if (isBreak) BREAK_SEC else FOCUS_SEC
    fun remaining(now: Long) = if (running) ((endAt - now + 999) / 1000).toInt().coerceIn(0, total) else left
}

/** Spontaner Gedanke, noch nicht einsortiert. */
data class Note(val id: Long, val text: String, val createdAt: Long)

data class Task(val id: Long, val title: String, val area: String, val done: Boolean = false, val details: String = "")

data class Diary(val good: List<String> = listOf("", "", ""), val learned: String = "") {
    val blank get() = learned.isBlank() && good.all { it.isBlank() }
}

val AREAS = listOf("Privat", "Arbeit", "DRK")

data class AppData(
    val name: String = "",
    val cap: Int = 0,
    val habitNames: List<String> = Habits.DEFAULT,
    val habits: Map<LocalDate, HabitDay> = emptyMap(),
    val reps: Map<LocalDate, Int> = emptyMap(),
    val sportDone: Set<LocalDate> = emptySet(),
    val rounds: Map<LocalDate, Int> = emptyMap(),
    val timer: Timer = Timer(),
    val notes: List<Note> = emptyList(),
    val tasks: List<Task> = emptyList(),
    val diary: Map<LocalDate, Diary> = emptyMap(),
    val hiddenCalendars: Set<Long> = emptySet(),
) {
    fun diaryOf(d: LocalDate) = diary[d] ?: Diary()

    /** Leere Einträge werden nicht aufgehoben. */
    fun writeDiary(d: LocalDate, entry: Diary) = copy(diary = if (entry.blank) diary - d else diary + (d to entry))

    private fun nextId() = maxOf(notes.maxOfOrNull { it.id } ?: 0, tasks.maxOfOrNull { it.id } ?: 0) + 1

    fun addNote(text: String, now: Long) =
        if (text.isBlank()) this else copy(notes = listOf(Note(nextId(), text.trim(), now)) + notes)

    /** Erste Zeile wird zum Titel. Passt nicht alles hinein, bleibt der ganze Gedanke als Notiz erhalten. */
    fun noteToTask(id: Long, area: String): AppData {
        val note = notes.find { it.id == id } ?: return this
        val title = note.text.lineSequence().first().take(140)
        val task = Task(nextId(), title, area, details = if (title == note.text) "" else note.text)
        return copy(notes = notes - note, tasks = listOf(task) + tasks)
    }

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
        return copy(reps = reps + (d to n), sportDone = if (n >= target) sportDone + d else sportDone - d)
    }

    fun sportComplete(d: LocalDate) = d in sportDone

    /** Bucht eine abgelaufene Runde genau einmal und schaltet zwischen Fokus und Pause um. */
    fun finishTimerIfDue(now: Long, day: LocalDate): AppData {
        if (!timer.running || now < timer.endAt) return this
        val next = timer.copy(isBreak = !timer.isBreak, endAt = 0, left = if (timer.isBreak) FOCUS_SEC else BREAK_SEC)
        return copy(timer = next, rounds = if (timer.isBreak) rounds else rounds + (day to (rounds[day] ?: 0) + 1))
    }

    fun toJson(): String = JSONObject().apply {
        put("version", 1)
        put("name", name); put("cap", cap)
        put("habitNames", JSONArray(habitNames))
        put("habits", JSONObject().also { o ->
            habits.forEach { (d, h) -> o.put(d.toString(), JSONObject().put("done", JSONArray(h.done.toList())).put("water", h.water)) }
        })
        put("reps", JSONObject().also { o -> reps.forEach { (d, n) -> o.put(d.toString(), n) } })
        put("sportDone", JSONArray(sportDone.map { it.toString() }))
        put("rounds", JSONObject().also { o -> rounds.forEach { (d, n) -> o.put(d.toString(), n) } })
        put("timer", JSONObject().put("isBreak", timer.isBreak).put("endAt", timer.endAt).put("left", timer.left)
            .put("task", timer.task).put("area", timer.area))
        put("notes", JSONArray(notes.map { JSONObject().put("id", it.id).put("text", it.text).put("createdAt", it.createdAt) }))
        put("tasks", JSONArray(tasks.map {
            JSONObject().put("id", it.id).put("title", it.title).put("area", it.area).put("done", it.done).put("details", it.details)
        }))
        put("hiddenCalendars", JSONArray(hiddenCalendars.toList()))
        put("diary", JSONObject().also { o ->
            diary.forEach { (d, e) -> o.put(d.toString(), JSONObject().put("good", JSONArray(e.good)).put("learned", e.learned)) }
        })
    }.toString()

    companion object {
        /** Wirft bei fremden oder kaputten Dateien, damit ein Import nichts überschreibt. */
        fun fromJson(text: String): AppData {
            val o = JSONObject(text)
            require(o.getInt("version") == 1)
            fun JSONObject.dates() = keys().asSequence().associateBy { LocalDate.parse(it) }
            val h = o.getJSONObject("habits")
            val r = o.getJSONObject("reps")
            val rounds = o.getJSONObject("rounds")
            val t = o.getJSONObject("timer")
            val names = o.getJSONArray("habitNames").let { a -> List(a.length()) { a.getString(it) } }
            // Stände aus Version 1.0 haben diese beiden Listen noch nicht
            fun <T> list(key: String, item: (JSONObject) -> T) =
                o.optJSONArray(key)?.let { a -> List(a.length()) { item(a.getJSONObject(it)) } }.orEmpty()
            val diary = o.optJSONObject("diary")
            return AppData(
                hiddenCalendars = o.optJSONArray("hiddenCalendars")?.let { a -> List(a.length()) { a.getLong(it) }.toSet() }.orEmpty(),
                diary = diary?.dates()?.mapValues { (_, k) ->
                    val e = diary.getJSONObject(k)
                    val good = e.getJSONArray("good")
                    Diary(List(3) { good.optString(it) }, e.getString("learned"))
                }.orEmpty(),
                notes = list("notes") { Note(it.getLong("id"), it.getString("text"), it.getLong("createdAt")) },
                tasks = list("tasks") {
                    Task(it.getLong("id"), it.getString("title"), it.getString("area"), it.getBoolean("done"), it.getString("details"))
                },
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
                rounds = rounds.dates().mapValues { (_, k) -> rounds.getInt(k) },
                timer = Timer(t.getBoolean("isBreak"), t.getLong("endAt"), t.getInt("left"), t.getString("task"), t.getString("area")),
            )
        }
    }
}

/** Ein Speicher für Oberfläche und Wecker, beide laufen im selben Prozess. */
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
    }
}
