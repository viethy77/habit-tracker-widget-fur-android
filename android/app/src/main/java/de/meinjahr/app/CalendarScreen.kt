package de.meinjahr.app

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val CLOCK = DateTimeFormatter.ofPattern("HH:mm")
private fun time(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(CLOCK)

@Composable
fun EventLine(e: Event, onClick: (() -> Unit)? = null) {
    var m = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Row(m, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(5.dp).height(36.dp).background(Color(e.color).copy(alpha = 1f), RoundedCornerShape(3.dp)))
        Column(Modifier.padding(start = 10.dp)) {
            Text(e.title, maxLines = 2, fontWeight = FontWeight.SemiBold)
            Muted((if (e.allDay) "Ganztägig" else "${time(e.begin)}–${time(e.end)}") + if (e.place.isBlank()) "" else " · ${e.place}")
        }
    }
}

@Composable
fun CalendarScreen(clock: Clock) = Screen {
    val context = LocalContext.current
    val today = clock.today
    var selected by remember { mutableStateOf(today) }
    var asked by remember { mutableIntStateOf(0) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { asked++ }

    Title("Kalender")
    if (!CalendarRepo.allowed(context)) {
        Panel("Kalender verbinden") {
            Text("Die App zeigt die Termine, die auf deinem Handy schon synchronisiert sind (z. B. Google oder Outlook). Sie liest nur und sendet nichts weiter.")
            Button({ permission.launch(Manifest.permission.READ_CALENDAR) }) { Text("Zugriff erlauben") }
            if (asked > 0) TextButton({
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
            }) { Text("Abgelehnt? In den App-Einstellungen erlauben") }
        }
        return@Screen
    }

    val month = YearMonth.from(selected)
    val hidden = Store.data.hiddenCalendars
    val events = remember(month, clock.resumes, asked, hidden) {
        CalendarRepo.byDay(CalendarRepo.events(context, month.atDay(1), month.atEndOfMonth(), hidden))
    }

    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ selected = month.minusMonths(1).atDay(1) }) { Icon(Icons.Rounded.ChevronLeft, "Vorheriger Monat") }
            Text(month.atDay(1).format("MMMM yyyy"), Modifier.weight(1f), fontWeight = FontWeight.Bold,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            IconButton({ selected = month.plusMonths(1).atDay(1) }) { Icon(Icons.Rounded.ChevronRight, "Nächster Monat") }
        }
        Row {
            listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So").forEach {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Muted(it) }
            }
        }
        val offset = month.atDay(1).dayOfWeek.value - 1
        val cells: List<LocalDate?> = List(offset) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
        cells.chunked(7).forEach { week ->
            Row {
                (0..6).forEach { i ->
                    val d = week.getOrNull(i)
                    Box(Modifier.weight(1f).height(44.dp), contentAlignment = Alignment.Center) {
                        if (d != null) {
                            val bg = if (d == selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                            Column(Modifier.size(40.dp).clip(CircleShape).background(bg).clickable { selected = d },
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                Text("${d.dayOfMonth}", fontWeight = if (d == today) FontWeight.Black else FontWeight.Normal,
                                    color = if (d == today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                                Box(Modifier.size(5.dp).background(
                                    if (d in events) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape))
                            }
                        }
                    }
                }
            }
        }
    }

    Panel(selected.format("EEEE, d. MMMM")) {
        val list = events[selected].orEmpty()
        if (list.isEmpty()) Muted("Keine Termine.")
        list.forEach { e -> EventLine(e) { CalendarRepo.openEvent(context, e) } }
    }
    Button({ CalendarRepo.newEvent(context, selected) }, Modifier.fillMaxWidth()) { Text("Neuer Termin") }
    CalendarChoice(remember(clock.resumes, asked) { CalendarRepo.calendars(context) })
}

@Composable
private fun CalendarChoice(calendars: List<Cal>) {
    val context = LocalContext.current
    var open by rememberSaveable { mutableStateOf(false) }
    val hidden = Store.data.hiddenCalendars
    Panel("Welche Kalender?") {
        TextButton({ open = !open }) {
            Text(if (open) "Liste schließen" else "${calendars.count { it.id !in hidden && it.synced }} von ${calendars.size} werden angezeigt")
        }
        if (!open) return@Panel
        calendars.forEach { cal ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(cal.id !in hidden && cal.synced, { on ->
                    Store.update(context) { it.copy(hiddenCalendars = if (on) it.hiddenCalendars - cal.id else it.hiddenCalendars + cal.id) }
                }, enabled = cal.synced)
                Box(Modifier.size(10.dp).background(Color(cal.color).copy(alpha = 1f), CircleShape))
                Column(Modifier.padding(start = 8.dp)) {
                    Text(cal.name)
                    Muted(if (cal.synced) cal.account else "${cal.account} · Synchronisierung ist aus")
                }
            }
        }
        Muted("Fehlt ein Kalender in dieser Liste oder ist seine Synchronisierung aus, schalte sie in deiner Kalender-App ein (Einstellungen, Kalender antippen, „Synchronisieren“). Danach hierher zurückkehren.")
    }
}
