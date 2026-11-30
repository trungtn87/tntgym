package vn.tnt.gym.feature

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import vn.tnt.gym.core.analytics.TrainingRules
import vn.tnt.gym.core.designsystem.*
import vn.tnt.gym.core.model.*

@Composable fun TrainingScreen(vm: GymViewModel, back: () -> Unit) {
    val dao = vm.repository.dao
    val programsFlow = remember(dao) { dao.programs() }
    val exercisesFlow = remember(dao) { dao.exercises() }
    val historyFlow = remember(dao) { dao.history(100, 0) }
    val decisionsFlow = remember(dao) { dao.journal("recommendation", 100) }
    val profileFlow = remember(dao) { dao.profile() }
    val programs by programsFlow.collectAsStateWithLifecycle(emptyList())
    val exercises by exercisesFlow.collectAsStateWithLifecycle(emptyList())
    val history by historyFlow.collectAsStateWithLifecycle(emptyList())
    val decisions by decisionsFlow.collectAsStateWithLifecycle(emptyList())
    val profile by profileFlow.collectAsStateWithLifecycle(null)
    var item by remember { mutableStateOf<Prescription?>(null) }
    var step by remember { mutableStateOf("") }
    var minRir by remember { mutableStateOf("1") }
    var low by remember { mutableStateOf("2") }
    var plateau by remember { mutableStateOf("4") }
    var technique by remember { mutableStateOf(false) }
    var pain by remember { mutableStateOf(false) }
    var fatigue by remember { mutableStateOf(false) }
    var suggestion by remember { mutableStateOf<Journal?>(null) }
    val prescriptions = programs.filterNot { it.archived }.flatMap { it.templates }.flatMap { it.items }.distinct()
    val exercisesById = remember(exercises) { exercises.associateBy { it.id } }
    val selected = item
    val exercise = exercisesById[selected?.exerciseId]
    val data = remember(history, exercise, selected) {
        history.mapNotNull { detail ->
            detail.movements.filter { entry ->
                val mv = entry.movement
                mv.exerciseId == selected?.exerciseId && mv.measure == Measure.LOAD && !mv.skipped &&
                    mv.equipment == exercise?.equipment && mv.targetMin == selected?.minReps && mv.targetMax == selected?.maxReps
            }.singleOrNull()?.let { detail.session.started to it.sets.sortedBy { s -> s.position } }
        }
    }
    val valid = selected != null && exercise?.measure == Measure.LOAD && data.isNotEmpty() &&
        (step.decimal() ?: 0.0) > 0 && minRir.decimal()?.let { it in 0.0..10.0 } == true &&
        (low.whole() ?: 0) in 2..10 && (plateau.whole() ?: 0) in 2..20

    Page("Gợi ý tập luyện") {
        item { TextButton(onClick = back) { Text("Quay lại") } }
        if (prescriptions.isEmpty()) item { Hint("Cần có bài trong giáo án và kết quả tập để tạo đề xuất.") }
        else item {
            Section("Đánh giá tải") {
                Options(exercise?.name ?: "Chọn bài trong giáo án", prescriptions, {
                    "${exercisesById[it.exerciseId]?.name ?: "Bài tập"} · ${it.count} × ${it.minReps}–${it.maxReps}"
                }) { item = it; suggestion = null; step = ""; technique = false; pain = false; fatigue = false }
                if (exercise != null && exercise.measure != Measure.LOAD) Hint("Gợi ý tải áp dụng cho bài ghi bằng tạ và rep.")
                if (data.isEmpty() && exercise?.measure == Measure.LOAD) Hint("Chưa có buổi tương đương đã lưu.")
                if (data.isNotEmpty()) Hint("${data.size} buổi tương đương · Gần nhất ${timeLabel(data.first().first)}")
                Field("Bước tạ thực tế (kg)", step, { step = it }, numeric = true)
                Field("RIR tối thiểu", minRir, { minRir = it }, numeric = true)
                Field("Số buổi dưới rep tối thiểu", low, { low = it }, numeric = true)
                Field("Số buổi theo dõi chững", plateau, { plateau = it }, numeric = true)
                CheckLabel("Kỹ thuật buổi gần nhất đạt", technique) { technique = it }
                CheckLabel("Có đau hoặc khó chịu", pain) { pain = it }
                CheckLabel("Có mệt mỏi", fatigue) { fatigue = it }
                Button(onClick = {
                    val target = checkNotNull(selected)
                    val observation = data.mapIndexed { index, (_, sets) ->
                        TrainingRules.Observation(sets, technique.takeIf { index == 0 }, pain.takeIf { index == 0 }, fatigue.takeIf { index == 0 })
                    }
                    val result = TrainingRules.progression(target, observation, TrainingRules.Config(checkNotNull(step.decimal()),
                        checkNotNull(minRir.decimal()), checkNotNull(low.whole()), checkNotNull(plateau.whole())))
                    if (result == null) vm.notify("Chưa đủ dữ liệu tương đương để gợi ý.")
                    else {
                        val basedOn = data.take(maxOf(checkNotNull(low.whole()), checkNotNull(plateau.whole())))
                            .joinToString("\n") { (start, sets) ->
                                timeLabel(start) + " · " + sets.filter { it.completed && it.kind == SetKind.WORK }
                                    .joinToString(", ") { "${num(it.load)} kg × ${it.reps ?: "—"}" }
                            }
                        val value = Journal(type = "recommendation", label = "${exercise?.name} · ${result.action}",
                            recorded = System.currentTimeMillis(), source = "Chờ quyết định",
                            metrics = result.load?.let { mapOf("load" to it) }.orEmpty(), notes = result.reason + "\n" + basedOn)
                        vm.run { dao.save(value); suggestion = value }
                    }
                }, enabled = valid) { Text("Tạo đề xuất") }
            }
        }
        suggestion?.let { current ->
            item {
                Section(current.label) {
                    Text(current.notes)
                    current.metrics["load"]?.let { Hint("Mức tạ tham khảo · ${num(it)} kg") }
                    Hint("Bạn có thể dùng đề xuất khi nhập mức tạ cho buổi tiếp theo.")
                    Row {
                        TextButton(onClick = { vm.run { dao.save(current.copy(source = "Đã chấp nhận")); suggestion = null } }) { Text("Chấp nhận") }
                        TextButton(onClick = { vm.run { dao.save(current.copy(source = "Đã từ chối")); suggestion = null } }) { Text("Từ chối") }
                    }
                }
            }
        }
        if (exercise != null) {
            val equipment = profile?.equipment.orEmpty().split(',', ';', '\n').map { searchKey(it.trim()) }.filter { it.isNotEmpty() }
            val avoid = profile?.avoid.orEmpty().split(',', ';', '\n').map { searchKey(it.trim()) }.filter { it.isNotEmpty() }
            val alternatives = exercises.filter {
                !it.archived && it.id != exercise.id && it.muscle == exercise.muscle && it.measure == exercise.measure &&
                    (equipment.isEmpty() || searchKey(it.equipment) in equipment) && avoid.none { avoidName -> searchKey(it.name).contains(avoidName) }
            }.sortedByDescending { it.equipment == exercise.equipment }.take(5)
            if (alternatives.isNotEmpty()) item {
                Section("Bài thay thế cùng nhóm cơ") {
                    alternatives.forEach { Hint("${it.name} · ${it.equipment}") }
                }
            }
        }
        if (decisions.isNotEmpty()) item { Text("Lịch sử đề xuất", style = MaterialTheme.typography.titleLarge) }
        items(decisions.filter { it.id != suggestion?.id }, key = { it.id }) { value ->
            Section(value.label) {
                Hint("${timeLabel(value.recorded)} · ${value.source}")
                Text(value.notes)
                if (value.source == "Chờ quyết định") TextButton(onClick = { suggestion = value }) { Text("Quyết định") }
            }
        }
    }
}

@Composable private fun CheckLabel(label: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row { Checkbox(checked, change); Text(label, Modifier.padding(top = 12.dp)) }
}
