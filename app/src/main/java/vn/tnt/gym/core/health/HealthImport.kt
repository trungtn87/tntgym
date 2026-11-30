package vn.tnt.gym.core.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.*
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.room.withTransaction
import vn.tnt.gym.core.database.GymDatabase
import vn.tnt.gym.core.model.Journal
import java.time.Duration
import java.time.Instant
import kotlin.reflect.KClass
import javax.inject.Inject

private data class HealthSource(val name: String, val record: KClass<out Record>)
private val sources = listOf(
    HealthSource("Cân nặng", WeightRecord::class), HealthSource("Bước chân", StepsRecord::class),
    HealthSource("Nhịp tim", HeartRateRecord::class), HealthSource("Nhịp tim nghỉ", RestingHeartRateRecord::class),
    HealthSource("HRV", HeartRateVariabilityRmssdRecord::class), HealthSource("Giấc ngủ", SleepSessionRecord::class),
    HealthSource("Năng lượng hoạt động", ActiveCaloriesBurnedRecord::class),
    HealthSource("Năng lượng tổng", TotalCaloriesBurnedRecord::class),
    HealthSource("Hoạt động thể chất", ExerciseSessionRecord::class), HealthSource("Quãng đường", DistanceRecord::class)
)

class HealthImport @Inject constructor(private val db: GymDatabase) {
    fun status(context: Context) = HealthConnectClient.getSdkStatus(context)
    val permissions = sources.associate { HealthPermission.getReadPermission(it.record) to it.name }
    fun client(context: Context) = HealthConnectClient.getOrCreate(context)

    suspend fun import(context: Context, days: Long): ImportResult {
        require(days in 1..30)
        val client = client(context)
        val granted = client.permissionController.getGrantedPermissions()
        val end = Instant.now()
        val time = TimeRangeFilter.between(end.minus(Duration.ofDays(days)), end)
        val all = mutableListOf<Journal>()
        val skipped = mutableListOf<String>()
        for (source in sources.filter { HealthPermission.getReadPermission(it.record) in granted }) {
            try {
                var token: String? = null
                do {
                    val page = client.readRecords(ReadRecordsRequest(recordType = source.record, timeRangeFilter = time, pageToken = token))
                    all += page.records.mapNotNull { journal(it, source.name) }
                    token = page.pageToken
                } while (token != null)
            } catch (_: SecurityException) {
                skipped += source.name
            } catch (_: UnsupportedOperationException) {
                skipped += source.name
            }
        }
        db.withTransaction { all.forEach { db.gymDao().save(it) } }
        return ImportResult(all.size, skipped)
    }

    private fun journal(record: Record, label: String): Journal? {
        val type: String
        val timestamp: Instant
        val metrics: Map<String, Double>
        when (record) {
            is WeightRecord -> { type = "body"; timestamp = record.time; metrics = mapOf("weight" to record.weight.inKilograms) }
            is StepsRecord -> { type = "health"; timestamp = record.startTime; metrics = mapOf("steps" to record.count.toDouble()) }
            is HeartRateRecord -> {
                if (record.samples.isEmpty()) return null
                type = "health"; timestamp = record.startTime
                metrics = mapOf("avgBpm" to record.samples.map { it.beatsPerMinute }.average())
            }
            is RestingHeartRateRecord -> { type = "health"; timestamp = record.time; metrics = mapOf("restingBpm" to record.beatsPerMinute.toDouble()) }
            is HeartRateVariabilityRmssdRecord -> { type = "health"; timestamp = record.time; metrics = mapOf("hrvMs" to record.heartRateVariabilityMillis) }
            is SleepSessionRecord -> { type = "health"; timestamp = record.startTime; metrics = mapOf("sleepMinutes" to Duration.between(record.startTime, record.endTime).toMillis() / 60000.0) }
            is ActiveCaloriesBurnedRecord -> { type = "health"; timestamp = record.startTime; metrics = mapOf("activeKcal" to record.energy.inKilocalories) }
            is TotalCaloriesBurnedRecord -> { type = "health"; timestamp = record.startTime; metrics = mapOf("totalKcal" to record.energy.inKilocalories) }
            is ExerciseSessionRecord -> { type = "health"; timestamp = record.startTime; metrics = mapOf("activityMinutes" to Duration.between(record.startTime, record.endTime).toMillis() / 60000.0) }
            is DistanceRecord -> { type = "health"; timestamp = record.startTime; metrics = mapOf("distanceKm" to record.distance.inKilometers) }
            else -> return null
        }
        val origin = record.metadata.dataOrigin.packageName
        return Journal(id = "hc:${record::class.simpleName}:$origin:${record.metadata.id}", type = type,
            recorded = timestamp.toEpochMilli(), label = label, source = "Health Connect · $origin", metrics = metrics)
    }

    data class ImportResult(val records: Int, val skipped: List<String>)
}
