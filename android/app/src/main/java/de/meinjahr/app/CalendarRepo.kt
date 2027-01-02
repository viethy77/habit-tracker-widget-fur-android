package de.meinjahr.app

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Instances
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

data class Event(val id: Long, val title: String, val begin: Long, val end: Long, val allDay: Boolean, val place: String, val color: Int) {
    /** Alle Tage, die der Termin berührt. Ganztägige Termine speichert Android in UTC. */
    fun days(zone: ZoneId = ZoneId.systemDefault()): List<LocalDate> {
        val z = if (allDay) ZoneOffset.UTC else zone
        val first = Instant.ofEpochMilli(begin).atZone(z).toLocalDate()
        val last = Instant.ofEpochMilli(maxOf(begin, end - 1)).atZone(z).toLocalDate()
        return generateSequence(first) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }.take(400).toList()
    }
}

data class Cal(val id: Long, val name: String, val account: String, val synced: Boolean, val color: Int)

/** Liest nur. Anlegen und Ändern übernimmt die Kalender-App des Handys. */
object CalendarRepo {
    fun allowed(c: Context) = c.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /** Alle Kalender, die Android kennt, auch ausgeblendete und nicht synchronisierte. */
    fun calendars(c: Context): List<Cal> {
        if (!allowed(c)) return emptyList()
        val columns = arrayOf(Calendars._ID, Calendars.CALENDAR_DISPLAY_NAME, Calendars.ACCOUNT_NAME, Calendars.SYNC_EVENTS,
            Calendars.CALENDAR_COLOR)
        return runCatching {
            c.contentResolver.query(Calendars.CONTENT_URI, columns, null, null, null)?.use { q ->
                buildList {
                    while (q.moveToNext()) add(Cal(q.getLong(0), q.getString(1) ?: "(ohne Namen)", q.getString(2).orEmpty(),
                        q.getInt(3) == 1, q.getInt(4)))
                }
            }.orEmpty()
        }.getOrDefault(emptyList()).sortedWith(compareBy({ it.account }, { it.name }))
    }

    /** [hidden] sind die in dieser App abgewählten Kalender. Was die Kalender-App ausblendet, spielt keine Rolle. */
    fun events(c: Context, from: LocalDate, until: LocalDate, hidden: Set<Long> = emptySet()): List<Event> {
        if (!allowed(c)) return emptyList()
        val zone = ZoneId.systemDefault()
        // Ein Tag Rand, weil ganztägige Termine in UTC liegen
        val uri = Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, from.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli())
            ContentUris.appendId(it, until.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli())
        }.build()
        val columns = arrayOf(Instances.EVENT_ID, Instances.TITLE, Instances.BEGIN, Instances.END, Instances.ALL_DAY,
            Instances.EVENT_LOCATION, Instances.DISPLAY_COLOR, Instances.CALENDAR_ID)
        return runCatching {
            c.contentResolver.query(uri, columns, null, null, "${Instances.BEGIN} ASC")?.use { q ->
                buildList {
                    while (q.moveToNext()) if (q.getLong(7) !in hidden) add(Event(q.getLong(0), q.getString(1) ?: "(ohne Titel)", q.getLong(2), q.getLong(3),
                        q.getInt(4) == 1, q.getString(5).orEmpty(), q.getInt(6)))
                }
            }.orEmpty()
        }.getOrDefault(emptyList())
    }

    fun byDay(events: List<Event>): Map<LocalDate, List<Event>> =
        events.flatMap { e -> e.days().map { it to e } }.groupBy({ it.first }, { it.second })
            .mapValues { (_, list) -> list.sortedWith(compareBy({ !it.allDay }, { it.begin })) }

    fun openEvent(c: Context, e: Event) = start(c, Intent(Intent.ACTION_VIEW,
        ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, e.id))
        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, e.begin)
        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, e.end))

    fun newEvent(c: Context, day: LocalDate) {
        val begin = day.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        start(c, Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, begin + 3_600_000))
    }

    private fun start(c: Context, i: Intent) {
        runCatching { c.startActivity(i) }
            .onFailure { android.widget.Toast.makeText(c, "Keine Kalender-App gefunden", android.widget.Toast.LENGTH_SHORT).show() }
    }
}
