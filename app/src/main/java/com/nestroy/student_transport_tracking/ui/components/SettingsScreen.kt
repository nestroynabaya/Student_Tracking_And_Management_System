package com.nestroy.student_transport_tracking.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.nestroy.student_transport_tracking.ui.theme.ThemeMode
import com.nestroy.student_transport_tracking.ui.theme.ThemeSettings

@Composable
private fun ThemeOption(title: String, subtitle: String?, mode: ThemeMode) {
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth().clickable { ThemeSettings.set(context, mode) }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = ThemeSettings.mode == mode, onClick = { ThemeSettings.set(context, mode) })
        Spacer(Modifier.width(8.dp))
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onLogout: () -> Unit,
    logoutEnabled: Boolean = true,
    logoutHint: String? = null
) {
    BackHandler(onBack = onBack)
    var confirm by remember { mutableStateOf(false) }
    val email = FirebaseAuth.getInstance().currentUser?.email

    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Log out?") },
        text = { Text("You will need to log in again to use the app.") },
        confirmButton = {
            TextButton({ confirm = false; onLogout() }) {
                Text("Log out", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton({ confirm = false }) { Text("Cancel") } }
    )

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        ScreenHeader("Settings", onBack)
        SectionTitle("Appearance")
        InfoCard {
            ThemeOption("Match phone", "Follow the phone's light or dark mode", ThemeMode.SYSTEM)
            ThemeOption("Light", null, ThemeMode.LIGHT)
            ThemeOption("Dark", null, ThemeMode.DARK)
        }
        SectionTitle("Account")
        InfoCard {
            Text("Signed in as", style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(email ?: "Unknown account", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(16.dp))
            OutlinedButton(
                onClick = { confirm = true },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                enabled = logoutEnabled,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) { Text("Log out", fontWeight = FontWeight.SemiBold) }
            if (!logoutEnabled && logoutHint != null) {
                Spacer(Modifier.height(8.dp))
                Text(logoutHint, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}