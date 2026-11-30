package vn.tnt.gym.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import vn.tnt.gym.core.database.ThemeMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dark = darkColorScheme(
    primary = Color(0xFFC8F46B), onPrimary = Color(0xFF192800), secondary = Color(0xFFBBCBA8),
    background = Color(0xFF111410), surface = Color(0xFF171C15), surfaceContainer = Color(0xFF20271D),
    onSurface = Color(0xFFE6EBDF), onSurfaceVariant = Color(0xFFBBC6B4)
)
private val light = lightColorScheme(
    primary = Color(0xFF406300), onPrimary = Color.White, primaryContainer = Color(0xFFD9F7A9),
    background = Color(0xFFF8FAF3), surface = Color(0xFFF8FAF3), surfaceContainer = Color(0xFFEAF0E4),
    onSurface = Color(0xFF171C14), onSurfaceVariant = Color(0xFF414A39)
)

@Composable fun GymTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val night = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    MaterialTheme(colorScheme = if (night) dark else light, content = content)
}

@Composable fun Page(title: String, content: LazyListScope.() -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Text(title, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold) }
        content()
    }
}

@Composable fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable fun Hint(value: String) {
    Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    numeric: Boolean = false,
    singleLine: Boolean = true
) {
    OutlinedTextField(value, onChange, modifier = modifier, label = { Text(label) }, singleLine = singleLine,
        keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text))
}

@Composable fun <T> Options(value: String, choices: List<T>, label: (T) -> String, onSelect: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }) { Text(value) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 360.dp)) {
            choices.forEach { choice -> DropdownMenuItem(text = { Text(label(choice)) }, onClick = {
                open = false
                onSelect(choice)
            }) }
        }
    }
}

@Composable fun Confirm(title: String, text: String, close: () -> Unit, actionLabel: String = "Xác nhận", action: () -> Unit) {
    AlertDialog(onDismissRequest = close, title = { Text(title) }, text = { Text(text) },
        confirmButton = { Button(onClick = action) { Text(actionLabel) } },
        dismissButton = { TextButton(onClick = close) { Text("Hủy") } })
}

@Composable fun DialogForm(
    title: String, close: () -> Unit, confirm: String = "Lưu", enabled: Boolean = true,
    save: () -> Unit, content: @Composable ColumnScope.() -> Unit
) {
    AlertDialog(onDismissRequest = close, title = { Text(title) },
        text = {
            androidx.compose.foundation.lazy.LazyColumn(
                modifier = Modifier.heightIn(max = 460.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 8.dp)
            ) {
                item { Column(verticalArrangement = Arrangement.spacedBy(8.dp), content = content) }
            }
        }, confirmButton = { Button(onClick = save, enabled = enabled) { Text(confirm) } },
        dismissButton = { TextButton(onClick = close) { Text("Hủy") } })
}

val vietnamese = Locale.forLanguageTag("vi-VN")
private val dateFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy", vietnamese)
private val timeFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy · HH:mm", vietnamese)
fun dayLabel(day: Long): String = LocalDate.ofEpochDay(day).format(dateFormat)
fun timeLabel(time: Long): String = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).format(timeFormat)
fun num(value: Double?): String = value?.let {
    java.text.NumberFormat.getNumberInstance(vietnamese).apply { maximumFractionDigits = 2 }.format(it)
} ?: "—"
fun input(value: Double?): String = value?.toString()?.removeSuffix(".0").orEmpty()
fun String.decimal(): Double? = trim().replace(',', '.').toDoubleOrNull()?.takeIf(Double::isFinite)
fun String.nonnegative(): Double? = decimal()?.takeIf { it >= 0 }
fun String.whole(): Int? = trim().toIntOrNull()?.takeIf { it >= 0 }
fun String.day(): LocalDate? = runCatching { LocalDate.parse(trim()) }.getOrNull()
fun today() = LocalDate.now()
fun duration(millis: Long): String {
    val seconds = millis.coerceAtLeast(0) / 1000
    return String.format(Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
}
