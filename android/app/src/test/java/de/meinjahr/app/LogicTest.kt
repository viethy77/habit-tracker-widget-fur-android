package de.meinjahr.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LogicTest {
    private val d1 = LocalDate.of(2027, 1, 1)

    @Test fun challengeFollowsTheDayOfYear() {
        assertEquals(1 to Exercise.BURPEE, Challenge.target(d1, 0) to Challenge.exercise(d1))
        assertEquals(2 to Exercise.SQUAT, Challenge.target(d1.plusDays(1), 0) to Challenge.exercise(d1.plusDays(1)))
        assertEquals(3 to Exercise.BURPEE, Challenge.target(d1.plusDays(2), 0) to Challenge.exercise(d1.plusDays(2)))
        assertEquals(365, Challenge.target(LocalDate.of(2027, 12, 31), 0))
        assertEquals(33489, Challenge.yearTotal(Exercise.BURPEE, 0))
        assertEquals(33306, Challenge.yearTotal(Exercise.SQUAT, 0))
        assertEquals(50, Challenge.target(LocalDate.of(2027, 6, 1), 50))
    }

    @Test fun repsStopAtTargetAndSurviveACapChange() {
        val day = LocalDate.of(2027, 2, 9) // Tag 40
        var a = AppData().addReps(day, 30)
        assertFalse(a.sportComplete(day))
        a = a.addReps(day, 30)
        assertEquals(40, a.reps[day])
        assertTrue(a.sportComplete(day))
        assertTrue(a.copy(cap = 100).sportComplete(day))
    }

    @Test fun habitStreakNeedsWaterAndThreeHabits() {
        var a = AppData().addWater(d1, 8).toggleHabit(d1, 0).toggleHabit(d1, 1)
        assertFalse(Habits.full(a.habits[d1]))
        a = a.toggleHabit(d1, 2)
        assertEquals(1, Habits.streak(a.habits, d1))
        assertEquals(1, Habits.streak(a.habits, d1.plusDays(1))) // heute noch offen
        assertEquals(0, Habits.streak(a.habits, d1.plusDays(2)))
    }

    @Test fun timerIsBookedExactlyOnce() {
        val a = AppData(timer = Timer(endAt = 1000))
        assertEquals(a, a.finishTimerIfDue(999, d1))
        val b = a.finishTimerIfDue(1000, d1).finishTimerIfDue(2000, d1)
        assertEquals(1, b.rounds[d1])
        assertTrue(b.timer.isBreak)
        assertEquals(BREAK_SEC, b.timer.left)
    }

    @Test fun backupRoundTripAndRejectsForeignFiles() {
        val a = AppData(name = "Test", cap = 50).addWater(d1, 3).toggleHabit(d1, 1).addReps(d1, 1)
            .copy(rounds = mapOf(d1 to 2), timer = Timer(task = "x", area = "DRK"))
        assertEquals(a, AppData.fromJson(a.toJson()))
        assertThrows(Exception::class.java) { AppData.fromJson("{}") }
    }

    @Test fun thoughtBecomesATask() {
        val a = AppData().addNote("  ", 1).addNote("Geschenk besorgen\nfür Samstag", 1)
        val id = a.notes.single().id
        val b = a.noteToTask(id, "DRK")
        assertTrue(b.notes.isEmpty())
        assertEquals("Geschenk besorgen", b.tasks.single().title)
        assertEquals("Geschenk besorgen\nfür Samstag", b.tasks.single().details)
        assertEquals(b, b.noteToTask(id, "DRK")) // doppelt getippt
        assertEquals(b.addNote("neu", 2), AppData.fromJson(b.addNote("neu", 2).toJson()))
    }

    @Test fun dataFromVersion10StillLoads() {
        val old = org.json.JSONObject(AppData(name = "Test").addWater(d1, 3).toJson()).apply { remove("notes"); remove("tasks"); remove("diary") }
        val a = AppData.fromJson(old.toString())
        assertEquals(3, a.habitDay(d1).water)
        assertTrue(a.notes.isEmpty() && a.tasks.isEmpty())
    }

    @Test fun diaryIsSavedAndEmptyEntriesVanish() {
        val a = AppData().writeDiary(d1, Diary(listOf("Sonne", "", ""), "Knoten binden"))
        assertEquals(a, AppData.fromJson(a.toJson()))
        assertTrue(a.writeDiary(d1, Diary()).diary.isEmpty())
    }

    @Test fun sleepCountsOneSourceAndOnlyLastNight() {
        val zone = ZoneId.of("Europe/Berlin")
        fun at(day: Int, h: Int) = java.time.LocalDateTime.of(2027, 1, day, h, 0).atZone(zone).toInstant()
        val sessions = listOf(
            Sleep("garmin", at(1, 23), at(2, 6), java.time.Duration.ofMinutes(30)),
            Sleep("handy", at(1, 23), at(2, 5)),
            Sleep("garmin", at(1, 1), at(1, 8)), // vorletzte Nacht
        )
        assertEquals(390L, sleepMinutes(sessions, LocalDate.of(2027, 1, 2), zone))
        assertEquals(null, sleepMinutes(emptyList(), d1, zone))
    }

    @Test fun allDayAndMultiDayEvents() {
        val start = d1.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val e = Event(1, "x", start, start + 2 * 86_400_000L, true, "", 0)
        assertEquals(listOf(d1, d1.plusDays(1)), e.days(ZoneId.of("America/New_York")))
    }
}
