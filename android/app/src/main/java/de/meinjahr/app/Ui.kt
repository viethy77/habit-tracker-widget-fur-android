package de.meinjahr.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Light = lightColorScheme(
    primary = Color(0xFF2E5E7E), onPrimary = Color.White, primaryContainer = Color(0xFFCFE6F5), onPrimaryContainer = Color(0xFF0B2B40),
    secondaryContainer = Color(0xFFFFE3B3), onSecondaryContainer = Color(0xFF402A00),
    tertiary = Color(0xFF2E7D4F), onTertiary = Color.White,
    background = Color(0xFFF6F4F0), surface = Color(0xFFF6F4F0), surfaceContainer = Color(0xFFEDEAE4),
    surfaceContainerHighest = Color.White, surfaceVariant = Color(0xFFE6E2DA),
)
private val Dark = darkColorScheme(
    primary = Color(0xFF8CC8EC), onPrimary = Color(0xFF00344F), primaryContainer = Color(0xFF1F4A66), onPrimaryContainer = Color(0xFFCFE6F5),
    secondaryContainer = Color(0xFF5C4414), onSecondaryContainer = Color(0xFFFFE3B3),
    tertiary = Color(0xFF6FD69A), onTertiary = Color(0xFF00391C),
    background = Color(0xFF11161B), surface = Color(0xFF11161B), surfaceContainer = Color(0xFF181F26),
    surfaceContainerHighest = Color(0xFF1F2830), surfaceVariant = Color(0xFF2B353E),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)

fun LocalDate.format(pattern: String): String = format(DateTimeFormatter.ofPattern(pattern, Locale.GERMANY))

@Composable
fun Screen(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp), content = content,
)

@Composable
fun Panel(title: String? = null, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest)
    val body: @Composable ColumnScope.() -> Unit = {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (title != null) Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
    if (onClick == null) Card(Modifier.fillMaxWidth(), colors = colors, content = body)
    else Card(onClick, Modifier.fillMaxWidth(), colors = colors, content = body)
}

@Composable
fun Title(text: String) = Text(text, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)

@Composable
fun Bar(progress: Float, modifier: Modifier = Modifier) = LinearProgressIndicator(
    { progress.coerceIn(0f, 1f) }, modifier.fillMaxWidth(), trackColor = MaterialTheme.colorScheme.surfaceVariant, drawStopIndicator = {})

@Composable
fun Muted(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
fun DaySwitcher(day: LocalDate, today: LocalDate, min: LocalDate, onDay: (LocalDate) -> Unit) =
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton({ onDay(day.minusDays(1)) }, enabled = day > min) { Icon(Icons.Rounded.ChevronLeft, "Einen Tag zurück") }
        Text(when (day) { today -> "Heute"; today.minusDays(1) -> "Gestern"; else -> day.format("EEEE, d. MMMM") },
            Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontWeight = FontWeight.Bold)
        IconButton({ onDay(day.plusDays(1)) }, enabled = day < today) { Icon(Icons.Rounded.ChevronRight, "Einen Tag vor") }
    }

@Composable
fun Dot(done: Boolean, size: Dp, outline: Color = MaterialTheme.colorScheme.outline, easy: Boolean = false, onClick: (() -> Unit)? = null) {
    val fill = MaterialTheme.colorScheme.tertiary
    var m = Modifier.size(size).background(if (done) fill else if (easy) fill.copy(alpha = 0.4f) else outline.copy(alpha = 0.18f), CircleShape)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Box(m, contentAlignment = Alignment.Center) {
        if (done || easy) Icon(Icons.Rounded.Check, if (done) "erledigt" else "leichter Tag", Modifier.size(size * 0.7f),
            tint = MaterialTheme.colorScheme.onTertiary)
    }
}
