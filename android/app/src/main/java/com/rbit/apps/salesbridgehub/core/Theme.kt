package com.rbit.apps.salesbridgehub.core

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** SalesBridge "Fresh & light" palette, as in the web app: emerald brand on a green-grey canvas. */
object SB {
    val Slate50 = Color(0xFFF6F8F7)
    val Slate100 = Color(0xFFEEF2F0)
    val Slate200 = Color(0xFFE2E8E5)
    val Slate300 = Color(0xFFCDD6D2)
    val Slate400 = Color(0xFF9AA8A2)
    val Slate500 = Color(0xFF6B7A74)
    val Slate600 = Color(0xFF4F5D58)
    val Slate700 = Color(0xFF3A4743)
    val Slate800 = Color(0xFF24302C)
    val Slate900 = Color(0xFF13201C)

    val Brand50 = Color(0xFFECFDF5)
    val Brand100 = Color(0xFFD1FAE5)
    val Brand200 = Color(0xFFA7F3D0)
    val Brand400 = Color(0xFF34D399)
    val Brand500 = Color(0xFF10B981)
    val Brand600 = Color(0xFF059669)
    val Brand700 = Color(0xFF047857)
    val Brand800 = Color(0xFF065F46)
    val Brand900 = Color(0xFF064E3B)

    val Amber50 = Color(0xFFFFFBEB)
    val Amber300 = Color(0xFFFCD34D)
    val Amber700 = Color(0xFFB45309)
    val Amber800 = Color(0xFF92400E)
    val Rose50 = Color(0xFFFFF1F2)
    val Rose200 = Color(0xFFFECDD3)
    val Rose600 = Color(0xFFE11D48)
    val Rose700 = Color(0xFFBE123C)
    val Rose800 = Color(0xFF9F1239)
    val White = Color.White

    /** Badge colours for the order-status tones the web app uses. */
    fun tone(tone: String): Pair<Color, Color> = when (tone) {
        "amber", "yellow", "orange" -> Color(0xFFFFFBEB) to Color(0xFF92400E)
        "emerald", "lime", "teal" -> Color(0xFFECFDF5) to Color(0xFF065F46)
        "cyan" -> Color(0xFFECFEFF) to Color(0xFF155E75)
        "blue" -> Color(0xFFEFF6FF) to Color(0xFF1E40AF)
        "indigo" -> Color(0xFFEEF2FF) to Color(0xFF3730A3)
        "violet" -> Color(0xFFF5F3FF) to Color(0xFF5B21B6)
        "pink" -> Color(0xFFFDF2F8) to Color(0xFF9D174D)
        "rose" -> Color(0xFFFFF1F2) to Color(0xFF9F1239)
        else -> Slate100 to Slate700
    }
}

private val colors = lightColorScheme(
    primary = SB.Brand600,
    onPrimary = Color.White,
    primaryContainer = SB.Brand50,
    onPrimaryContainer = SB.Brand900,
    secondary = SB.Slate700,
    onSecondary = Color.White,
    secondaryContainer = SB.Brand100,
    onSecondaryContainer = SB.Brand900,
    background = SB.Slate50,
    onBackground = SB.Slate900,
    surface = Color.White,
    onSurface = SB.Slate900,
    surfaceVariant = SB.Slate100,
    onSurfaceVariant = SB.Slate500,
    surfaceContainer = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainerHigh = Color.White,
    outline = SB.Slate300,
    outlineVariant = SB.Slate200,
    error = SB.Rose600,
)

private val base = Typography()
private val typography = Typography(
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 19.sp),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.copy(fontSize = 15.sp),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp),
)

@Composable
fun SalesBridgeTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = typography, content = content)
}
