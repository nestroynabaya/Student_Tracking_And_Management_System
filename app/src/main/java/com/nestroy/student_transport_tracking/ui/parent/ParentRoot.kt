package com.nestroy.student_transport_tracking.ui.parent

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.firebase.auth.FirebaseAuth
import com.nestroy.student_transport_tracking.data.Student
import com.nestroy.student_transport_tracking.data.TripEvent
import com.nestroy.student_transport_tracking.ui.components.*
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

private enum class ParentTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Filled.Home),
    TRACK("Track", Icons.Filled.LocationOn),
    ALERTS("Alerts", Icons.Filled.Notifications),
    ABSENCE("Absence", Icons.Filled.Edit)
}

@Composable
fun ParentRoot(onLogout: () -> Unit) {
    val uid = FirebaseAuth.getInstance().currentUser?.uid ?: ""
    val vm: ParentViewModel = viewModel(key = "parent-$uid")
    var tab by remember { mutableStateOf(ParentTab.HOME) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    val selected = vm.children.find { it.id == selectedId } ?: vm.children.firstOrNull()

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            NavigationBar(windowInsets = WindowInsets(0, 0, 0, 0)) {
                ParentTab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t, onClick = { tab = t },
                        icon = { Icon(t.icon, contentDescription = t.label) },
                        label = { Text(t.label) }
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                ParentTab.HOME -> HomeTab(
                    vm,
                    onTrack = { selectedId = it.id; tab = ParentTab.TRACK },
                    onAbsence = { selectedId = it.id; tab = ParentTab.ABSENCE },
                    onLogout = onLogout
                )
                ParentTab.TRACK -> TrackTab(vm, selected) { selectedId = it.id }
                ParentTab.ALERTS -> AlertsTab(vm.events)
                ParentTab.ABSENCE -> AbsenceTab(vm, selected) { selectedId = it.id }
            }
        }
    }
}

// ---------- helpers ----------

private val tripLevelTypes = setOf("about_to_start", "started", "delay", "emergency")

private fun statusFor(child: Student, events: List<TripEvent>, now: Long): Pair<String, ChipKind> {
    val e = events
        .filter { now - it.timeMillis < 3 * 3600_000L }
        .filter { it.type in tripLevelTypes || it.message.contains(child.name, ignoreCase = true) }
        .firstOrNull() ?: return "No trip right now" to ChipKind.NEUTRAL
    return when (e.type) {
        "about_to_start" -> "Van about to start" to ChipKind.INFO
        "started" -> "Van is on the way" to ChipKind.INFO
        "about_to_arrive" -> "Van almost there" to ChipKind.WARNING
        "arrived" -> "Van has arrived" to ChipKind.SUCCESS
        "picked_up" -> "Picked up" to ChipKind.SUCCESS
        "dropped_off" -> "Dropped off" to ChipKind.SUCCESS
        "delay" -> "Van delayed" to ChipKind.WARNING
        "emergency" -> "Emergency reported" to ChipKind.ERROR
        else -> "Update received" to ChipKind.NEUTRAL
    }
}

private fun eventIcon(type: String): ImageVector = when (type) {
    "about_to_start" -> Icons.Filled.Notifications
    "started" -> Icons.Filled.PlayArrow
    "about_to_arrive" -> Icons.Filled.LocationOn
    "arrived" -> Icons.Filled.Place
    "picked_up" -> Icons.Filled.CheckCircle
    "dropped_off" -> Icons.Filled.Home
    "delay", "emergency" -> Icons.Filled.Warning
    else -> Icons.Filled.Notifications
}

@Composable
private fun EventBadge(type: String) {
    val bad = type == "emergency"
    IconBadge(
        eventIcon(type),
        container = if (bad) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
        tint = if (bad) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
    )
}

private fun relativeTime(millis: Long, now: Long): String {
    val sec = ((now - millis) / 1000).coerceAtLeast(0)
    return when {
        sec < 60 -> "just now"
        sec < 3600 -> "${sec / 60} min ago"
        sec < 86400 -> "${sec / 3600} h ago"
        else -> SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(millis))
    }
}

@Composable
private fun rememberNow(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = System.currentTimeMillis() } }
    return now
}

