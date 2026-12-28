package com.thousandlabs.eternalpose.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.thousandlabs.eternalpose.data.Kind
import com.thousandlabs.eternalpose.data.Prefs
import com.thousandlabs.eternalpose.data.Verdict

private val Light = lightColorScheme(
    primary = Color(0xFF1F5D73),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3E8EF),
    onPrimaryContainer = Color(0xFF0B2A36),
    secondary = Color(0xFF8A5A30),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF1E1CC),
    onSecondaryContainer = Color(0xFF3A2410),
    tertiary = Color(0xFFB8862E),
    background = Color(0xFFF6F1E7),
    onBackground = Color(0xFF1C1B18),
    surface = Color(0xFFFFFCF6),
    onSurface = Color(0xFF1C1B18),
    surfaceVariant = Color(0xFFEDE6D8),
    onSurfaceVariant = Color(0xFF5A554B),
    surfaceContainer = Color(0xFFF1EBDF),
    surfaceContainerHigh = Color(0xFFEBE4D6),
    surfaceContainerLow = Color(0xFFFAF6EE),
    outline = Color(0xFFB5AC9B),
    outlineVariant = Color(0xFFDCD4C4),
    error = Color(0xFFB3261E),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF8CC7DB),
    onPrimary = Color(0xFF06303F),
    primaryContainer = Color(0xFF15465A),
    onPrimaryContainer = Color(0xFFD3E8EF),
    secondary = Color(0xFFE0B98C),
    onSecondary = Color(0xFF3A2410),
    secondaryContainer = Color(0xFF5A3A1E),
    onSecondaryContainer = Color(0xFFF1E1CC),
    tertiary = Color(0xFFE3B65E),
    background = Color(0xFF0E1A22),
    onBackground = Color(0xFFE6E1D7),
    surface = Color(0xFF13222C),
    onSurface = Color(0xFFE6E1D7),
    surfaceVariant = Color(0xFF223541),
    onSurfaceVariant = Color(0xFFB9C3C8),
    surfaceContainer = Color(0xFF182A35),
    surfaceContainerHigh = Color(0xFF1E323E),
    surfaceContainerLow = Color(0xFF12202A),
    outline = Color(0xFF5D7280),
    outlineVariant = Color(0xFF2C4250),
    error = Color(0xFFF2B8B5),
)

private val Type = Typography(
    titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp),
    bodyMedium = TextStyle(fontSize = 14.sp),
    bodySmall = TextStyle(fontSize = 12.sp),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun isDark(): Boolean = when (Prefs.theme.value) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }

@Composable
fun EternalTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isDark()) Dark else Light, typography = Type, content = content)
}

@Composable
fun verdictColor(v: Verdict): Color {
    val dark = isDark()
    return when (v) {
        Verdict.KEEP -> if (dark) Color(0xFF8CC7DB) else Color(0xFF1F5D73)
        Verdict.PERSONAL -> if (dark) Color(0xFFB7A6E8) else Color(0xFF5B4A9A)
        Verdict.CAUTION -> if (dark) Color(0xFFE8C06A) else Color(0xFF9A6A12)
        Verdict.SAFE -> if (dark) Color(0xFF86D19A) else Color(0xFF2E7D44)
        Verdict.LEFTOVER -> if (dark) Color(0xFFF0A07A) else Color(0xFFB4532A)
        Verdict.EMPTY -> if (dark) Color(0xFFA9B4BA) else Color(0xFF6B7378)
        Verdict.UNKNOWN -> if (dark) Color(0xFFA9B4BA) else Color(0xFF6B7378)
    }
}

fun kindColor(k: Kind): Color = when (k) {
    Kind.FOLDER -> Color(0xFFB8862E)
    Kind.IMAGE -> Color(0xFF2E8B8B)
    Kind.VIDEO -> Color(0xFFC0503A)
    Kind.AUDIO -> Color(0xFF7A5AB8)
    Kind.DOC -> Color(0xFF3A6FB0)
    Kind.PDF -> Color(0xFFB23A3A)
    Kind.APK -> Color(0xFF4E9A3A)
    Kind.ARCHIVE -> Color(0xFF8A6A3A)
    Kind.CODE -> Color(0xFF5A6A78)
    Kind.OTHER -> Color(0xFF7A7F86)
}
