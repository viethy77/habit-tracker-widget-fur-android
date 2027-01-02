package de.meinjahr.app

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDateTime
import java.time.ZoneId

/** Bilder jeder Seite zur Sichtprüfung: gradle recordRoborazziDebug */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h880dp-xhdpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private fun shot(tab: Tab) {
        val c = RuntimeEnvironment.getApplication()
        val now = LocalDateTime.of(2027, 1, 2, 7, 30)
        val today = now.toLocalDate()
        Store.update(c) {
            AppData(name = "Alex").addWater(today, 3).toggleHabit(today, 0)
                .addNote("Wanderroute für Ostern suchen", 1).noteToTask(1, "Privat").addNote("Idee: Erste-Hilfe-Kurs auffrischen", 2)
        }
        Store.update(c) { it.writeDiary(today, Diary(listOf("Spaziergang in der Sonne", "Gutes Gespräch", ""), "Dass kleine Sätze reichen")) }
        Health.vitals = Vitals(today, steps = 4210, sleepMinutes = 335, restingPulse = 58)
        val clock = Clock(now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), 1)
        compose.setContent { AppTheme { App(tab, clock) } }
        compose.onRoot().captureRoboImage("build/shots/${tab.name.lowercase()}.png")
    }

    @Test fun today() = shot(Tab.TODAY)
    @Test fun focus() = shot(Tab.FOCUS)
    @Test fun habits() = shot(Tab.HABITS)
    @Test fun calendar() = shot(Tab.CALENDAR)
    @Test fun sport() = shot(Tab.SPORT)
    @Test fun notes() = shot(Tab.NOTES)
    @Test fun diary() = shot(Tab.DIARY)
}
