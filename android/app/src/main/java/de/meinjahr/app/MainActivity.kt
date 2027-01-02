package de.meinjahr.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        Store.load(this)
        setContent { AppTheme { App() } }
    }

    override fun onResume() {
        super.onResume()
        Reminder.schedule(this)
        Widgets.refresh(this)
        lifecycleScope.launch { Health.refresh(this@MainActivity) }
    }
}

/** DIARY hat keinen Platz in der Leiste und wird von „Heute“ aus geöffnet. */
enum class Tab(val label: String) { TODAY("Heute"), HABITS("Routinen"), CALENDAR("Kalender"), SPORT("Sport"), DIARY("Tagebuch") }

/** Uhrzeit und Anzahl der Rückkehren in die App, solange sie sichtbar ist. */
data class Clock(val now: Long, val resumes: Int) {
    private val zoned get() = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())
    val today get() = zoned.toLocalDate()
    val hour get() = zoned.hour
}

@Composable
fun rememberClock(): Clock {
    val owner = LocalLifecycleOwner.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var resumes by remember { mutableIntStateOf(0) }
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            resumes++
            while (true) {
                now = System.currentTimeMillis()
                delay(500)
            }
        }
    }
    return Clock(now, resumes)
}

@Composable
fun App(start: Tab = Tab.TODAY, clock: Clock = rememberClock()) {
    var tab by rememberSaveable { mutableStateOf(start) }
    val saved = rememberSaveableStateHolder()
    BackHandler(tab != Tab.TODAY) { tab = Tab.TODAY }
    Scaffold(bottomBar = {
        NavigationBar {
            Tab.entries.filter { it != Tab.DIARY }.forEach { t ->
                val icon = when (t) {
                    Tab.TODAY -> Icons.Rounded.WbSunny
                    Tab.HABITS -> Icons.Rounded.CheckCircle
                    Tab.CALENDAR -> Icons.Rounded.CalendarMonth
                    Tab.SPORT -> Icons.Rounded.FitnessCenter
                    Tab.DIARY -> Icons.Rounded.WbSunny
                }
                NavigationBarItem(selected = tab == t || (tab == Tab.DIARY && t == Tab.TODAY), onClick = { tab = t }, icon = { Icon(icon, null) },
                    label = { Text(t.label, maxLines = 1, style = MaterialTheme.typography.labelSmall) })
            }
        }
    }) { pad ->
        Box(Modifier.padding(pad)) {
            saved.SaveableStateProvider(tab) {
                when (tab) {
                    Tab.TODAY -> TodayScreen(clock) { tab = it }
                    Tab.HABITS -> HabitsScreen(clock)
                    Tab.CALENDAR -> CalendarScreen(clock)
                    Tab.SPORT -> SportScreen(clock)
                    Tab.DIARY -> DiaryScreen(clock) { tab = it }
                }
            }
        }
    }
}
