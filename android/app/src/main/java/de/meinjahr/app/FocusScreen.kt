package de.meinjahr.app

import android.Manifest
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun FocusScreen(clock: Clock) = Screen {
    val context = LocalContext.current
    val data = Store.data
    val t = data.timer
    val left = t.remaining(clock.now)

    fun change(timer: Timer) {
        Store.update(context) { it.copy(timer = timer) }
        if (timer.running) FocusAlarm.schedule(context, timer) else FocusAlarm.cancel(context)
    }
    fun start() = change(Store.data.timer.let { it.copy(endAt = System.currentTimeMillis() + it.left * 1000L) })

    // Der Timer startet auch dann, wenn Benachrichtigungen abgelehnt werden
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { start() }

    val activity = LocalActivity.current
    DisposableEffect(t.running) {
        if (t.running) activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    Title("Fokus-Timer")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(!t.isBreak, { change(t.copy(isBreak = false, endAt = 0, left = FOCUS_SEC)) }, { Text("Fokus 25 Min") })
        FilterChip(t.isBreak, { change(t.copy(isBreak = true, endAt = 0, left = BREAK_SEC)) }, { Text("Pause 5 Min") })
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator({ left.toFloat() / t.total }, Modifier.size(240.dp), strokeWidth = 14.dp,
            trackColor = MaterialTheme.colorScheme.surfaceVariant)
        Text("%02d:%02d".format(left / 60, left % 60), fontSize = 56.sp)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
        Button({
            if (t.running) change(t.copy(endAt = 0, left = t.remaining(System.currentTimeMillis())))
            else if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            else start()
        }) { Text(if (t.running) "Pause" else if (t.left < t.total) "Weiter" else "Start") }
        OutlinedButton({ change(t.copy(endAt = 0, left = t.total)) }) { Text("Zurücksetzen") }
    }
    Panel("Woran arbeitest du?") {
        OutlinedTextField(t.task, { v -> Store.update(context) { it.copy(timer = it.timer.copy(task = v.take(140))) } },
            Modifier.fillMaxWidth(), placeholder = { Text("Aufgabe") }, singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Privat", "Arbeit", "DRK").forEach { a ->
                FilterChip(t.area == a, { Store.update(context) { it.copy(timer = it.timer.copy(area = a)) } }, { Text(a) })
            }
        }
    }
    val n = data.rounds[clock.today] ?: 0
    Muted("Heute: $n ${if (n == 1) "Runde" else "Runden"} · ${n * 25} Minuten Fokus")
}
