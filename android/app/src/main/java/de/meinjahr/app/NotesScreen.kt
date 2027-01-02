package de.meinjahr.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId

/** Schnelles Festhalten, auf „Heute“ und auf der Gedankenseite. */
@Composable
fun CapturePanel() = Panel("Spontaner Gedanke") {
    val context = LocalContext.current
    var text by rememberSaveable { mutableStateOf("") }
    OutlinedTextField(text, { text = it.take(4000) }, Modifier.fillMaxWidth(), placeholder = { Text("Was geht dir durch den Kopf?") }, minLines = 2)
    Button({
        Store.update(context) { it.addNote(text, System.currentTimeMillis()) }
        text = ""
    }, enabled = text.isNotBlank()) { Text("Festhalten") }
}

@Composable
fun NotesScreen(go: (Tab) -> Unit) = Screen {
    val context = LocalContext.current
    val data = Store.data
    var editNote by remember { mutableStateOf<Note?>(null) }
    var editTask by remember { mutableStateOf<Task?>(null) }
    var delete by remember { mutableStateOf<Pair<String, (AppData) -> AppData>?>(null) }

    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton({ go(Tab.TODAY) }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Zurück") }
        Title("Gedanken & Aufgaben")
    }
    CapturePanel()

    data.notes.forEach { note ->
        Panel {
            Text(note.text)
            Muted(Instant.ofEpochMilli(note.createdAt).atZone(ZoneId.systemDefault()).toLocalDate().format("d. MMMM"))
            Muted("Als Aufgabe übernehmen:")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AREAS.forEach { a -> AssistChip({ Store.update(context) { it.noteToTask(note.id, a) } }, { Text(a) }) }
            }
            Row {
                TextButton({ editNote = note }) { Text("Bearbeiten") }
                TextButton({ delete = note.text to { d -> d.copy(notes = d.notes.filterNot { it.id == note.id }) } }) { Text("Löschen") }
            }
        }
    }

    listOf(false to "Offene Aufgaben", true to "Erledigt").forEach { (done, heading) ->
        val tasks = data.tasks.filter { it.done == done }
        if (tasks.isNotEmpty()) Panel(heading) {
            tasks.forEach { task ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(task.done, { v ->
                        Store.update(context) { d -> d.copy(tasks = d.tasks.map { if (it.id == task.id) it.copy(done = v) else it }) }
                    })
                    androidx.compose.foundation.layout.Column(Modifier.weight(1f).padding(start = 4.dp)) {
                        Text(task.title, textDecoration = if (done) TextDecoration.LineThrough else null,
                            style = MaterialTheme.typography.bodyLarge)
                        Muted(task.area)
                        if (task.details.isNotBlank()) Muted(task.details)
                    }
                }
                Row(Modifier.padding(start = 40.dp)) {
                    if (!done) TextButton({
                        Store.update(context) { it.copy(timer = it.timer.copy(task = task.title.take(140), area = task.area)) }
                        go(Tab.FOCUS)
                    }) { Text("Fokus") }
                    TextButton({ editTask = task }) { Text("Bearbeiten") }
                    TextButton({ delete = task.title to { d -> d.copy(tasks = d.tasks.filterNot { it.id == task.id }) } }) { Text("Löschen") }
                }
            }
        }
    }

    editNote?.let { note ->
        EditDialog(note.text, single = false, { editNote = null }) { text ->
            Store.update(context) { d -> d.copy(notes = d.notes.map { if (it.id == note.id) it.copy(text = text) else it }) }
        }
    }
    editTask?.let { task ->
        EditDialog(task.title, single = true, { editTask = null }) { text ->
            Store.update(context) { d -> d.copy(tasks = d.tasks.map { if (it.id == task.id) it.copy(title = text.take(140)) else it }) }
        }
    }
    delete?.let { (label, change) ->
        AlertDialog(
            onDismissRequest = { delete = null },
            title = { Text("Wirklich löschen?") },
            text = { Text(label, maxLines = 4) },
            confirmButton = { TextButton({ Store.update(context, change); delete = null }) { Text("Löschen") } },
            dismissButton = { TextButton({ delete = null }) { Text("Abbrechen") } },
        )
    }
}

@Composable
private fun EditDialog(start: String, single: Boolean, close: () -> Unit, save: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(start) }
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Bearbeiten") },
        text = { OutlinedTextField(text, { text = it.take(4000) }, singleLine = single) },
        confirmButton = { TextButton({ save(text.trim()); close() }, enabled = text.isNotBlank()) { Text("Speichern") } },
        dismissButton = { TextButton(close) { Text("Abbrechen") } },
    )
}
