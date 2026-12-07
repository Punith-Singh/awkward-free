package com.punith.awkwardfree.ui.theme

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.punith.awkwardfree.R

internal val Jakarta = FontFamily(
    Font(R.font.jakarta_regular, FontWeight.Normal),
    Font(R.font.jakarta_medium, FontWeight.Medium),
    Font(R.font.jakarta_semibold, FontWeight.SemiBold),
    Font(R.font.jakarta_bold, FontWeight.Bold),
    Font(R.font.jakarta_extrabold, FontWeight.ExtraBold)
)
internal fun appTypography(): Typography {
    val t = Typography()
    return t.copy(
        displayLarge = t.displayLarge.copy(fontFamily = Jakarta, letterSpacing = 0.sp, lineHeight = TextUnit.Unspecified), displayMedium = t.displayMedium.copy(fontFamily = Jakarta, letterSpacing = 0.sp, lineHeight = TextUnit.Unspecified), displaySmall = t.displaySmall.copy(fontFamily = Jakarta, letterSpacing = 0.sp, lineHeight = TextUnit.Unspecified),
        headlineLarge = t.headlineLarge.copy(fontFamily = Jakarta, letterSpacing = 0.sp, lineHeight = TextUnit.Unspecified), headlineMedium = t.headlineMedium.copy(fontFamily = Jakarta, letterSpacing = 0.sp, lineHeight = TextUnit.Unspecified), headlineSmall = t.headlineSmall.copy(fontFamily = Jakarta, letterSpacing = 0.sp, lineHeight = TextUnit.Unspecified),
        titleLarge = t.titleLarge.copy(fontFamily = Jakarta, letterSpacing = 0.sp, lineHeight = TextUnit.Unspecified), titleMedium = t.titleMedium.copy(fontFamily = Jakarta, letterSpacing = 0.sp, lineHeight = TextUnit.Unspecified), titleSmall = t.titleSmall.copy(fontFamily = Jakarta, letterSpacing = 0.sp, lineHeight = TextUnit.Unspecified),
        bodyLarge = t.bodyLarge.copy(fontFamily = Jakarta, letterSpacing = 0.sp, lineHeight = TextUnit.Unspecified), bodyMedium = t.bodyMedium.copy(fontFamily = Jakarta, letterSpacing = 0.sp, lineHeight = TextUnit.Unspecified), bodySmall = t.bodySmall.copy(fontFamily = Jakarta, fontSize = 13.sp, letterSpacing = 0.sp, lineHeight = TextUnit.Unspecified),
        labelLarge = t.labelLarge.copy(fontFamily = Jakarta, letterSpacing = 0.sp, lineHeight = TextUnit.Unspecified), labelMedium = t.labelMedium.copy(fontFamily = Jakarta, letterSpacing = 0.sp, lineHeight = TextUnit.Unspecified), labelSmall = t.labelSmall.copy(fontFamily = Jakarta, fontSize = 12.sp, letterSpacing = 0.sp, lineHeight = TextUnit.Unspecified)
    )
}
internal fun appShapes() = Shapes(extraSmall = RoundedCornerShape(14.dp), small = RoundedCornerShape(16.dp), medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(28.dp))

internal val BackgroundLight = Color(0xFFF7F6FA)
internal val InkLight = Color(0xFF201C32)
internal val MutedLight = Color(0xFF625D73)
internal val Violet = Color(0xFF674FE8)
internal val Deep = Color(0xFF241D50)
internal val VioletDark = Color(0xFF4A34C4)
internal val LavenderLight = Color(0xFFE9E4FF)
internal val Lime = Color(0xFFD9F99D)
internal val LineLight = Color(0xFFE4E0EC)
internal val Peach = Color(0xFFFFE5D9)

internal val Success = Color(0xFF116A47)
internal val SuccessSoft = Color(0xFFDDF6EA)
internal val Danger = Color(0xFFAA2630)
internal val DangerSoft = Color(0xFFFDE7E8)
internal val Warn = Color(0xFF865300)
internal val WarnSoft = Color(0xFFFFF0D2)
internal val HeroEnd = Color(0xFF3D2FA3)
internal val CardBorder = LineLight

internal fun premiumScheme(dark: Boolean): ColorScheme = if (dark) darkColorScheme(
    primary = Color(0xFFB8AAFF), onPrimary = Color(0xFF201548),
    primaryContainer = Color(0xFF393056), onPrimaryContainer = Color(0xFFE9E4FF),
    secondary = Color(0xFFB8AAFF), secondaryContainer = Color(0xFF393056),
    onSecondaryContainer = Color(0xFFF4F1FA), background = Color(0xFF121019),
    surface = Color(0xFF1D1928), onSurface = Color(0xFFF4F1FA),
    onBackground = Color(0xFFF4F1FA), onSurfaceVariant = Color(0xFFB9B2CB),
    surfaceVariant = Color(0xFF272235), outline = Color(0xFF393248),
    error = Color(0xFFFF9AA7), errorContainer = Color(0xFF49232D), onErrorContainer = Color(0xFFFFD9DE)
) else lightColorScheme(
    primary = Violet, onPrimary = Color.White, primaryContainer = LavenderLight, onPrimaryContainer = InkLight,
    secondary = Violet, secondaryContainer = LavenderLight, onSecondaryContainer = InkLight,
    surface = Color.White, background = BackgroundLight, onSurface = InkLight, onBackground = InkLight,
    onSurfaceVariant = MutedLight, surfaceVariant = Color(0xFFEFEDF5), outline = LineLight,
    error = Danger, errorContainer = DangerSoft, onErrorContainer = Danger
)

internal val Background: Color @Composable get() = MaterialTheme.colorScheme.background
internal val Ink: Color @Composable get() = MaterialTheme.colorScheme.onSurface
internal val Muted: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
internal val Lavender: Color @Composable get() = MaterialTheme.colorScheme.primaryContainer
internal val Line: Color @Composable get() = MaterialTheme.colorScheme.outline
