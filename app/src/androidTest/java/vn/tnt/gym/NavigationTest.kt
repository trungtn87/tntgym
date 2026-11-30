package vn.tnt.gym

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

class NavigationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun opensDashboardCalendarAndWorkoutOffline() {
        compose.onAllNodesWithText("Tổng quan")[0].assertExists()
        compose.onNodeWithText("Lịch tập").performClick()
        compose.onNodeWithText("Lên lịch").assertExists()
        compose.onNodeWithText("Tập luyện").performClick()
        compose.onNodeWithText("Bắt đầu buổi tập tự do").assertExists().performClick()
        compose.onNodeWithText("Bắt đầu", substring = false).performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Thêm bài tập").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Kết thúc").performClick()
        compose.onNodeWithText("Lưu").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Bắt đầu buổi tập tự do").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Tiến độ").performClick()
        compose.onNodeWithText("Nhật ký tập luyện").assertExists()
    }
}
