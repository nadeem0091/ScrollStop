package com.scrollstop.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.scrollstop.app.R

// Brand palette (used when dynamic color is not available).
val Teal = Color(0xFF0F766E)
val TealDark = Color(0xFF0B5750)
val TealLight = Color(0xFF5EEAD4)
val Coral = Color(0xFFF97366)
val CoralDark = Color(0xFFE0544A)
val OffWhite = Color(0xFFFAF9F6)
val Ink = Color(0xFF1B2524)
val OnGreen = Color(0xFF16A34A)
val Danger = Color(0xFFDC2626)

/** Fixed status colors that must not change with dynamic color. */
@Immutable
data class StatusColors(
    val on: Color,
    val onSoft: Color,
    val off: Color,
    val offSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
)

val LocalStatusColors = staticCompositionLocalOf {
    StatusColors(OnGreen, Color(0xFFDCFCE7), Color(0xFF94A3B8), Color(0xFFE2E8F0), Danger, Color(0xFFFEE2E2))
}

private val LightBrand = lightColorScheme(
    primary = Teal,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCCFBF1),
    onPrimaryContainer = TealDark,
    secondary = Coral,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE1DC),
    onSecondaryContainer = Color(0xFF7A2017),
    background = OffWhite,
    onBackground = Ink,
    surface = OffWhite,
    onSurface = Ink,
    surfaceVariant = Color(0xFFE7EFEE),
    onSurfaceVariant = Color(0xFF4A5A58),
    surfaceContainer = Color(0xFFF1F4F3),
    surfaceContainerHigh = Color(0xFFEAF0EF),
)

private val DarkBrand = darkColorScheme(
    primary = TealLight,
    onPrimary = Color(0xFF003731),
    primaryContainer = TealDark,
    onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = Color(0xFFFF9F94),
    onSecondary = Color(0xFF5C1610),
    secondaryContainer = Color(0xFF7A2E25),
    onSecondaryContainer = Color(0xFFFFDAD5),
    background = Color(0xFF101716),
    onBackground = Color(0xFFE2E9E8),
    surface = Color(0xFF101716),
    onSurface = Color(0xFFE2E9E8),
    surfaceVariant = Color(0xFF2A3634),
    onSurfaceVariant = Color(0xFFB9C9C6),
    surfaceContainer = Color(0xFF18211F),
    surfaceContainerHigh = Color(0xFF212B29),
)

val NastaliqFamily = FontFamily(Font(R.font.noto_nastaliq_urdu))

/**
 * Nastaliq letters are tall and sloped: they need extra line height and font padding,
 * otherwise the dots get clipped.
 */
@Suppress("DEPRECATION")
private fun Typography.forUrdu(): Typography {
    fun TextStyle.u(): TextStyle = copy(
        fontFamily = NastaliqFamily,
        lineHeight = 2.0.em,
        platformStyle = PlatformTextStyle(includeFontPadding = true),
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )
    return Typography(
        displayLarge = displayLarge.u(), displayMedium = displayMedium.u(), displaySmall = displaySmall.u(),
        headlineLarge = headlineLarge.u(), headlineMedium = headlineMedium.u(), headlineSmall = headlineSmall.u(),
        titleLarge = titleLarge.u(), titleMedium = titleMedium.u(), titleSmall = titleSmall.u(),
        bodyLarge = bodyLarge.u(), bodyMedium = bodyMedium.u(), bodySmall = bodySmall.u(),
        labelLarge = labelLarge.u(), labelMedium = labelMedium.u(), labelSmall = labelSmall.u(),
    )
}

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun ScrollStopTheme(
    urdu: Boolean,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val scheme: ColorScheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> DarkBrand
        else -> LightBrand
    }
    val typography = if (urdu) Typography().forUrdu() else Typography()
    val status = if (darkTheme) {
        StatusColors(Color(0xFF4ADE80), Color(0xFF14532D), Color(0xFF64748B), Color(0xFF1E293B), Color(0xFFF87171), Color(0xFF450A0A))
    } else {
        StatusColors(OnGreen, Color(0xFFDCFCE7), Color(0xFF94A3B8), Color(0xFFE2E8F0), Danger, Color(0xFFFEE2E2))
    }
    CompositionLocalProvider(LocalStatusColors provides status) {
        MaterialTheme(colorScheme = scheme, typography = typography, shapes = AppShapes, content = content)
    }
}
