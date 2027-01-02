package de.meinjahr.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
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

/** Baut die drei Startbildschirm-Widgets aus dem gespeicherten Stand. Ein Tipp gilt immer für heute. */
object Widgets {
    private fun open(c: Context) = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)

    private fun tap(c: Context, action: String, index: Int = 0) = PendingIntent.getBroadcast(
        c, index, Intent(c, WaterWidget::class.java).setAction(action).putExtra("index", index),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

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

    private fun RemoteViews.sport(c: Context, today: LocalDate) {
        setTextViewText(R.id.sport, sportText(today))
        val state = sportState(today)
        setViewVisibility(R.id.done, if (state == null && Challenge.inYear(today)) View.VISIBLE else View.GONE)
        setViewVisibility(R.id.state, if (state != null) View.VISIBLE else View.GONE)
        setTextViewText(R.id.state, state.orEmpty())
        setOnClickPendingIntent(R.id.done, tap(c, SPORT_DONE))
        setOnClickPendingIntent(R.id.root, open(c))
    }

    fun sport(c: Context) = RemoteViews(c.packageName, R.layout.widget_sport).apply { sport(c, LocalDate.now()) }

    fun day(c: Context) = RemoteViews(c.packageName, R.layout.widget_day).apply {
        val today = LocalDate.now()
        val data = Store.data
        val day = data.habitDay(today)
        sport(c, today)
        setTextViewText(R.id.title, today.format("EEEE, d. MMMM"))
        setTextViewText(R.id.streak, "Serie ${data.streak(today)}")
        val rows = listOf(R.id.habit0, R.id.habit1, R.id.habit2, R.id.habit3)
        rows.forEachIndexed { i, id ->
            setTextViewText(id, (if (i in day.done) "✓  " else "○  ") + data.habitNames[i])
            setOnClickPendingIntent(id, tap(c, HABIT, i))
        }
        setTextViewText(R.id.water, "Wasser ${day.water}/$GOAL_WATER")
        setOnClickPendingIntent(R.id.plus, tap(c, WATER_PLUS))
        setOnClickPendingIntent(R.id.minus, tap(c, WATER_MINUS))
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
        when (intent.action) {
            WATER_PLUS -> Store.update(c) { it.addWater(today, 1) }
            WATER_MINUS -> Store.update(c) { it.addWater(today, -1) }
            HABIT -> Store.update(c) { it.toggleHabit(today, intent.getIntExtra("index", 0)) }
            SPORT_DONE -> if (Challenge.inYear(today)) Store.update(c) { it.addReps(today, Challenge.target(today, it.cap)) }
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
