package vn.tnt.gym.feature

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import vn.tnt.gym.core.designsystem.Hint
import vn.tnt.gym.core.designsystem.dayLabel
import java.time.LocalDate

@Composable fun ActivityHeatmap(activeDays: Map<LocalDate, Int>, end: LocalDate) {
    val monday = end.minusDays((end.dayOfWeek.value - 1).toLong()).minusWeeks(5)
    val colors = MaterialTheme.colorScheme
    val description = (0L..41L).map { monday.plusDays(it) }.filter { it <= end }
        .joinToString(", ") { day -> "${dayLabel(day.toEpochDay())}: ${activeDays[day] ?: 0} buổi" }
    Column(Modifier.semantics { contentDescription = description }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(6) { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(dayLabel(monday.plusWeeks(week.toLong()).toEpochDay()).take(5), Modifier.width(54.dp),
                    style = MaterialTheme.typography.labelSmall)
                repeat(7) { day ->
                    val date = monday.plusDays((week * 7 + day).toLong())
                    val count = activeDays[date] ?: 0
                    val color = when {
                        date > end -> colors.surfaceContainer
                        count == 0 -> colors.outlineVariant
                        count == 1 -> colors.primary.copy(alpha = 0.45f)
                        else -> colors.primary
                    }
                    Box(Modifier.weight(1f).height(14.dp).background(color, RoundedCornerShape(3.dp)))
                }
            }
        }
    }
    Hint("Ô đậm hơn khi có nhiều buổi trong ngày.")
}

@Composable fun WeeklySessions(activeDays: Map<LocalDate, Int>, end: LocalDate) {
    val first = end.minusDays((end.dayOfWeek.value - 1).toLong()).minusWeeks(5)
    val weeks = (0L..5L).map { offset ->
        val start = first.plusWeeks(offset)
        start to activeDays.filterKeys { it in start..start.plusDays(6) }.values.sum()
    }
    val max = weeks.maxOf { it.second }.coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        weeks.forEach { (date, count) ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(dayLabel(date.toEpochDay()).take(5), Modifier.width(48.dp), style = MaterialTheme.typography.labelSmall)
                Box(Modifier.weight(1f).height(14.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(3.dp))) {
                    if (count > 0) Box(Modifier.fillMaxHeight().fillMaxWidth(count.toFloat() / max)
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(3.dp)))
                }
                Text("$count", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable fun SorenessMap(back: Boolean, values: Map<String, Double>) {
    val colors = MaterialTheme.colorScheme
    val groups = listOf("Ngực", "Lưng", "Vai", "Tay", "Chân", "Mông", "Bụng")
    val description = values.filterKeys { it.startsWith("sore") }.mapNotNull { (key, value) ->
        key.removePrefix("sore").toIntOrNull()?.let(groups::getOrNull)?.let { "$it ${value.toInt()} trên 10" }
    }.joinToString(", ").ifBlank { "Chưa có mức đau cơ" }

    Canvas(Modifier.fillMaxWidth().height(180.dp).semantics {
        contentDescription = (if (back) "Mặt sau" else "Mặt trước") + ". " + description
    }) {
        val scale = size.height / 165f
        val center = size.width / 2
        fun point(x: Float, y: Float) = Offset(center + x * scale, y * scale)
        fun score(index: Int) = when (val value = values["sore$index"]) {
            null -> colors.outlineVariant
            else -> if (value >= 7) colors.error else colors.primary.copy(alpha = (0.22 + value / 12).toFloat())
        }
        fun limb(x1: Float, y1: Float, x2: Float, y2: Float, width: Float, group: Int) =
            drawLine(score(group), point(x1, y1), point(x2, y2), width * scale, StrokeCap.Round)
        fun region(x: Float, y: Float, width: Float, height: Float, group: Int) =
            drawRoundRect(score(group), point(x, y), Size(width * scale, height * scale), CornerRadius(4 * scale))
        drawCircle(colors.outlineVariant, 11 * scale, point(0f, 14f))
        region(-8f, 22f, 16f, 15f, if (back) 1 else 0)
        limb(-22f, 40f, -32f, 47f, 15f, 2)
        limb(22f, 40f, 32f, 47f, 15f, 2)
        limb(-31f, 53f, -43f, 95f, 11f, 3)
        limb(31f, 53f, 43f, 95f, 11f, 3)
        region(-19f, 33f, 38f, 22f, if (back) 1 else 0)
        region(-16f, 55f, 32f, 23f, if (back) 1 else 6)
        region(-18f, 78f, 36f, 17f, if (back) 5 else 4)
        limb(-11f, 100f, -14f, 151f, 15f, 4)
        limb(11f, 100f, 14f, 151f, 15f, 4)
    }
}
