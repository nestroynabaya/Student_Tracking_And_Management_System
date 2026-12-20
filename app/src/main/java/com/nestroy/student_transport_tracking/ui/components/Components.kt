package com.nestroy.student_transport_tracking.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nestroy.student_transport_tracking.ui.theme.StatusAmber
import com.nestroy.student_transport_tracking.ui.theme.StatusGreen
import com.nestroy.student_transport_tracking.ui.theme.StatusRed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings

@Composable
fun AppButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    loading: Boolean = false, enabled: Boolean = true
) {
    Button(
        onClick = { if (!loading) onClick() },
        modifier = modifier.fillMaxWidth().height(52.dp),
        enabled = enabled,
        shape = RoundedCornerShape(14.dp)
    ) {
        if (loading) {
            CircularProgressIndicator(
                Modifier.size(20.dp), strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary
            )
            Spacer(Modifier.width(10.dp))
        }
        Text(text, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun AppOutlinedButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(52.dp),
        enabled = enabled,
        shape = RoundedCornerShape(14.dp)
    ) { Text(text, fontWeight = FontWeight.SemiBold) }
}

enum class ChipKind { SUCCESS, WARNING, ERROR, INFO, NEUTRAL }

@Composable
fun StatusChip(text: String, kind: ChipKind = ChipKind.NEUTRAL) {
    val dot = when (kind) {
        ChipKind.SUCCESS -> StatusGreen
        ChipKind.WARNING -> StatusAmber
        ChipKind.ERROR -> StatusRed
        ChipKind.INFO -> MaterialTheme.colorScheme.primary
        ChipKind.NEUTRAL -> MaterialTheme.colorScheme.outline
    }
    Surface(color = dot.copy(alpha = 0.16f), shape = RoundedCornerShape(50)) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(8.dp).background(dot, CircleShape))
            Spacer(Modifier.width(8.dp))
            Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
fun InfoCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) { Column(Modifier.padding(16.dp), content = content) }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(vertical = 8.dp)
    )
}

@Composable
fun IconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    container: Color = MaterialTheme.colorScheme.primaryContainer,
    tint: Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    Box(modifier.size(size).background(container, CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.5f))
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, message: String) {
    Column(
        Modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        IconBadge(icon, size = 72.dp)
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(
            message, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun ErrorBanner(message: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(12.dp)
    ) {
        Text(
            message, Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer
        )
    }
}

@Composable
fun ScreenHeader(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null
) {
    Column(Modifier.fillMaxWidth()) {
        if (onBack != null) TextButton(onBack) { Text("‹ Back") }
        Row(
            Modifier.fillMaxWidth().padding(top = if (onBack == null) 16.dp else 0.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            actions?.invoke(this)
        }
    }
}

@Composable
fun SettingsAction(onClick: () -> Unit) {
    IconButton(onClick) { Icon(Icons.Filled.Settings, contentDescription = "Settings") }
}

fun friendlyError(raw: String?): String {
    val m = (raw ?: "").lowercase()
    return when {
        m.isBlank() -> "Something went wrong. Please try again."
        "already in use" in m -> "That email is already registered. Try logging in."
        "credential" in m || "password is invalid" in m || "no user record" in m || "malformed" in m ->
            "Wrong email or password."
        "badly formatted" in m -> "Enter a valid email address."
        "network" in m || "unable to resolve host" in m || "timeout" in m ->
            "No internet connection. Check your data or Wi-Fi."
        "at least 6" in m || "weak" in m -> "Choose a password with at least 6 characters."
        "no role assigned" in m -> "Your account has no role yet. Ask the school administrator."
        "too many" in m || "blocked" in m -> "Too many attempts. Please wait a moment and try again."
        "permission" in m -> "You do not have permission to do that."
        else -> raw ?: "Something went wrong. Please try again."
    }
}