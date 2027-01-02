# habit-tracker-widget-fur-android

**Habit Buddy**: ein Habit-Tracker als Android-Widget für die Claude-App.

- 4 Gewohnheiten direkt im Widget abhaken
- Wasser zählen (8 Gläser), mit einem Glas, das sich füllt
- Oktopus-Buddy, dessen Zustand sich nach den letzten Tagen richtet
- Wochenkreise Montag bis Sonntag und Serie
- Ein Tag ist voll mit 8 Gläsern Wasser und mindestens 3 von 4 Gewohnheiten
- Frühere Tage lassen sich nachträglich ausfüllen

## Dateien

- `widget.js`: Code des Widgets
- `widget.json`: Name, Beschreibung und Änderungswünsche

Das ist keine eigenständige Android-App. Das Widget läuft nur in der Claude-App. Die gespeicherten Einträge (Haken, Wasser) sind nicht Teil dieses Repositorys.

## Android-App „Ankerplatz“

Im Ordner `android/` liegt eine eigenständige App (Kotlin, Jetpack Compose, ab Android 8), unabhängig vom Widget oben.

- **Heute**: Begrüßung mit Oktopus, Spruch des Tages, Überblick
- **Widgets**: Wasser (2×1), Sport (2×2), Tagesübersicht (4×3, mit Blättern in frühere Tage)
- **Mit Claude**: öffnet die Claude-App mit vorbereitetem Text (Ideen oder Wochenzahlen, ohne Tagebuch)
- **Erinnerungen**: morgens und abends, Zeiten einstellbar
- **Für schwache Tage**: 2 Jokertage pro Monat beim Sport; „Heute reicht wenig“ hält die Serie (1 Glas Wasser, 1 guter Moment, höchstens 2-mal pro Woche)
- **Tagebuch**: drei gute Dinge und was ich gelernt habe, pro Tag
- **Garmin-Werte**: Schlaf, Schritte, Ruhepuls und Training über Health Connect (Garmin gibt sie dort ab Android 14 weiter); Hinweis beim Sport nach kurzer Nacht
- **Routinen**: vier Gewohnheiten, Wasser, Wochenkreise, Serie (ohne Buddy)
- **Kalender**: Termine aus dem Handykalender (nur lesen), neue Termine über die Kalender-App
- **Sport**: Challenge 2027, Tag n = n Wiederholungen, abwechselnd Burpees und Kniebeugen; optionales Tageslimit

Die App sendet selbst nichts ins Netz. Ist die Android-Sicherung eingeschaltet, landen die Einträge (auch das Tagebuch) in deiner Google-Sicherung. Eine eigene Sicherungsdatei gibt es unter Einstellungen; sie ist unverschlüsselt.

### Bauen

Braucht JDK 17+ und das Android SDK (Platform 36).

```sh
cd android
./gradlew testDebugUnitTest
./gradlew assembleRelease -PownerName=DeinName -PkeystoreFile=/pfad/meinjahr.keystore -PkeystorePassword=...
```

Ohne `keystoreFile` wird mit dem Debug-Schlüssel signiert. Updates lassen sich nur mit demselben Schlüssel über eine installierte App spielen.
