package vn.tnt.gym

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test
import vn.tnt.gym.core.database.ThemeMode
import vn.tnt.gym.core.designsystem.GymTheme
import vn.tnt.gym.core.model.*
import vn.tnt.gym.feature.ProgramDetails
import java.time.LocalDate

class ProgramPreviewTest {
    @get:Rule val compose = createComposeRule()

    @Test fun previewShowsWeeklyChangesRestDaysAndCardioTime() {
        val squat = Exercise(id = "squat", name = "Squat", muscle = "Chân", equipment = "Tay không", measure = Measure.BODY)
        val bike = Exercise(id = "bike", name = "Đạp xe", muscle = "Toàn thân", equipment = "Xe đạp", measure = Measure.CARDIO)
        val first = Template(id = "first", name = "Làm quen", items = listOf(Prescription(squat.id, count = 1, minReps = 8, maxReps = 10)))
        val second = Template(id = "second", name = "Tăng dần", items = listOf(Prescription(squat.id, count = 2, minReps = 10, maxReps = 12)))
        val ride = Template(id = "ride", name = "Buổi sức bền", items = listOf(Prescription(bike.id, count = 1, seconds = 3600, restSeconds = 0)))
        val cycle = listOf(
            CycleDay(1, 1, first.id), CycleDay(1, 2, restDay = true, title = "Ngày hồi phục"),
            CycleDay(2, 1, second.id), CycleDay(2, 2, ride.id)
        )
        compose.setContent {
            GymTheme(ThemeMode.SYSTEM) {
                Column {
                    ProgramDetails("", "", 2, listOf(first, second, ride), cycle,
                        mapOf(squat.id to squat, bike.id to bike), LocalDate.of(2026, 12, 14))
                }
            }
        }
        compose.onNodeWithText("Ngày hồi phục").assertExists()
        compose.onNodeWithText("Làm quen ▾").performClick()
        compose.onNodeWithText("1 hiệp × 8–10 lần", substring = true).assertExists()
        compose.onNodeWithText("Tuần 1 / 2").performClick()
        compose.onNodeWithText("Tuần 2", substring = false).performClick()
        compose.onNodeWithText("Ngày hồi phục").assertDoesNotExist()
        compose.onNodeWithText("Tăng dần ▾").performClick()
        compose.onNodeWithText("2 hiệp × 10–12 lần", substring = true).assertExists()
        compose.onNodeWithText("Buổi sức bền ▾").performClick()
        compose.onNodeWithText("1 hiệp × 60 phút", substring = false).assertExists()
        compose.onNodeWithText("1 hiệp × 8–12 lần", substring = true).assertDoesNotExist()
    }
}
