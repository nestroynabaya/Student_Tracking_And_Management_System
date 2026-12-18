package com.nestroy.student_transport_tracking.ui.admin

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nestroy.student_transport_tracking.ui.components.ThemeToggle

@Composable
fun AdminRoot(onLogout: () -> Unit) {
    var screen by remember { mutableStateOf("home") }
    val back = { screen = "home" }
    when (screen) {
        "vans" -> VansScreen(onBack = back)
        "students" -> StudentsScreen(onBack = back)
        "routes" -> RoutesScreen(onBack = back)
        "live" -> LiveViewScreen(onBack = back)
        "reports" -> ReportsScreen(onBack = back)
        else -> AdminHome({ screen = it }, onLogout)
    }
}

@Composable
fun AdminHome(go: (String) -> Unit, onLogout: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Administrator dashboard", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(24.dp))
        Button({ go("live") }, Modifier.fillMaxWidth()) { Text("Live view of vans") }
        Spacer(Modifier.height(8.dp))
        Button({ go("reports") }, Modifier.fillMaxWidth()) { Text("Trips and reports") }
        Spacer(Modifier.height(8.dp))
        Button({ go("vans") }, Modifier.fillMaxWidth()) { Text("Manage vans and drivers") }
        Spacer(Modifier.height(8.dp))
        Button({ go("students") }, Modifier.fillMaxWidth()) { Text("Manage students") }
        Spacer(Modifier.height(8.dp))
        Button({ go("routes") }, Modifier.fillMaxWidth()) { Text("Set routes") }
        Spacer(Modifier.height(16.dp))
        ThemeToggle()
        OutlinedButton(onLogout) { Text("Log out") }
    }
}