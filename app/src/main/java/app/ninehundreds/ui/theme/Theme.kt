package app.ninehundreds.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle

/** ALL app colors live here. Pastels always carry dark text (ink) for contrast. */
@Immutable
data class NineColors(
    val background: Color,
    val surface: Color,
    val ink: Color,
    val inkSoft: Color,
    val onInk: Color,
    val chip: Color,
    val track: Color,
    val lavender: Color,
    val lavenderStrong: Color,
    val mint: Color,
    val mintStrong: Color,
    val ring: Color,
    val peach: Color,
    val sky: Color,
    val butter: Color,
    val danger: Color,
)

val LightNineColors = NineColors(
    background = Color(0xFFF6F4FB),
    surface = Color(0xFFFFFFFF),
    ink = Color(0xFF26233A),
    inkSoft = Color(0xFF5C5872),
    onInk = Color(0xFFFFFFFF),
    chip = Color(0xFFF0EDF8),
    track = Color(0xFFE8E3F6),
    lavender = Color(0xFFE3DCFA),
    lavenderStrong = Color(0xFFD6CCF8),
    mint = Color(0xFFCFF0E0),
    mintStrong = Color(0xFFA8E3C8),
    ring = Color(0xFF7FD3AE),
    peach = Color(0xFFFFE1D2),
    sky = Color(0xFFCFE4FA),
    butter = Color(0xFFFFE7A0),
    danger = Color(0xFFA3213F),
)

val DarkNineColors = NineColors(
    background = Color(0xFF1B1926),
    surface = Color(0xFF26233A),
    ink = Color(0xFFF3F0FA),
    inkSoft = Color(0xFFC4BFD6),
    onInk = Color(0xFF1B1926),
    chip = Color(0xFF332F48),
    track = Color(0xFF332F48),
    lavender = Color(0xFF3B3458),
    lavenderStrong = Color(0xFF4A4170),
    mint = Color(0xFF24463A),
    mintStrong = Color(0xFF2F5E4C),
    ring = Color(0xFF5FBF97),
    peach = Color(0xFF4A3329),
    sky = Color(0xFF2A3F57),
    butter = Color(0xFF4D4224),
    danger = Color(0xFFFF8FA8),
)

/** Pastel dots for projects; a project's colorIndex picks one. */
val ProjectColors = listOf(
    Color(0xFF8FC3F0), Color(0xFFB6A6F2), Color(0xFF86D5B0), Color(0xFFF7B49A),
    Color(0xFFF2A7C3), Color(0xFFF2D479), Color(0xFF8ED4D0), Color(0xFFD0A8E8),
)

private val NoProjectColor = Color(0xFFD9D4E6)

fun projectColor(index: Int?): Color =
    if (index == null) NoProjectColor else ProjectColors[Math.floorMod(index, ProjectColors.size)]

/** Tabular figures so ticking numbers don't jiggle. */
val NumberStyle = TextStyle(fontFeatureSettings = "tnum")

private val LocalNineColors = staticCompositionLocalOf { LightNineColors }

object Nine {
    val colors: NineColors
        @Composable
        @ReadOnlyComposable
        get() = LocalNineColors.current
}

@Composable
fun NineTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (dark) DarkNineColors else LightNineColors
    CompositionLocalProvider(LocalNineColors provides colors) {
        MaterialTheme(colorScheme = materialScheme(colors, dark), content = content)
    }
}

/** Material components (text fields, dialogs, menus) take their colors from here. */
private fun materialScheme(c: NineColors, dark: Boolean): ColorScheme =
    if (dark) {
        darkColorScheme(
            primary = c.ink, onPrimary = c.onInk,
            primaryContainer = c.lavender, onPrimaryContainer = c.ink,
            secondaryContainer = c.lavender, onSecondaryContainer = c.ink,
            background = c.background, onBackground = c.ink,
            surface = c.surface, onSurface = c.ink,
            surfaceVariant = c.chip, onSurfaceVariant = c.inkSoft,
            surfaceContainerLowest = c.surface, surfaceContainerLow = c.surface,
            surfaceContainer = c.surface, surfaceContainerHigh = c.surface,
            surfaceContainerHighest = c.chip,
            outline = c.inkSoft, error = c.danger,
        )
    } else {
        lightColorScheme(
            primary = c.ink, onPrimary = c.onInk,
            primaryContainer = c.lavender, onPrimaryContainer = c.ink,
            secondaryContainer = c.lavender, onSecondaryContainer = c.ink,
            background = c.background, onBackground = c.ink,
            surface = c.surface, onSurface = c.ink,
            surfaceVariant = c.chip, onSurfaceVariant = c.inkSoft,
            surfaceContainerLowest = c.surface, surfaceContainerLow = c.surface,
            surfaceContainer = c.surface, surfaceContainerHigh = c.surface,
            surfaceContainerHighest = c.chip,
            outline = c.inkSoft, error = c.danger,
        )
    }
