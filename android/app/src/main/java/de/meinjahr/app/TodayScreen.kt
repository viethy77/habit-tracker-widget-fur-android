package de.meinjahr.app

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.Switch
import androidx.compose.material3.Button
import android.provider.Settings
import android.os.Build
import android.content.Intent
import android.app.TimePickerDialog
import android.Manifest
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
fun TodayScreen(clock: Clock, go: (Tab) -> Unit) = Screen {
    val context = LocalContext.current
    val data = Store.data
    val today = clock.today
    var settings by rememberSaveable { mutableStateOf(false) }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Muted(today.format("EEEE, d. MMMM yyyy"), Modifier.weight(1f))
        IconButton({ settings = true }) { Icon(Icons.Rounded.Settings, "Einstellungen") }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Title(greeting(clock.hour) + if (data.name.isBlank()) "" else ",\n${data.name}")
        }
        Image(painterResource(R.drawable.octopus), "Oktopus", Modifier.size(140.dp))
    }

    Text("Jeder Tag hat seine Gezeiten.", style = MaterialTheme.typography.titleMedium, fontStyle = FontStyle.Italic,
        color = MaterialTheme.colorScheme.primary)

    var asked by remember { mutableIntStateOf(0) }
    val notify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { asked++ }
    val wanted = data.reminders.morningOn || data.reminders.eveningOn
    if (wanted && remember(clock.resumes, asked) { !Reminder.allowed(context) }) Panel("Erinnerungen") {
        Muted("Damit ${clockText(data.reminders.morning)} und ${clockText(data.reminders.evening)} Uhr ankommen, braucht die App Benachrichtigungen.")
        Button({
            if (Build.VERSION.SDK_INT >= 33 && asked == 0) notify.launch(Manifest.permission.POST_NOTIFICATIONS)
            else context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
        }) { Text("Erlauben") }
    }

    // Abends steht das Tagebuch oben, sonst weiter unten
    val diary = @Composable {
        val e = data.diaryOf(today)
        Panel("Tagebuch", onClick = { go(Tab.DIARY) }) {
            val good = e.good.count { it.isNotBlank() }
            Muted(if (e.blank) "Drei gute Dinge und was du gelernt hast" else "$good von 3 guten Dingen" + if (e.learned.isBlank()) "" else " · Gelerntes notiert")
        }
    }
    val evening = clock.hour >= 18
    if (evening) diary()

    Panel("Gedanke des Tages") {
        Text("„${quoteFor(today)}“", style = MaterialTheme.typography.titleLarge, fontStyle = FontStyle.Italic)
    }

    if (Challenge.inYear(today)) {
        Panel {
            Text("Tag ${today.dayOfYear} von ${today.lengthOfYear()}")
            Bar(today.dayOfYear.toFloat() / today.lengthOfYear())
        }
        val target = Challenge.target(today, data.cap)
        Panel("Sport-Challenge", onClick = { go(Tab.SPORT) }) {
            Text("$target × ${Challenge.exercise(today).label}", style = MaterialTheme.typography.headlineSmall)
            Muted(if (data.sportComplete(today)) "Geschafft ✓" else if (today in data.jokers) "Jokertag" else "${data.reps[today] ?: 0} von $target erledigt")
        }
    } else if (today.year < YEAR) {
        Panel { Text("Noch ${ChronoUnit.DAYS.between(today, LocalDate.of(YEAR, 1, 1))} Tage bis $YEAR") }
    }

    HealthPanel(clock)

    val day = data.habitDay(today)
    Panel("Routinen", onClick = { go(Tab.HABITS) }) {
        Text("${day.done.size} von ${data.habitNames.size} · ${day.water}/$GOAL_WATER Gläser Wasser")
        Muted("Serie: ${data.streak(today)} volle Tage" + if (today in data.easy) " · heute reicht wenig" else "")
    }

    val events = remember(today, clock.resumes, data.hiddenCalendars) {
        CalendarRepo.byDay(CalendarRepo.events(context, today, today.plusDays(1), data.hiddenCalendars))[today].orEmpty()
    }
    Panel("Termine heute", onClick = { go(Tab.CALENDAR) }) {
        if (!CalendarRepo.allowed(context)) Muted("Tippe hier, um deinen Kalender zu verbinden.")
        else if (events.isEmpty()) Muted("Heute steht nichts im Kalender.")
        events.take(4).forEach { EventLine(it) }
        if (events.size > 4) Muted("+ ${events.size - 4} weitere")
    }

    if (!evening) diary()
    ClaudePanel(clock)

    if (settings) SettingsDialog { settings = false }
}

