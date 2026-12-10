package vn.tnt.gym.feature

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import vn.tnt.gym.core.designsystem.*
import vn.tnt.gym.core.model.*
import java.text.Normalizer
import java.util.Locale

fun searchKey(value: String) = Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
    .replace(Regex("\\p{M}+"), "").replace('đ', 'd')

private fun Exercise.matches(query: String) = searchKey("$name $english $aliases").contains(searchKey(query.trim()))

@OptIn(ExperimentalLayoutApi::class)
@Composable fun ExerciseLibrary(vm: GymViewModel, back: () -> Unit) {
    val flow = remember(vm) { vm.repository.dao.exercises() }
    val exercises by flow.collectAsStateWithLifecycle(emptyList())
    var query by rememberSaveable { mutableStateOf("") }
    var muscle by rememberSaveable { mutableStateOf("") }
    var equipment by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("Đang dùng") }
    var selected by remember { mutableStateOf<Exercise?>(null) }
    var editing by remember { mutableStateOf<Exercise?>(null) }
    val visible = remember(exercises, query, muscle, equipment, filter) {
        exercises.filter {
            it.matches(query) && (muscle.isEmpty() || it.muscle == muscle) && (equipment.isEmpty() || it.equipment == equipment)
                && when (filter) { "Yêu thích" -> it.favorite && !it.archived; "Đã ẩn" -> it.archived; else -> !it.archived }
        }
    }
    Page("Thư viện bài tập", back = back) {
        item {
            Button(onClick = { editing = Exercise(name = "", muscle = "", equipment = "") }) { Text("Thêm bài tập") }
        }
        item { Field("Tìm tên tiếng Việt hoặc tiếng Anh", query, { query = it }) }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Options(muscle.ifEmpty { "Nhóm cơ" }, listOf("") + exercises.map { it.muscle }.distinct().sorted(),
                    { it.ifEmpty { "Tất cả nhóm cơ" } }) { muscle = it }
                Options(equipment.ifEmpty { "Thiết bị" }, listOf("") + exercises.map { it.equipment }.distinct().sorted(),
                    { it.ifEmpty { "Tất cả thiết bị" } }) { equipment = it }
            }
        }
        item { Options(filter, listOf("Đang dùng", "Yêu thích", "Đã ẩn"), { it }) { filter = it } }
        if (visible.isEmpty()) item { Hint("Không có bài tập phù hợp.") }
        items(visible, key = { it.id }) { exercise ->
            ListItem(headlineContent = { Text(exercise.name) }, supportingContent = { Text("${exercise.english} · ${exercise.muscle} · ${exercise.equipment}") },
                trailingContent = { if (exercise.favorite) Icon(Icons.Filled.Star, "Yêu thích", tint = MaterialTheme.colorScheme.primary) }, modifier = Modifier.clip(MaterialTheme.shapes.medium).clickable { selected = exercise })
        }
    }
    selected?.let { item ->
        val exercise = exercises.firstOrNull { it.id == item.id } ?: item
        DialogForm(exercise.name, { selected = null }, confirm = "Chỉnh sửa", save = { selected = null; editing = exercise }) {
            Hint("${exercise.english} · ${exercise.muscle} · ${exercise.equipment}")
            Hint(exercise.measure.label)
            if (exercise.pattern.isNotBlank()) Hint("${exercise.pattern} · ${exercise.difficulty}")
            if (exercise.secondary.isNotBlank()) Hint("Nhóm cơ phụ · ${exercise.secondary}")
            if (exercise.instructions.isNotBlank()) Text(exercise.instructions)
            if (exercise.breathing.isNotBlank()) Hint("Hít thở · ${exercise.breathing}")
            if (exercise.mistakes.isNotBlank()) Hint("Lỗi thường gặp · ${exercise.mistakes}")
            if (exercise.safety.isNotBlank()) Hint(exercise.safety)
            val alternatives = exercises.filter {
                it.id != exercise.id && !it.archived && it.muscle == exercise.muscle &&
                    it.pattern == exercise.pattern && it.measure == exercise.measure
            }.take(3)
            if (alternatives.isNotEmpty()) Hint("Bài tương đương · " + alternatives.joinToString(" · ") { it.name })
            if (exercise.source.startsWith("https://")) {
                val handler = LocalUriHandler.current
                TextButton(onClick = { runCatching { handler.openUri(exercise.source) } }) { Text("Mở thư viện tham khảo") }
            }
            if (exercise.notes.isNotBlank()) Hint(exercise.notes)
            VideoLink(exercise.video)
            TextButton(onClick = { vm.run { vm.repository.dao.save(exercise.copy(favorite = !exercise.favorite)) } }) {
                Text(if (exercise.favorite) "Bỏ yêu thích" else "Yêu thích")
            }
            TextButton(onClick = {
                vm.run { vm.repository.dao.save(exercise.copy(archived = !exercise.archived)) }
                selected = null
            }) { Text(if (exercise.archived) "Hiện lại bài tập" else "Ẩn bài tập") }
        }
    }
    editing?.let { ExerciseForm(it, { editing = null }, vm) }
}

