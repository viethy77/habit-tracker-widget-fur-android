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

    @Test fun backupRoundTripAndRejectsForeignFiles() {
        val a = AppData(name = "Test", cap = 50).addWater(d1, 3).toggleHabit(d1, 1).addReps(d1, 1)
            .copy(hiddenCalendars = setOf(3L))
        assertEquals(a, AppData.fromJson(a.toJson()))
        assertThrows(Exception::class.java) { AppData.fromJson("{}") }
    }

    @Test fun entriesFromRemovedFeaturesSurviveTheUpdate() {
        val old = org.json.JSONObject(AppData(name = "Test").addWater(d1, 3).toJson())
            .put("notes", org.json.JSONArray("""[{"id":1,"text":"Idee","createdAt":2}]"""))
            .put("rounds", org.json.JSONObject("""{"2027-01-01":2}"""))
            .put("timer", org.json.JSONObject("""{"endAt":0}"""))
        val saved = org.json.JSONObject(AppData.fromJson(old.toString()).addWater(d1, 1).toJson())
        assertEquals("Idee", saved.getJSONArray("notes").getJSONObject(0).getString("text"))
        assertEquals(2, saved.getJSONObject("rounds").getInt("2027-01-01"))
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
