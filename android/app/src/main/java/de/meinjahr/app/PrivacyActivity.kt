package de.meinjahr.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.material3.Text

class PrivacyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AppTheme {
                Surface {
                    Screen {
                        Title("Deine Gesundheitsdaten")
                        Text("Ankerplatz liest Schritte, Schlaf, Ruhepuls und Training aus Health Connect und zeigt sie auf deinem Handy an. " +
                            "Die App speichert diese Werte nicht, schreibt nichts zurück und sendet nichts weiter. " +
                            "Die Freigabe kannst du jederzeit in Health Connect widerrufen.")
                    }
                }
            }
        }
    }
}
