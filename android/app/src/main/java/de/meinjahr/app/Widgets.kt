package de.meinjahr.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

private const val WATER_PLUS = "de.meinjahr.app.WATER_PLUS"
private const val WATER_MINUS = "de.meinjahr.app.WATER_MINUS"
private const val SPORT_DONE = "de.meinjahr.app.SPORT_DONE"
private const val HABIT = "de.meinjahr.app.HABIT"
private const val NEW_DAY = "de.meinjahr.app.NEW_DAY"
private const val SHOW = "de.meinjahr.app.SHOW_DAY"
private const val STAY = 10 * 60_000L   // danach springt das große Widget zurück auf heute

private val TILE_DONE = listOf(R.drawable.tile_done0, R.drawable.tile_done1, R.drawable.tile_done2, R.drawable.tile_done3)
private val TILE_OPEN = listOf(R.drawable.tile_open0, R.drawable.tile_open1, R.drawable.tile_open2, R.drawable.tile_open3)
private val SEGMENTS = listOf(R.id.seg0, R.id.seg1, R.id.seg2, R.id.seg3, R.id.seg4, R.id.seg5, R.id.seg6, R.id.seg7)

/** Baut die drei Startbildschirm-Widgets aus dem gespeicherten Stand. Nur das große kann in frühere Tage blättern. */
object Widgets {
    private fun open(c: Context) = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)

    /** [day] ist der Tag, den das angetippte Widget gerade zeigt; ohne Angabe gilt heute. Die Adresse hält die Knöpfe auseinander. */
    private fun tap(c: Context, action: String, index: Int = 0, day: LocalDate? = null): PendingIntent {
        val intent = Intent(c, WaterWidget::class.java).setAction(action).putExtra("index", index)
            .setData(Uri.parse("ankerplatz://tap/$index/${day ?: "today"}"))
        if (day != null) intent.putExtra("day", day.toString())
        return PendingIntent.getBroadcast(c, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun view(c: Context) = c.getSharedPreferences("widget", Context.MODE_PRIVATE)

    /** Der im großen Widget aufgeschlagene Tag. */
    fun shownDay(c: Context, today: LocalDate = LocalDate.now()): LocalDate {
        val p = view(c)
        val day = p.getString("day", null)?.let(LocalDate::parse) ?: return today
        return if (System.currentTimeMillis() < p.getLong("until", 0) && day < today && day >= today.minusDays(BACK_DAYS)) day else today
    }

    private fun show(c: Context, day: LocalDate) {
        val today = LocalDate.now()
        val until = System.currentTimeMillis() + STAY
        if (day >= today) view(c).edit().clear().apply()
        else {
            view(c).edit().putString("day", maxOf(day, today.minusDays(BACK_DAYS)).toString()).putLong("until", until).apply()
            c.getSystemService(AlarmManager::class.java).set(AlarmManager.RTC, until + 1000, tap(c, NEW_DAY, 1))
        }
    }

    fun water(c: Context): RemoteViews {
        val n = Store.data.habitDay(LocalDate.now()).water
        return RemoteViews(c.packageName, R.layout.widget_water).apply {
            setTextViewText(R.id.water, "$n/$GOAL_WATER")
            setOnClickPendingIntent(R.id.plus, tap(c, WATER_PLUS))
            setOnClickPendingIntent(R.id.root, open(c))
        }
    }

    private fun sportText(today: LocalDate) = if (Challenge.inYear(today))
        "${Challenge.target(today, Store.data.cap)} × ${Challenge.exercise(today).label}" else "Challenge $YEAR"

    private fun sportState(today: LocalDate) = when {
        !Challenge.inYear(today) -> null
        Store.data.sportComplete(today) -> "✓ Geschafft"
        today in Store.data.jokers -> "Jokertag"
        else -> null
    }

    private fun RemoteViews.sport(c: Context, day: LocalDate, shown: LocalDate?) {
        setTextViewText(R.id.sport, sportText(day))
        val state = sportState(day)
        setViewVisibility(R.id.done, if (state == null && Challenge.inYear(day)) View.VISIBLE else View.GONE)
        setViewVisibility(R.id.state, if (state != null) View.VISIBLE else View.GONE)
        setTextViewText(R.id.state, state.orEmpty())
        setOnClickPendingIntent(R.id.done, tap(c, SPORT_DONE, day = shown))
        setOnClickPendingIntent(R.id.root, open(c))
    }

    fun sport(c: Context) = RemoteViews(c.packageName, R.layout.widget_sport).apply { sport(c, LocalDate.now(), null) }

    fun day(c: Context) = RemoteViews(c.packageName, R.layout.widget_day).apply {
        val today = LocalDate.now()
        val shown = shownDay(c, today)
        val data = Store.data
        val day = data.habitDay(shown)
        sport(c, shown, shown)

        setTextViewText(R.id.title, when (shown) {
            today -> "Heute, " + shown.format("d. MMM")
            today.minusDays(1) -> "Gestern, " + shown.format("d. MMM")
            else -> shown.format("EE, d. MMM")
        })
        val streak = data.streak(today)
        setTextViewText(R.id.streak, when {
            Habits.full(day) -> "Tag voll! 🎉"
            data.easyDone(shown) -> "Leichter Tag geschafft"
            shown < today -> "Nachtragen · hier tippen für heute"
            else -> "Serie $streak ${if (streak == 1) "Tag" else "Tage"}"
        })
        setOnClickPendingIntent(R.id.date, tap(c, SHOW, 0, today))
        val earliest = today.minusDays(BACK_DAYS)
        listOf(Triple(R.id.prev, shown.minusDays(1), shown > earliest), Triple(R.id.next, shown.plusDays(1), shown < today))
            .forEachIndexed { i, (id, target, possible) ->
                setViewVisibility(id, if (possible) View.VISIBLE else View.INVISIBLE)
                setOnClickPendingIntent(id, tap(c, SHOW, i + 1, target))
            }

        listOf(R.id.habit0, R.id.habit1, R.id.habit2, R.id.habit3).forEachIndexed { i, id ->
            val done = i in day.done
            setTextViewText(id, (if (done) "✓ " else "") + data.habitNames[i])
            setInt(id, "setBackgroundResource", if (done) TILE_DONE[i] else TILE_OPEN[i])
            setTextColor(id, c.getColor(if (done) R.color.w_on_accent else R.color.w_ink))
            setContentDescription(id, data.habitNames[i] + if (done) ", erledigt" else ", offen")
            setOnClickPendingIntent(id, tap(c, HABIT, i, shown))
        }
        setTextViewText(R.id.water, "${day.water}/$GOAL_WATER")
        setOnClickPendingIntent(R.id.plus, tap(c, WATER_PLUS, day = shown))
        setOnClickPendingIntent(R.id.minus, tap(c, WATER_MINUS, day = shown))
        SEGMENTS.forEachIndexed { i, id -> setImageViewResource(id, if (i < day.water) R.drawable.seg_full else R.drawable.seg_empty) }
    }

    fun refresh(c: Context) {
        Store.load(c)
        val manager = AppWidgetManager.getInstance(c) ?: return
        var any = false
        listOf(WaterWidget::class.java to ::water, SportWidget::class.java to ::sport, DayWidget::class.java to ::day).forEach { (cls, build) ->
            val ids = manager.getAppWidgetIds(ComponentName(c, cls))
            if (ids.isNotEmpty()) { any = true; manager.updateAppWidget(ids, build(c)) }
        }
        // Kurz nach Mitternacht auf den neuen Tag umschalten, ohne das Handy dafür zu wecken
        if (any) {
            val midnight = LocalDateTime.now().toLocalDate().plusDays(1).atTime(0, 1)
            c.getSystemService(AlarmManager::class.java)
                .set(AlarmManager.RTC, midnight.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), tap(c, NEW_DAY))
        }
    }

    fun handle(c: Context, intent: Intent) {
        Store.load(c)
        val today = LocalDate.now()
        val tapped = intent.getStringExtra("day")?.let(LocalDate::parse)
        val day = tapped ?: today
        // Wer in einem früheren Tag nachträgt, bekommt wieder volle zehn Minuten
        if (intent.action != SHOW && tapped != null && tapped < today) show(c, tapped)
        when (intent.action) {
            WATER_PLUS -> Store.update(c) { it.addWater(day, 1) }
            WATER_MINUS -> Store.update(c) { it.addWater(day, -1) }
            HABIT -> Store.update(c) { it.toggleHabit(day, intent.getIntExtra("index", 0)) }
            SPORT_DONE -> if (Challenge.inYear(day)) Store.update(c) { it.addReps(day, Challenge.target(day, it.cap)) }
            SHOW -> { show(c, day); refresh(c) }
            NEW_DAY -> refresh(c)
        }
    }
}

abstract class BaseWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        Widgets.handle(context, intent)
        super.onReceive(context, intent)
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = Widgets.refresh(context)
}

class WaterWidget : BaseWidget()
class SportWidget : BaseWidget()
class DayWidget : BaseWidget()
