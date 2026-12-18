package com.nestroy.student_transport_tracking.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.nestroy.student_transport_tracking.ui.theme.ThemeMode
import com.nestroy.student_transport_tracking.ui.theme.ThemeSettings

@Composable
fun ThemeToggle() {
    val context = LocalContext.current
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(ThemeMode.SYSTEM to "Auto", ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark")
            .forEach { (mode, label) ->
                FilterChip(
                    selected = ThemeSettings.mode == mode,
                    onClick = { ThemeSettings.set(context, mode) },
                    label = { Text(label) }
                )
            }
    }
}