@Composable
private fun SettingsDialog(close: () -> Unit) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(Store.data.name) }
    var cap by remember { mutableStateOf(Store.data.cap) }
    var names by remember { mutableStateOf(Store.data.habitNames) }
    var reminders by remember { mutableStateOf(Store.data.reminders) }

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) toast(context, if (writeBackup(context, uri)) "Sicherung gespeichert" else "Sichern hat nicht geklappt")
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val ok = readBackup(context, uri)
            toast(context, if (ok) "Sicherung geladen" else "Das ist keine gültige Sicherung")
            if (ok) close()
        }
    }

    AlertDialog(
        onDismissRequest = close,
        title = { Text("Einstellungen") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it.take(30) }, label = { Text("Dein Name") }, singleLine = true)
                ReminderRow("Morgens", reminders.morningOn, reminders.morning,
                    { reminders = reminders.copy(morningOn = it) }, { reminders = reminders.copy(morning = it) })
                ReminderRow("Abends", reminders.eveningOn, reminders.evening,
                    { reminders = reminders.copy(eveningOn = it) }, { reminders = reminders.copy(evening = it) })
                Text("Sport: höchstens pro Tag")
                listOf(listOf(0 to "Ohne Limit", 30 to "30"), listOf(50 to "50", 100 to "100")).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (v, label) -> FilterChip(cap == v, { cap = v }, { Text(label) }) }
                    }
                }
                names.forEachIndexed { i, value ->
                    OutlinedTextField(value, { v -> names = names.toMutableList().also { it[i] = v.take(40) } },
                        label = { Text("Routine ${i + 1}") }, singleLine = true)
                }
                OutlinedButton({ export.launch("ankerplatz-sicherung.json") }) { Text("Daten sichern") }
                OutlinedButton({ import.launch(arrayOf("*/*")) }) { Text("Sicherung laden") }
                Muted("„Sicherung laden“ ersetzt alle Einträge in der App.")
            }
        },
        confirmButton = {
            TextButton({
                Store.update(context) {
                    it.copy(name = name.trim(), cap = cap, reminders = reminders,
                        habitNames = names.mapIndexed { i, n -> n.trim().ifBlank { Habits.DEFAULT[i] } })
                }
                Reminder.schedule(context)
                close()
            }) { Text("Speichern") }
        },
        dismissButton = { TextButton(close) { Text("Abbrechen") } },
    )
}

@Composable
private fun ReminderRow(label: String, on: Boolean, minutes: Int, setOn: (Boolean) -> Unit, setTime: (Int) -> Unit) {
    val context = LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("$label erinnern", Modifier.weight(1f))
        TextButton({ TimePickerDialog(context, { _, h, m -> setTime(h * 60 + m) }, minutes / 60, minutes % 60, true).show() }, enabled = on) {
            Text(clockText(minutes))
        }
        Switch(on, setOn)
    }
}

private fun toast(c: Context, text: String) = Toast.makeText(c, text, Toast.LENGTH_SHORT).show()

private fun writeBackup(c: Context, uri: Uri) = runCatching {
    c.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(Store.data.toJson().toByteArray()) }
}.isSuccess

private fun readBackup(c: Context, uri: Uri) = runCatching {
    val loaded = AppData.fromJson(c.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() })
    Store.update(c) { loaded }
    Reminder.schedule(c)
}.isSuccess
