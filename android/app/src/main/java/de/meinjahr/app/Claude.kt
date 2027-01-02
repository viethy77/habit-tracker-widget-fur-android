package de.meinjahr.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDate

private const val ABOUT = "Ich nutze meine eigene Android-App „Ankerplatz“: Begrüßung mit Oktopus, vier Routinen und Wasser mit Serie, " +
    "Jokertage und „Heute reicht wenig“, Sport-Challenge 2027 (Tag n = n Wiederholungen Burpees oder Kniebeugen), " +
    "Tagebuch, Kalender, Garmin-Werte, Erinnerungen und Widgets."

fun ideasPrompt() = "$ABOUT\n\nWelche drei Ideen könnten mein Jahr und die App noch bereichern? Frag mich zuerst, was mir gerade schwerfällt."

/** Nur Zahlen der letzten sieben Tage, bewusst ohne Tagebuchtexte und Namen. */
fun weekPrompt(data: AppData, today: LocalDate): String {
    val days = (0L..6L).map { today.minusDays(it) }
    return "$ABOUT\n\nMeine letzten 7 Tage: ${days.count { Habits.full(data.habits[it]) }} volle Tage, " +
        "${days.count { data.easyDone(it) }} leichte Tage, Sport an ${days.count { data.sportComplete(it) }} Tagen, " +
        "${days.count { it in data.jokers }} Joker, Wasser im Schnitt ${days.sumOf { data.habitDay(it).water } / 7} Gläser, " +
        "Tagebuch an ${days.count { it in data.diary }} Tagen.\n\nWas fällt dir auf, und was wäre ein kleiner Schritt für nächste Woche?"
}

/** Übergibt den Text an die Claude-App. Gesendet wird erst, wenn man dort selbst abschickt. */
private fun ask(c: Context, text: String) {
    c.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Ankerplatz", text))
    val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    runCatching { c.startActivity(Intent(share).setPackage("com.anthropic.claude")) }.onFailure {
        Toast.makeText(c, "Text ist auch in der Zwischenablage", Toast.LENGTH_LONG).show()
        runCatching { c.startActivity(Intent.createChooser(share, "Teilen mit")) }
    }
}

@Composable
fun ClaudePanel(clock: Clock) = Panel("Mit Claude") {
    val context = LocalContext.current
    Button({ ask(context, ideasPrompt()) }) { Text("Neue Ideen holen") }
    OutlinedButton({ ask(context, weekPrompt(Store.data, clock.today)) }) { Text("Meine Woche besprechen") }
    Muted("Öffnet Claude mit vorbereitetem Text. Gesendet wird erst, wenn du dort abschickst. Dein Tagebuch ist nicht dabei.")
}
