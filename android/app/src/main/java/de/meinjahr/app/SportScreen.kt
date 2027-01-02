package de.meinjahr.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
fun SportScreen(clock: Clock) = Screen {
    val context = LocalContext.current
    val data = Store.data
    val today = clock.today
    val first = LocalDate.of(YEAR, 1, 1)
    var picked by remember { mutableStateOf<LocalDate?>(null) }

    Title("Sport-Challenge $YEAR")
    if (today < first) {
        Muted("Start am 1. Januar $YEAR mit 1 Burpee.")
        return@Screen
    }
    val last = minOf(today, LocalDate.of(YEAR, 12, 31))
    val day = picked ?: last
    val target = Challenge.target(day, data.cap)
    val done = (data.reps[day] ?: 0).coerceAtMost(target)
    val exercise = Challenge.exercise(day)
    val complete = data.sportComplete(day)
    val joker = day in data.jokers

    DaySwitcher(day, today, first) { picked = it.takeIf { d -> d < last } }

    Panel("Tag ${day.dayOfYear}") {
        Text("$target × ${exercise.label}", style = MaterialTheme.typography.displaySmall)
        Bar(if (complete) 1f else done.toFloat() / target)
        Muted(if (complete) "Geschafft ✓" else if (joker) "Jokertag: heute ist frei" else "$done erledigt, noch ${target - done}")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 5, 10).forEach { n ->
                OutlinedButton({ Store.update(context) { it.addReps(day, n) } }, enabled = !complete) { Text("+$n") }
            }
        }
        Button({ Store.update(context) { it.addReps(day, target) } }, enabled = !complete) { Text("Alles geschafft") }
        if (done > 0 || complete) TextButton({ Store.update(context) { it.addReps(day, -Int.MAX_VALUE / 2) } }) { Text("Tag zurücksetzen") }
        if (joker) TextButton({ Store.update(context) { it.copy(jokers = it.jokers - day) } }) { Text("Joker zurücknehmen") }
        else if (!complete) {
            val left = data.jokersLeft(day)
            OutlinedButton({ Store.update(context) { it.useJoker(day) } }, enabled = left > 0) { Text("Joker einsetzen") }
            Muted("Noch $left von $JOKERS_PER_MONTH Jokern im ${day.format("MMMM")}")
        }
        if (day == today && Health.vitals?.takeIf { it.day == today }?.shortNight == true)
            Text("Laut Garmin war die Nacht kurz. Mach kleine Sätze oder hol den Rest an einem besseren Tag nach.")
        if (target > 50) Muted("Tipp: in Sätze aufteilen und über den Tag verteilen. Bei Schmerzen abbrechen.")
    }

    // Nachholen: die letzten offenen Tage
    val open = generateSequence(last.minusDays(1)) { it.minusDays(1) }
        .takeWhile { it >= first }.filterNot { data.sportComplete(it) || it in data.jokers }.take(5).toList()
    if (open.isNotEmpty()) Panel("Noch offen") {
        open.forEach { d ->
            TextButton({ picked = d }) {
                Text("${d.format("d. MMM")}: ${Challenge.target(d, data.cap)} × ${Challenge.exercise(d).label}")
            }
        }
    }

    Panel("Dein Jahr") {
        Text("${data.sportDone.count { it.year == YEAR }} Tage geschafft")
        Exercise.entries.forEach { e ->
            val sum = data.reps.filterKeys { it.year == YEAR && Challenge.exercise(it) == e }.values.sum()
            Muted("${e.label}: %,d von %,d".format(java.util.Locale.GERMANY, sum, Challenge.yearTotal(e, data.cap)))
        }
    }
}
