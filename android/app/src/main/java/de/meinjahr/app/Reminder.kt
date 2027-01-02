package de.meinjahr.app

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Uhrzeiten als Minuten seit Mitternacht. */
data class Reminders(
    val morningOn: Boolean = true, val morning: Int = 7 * 60 + 30,
    val eveningOn: Boolean = true, val evening: Int = 20 * 60 + 30,
)

fun clockText(minutes: Int) = "%02d:%02d".format(minutes / 60, minutes % 60)

fun nextTrigger(now: LocalDateTime, minutes: Int): LocalDateTime {
    val today = now.toLocalDate().atTime(minutes / 60, minutes % 60)
    return if (today.isAfter(now)) today else today.plusDays(1)
}

/** Titel und Text der Erinnerung, oder null, wenn es nichts zu erinnern gibt. */
fun reminderText(data: AppData, morning: Boolean, today: LocalDate): Pair<String, String>? {
    if (morning) {
        val sport = if (Challenge.inYear(today) && !data.sportComplete(today) && today !in data.jokers)
            "Heute: ${Challenge.target(today, data.cap)} × ${Challenge.exercise(today).label}" else quoteFor(today)
        return "Guten Morgen" to sport
    }
    val entry = data.diaryOf(today)
    if (entry.good.all { it.isNotBlank() } && entry.learned.isNotBlank()) return null
    return "Drei gute Dinge?" to "Und was hast du heute gelernt?"
}

/** Ungefähre Wecker: ein paar Minuten Verspätung sind bei Erinnerungen in Ordnung. */
object Reminder {
    private const val MORNING = "de.meinjahr.app.MORNING"
    private const val EVENING = "de.meinjahr.app.EVENING"

    fun schedule(c: Context) {
        Store.load(c)
        val r = Store.data.reminders
        set(c, MORNING, r.morningOn, r.morning)
        set(c, EVENING, r.eveningOn, r.evening)
    }

    private fun set(c: Context, action: String, on: Boolean, minutes: Int) {
        val am = c.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(c, 0, Intent(c, ReminderReceiver::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        if (!on) { am.cancel(pi); return }
        val at = nextTrigger(LocalDateTime.now(), minutes).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    fun allowed(c: Context) = c.getSystemService(NotificationManager::class.java).areNotificationsEnabled()

    fun fired(c: Context, action: String?) {
        Store.load(c)
        if (action == MORNING || action == EVENING) {
            val text = reminderText(Store.data, action == MORNING, LocalDate.now())
            if (text != null && allowed(c)) {
                val nm = c.getSystemService(NotificationManager::class.java)
                nm.createNotificationChannel(NotificationChannel("reminder", "Erinnerungen", NotificationManager.IMPORTANCE_DEFAULT))
                val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
                nm.notify(if (action == MORNING) 1 else 2, Notification.Builder(c, "reminder").setSmallIcon(R.drawable.ic_anchor)
                    .setContentTitle(text.first).setContentText(text.second).setContentIntent(open).setAutoCancel(true).build())
            }
        }
        schedule(c)
    }
}

/** Weckt zur Erinnerung und plant nach Neustart, Update oder Zeitumstellung neu. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Reminder.fired(context, intent.action)
}
