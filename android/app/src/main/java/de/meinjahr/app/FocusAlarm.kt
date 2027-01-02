package de.meinjahr.app

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import java.time.LocalDate

/** Wecker und Benachrichtigungen, damit die Runde auch bei ausgeschaltetem Bildschirm endet. */
object FocusAlarm {
    private const val RUNNING = 1
    private const val DONE = 2

    private fun open(c: Context) = PendingIntent.getActivity(
        c, 0, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)

    private fun alarm(c: Context) = PendingIntent.getBroadcast(
        c, 0, Intent(c, AlarmReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun notify(c: Context, id: Int, channel: String, build: Notification.Builder.() -> Unit) {
        if (Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("running", "Laufender Timer", NotificationManager.IMPORTANCE_LOW))
        nm.createNotificationChannel(NotificationChannel("done", "Timer abgelaufen", NotificationManager.IMPORTANCE_HIGH))
        nm.notify(id, Notification.Builder(c, channel).setSmallIcon(R.drawable.ic_timer).setContentIntent(open(c)).apply(build).build())
    }

    fun schedule(c: Context, t: Timer) {
        val am = c.getSystemService(AlarmManager::class.java)
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.endAt, alarm(c))
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.endAt, alarm(c))
        }
        c.getSystemService(NotificationManager::class.java).cancel(DONE)
        notify(c, RUNNING, "running") {
            setContentTitle(if (t.isBreak) "Pause läuft" else "Fokus läuft")
            setContentText(t.task.ifBlank { t.area })
            setOngoing(true); setUsesChronometer(true); setChronometerCountDown(true); setWhen(t.endAt); setShowWhen(true)
        }
    }

    fun cancel(c: Context) {
        c.getSystemService(AlarmManager::class.java).cancel(alarm(c))
        c.getSystemService(NotificationManager::class.java).cancel(RUNNING)
    }

    /** Aufgerufen vom Wecker und von der offenen App; wer zuerst kommt, bucht die Runde. */
    fun finishIfDue(c: Context) {
        Store.load(c)
        val before = Store.data.timer
        if (!before.running || System.currentTimeMillis() < before.endAt) return
        Store.update(c) { it.finishTimerIfDue(System.currentTimeMillis(), LocalDate.now()) }
        cancel(c)
        notify(c, DONE, "done") {
            setContentTitle(if (before.isBreak) "Pause vorbei" else "Fokusrunde geschafft")
            setContentText(if (before.isBreak) "Bereit für die nächste Runde?" else "Zeit für 5 Minuten Pause.")
            setAutoCancel(true)
        }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = FocusAlarm.finishIfDue(context)
}
