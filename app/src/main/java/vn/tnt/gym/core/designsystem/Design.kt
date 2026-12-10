package vn.tnt.gym.core.designsystem

import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import android.app.Activity
import androidx.core.view.WindowCompat
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.sp
import vn.tnt.gym.R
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import vn.tnt.gym.core.database.ThemeMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// The launcher mark, workout panels and widget share the same training-club colours.
internal val ClubInk = Color(0xFF192218)
internal val ClubLime = Color(0xFFD2FA76)

private val dark = darkColorScheme(
    primary = ClubLime, onPrimary = ClubInk,
    primaryContainer = Color(0xFF344922), onPrimaryContainer = Color(0xFFE2FFBD),
    secondary = Color(0xFFB5D4BC), onSecondary = ClubInk,
    secondaryContainer = Color(0xFF314437), onSecondaryContainer = Color(0xFFDAF3DB),
    tertiary = Color(0xFFFFBC82), onTertiary = Color(0xFF462706),
    background = Color(0xFF10150F), onBackground = Color(0xFFF3F6ED),
    surface = Color(0xFF1B221B), onSurface = Color(0xFFF3F6ED),
    surfaceContainerLowest = Color(0xFF10150F), surfaceContainerLow = Color(0xFF182018),
    surfaceContainer = Color(0xFF222B22), surfaceContainerHigh = Color(0xFF2B352A),
    surfaceContainerHighest = Color(0xFF354034), surfaceVariant = Color(0xFF354034),
    onSurfaceVariant = Color(0xFFC1CBBC), outline = Color(0xFF909D89), outlineVariant = Color(0xFF3D493B)
)
private val light = lightColorScheme(
    primary = Color(0xFF395F19), onPrimary = Color.White,
    primaryContainer = Color(0xFFE2F4CC), onPrimaryContainer = Color(0xFF233F13),
    secondary = Color(0xFF45634D), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3ECD9), onSecondaryContainer = Color(0xFF283C23),
    tertiary = Color(0xFF924510), onTertiary = Color.White,
    background = Color(0xFFF4F5EE), onBackground = ClubInk,
    surface = Color(0xFFFEFFF9), onSurface = ClubInk,
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF7F8F2),
    surfaceContainer = Color(0xFFEEF1E7), surfaceContainerHigh = Color(0xFFE7EBE0),
    surfaceContainerHighest = Color(0xFFE0E5D8), surfaceVariant = Color(0xFFE0E5D8),
    onSurfaceVariant = Color(0xFF4E5B4C), outline = Color(0xFF788473), outlineVariant = Color(0xFFD5DBCE)
)

private val condensed = FontFamily(android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD))
private val base = Typography()
private val gymType = Typography(
    headlineLarge = base.headlineLarge.copy(fontFamily = condensed, fontWeight = FontWeight.Bold,
        fontSize = 38.sp, lineHeight = 44.sp),
    headlineSmall = base.headlineSmall.copy(fontFamily = condensed, fontWeight = FontWeight.Bold),
    titleLarge = base.titleLarge.copy(fontFamily = condensed, fontWeight = FontWeight.Bold),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold)
)
private val gymShapes = Shapes(small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp), extraLarge = RoundedCornerShape(28.dp))

@Composable fun GymTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val night = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    MaterialTheme(colorScheme = if (night) dark else light, typography = gymType, shapes = gymShapes, content = content)
}

@Composable fun Activity.GymWindowTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    GymTheme(mode) {
        val lightBars = MaterialTheme.colorScheme.background.luminance() > 0.5f
        SideEffect {
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = lightBars
                isAppearanceLightNavigationBars = lightBars
            }
        }
        content()
    }
}

@Composable fun Page(title: String, back: (() -> Unit)? = null, content: LazyListScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (back != null) IconButton(onClick = back) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại")
                    }
                    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge)
                }
            }
            content()
        }
    }
}

@Composable fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}

@Composable fun TrainingPanel(label: String, title: String, content: @Composable ColumnScope.() -> Unit) {
    MaterialTheme(colorScheme = dark) {
        Surface(modifier = Modifier.fillMaxWidth(), shape = gymShapes.large, color = ClubInk, contentColor = dark.onSurface) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(label, color = ClubLime, style = MaterialTheme.typography.labelLarge)
                        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
                    }
                    Box(Modifier.size(66.dp), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.matchParentSize()) {
                            for (fraction in listOf(.36f, .44f, .49f)) {
                                drawCircle(ClubLime.copy(alpha = .26f), size.minDimension * fraction, style = Stroke(1.dp.toPx()))
                            }
                        }
                        Image(painterResource(R.drawable.gym_foreground), null, Modifier.fillMaxSize())
                    }
                }
                content()
            }
        }
    }
}

@Composable fun DestinationRow(label: String, open: () -> Unit) {
    Surface(onClick = open, shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable fun SwitchRow(label: String, checked: Boolean, enabled: Boolean = true, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, enabled = enabled,
        role = Role.Switch, onValueChange = change), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f))
        Switch(checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable fun CheckRow(label: String, checked: Boolean, enabled: Boolean = true, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, enabled = enabled,
        role = Role.Checkbox, onValueChange = change), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Checkbox(checked, onCheckedChange = null, enabled = enabled)
        Text(label, Modifier.weight(1f))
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
    OutlinedTextField(value, onChange, modifier = modifier, label = { Text(label) }, singleLine = singleLine, shape = MaterialTheme.shapes.small,
        keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text))
}

@Composable fun <T> Options(value: String, choices: List<T>, label: (T) -> String, onSelect: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }, shape = MaterialTheme.shapes.small) {
            Text(value, Modifier.weight(1f, fill = false))
            Icon(Icons.Filled.ArrowDropDown, null)
        }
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