@Composable
private fun ChildPicker(children: List<Student>, selected: Student?, onSelect: (Student) -> Unit) {
    if (children.size < 2) return
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        children.forEach { c ->
            FilterChip(selected = selected?.id == c.id, onClick = { onSelect(c) }, label = { Text(c.name) })
        }
    }
}

// ---------- Home ----------

@Composable
private fun ChildCard(child: Student, events: List<TripEvent>, now: Long, onTrack: () -> Unit, onAbsence: () -> Unit) {
    val (text, kind) = statusFor(child, events, now)
    InfoCard(Modifier.padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(child.name.take(1).uppercase(), fontSize = 20.sp, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(child.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                StatusChip(text, kind)
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppButton("Track van", onTrack, Modifier.weight(1f))
            AppOutlinedButton("Absence", onAbsence, Modifier.weight(1f))
        }
    }
}

@Composable
private fun HomeTab(vm: ParentViewModel, onTrack: (Student) -> Unit, onAbsence: (Student) -> Unit, onLogout: () -> Unit) {
    val now = rememberNow()
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item { ScreenHeader("My children") }
        vm.error?.let { item { ErrorBanner(friendlyError(it)); Spacer(Modifier.height(8.dp)) } }
        if (vm.children.isEmpty()) {
            item {
                EmptyState(Icons.Filled.Person, "No children linked yet",
                    "Ask the school administrator to link your child to your account.")
            }
        }
        items(vm.children, key = { it.id }) { c ->
            ChildCard(c, vm.events, now, onTrack = { onTrack(c) }, onAbsence = { onAbsence(c) })
        }
        vm.events.firstOrNull()?.let { e ->
            item {
                SectionTitle("Latest update")
                InfoCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        EventBadge(e.type)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(e.message, style = MaterialTheme.typography.bodyLarge)
                            Text(relativeTime(e.timeMillis, now), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        item {
            SectionTitle("Settings")
            InfoCard {
                Text("Appearance", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                ThemeToggle()
                Spacer(Modifier.height(16.dp))
                AppOutlinedButton("Log out", onLogout)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

// ---------- Track ----------

@Composable
private fun TrackTab(vm: ParentViewModel, selected: Student?, onSelect: (Student) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            ScreenHeader("Track the van")
            ChildPicker(vm.children, selected, onSelect)
        }
        if (selected == null) {
            EmptyState(Icons.Filled.LocationOn, "No child linked yet",
                "Once the school links your child to a van, you can follow it here.")
        } else {
            ParentTrackScreen(selected.vanId, selected.name)
        }
    }
}

// ---------- Alerts ----------

@Composable
private fun AlertsTab(events: List<TripEvent>) {
    val now = rememberNow()
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item { ScreenHeader("Notifications") }
        if (events.isEmpty()) {
            item {
                EmptyState(Icons.Filled.Notifications, "No notifications yet",
                    "You will be told when the van is about to start, close by, and has arrived.")
            }
        }
        items(events, key = { it.id }) { e ->
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                EventBadge(e.type)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(e.message, style = MaterialTheme.typography.bodyLarge)
                    Text(relativeTime(e.timeMillis, now), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            HorizontalDivider()
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

// ---------- Absence ----------

@Composable
private fun AbsenceTab(vm: ParentViewModel, selected: Student?, onSelect: (Student) -> Unit) {
    var tomorrow by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        ScreenHeader("Report absence")
        if (selected == null) {
            EmptyState(Icons.Filled.Edit, "No child linked yet", "You can report an absence once your child is linked.")
            return@Column
        }
        Text("Child", style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(6.dp))
        if (vm.children.size > 1) ChildPicker(vm.children, selected, onSelect)
        else StatusChip(selected.name, ChipKind.INFO)
        Spacer(Modifier.height(16.dp))
        Text("Which day?", style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!tomorrow, { tomorrow = false }, label = { Text("Today") })
            FilterChip(tomorrow, { tomorrow = true }, label = { Text("Tomorrow") })
        }
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = reason, onValueChange = { reason = it }, label = { Text("Reason (optional)") },
            minLines = 2, modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(16.dp))
        AppButton("Send to school and driver", {
            vm.reportAbsence(selected, if (tomorrow) LocalDate.now().plusDays(1) else LocalDate.now(), reason)
            reason = ""
        })
        vm.message?.let {
            Spacer(Modifier.height(16.dp))
            InfoCard { Text(it) }
        }
    }
}