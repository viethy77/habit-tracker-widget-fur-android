package de.meinjahr.app

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ContentProvider
import android.content.ContentValues
import android.database.MatrixCursor
import android.net.Uri
import android.provider.CalendarContract.Instances
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId

class FakeCalendar : ContentProvider() {
    override fun onCreate() = true
    override fun query(uri: Uri, columns: Array<String>?, s: String?, a: Array<String>?, o: String?) =
        MatrixCursor(columns!!).apply {
            val begin = LocalDate.of(2027, 1, 2).atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val row = mapOf(Instances.EVENT_ID to 7L, Instances.TITLE to "Zahnarzt", Instances.BEGIN to begin,
                Instances.END to begin + 3_600_000, Instances.ALL_DAY to 0, Instances.EVENT_LOCATION to "Praxis",
                Instances.DISPLAY_COLOR to -0xbb8000, Instances.CALENDAR_ID to 3L)
            addRow(columns.map { row[it] })
        }
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<String>?) = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<String>?) = 0
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SystemTest {
    private val app get() = RuntimeEnvironment.getApplication()

    @Test fun readsEventsFromThePhoneCalendar() {
        Robolectric.buildContentProvider(FakeCalendar::class.java).create("com.android.calendar")
        val day = LocalDate.of(2027, 1, 2)
        assertTrue(CalendarRepo.events(app, day, day).isEmpty()) // ohne Erlaubnis nichts
        shadowOf(app).grantPermissions(Manifest.permission.READ_CALENDAR)
        val e = CalendarRepo.byDay(CalendarRepo.events(app, day, day))[day]!!.single()
        assertEquals(listOf("Zahnarzt", "Praxis"), listOf(e.title, e.place))
        assertTrue(CalendarRepo.events(app, day, day, setOf(3L)).isEmpty()) // abgewählter Kalender
    }

    @Test fun timerSetsAnAlarmAndNotifiesWhenDue() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))
        val notes = shadowOf(app.getSystemService(NotificationManager::class.java))
        val timer = Timer(endAt = System.currentTimeMillis() + 60_000)
        Store.update(app) { AppData(timer = timer) }
        FocusAlarm.schedule(app, timer)
        assertEquals(1, alarms.scheduledAlarms.size)
        assertEquals(1, notes.size())

        Store.update(app) { it.copy(timer = timer.copy(endAt = System.currentTimeMillis() - 1)) }
        AlarmReceiver().onReceive(app, android.content.Intent())
        assertEquals("Fokusrunde geschafft", notes.allNotifications.single().extras.getString("android.title"))
        assertEquals(1, Store.data.rounds[LocalDate.now()])
    }
}
