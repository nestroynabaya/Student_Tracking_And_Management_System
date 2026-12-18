package com.nestroy.student_transport_tracking.ui.parent

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.firebase.auth.FirebaseAuth
import com.nestroy.student_transport_tracking.data.Student
import com.nestroy.student_transport_tracking.data.TripEvent
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale
import com.nestroy.student_transport_tracking.ui.components.ThemeToggle

@Composable
fun ParentRoot(onLogout: () -> Unit) {
    val uid = FirebaseAuth.getInstance().currentUser?.uid ?: ""
    val vm: ParentViewModel = viewModel(key = "parent-$uid")
    var screen by remember { mutableStateOf("home") }
    var tracked by remember { mutableStateOf<Student?>(null) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    val child = tracked
    when {
        screen == "track" && child != null ->
            ParentTrackScreen(child.vanId, child.name) { screen = "home" }
        screen == "events" -> EventsScreen(vm.events) { screen = "home" }
        screen == "absence" -> AbsenceScreen(vm) { screen = "home" }
        else -> ParentHome(vm, onTrack = { tracked = it; screen = "track" },
            onEvents = { screen = "events" }, onAbsence = { screen = "absence" }, onLogout = onLogout)
    }
}

@Composable
fun ParentHome(
    vm: ParentViewModel, onTrack: (Student) -> Unit, onEvents: () -> Unit,
    onAbsence: () -> Unit, onLogout: () -> Unit
) {
    LazyColumn(Modifier.fillMaxSize().padding(24.dp)) {
        item {
            Text("My children", style = MaterialTheme.typography.headlineMedium)
            vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (vm.children.isEmpty()) Text("No children are linked to your account yet. Ask the school.")
        }
        items(vm.children, key = { it.id }) { c ->
            Card(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text(c.name, style = MaterialTheme.typography.titleMedium)
                    Button({ onTrack(c) }) { Text("Track the van") }
                }
            }
        }
        item {
            Spacer(Modifier.height(12.dp))
            Button(onEvents, Modifier.fillMaxWidth()) { Text("Notifications (${vm.events.size})") }
            Spacer(Modifier.height(8.dp))
            Button(onAbsence, Modifier.fillMaxWidth()) { Text("Report absence") }
            Spacer(Modifier.height(8.dp))
            ThemeToggle()
            OutlinedButton(onLogout, Modifier.fillMaxWidth()) { Text("Log out") }
        }
    }
}

@Composable
fun EventsScreen(events: List<TripEvent>, onBack: () -> Unit) {
    val fmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()) }
    Column(Modifier.fillMaxSize().padding(24.dp)) {
        TextButton(onBack) { Text("Back") }
        Text("Notifications", style = MaterialTheme.typography.headlineMedium)
        if (events.isEmpty()) Text("No notifications yet.")
        LazyColumn {
            items(events, key = { it.id }) { e ->
                Column(Modifier.padding(vertical = 6.dp)) {
                    Text(e.message)
                    Text(fmt.format(Date(e.timeMillis)), style = MaterialTheme.typography.bodySmall)
                }
                HorizontalDivider()
            }
        }
    }
}

@Composable
fun AbsenceScreen(vm: ParentViewModel, onBack: () -> Unit) {
    var chosen by remember { mutableStateOf<Student?>(null) }
    var tomorrow by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf("") }
    val child = chosen ?: vm.children.firstOrNull()
    Column(Modifier.fillMaxSize().padding(24.dp)) {
        TextButton(onBack) { Text("Back") }
        Text("Report absence", style = MaterialTheme.typography.headlineMedium)
        if (child == null) {
            Text("No children are linked to your account yet.")
        } else {
            vm.children.forEach { c ->
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    RadioButton(selected = child.id == c.id, onClick = { chosen = c })
                    Text(c.name)
                }
            }
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                RadioButton(selected = !tomorrow, onClick = { tomorrow = false }); Text("Today")
                Spacer(Modifier.width(16.dp))
                RadioButton(selected = tomorrow, onClick = { tomorrow = true }); Text("Tomorrow")
            }
            OutlinedTextField(reason, { reason = it }, label = { Text("Reason (optional)") },
                modifier = Modifier.fillMaxWidth())
            vm.message?.let { Text(it) }
            Spacer(Modifier.height(8.dp))
            Button({
                vm.reportAbsence(child, if (tomorrow) LocalDate.now().plusDays(1) else LocalDate.now(), reason)
            }, Modifier.fillMaxWidth()) { Text("Send") }
        }
    }
}