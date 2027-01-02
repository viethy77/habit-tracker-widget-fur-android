package de.meinjahr.app

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDate

@Composable
fun DiaryScreen(clock: Clock, go: (Tab) -> Unit) = Screen {
    val context = LocalContext.current
    val data = Store.data
    val today = clock.today
    // null = heute, damit die Ansicht um Mitternacht mitwandert
    var picked by remember { mutableStateOf<LocalDate?>(null) }
    val day = picked ?: today
    fun show(d: LocalDate) { picked = d.takeIf { it < today } }
    val entry = data.diaryOf(day)
    fun save(change: (Diary) -> Diary) = Store.update(context) { it.writeDiary(day, change(it.diaryOf(day))) }

    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton({ go(Tab.TODAY) }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Zurück") }
        Title("Tagebuch")
    }
    DaySwitcher(day, today, today.minusDays(730), ::show)
    Panel("Drei Dinge, die heute gut waren".takeIf { day == today } ?: "Drei Dinge, die gut waren") {
        entry.good.forEachIndexed { i, text ->
            OutlinedTextField(text, { v -> save { d -> d.copy(good = d.good.toMutableList().also { it[i] = v.take(1000) }) } },
                Modifier.fillMaxWidth(), label = { Text("${i + 1}.") })
        }
    }
    Panel(if (day == today) "Was habe ich heute gelernt?" else "Was habe ich gelernt?") {
        OutlinedTextField(entry.learned, { v -> save { it.copy(learned = v.take(4000)) } }, Modifier.fillMaxWidth(), minLines = 3)
    }
    Muted("Wird beim Tippen gespeichert.")

    val earlier = data.diary.keys.filter { it != day }.sortedDescending().take(14)
    if (earlier.isNotEmpty()) Panel("Nachlesen") {
        earlier.forEach { d ->
            val e = data.diaryOf(d)
            TextButton({ show(d) }) {
                Text("${d.format("EE, d. MMM")}: ${(e.good + e.learned).first { it.isNotBlank() }}", maxLines = 1)
            }
        }
    }
}
