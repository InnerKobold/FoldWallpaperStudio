package com.foldstudio.wallpaper.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val StudioDarkColorScheme = darkColorScheme(
    primary = Color(0xFF76D1FF),
    onPrimary = Color(0xFF003549),
    primaryContainer = Color(0xFF004D69),
    onPrimaryContainer = Color(0xFFC2E8FF),
    secondary = Color(0xFFB4CAD8),
    onSecondary = Color(0xFF1F333F),
    secondaryContainer = Color(0xFF354A56),
    onSecondaryContainer = Color(0xFFD0E6F5),
    tertiary = Color(0xFFF5C451),
    onTertiary = Color(0xFF3F2E00),
    tertiaryContainer = Color(0xFF5B4300),
    onTertiaryContainer = Color(0xFFFFE08D),
    background = Color(0xFF0A0D12),
    onBackground = Color(0xFFE3E7EE),
    surface = Color(0xFF0F131A),
    onSurface = Color(0xFFE3E7EE),
    surfaceVariant = Color(0xFF1D2430),
    onSurfaceVariant = Color(0xFFB8C2CE),
    outline = Color(0xFF5C6675),
    outlineVariant = Color(0xFF2B3442),
    surfaceContainerLow = Color(0xFF131822),
    surfaceContainer = Color(0xFF171D28),
    surfaceContainerHigh = Color(0xFF1F2735),
    surfaceContainerHighest = Color(0xFF283142)
)

private val StudioLightColorScheme = lightColorScheme(
    primary = Color(0xFF005F82),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC3E8FF),
    onPrimaryContainer = Color(0xFF001E2C),
    secondary = Color(0xFF4B6270),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCEE6F7),
    onSecondaryContainer = Color(0xFF061E2B),
    tertiary = Color(0xFF785A00),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF5F7FB),
    onBackground = Color(0xFF171C22),
    surface = Color(0xFFF5F7FB),
    onSurface = Color(0xFF171C22),
    surfaceVariant = Color(0xFFE1E8F0),
    onSurfaceVariant = Color(0xFF414A54)
)

private val StudioTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)

@Composable
fun FoldScapeWallpaperTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> StudioDarkColorScheme
        else -> StudioLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = StudioTypography,
        content = content
    )
}
