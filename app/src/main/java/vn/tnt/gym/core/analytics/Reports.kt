package vn.tnt.gym.core.analytics

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import vn.tnt.gym.core.database.SessionDetail
import vn.tnt.gym.core.model.Journal
import vn.tnt.gym.core.model.Schedule
import vn.tnt.gym.core.model.Status
import java.time.Instant
import java.time.ZoneId

@Serializable
data class Report(
    val format: String = "TNT_GYM_REPORT",
    val schema: Int = 1,
    val from: String,
    val toInclusive: String,
    val zone: String,
    val workout: WorkoutReport? = null,
    val bodyChange: Map<String, Double>? = null,
    val nutritionDailyAverage: Map<String, Double>? = null,
    val sleepHours: Double? = null
)

@Serializable
data class WorkoutReport(
    val sessions: Int,
    val completed: Int,
    val partial: Int,
    val planned: Int,
    val plannedCompleted: Int,
    val skipped: Int,
    val completionPercent: Double?,
    val minutes: Double,
    val sets: Int,
    val reps: Int,
    val workingVolumeKgReps: Double?,
    val muscleSets: Map<String, Int>,
    val records: List<ReportRecord>
)

@Serializable data class ReportRecord(val exercise: String, val metric: String, val value: Double, val at: Long)

object Reports {
    fun build(
        from: String, to: String, zone: ZoneId, sessions: List<SessionDetail>?, plans: List<Schedule>,
        body: List<Journal>?, nutrition: List<Journal>?, recovery: List<Journal>?
    ): Report {
        val workout = sessions?.let { details ->
            val totals = Analytics.summarize(details)
            val eligible = plans.filter { it.status != Status.RESCHEDULED && !it.restDay }
            val complete = eligible.count { it.status == Status.COMPLETED }
            WorkoutReport(totals.sessions, totals.complete, details.count { it.session.status == Status.PARTIAL },
                eligible.size, complete, eligible.count { it.status == Status.SKIPPED },
                if (eligible.isEmpty()) null else complete * 100.0 / eligible.size,
                totals.millis / 60_000.0, totals.sets, totals.reps,
                totals.volume.takeIf { details.any { detail -> Analytics.performed(detail).any { (movement, set) ->
                    Analytics.volume(set, movement.measure) != null
                } } }, totals.muscles,
                Analytics.records(details).map { ReportRecord(it.exercise, it.label, it.value, it.at) })
        }
        val changes = body?.sortedBy(Journal::recorded)?.flatMap { it.metrics.entries }
            ?.groupBy({ it.key }, { it.value })?.mapNotNull { (key, values) ->
                if (values.size >= 2) key to values.last() - values.first() else null
            }?.toMap()?.takeIf { it.isNotEmpty() }
        fun daily(values: List<Journal>, key: String) = values.groupBy { Instant.ofEpochMilli(it.recorded).atZone(zone).toLocalDate() }
            .values.mapNotNull { day -> day.mapNotNull { it.metrics[key] }.takeIf { it.isNotEmpty() }?.sum() }
        val nutritionAverage = nutrition?.let { rows ->
            rows.flatMap { it.metrics.keys }.distinct().associateWith { daily(rows, it).average() }.takeIf { it.isNotEmpty() }
        }
        val sleep = recovery?.let { daily(it, "sleep").takeIf { values -> values.isNotEmpty() }?.average() }
        return Report(from = from, toInclusive = to, zone = zone.id, workout = workout, bodyChange = changes,
            nutritionDailyAverage = nutritionAverage, sleepHours = sleep)
    }

    private val json = Json { prettyPrint = true; explicitNulls = false; encodeDefaults = true }

    fun export(report: Report, format: String): String = when (format) {
        "JSON" -> json.encodeToString(report)
        "AI_EXPORT" -> json.encodeToString(report.copy(format = "AI_EXPORT"))
        "CSV" -> (listOf(listOf("chi_so", "gia_tri")) + rows(report).map { listOf(it.first, it.second) })
            .joinToString("\r\n", postfix = "\r\n") { row -> row.joinToString(",") { csvValue(it) } }
        "Markdown" -> "# Báo cáo TNT Gym\n\n" + rows(report).joinToString("\n") {
            "- **${it.first.replace("|", "\\|")}** · ${it.second}"
        } + "\n"
        else -> rows(report).joinToString("\n", postfix = "\n") { "${it.first} · ${it.second}" }
    }

    private fun csvValue(value: String): String {
        val safe = if (value.trimStart().firstOrNull() in listOf('=', '+', '-', '@') && value.toDoubleOrNull() == null) "'$value" else value
        return "\"" + safe.replace("\"", "\"\"") + "\""
    }

    private fun rows(r: Report): List<Pair<String, String>> = buildList {
        add("Từ ngày" to r.from); add("Đến ngày" to r.toInclusive); add("Múi giờ" to r.zone)
        r.workout?.let { w ->
            add("Số buổi đã lưu" to w.sessions.toString())
            add("Buổi hoàn thành" to w.completed.toString())
            add("Buổi tập một phần" to w.partial.toString())
            add("Buổi đã lên lịch" to w.planned.toString())
            add("Buổi bỏ qua" to w.skipped.toString())
            w.completionPercent?.let { add("Hoàn thành lịch (%)" to it.toString()) }
            add("Thời lượng (phút)" to w.minutes.toString())
            add("Tổng set" to w.sets.toString()); add("Tổng rep" to w.reps.toString())
            w.workingVolumeKgReps?.let { add("Volume chính (kg·rep)" to it.toString()) }
            w.muscleSets.forEach { (key, value) -> add("Set $key" to value.toString()) }
            w.records.forEach { add("Kỷ lục · ${it.exercise} · ${it.metric}" to it.value.toString()) }
        }
        r.bodyChange?.forEach { (key, value) -> add("Thay đổi số đo · $key" to value.toString()) }
        r.nutritionDailyAverage?.forEach { (key, value) -> add("Dinh dưỡng trung bình · $key" to value.toString()) }
        r.sleepHours?.let { add("Giấc ngủ trung bình (giờ)" to it.toString()) }
    }
}
