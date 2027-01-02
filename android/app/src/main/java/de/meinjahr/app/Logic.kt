package de.meinjahr.app

import java.time.LocalDate

const val YEAR = 2027
const val GOAL_WATER = 8
const val BACK_DAYS = 30L
const val JOKERS_PER_MONTH = 2
const val EASY_PER_WEEK = 2

enum class Exercise(val label: String) { BURPEE("Burpees"), SQUAT("Kniebeugen") }

/** Tag n des Jahres = n Wiederholungen; ungerade Tage Burpees, gerade Kniebeugen. */
object Challenge {
    fun inYear(date: LocalDate) = date.year == YEAR
    fun exercise(date: LocalDate) = if (date.dayOfYear % 2 == 1) Exercise.BURPEE else Exercise.SQUAT
    fun target(date: LocalDate, cap: Int): Int = if (cap > 0) minOf(date.dayOfYear, cap) else date.dayOfYear
    fun yearTotal(e: Exercise, cap: Int): Int = (0 until LocalDate.of(YEAR, 1, 1).lengthOfYear())
        .map { LocalDate.of(YEAR, 1, 1).plusDays(it.toLong()) }
        .filter { exercise(it) == e }
        .sumOf { target(it, cap) }
}

data class HabitDay(val done: Set<Int> = emptySet(), val water: Int = 0)

object Habits {
    val DEFAULT = listOf("Bewegung", "Lesen", "Etwas nur für mich getan", "Früh ins Bett gehen")

    /** Voller Tag: alle Gläser Wasser und höchstens eine Gewohnheit offen. */
    fun full(day: HabitDay?) = day != null && day.water >= GOAL_WATER && day.done.size >= DEFAULT.size - 1

    /** Serie voller Tage. Erfüllte leichte Tage halten sie, zählen aber nicht mit. Ein offener heutiger Tag bricht sie nicht. */
    fun streak(log: Map<LocalDate, HabitDay>, today: LocalDate, easyDone: (LocalDate) -> Boolean = { false }): Int {
        var day = if (full(log[today]) || easyDone(today)) today else today.minusDays(1)
        var n = 0
        while (true) {
            if (full(log[day])) n++ else if (!easyDone(day)) return n
            day = day.minusDays(1)
        }
    }
}

fun greeting(hour: Int) = when (hour) {
    in 4..10 -> "Guten Morgen"
    in 11..17 -> "Hallo"
    else -> "Guten Abend"
}

// Eigene Sprüche ohne Zuschreibung, damit niemandem ein falsches Zitat in den Mund gelegt wird.
val QUOTES = listOf(
    "Heute zählt nicht perfekt, heute zählt angefangen.",
    "Ein kleiner Schritt ist mehr als ein großer Vorsatz.",
    "Du musst nicht schnell sein, nur wiederkommen.",
    "Was du täglich tust, wird zu dem, was du bist.",
    "Pausen gehören zum Weg.",
    "Fang an, bevor du dich bereit fühlst.",
    "Ein ausgelassener Tag ist kein verlorenes Jahr.",
    "Mach es dir leicht, das Richtige zu tun.",
    "Dein Tempo ist das richtige Tempo.",
    "Erst das Wichtige, dann das Laute.",
    "Fünf Minuten sind besser als null.",
    "Stolz entsteht aus gehaltenen Versprechen an dich selbst.",
    "Nicht alles auf einmal. Aber heute etwas.",
    "Gut für dich zu sorgen ist keine Nebensache.",
    "Mut ist oft leise und fängt einfach an.",
    "Vergleich dich mit gestern, nicht mit anderen.",
    "Ein Nein zu viel Trubel ist ein Ja zu dir.",
    "Neugier bringt dich weiter als Druck.",
    "Auch langsam ist vorwärts.",
    "Schreib heute eine Seite, auf die du gern zurückblätterst.",
    "Energie ist wertvoll. Gib sie bewusst aus.",
    "Wer Pausen plant, hält länger durch.",
    "Das Schwerste ist oft die erste Minute.",
    "Freu dich über das, was schon klappt.",
    "Gewohnheiten schlagen Willenskraft.",
    "Sei so freundlich zu dir wie zu einer guten Freundin.",
    "Eine Sache zur Zeit, und die ganz.",
    "Der beste Zeitpunkt für einen Neustart ist der nächste Moment.",
    "Dranbleiben sieht an den meisten Tagen unspektakulär aus.",
    "Hör auf deinen Körper, er redet mit.",
    "Heute darf es einfach sein.",
)

fun quoteFor(date: LocalDate) = QUOTES[Math.floorMod(date.toEpochDay(), QUOTES.size.toLong()).toInt()]
