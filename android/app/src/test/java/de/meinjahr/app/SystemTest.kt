package de.meinjahr.app

import android.Manifest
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

    @Test fun remindersAreScheduledAndShown() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val alarms = shadowOf(app.getSystemService(android.app.AlarmManager::class.java))
        val notes = shadowOf(app.getSystemService(android.app.NotificationManager::class.java))
        Store.update(app) { AppData() }
        Reminder.schedule(app)
        assertEquals(2, alarms.scheduledAlarms.size)
        ReminderReceiver().onReceive(app, android.content.Intent("de.meinjahr.app.MORNING"))
        assertEquals("Guten Morgen", notes.allNotifications.single().extras.getString("android.title"))
        Store.update(app) { it.copy(reminders = Reminders(morningOn = false, eveningOn = false)) }
        Reminder.schedule(app)
        assertEquals(0, alarms.scheduledAlarms.size)
    }

    @Test fun widgetsRenderAndReactToTaps() {
        Store.update(app) { AppData() }
        val today = LocalDate.now()
        fun view() = Widgets.day(app).apply(app, android.widget.FrameLayout(app))
        view().findViewById<android.view.View>(R.id.plus).performClick()
        view().findViewById<android.view.View>(R.id.habit1).performClick()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        // Robolectric stellt den Broadcast nach dem Klick nicht immer zu, deshalb direkt an den Empfänger
        shadowOf(app).broadcastIntents.toList().forEach { if (it.component?.className == WaterWidget::class.java.name) Widgets.handle(app, it) }
        assertEquals(1, Store.data.habitDay(today).water)
        assertEquals(setOf(1), Store.data.habitDay(today).done)
        assertEquals("1/8", view().findViewById<android.widget.TextView>(R.id.water).text.toString())
        Widgets.water(app).apply(app, android.widget.FrameLayout(app))
        Widgets.sport(app).apply(app, android.widget.FrameLayout(app))
    }

    @Test fun largeWidgetPagesBackAndFillsInThatDay() {
        Store.update(app) { AppData() }
        val today = LocalDate.now()
        fun tapOn(id: Int) {
            shadowOf(app).clearBroadcastIntents()
            Widgets.day(app).apply(app, android.widget.FrameLayout(app)).findViewById<android.view.View>(id).performClick()
            shadowOf(android.os.Looper.getMainLooper()).idle()
            shadowOf(app).broadcastIntents.toList().forEach { Widgets.handle(app, it) }
        }
        tapOn(R.id.prev)
        assertEquals(today.minusDays(1), Widgets.shownDay(app))
        tapOn(R.id.plus)
        assertEquals(1, Store.data.habitDay(today.minusDays(1)).water)
        assertEquals(0, Store.data.habitDay(today).water)
        // das kleine Widget bleibt bei heute
        shadowOf(app).clearBroadcastIntents()
        Widgets.water(app).apply(app, android.widget.FrameLayout(app)).findViewById<android.view.View>(R.id.plus).performClick()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        shadowOf(app).broadcastIntents.toList().forEach { Widgets.handle(app, it) }
        assertEquals(1, Store.data.habitDay(today).water)
        tapOn(R.id.next)
        assertEquals(today, Widgets.shownDay(app))
    }

    @Test fun weekSummaryContainsNoDiaryText() {
        val today = LocalDate.of(2027, 1, 2)
        val data = AppData(name = "Geheim").writeDiary(today, Diary(listOf("Vertraulich", "", ""), "Privat gelernt"))
        val text = weekPrompt(data, today)
        assertTrue("Tagebuch an 1 Tagen" in text)
        assertTrue(listOf("Geheim", "Vertraulich", "Privat gelernt").none { it in text })
    }

    @Test fun readsEventsFromThePhoneCalendar() {
        Robolectric.buildContentProvider(FakeCalendar::class.java).create("com.android.calendar")
        val day = LocalDate.of(2027, 1, 2)
        assertTrue(CalendarRepo.events(app, day, day).isEmpty()) // ohne Erlaubnis nichts
        shadowOf(app).grantPermissions(Manifest.permission.READ_CALENDAR)
        val e = CalendarRepo.byDay(CalendarRepo.events(app, day, day))[day]!!.single()
        assertEquals(listOf("Zahnarzt", "Praxis"), listOf(e.title, e.place))
        assertTrue(CalendarRepo.events(app, day, day, setOf(3L)).isEmpty()) // abgewählter Kalender
    }
}
