package vn.tnt.gym.core.designsystem

import androidx.compose.foundation.BorderStroke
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
    primary = Color(0xFFA5C5FF), onPrimary = Color(0xFF062852),
    primaryContainer = Color(0xFF183C6B), onPrimaryContainer = Color(0xFFDAE8FF),
    secondary = Color(0xFFAAC8ED), tertiary = Color(0xFF35DBF0),
    secondaryContainer = Color(0xFF21344B), onSecondaryContainer = Color(0xFFE1EEFF),
    background = Color(0xFF0B111C), surface = Color(0xFF101925), surfaceContainer = Color(0xFF15202F),
    surfaceContainerHigh = Color(0xFF1B293B), onSurface = Color(0xFFEAF1FF),
    onSurfaceVariant = Color(0xFFB7C5D9), outlineVariant = Color(0xFF33435B)
)
private val light = lightColorScheme(
    primary = Color(0xFF084CD8), onPrimary = Color.White,
    primaryContainer = Color(0xFFE6EFFF), onPrimaryContainer = Color(0xFF123570),
    secondary = Color(0xFF405D82), tertiary = Color(0xFF009BB5),
    secondaryContainer = Color(0xFFEAF2FF), onSecondaryContainer = Color(0xFF13365B),
    background = Color.White, surface = Color.White, surfaceContainer = Color(0xFFF5F8FE),
    surfaceContainerLow = Color(0xFFF8FAFE), surfaceContainerHigh = Color(0xFFF1F6FF),
    surfaceContainerHighest = Color(0xFFE7EDF6), onSurface = Color(0xFF101B31),
    onSurfaceVariant = Color(0xFF485972), outline = Color(0xFF7D8DA6), outlineVariant = Color(0xFFD4DFEF)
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
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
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
