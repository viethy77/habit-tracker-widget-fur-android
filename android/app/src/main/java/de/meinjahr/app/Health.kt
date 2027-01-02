package de.meinjahr.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private const val GARMIN_APP = "com.garmin.android.apps.connectmobile"

/** Werte von heute. null heißt: nicht freigegeben oder nicht geliefert. */
data class Vitals(
    val day: LocalDate,
    val steps: Long? = null,
    val sleepMinutes: Long? = null,
    val restingPulse: Long? = null,
    val workoutMinutes: Long? = null,
) {
    val shortNight get() = sleepMinutes != null && sleepMinutes < 6 * 60
    val empty get() = steps == null && sleepMinutes == null && restingPulse == null && workoutMinutes == null
}

data class Sleep(val source: String, val start: Instant, val end: Instant, val awake: Duration = Duration.ZERO)

/** Schlaf der Nacht, die heute endet. Liefern mehrere Apps dieselbe Nacht, zählt nur eine Quelle. */
fun sleepMinutes(sessions: List<Sleep>, today: LocalDate, zone: ZoneId): Long? = sessions
    .filter { it.end.atZone(zone).toLocalDate() == today }
    .groupBy { it.source }
    .map { (_, list) -> list.sumOf { (Duration.between(it.start, it.end) - it.awake).toMinutes() } }
    .maxOrNull()

/** Liest nur aus Health Connect. Garmin Connect schreibt dort hinein. Gespeichert wird nichts. */
object Health {
    val PERMISSIONS = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(RestingHeartRateRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
    )

    var vitals by mutableStateOf<Vitals?>(null)
    var connected by mutableStateOf(false)
        private set

    fun status(c: Context) = HealthConnectClient.getSdkStatus(c)

    suspend fun refresh(c: Context) {
        if (status(c) != HealthConnectClient.SDK_AVAILABLE) return
        val client = HealthConnectClient.getOrCreate(c)
        val granted = runCatching { client.permissionController.getGrantedPermissions() }.getOrDefault(emptySet())
        connected = granted.any { it in PERMISSIONS }
        if (!connected) { vitals = null; return }

        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        val now = Instant.now()
        val midnight = today.atStartOfDay(zone).toInstant()
        // Jeder Wert für sich: eine fehlende Freigabe darf die anderen nicht mitreißen
        suspend fun <T> read(block: suspend () -> T?): T? = runCatching { block() }.getOrNull()

        vitals = Vitals(
            day = today,
            steps = read {
                client.aggregate(AggregateRequest(setOf(StepsRecord.COUNT_TOTAL), TimeRangeFilter.between(midnight, now)))[StepsRecord.COUNT_TOTAL]
            },
            sleepMinutes = read {
                val range = TimeRangeFilter.between(midnight.minus(Duration.ofHours(12)), now)
                val sessions = client.readRecords(ReadRecordsRequest(SleepSessionRecord::class, range)).records.map { r ->
                    val awake = r.stages.filter { it.stage == SleepSessionRecord.STAGE_TYPE_AWAKE }
                        .fold(Duration.ZERO) { sum, s -> sum + Duration.between(s.startTime, s.endTime) }
                    Sleep(r.metadata.dataOrigin.packageName, r.startTime, r.endTime, awake)
                }
                sleepMinutes(sessions, today, zone)
            },
            restingPulse = read {
                val range = TimeRangeFilter.between(midnight.minus(Duration.ofDays(1)), now)
                client.readRecords(ReadRecordsRequest(RestingHeartRateRecord::class, range)).records.maxByOrNull { it.time }?.beatsPerMinute
            },
            workoutMinutes = read {
                client.readRecords(ReadRecordsRequest(ExerciseSessionRecord::class, TimeRangeFilter.between(midnight, now))).records
                    .takeIf { it.isNotEmpty() }?.sumOf { Duration.between(it.startTime, it.endTime).toMinutes() }
            },
        )
    }
}

@Composable
fun HealthPanel(clock: Clock) = Panel("Garmin-Werte") {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val permission = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        scope.launch { Health.refresh(context) }
    }
    val v = Health.vitals?.takeIf { it.day == clock.today }
    val garmin = context.packageManager.getLaunchIntentForPackage(GARMIN_APP)
    when {
        v != null && !v.empty -> {
            v.sleepMinutes?.let { Text("Schlaf: ${it / 60} Std. ${it % 60} Min.", style = MaterialTheme.typography.titleLarge) }
            v.steps?.let { Text("Schritte: %,d".format(java.util.Locale.GERMANY, it)) }
            v.restingPulse?.let { Text("Ruhepuls: $it") }
            v.workoutMinutes?.let { Text("Training heute: $it Min.") }
        }
        Health.connected -> Muted("Für heute ist noch nichts angekommen. Öffne Garmin Connect, synchronisiere die Uhr und prüfe dort, ob die Weitergabe an Health Connect eingeschaltet ist.")
        Health.status(context) == HealthConnectClient.SDK_AVAILABLE -> {
            Muted("Schlaf, Schritte, Ruhepuls und Training aus Health Connect anzeigen. Die App liest nur.")
            Button({ permission.launch(Health.PERMISSIONS) }) { Text("Verbinden") }
        }
        Health.status(context) == HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> {
            Muted("Health Connect muss installiert oder aktualisiert werden.")
            TextButton({
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.google.android.apps.healthdata")))
                }
            }) { Text("Zum Play Store") }
        }
        else -> Muted("Health Connect ist auf diesem Handy nicht verfügbar.")
    }
    if (garmin != null) TextButton({ context.startActivity(garmin) }) { Text("Body Battery & Stress in Garmin Connect") }
}
