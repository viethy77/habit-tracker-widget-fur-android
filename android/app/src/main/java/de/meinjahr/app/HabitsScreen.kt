package de.meinjahr.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
fun HabitsScreen(clock: Clock) = Screen {
    val context = LocalContext.current
    val data = Store.data
    val today = clock.today
    // null = heute, damit die Ansicht um Mitternacht mitwandert
    var picked by remember { mutableStateOf<LocalDate?>(null) }
    val day = picked ?: today
    fun show(d: LocalDate) { picked = d.takeIf { it < today } }
    val entry = data.habitDay(day)
    val streak = data.streak(today)

    Title("Routinen")
    Muted("Serie: $streak ${if (streak == 1) "Tag" else "Tage"} · Voller Tag = $GOAL_WATER Gläser Wasser und mindestens 3 von 4")
    DaySwitcher(day, today, today.minusDays(BACK_DAYS), ::show)

    Panel(if (Habits.full(entry)) "Tag voll! 🎉" else if (data.easyDone(day)) "Leichter Tag geschafft" else "${entry.done.size} von ${data.habitNames.size}") {
        data.habitNames.forEachIndexed { i, name ->
            Row(Modifier.fillMaxWidth().clickable { Store.update(context) { it.toggleHabit(day, i) } }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Dot(i in entry.done, 32.dp)
                Text(name, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }

    Panel("Wasser: ${entry.water}/$GOAL_WATER Gläser") {
        Bar(entry.water.toFloat() / GOAL_WATER)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button({ Store.update(context) { it.addWater(day, 1) } }) { Text("+ 1 Glas") }
            OutlinedButton({ Store.update(context) { it.addWater(day, -1) } }, enabled = entry.water > 0) { Text("− 1") }
        }
    }

    if (day in data.easy) Panel("Heute reicht wenig".takeIf { day == today } ?: "Leichter Tag") {
        val diary = data.diaryOf(day)
        Text((if (entry.water >= 1) "✓ " else "○ ") + "1 Glas Wasser")
        Text((if (diary.good.any { it.isNotBlank() }) "✓ " else "○ ") + "1 guter Moment")
        OutlinedTextField(diary.good[0], { v ->
            Store.update(context) { d ->
                val e = d.diaryOf(day)
                d.writeDiary(day, e.copy(good = listOf(v.take(1000)) + e.good.drop(1)))
            }
        }, Modifier.fillMaxWidth(), label = { Text("Ein guter Moment (steht auch im Tagebuch)") })
        if (data.easyDone(day)) Muted("Das reicht. Deine Serie bleibt.")
        TextButton({ Store.update(context) { it.copy(easy = it.easy - day) } }) { Text("Doch ein normaler Tag") }
    } else if (day >= today.minusDays(1) && !Habits.full(entry)) Panel {
        OutlinedButton({ Store.update(context) { it.makeEasy(day, today) } }, enabled = data.canBeEasy(day, today)) {
            Text(if (day == today) "Heute reicht wenig" else "Gestern reichte wenig")
        }
        Muted("1 Glas Wasser und 1 guter Moment halten die Serie. Noch ${data.easyLeft(day)}-mal in dieser Woche.")
    }

    val monday = day.minusDays(day.dayOfWeek.value - 1L)
    Panel("Woche") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            (0L..6L).forEach { i ->
                val d = monday.plusDays(i)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val reachable = d <= today && d >= today.minusDays(BACK_DAYS)
                    Dot(Habits.full(data.habits[d]), 32.dp, easy = data.easyDone(d), onClick = if (reachable) ({ show(d) }) else null)
                    Text(d.format("EE").take(2), fontWeight = if (d == day) FontWeight.Black else FontWeight.Normal)
                }
            }
        }
    }
}
