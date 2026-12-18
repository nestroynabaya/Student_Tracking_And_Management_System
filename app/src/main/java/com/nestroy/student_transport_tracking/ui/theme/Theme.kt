package com.nestroy.student_transport_tracking.ui.theme

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class ThemeMode { SYSTEM, LIGHT, DARK }

object ThemeSettings {
    var mode by mutableStateOf(ThemeMode.SYSTEM)
        private set

    fun load(context: Context) {
        val saved = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            .getString("theme", ThemeMode.SYSTEM.name)
        mode = runCatching { ThemeMode.valueOf(saved ?: "") }.getOrDefault(ThemeMode.SYSTEM)
    }

    fun set(context: Context, newMode: ThemeMode) {
        mode = newMode
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            .edit().putString("theme", newMode.name).apply()
    }
}

private val LightColors = lightColorScheme(
    primary = OrangePrimaryLight, onPrimary = Color.White,
    primaryContainer = OrangeContainerLight, onPrimaryContainer = OnOrangeContainerLight,
    secondary = BrownSecondaryLight, onSecondary = Color.White,
    secondaryContainer = BrownContainerLight, onSecondaryContainer = OnOrangeContainerLight,
    background = BackgroundLight, onBackground = OnSurfaceLight,
    surface = SurfaceLight, onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight, onSurfaceVariant = Color(0xFF52443B),
    outline = OutlineLight
)

private val DarkColors = darkColorScheme(
    primary = OrangePrimaryDark, onPrimary = Color(0xFF4F2400),
    primaryContainer = OrangeContainerDark, onPrimaryContainer = OnOrangeContainerDark,
    secondary = BrownSecondaryDark, onSecondary = Color(0xFF442B1B),
    secondaryContainer = BrownContainerDark, onSecondaryContainer = BrownContainerLight,
    background = BackgroundDark, onBackground = OnSurfaceDark,
    surface = SurfaceDark, onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark, onSurfaceVariant = Color(0xFFD7C2B8),
    outline = OutlineDark
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp)
)

@Composable
fun Student_Transport_TrackingTheme(content: @Composable () -> Unit) {
    val dark = when (ThemeSettings.mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}