@Composable private fun ExerciseForm(exercise: Exercise, close: () -> Unit, vm: GymViewModel) {
    var draft by remember(exercise.id) { mutableStateOf(exercise) }
    val linkOk = draft.video.isBlank() || runCatching { java.net.URI(draft.video).let {
        it.scheme == "https" && !it.host.isNullOrBlank()
    } }.getOrDefault(false)
    DialogForm("Bài tập", close, enabled = draft.name.isNotBlank() && draft.muscle.isNotBlank() &&
        draft.equipment.isNotBlank() && linkOk, save = {
        vm.run { vm.repository.dao.save(draft.copy(name = draft.name.trim(), muscle = draft.muscle.trim(), equipment = draft.equipment.trim())) }
        close()
    }) {
        Field("Tên tiếng Việt", draft.name, { draft = draft.copy(name = it) })
        Field("Tên tiếng Anh", draft.english, { draft = draft.copy(english = it) })
        Field("Tên gọi khác", draft.aliases, { draft = draft.copy(aliases = it) })
        Field("Kiểu chuyển động", draft.pattern, { draft = draft.copy(pattern = it) })
        Field("Độ khó", draft.difficulty, { draft = draft.copy(difficulty = it) })
        Field("Nhóm cơ", draft.muscle, { draft = draft.copy(muscle = it) })
        Field("Nhóm cơ phụ", draft.secondary, { draft = draft.copy(secondary = it) })
        Field("Thiết bị", draft.equipment, { draft = draft.copy(equipment = it) })
        Options(draft.measure.label, Measure.entries, Measure::label) { draft = draft.copy(measure = it) }
        Field("Hướng dẫn", draft.instructions, { draft = draft.copy(instructions = it) }, singleLine = false)
        Field("Hít thở", draft.breathing, { draft = draft.copy(breathing = it) })
        Field("Lỗi thường gặp", draft.mistakes, { draft = draft.copy(mistakes = it) })
        Field("Lưu ý an toàn", draft.safety, { draft = draft.copy(safety = it) })
        Field("Link video HTTPS", draft.video, { draft = draft.copy(video = it.trim()) })
        Field("Ghi chú cá nhân", draft.notes, { draft = draft.copy(notes = it) }, singleLine = false)
    }
}

@Composable fun VideoLink(link: String) {
    val uri = LocalUriHandler.current
    if (link.startsWith("https://")) TextButton(onClick = { runCatching { uri.openUri(link) } }) {
        Text(if (link.startsWith("https://www.youtube.com/results?")) "Tìm video trên YouTube" else "Mở link hướng dẫn")
    }
}

@Composable fun ExercisePicker(vm: GymViewModel, close: () -> Unit, select: (Exercise) -> Unit) {
    val flow = remember(vm) { vm.repository.dao.exercises() }
    val exercises by flow.collectAsStateWithLifecycle(emptyList())
    var query by rememberSaveable { mutableStateOf("") }
    val visible = remember(query, exercises) { exercises.filter { !it.archived && it.matches(query) } }
    AlertDialog(onDismissRequest = close, title = { Text("Chọn bài tập") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Field("Tìm bài tập", query, { query = it })
            LazyColumn(Modifier.heightIn(max = 330.dp)) {
                items(visible, key = { it.id }) { exercise ->
                    ListItem(headlineContent = { Text(exercise.name) },
                        supportingContent = { Text("${exercise.muscle} · ${exercise.equipment}") },
                        modifier = Modifier.clickable { select(exercise) })
                }
            }
            if (visible.isEmpty()) Hint("Không có bài tập phù hợp.")
        }
    }, confirmButton = { TextButton(onClick = close) { Text("Hủy") } })
}
