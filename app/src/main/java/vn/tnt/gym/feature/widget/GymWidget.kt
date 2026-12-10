package vn.tnt.gym.feature.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import vn.tnt.gym.core.designsystem.ClubInk
import vn.tnt.gym.core.designsystem.ClubLime
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.appwidget.*
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.layout.*
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dagger.hilt.EntryPoints
import kotlinx.coroutines.flow.first
import vn.tnt.gym.MainActivity
import vn.tnt.gym.core.database.WorkerAccess
import vn.tnt.gym.core.designsystem.dayLabel
import vn.tnt.gym.core.designsystem.num
import vn.tnt.gym.core.model.Status
import java.time.LocalDate

class GymWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = GymWidget()
}

class GymWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(setOf(DpSize(110.dp, 105.dp), DpSize(235.dp, 105.dp), DpSize(235.dp, 160.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val dao = EntryPoints.get(context.applicationContext, WorkerAccess::class.java).repository().dao
        val now = LocalDate.now()
        val epoch = now.toEpochDay()
        val first = epoch - now.dayOfWeek.value + 1
        val row = dao.scheduleBetween(first, first + 6).first()
        val today = row.firstOrNull { it.day == epoch && !it.restDay && it.status in setOf(Status.PLANNED, Status.IN_PROGRESS) }
        val muscles = today?.items?.mapNotNull { dao.exercise(it.exerciseId)?.muscle }?.distinct().orEmpty()
        val planned = row.count { it.status != Status.RESCHEDULED && !it.restDay }
        val done = row.count { it.status == Status.COMPLETED }
        val weigh = dao.journal("body", 120).first().firstNotNullOfOrNull { it.metrics["weight"] }
        val open = Intent(context, MainActivity::class.java).putExtra(MainActivity.OPEN_WORKOUT, true)
        provideContent {
            val size = LocalSize.current
            Column(GlanceModifier.fillMaxSize().background(ClubInk).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Label(if (size.width < 200.dp) "TNT Gym" else "TNT Gym · ${dayLabel(epoch)}", true)
                Label(today?.title ?: "Chưa có lịch")
                if (size.height >= 145.dp && muscles.isNotEmpty()) Label(muscles.joinToString(" · "))
                if (size.width >= 200.dp) Label("Tuần $done/$planned" + (weigh?.let { " · ${num(it)} kg" } ?: ""))
                Spacer(GlanceModifier.height(3.dp))
                Button("Mở tập luyện", actionStartActivity(open), modifier = GlanceModifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(backgroundColor = ColorProvider(ClubLime), contentColor = ColorProvider(ClubInk)))
            }
        }
    }
}

@Composable private fun Label(value: String, bold: Boolean = false) {
    Text(value, maxLines = 1, style = TextStyle(color = ColorProvider(if (bold) ClubLime else Color(0xFFF3F6EC)),
        fontSize = if (bold) 13.sp else 12.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal))
}
