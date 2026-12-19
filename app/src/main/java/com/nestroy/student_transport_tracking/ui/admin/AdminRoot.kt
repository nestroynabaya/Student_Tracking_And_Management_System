package com.nestroy.student_transport_tracking.ui.admin

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nestroy.student_transport_tracking.data.*
import com.nestroy.student_transport_tracking.ui.components.*
import com.nestroy.student_transport_tracking.ui.theme.StatusGreen
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

private enum class AdminTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Filled.Home),
    LIVE("Live", Icons.Filled.LocationOn),
    REPORTS("Reports", Icons.Filled.List),
    SETUP("Setup", Icons.Filled.Settings)
}

@Composable
fun AdminRoot(onLogout: () -> Unit) {
    var tab by remember { mutableStateOf(AdminTab.HOME) }
    var setupScreen by remember { mutableStateOf<String?>(null) }
    val toHome = { tab = AdminTab.HOME }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            NavigationBar(windowInsets = WindowInsets(0, 0, 0, 0)) {
                AdminTab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { if (t == AdminTab.SETUP) setupScreen = null; tab = t },
                        icon = { Icon(t.icon, contentDescription = t.label) },
                        label = { Text(t.label) }
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                AdminTab.HOME -> AdminDashboard(
                    onGo = { target ->
                        when (target) {
                            "live" -> tab = AdminTab.LIVE
                            "reports" -> tab = AdminTab.REPORTS
                            else -> { setupScreen = target; tab = AdminTab.SETUP }
                        }
                    },
                    onLogout = onLogout
                )
                AdminTab.LIVE -> LiveViewScreen(onBack = toHome)
                AdminTab.REPORTS -> ReportsScreen(onBack = toHome)
                AdminTab.SETUP -> when (setupScreen) {
                    "vans" -> VansScreen(onBack = { setupScreen = null })
                    "students" -> StudentsScreen(onBack = { setupScreen = null })
                    "routes" -> RoutesScreen(onBack = { setupScreen = null })
                    else -> SetupMenu(onOpen = { setupScreen = it })
                }
            }
        }
    }
}

class AdminDashboardViewModel(
    vanRepo: VanRepository = VanRepository(),
    studentRepo: StudentRepository = StudentRepository(),
    users: UserRepository = UserRepository()
) : ViewModel() {
    var vans by mutableStateOf<List<Van>>(emptyList()); private set
    var students by mutableStateOf<List<Student>>(emptyList()); private set
    var drivers by mutableStateOf<List<Driver>>(emptyList()); private set
    var parents by mutableStateOf<List<Parent>>(emptyList()); private set
    var error by mutableStateOf<String?>(null); private set

    init {
        viewModelScope.launch { vanRepo.vans().catch { error = it.message }.collect { vans = it } }
        viewModelScope.launch { studentRepo.allStudents().catch { error = it.message }.collect { students = it } }
        viewModelScope.launch { users.drivers().catch { error = it.message }.collect { drivers = it } }
        viewModelScope.launch { users.parents().catch { error = it.message }.collect { parents = it } }
    }
}

@Composable
private fun StatCard(icon: ImageVector, value: Int, label: String, modifier: Modifier = Modifier) {
    InfoCard(modifier) {
        IconBadge(icon, size = 40.dp)
        Spacer(Modifier.height(10.dp))
        Text(value.toString(), fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ActionCard(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
            .clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null,
                tint = MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
private fun ChecklistRow(done: Boolean?, text: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        when (done) {
            true -> Icon(Icons.Filled.CheckCircle, contentDescription = "Done", tint = StatusGreen,
                modifier = Modifier.size(24.dp))
            false -> Box(Modifier.size(24.dp).border(2.dp, MaterialTheme.colorScheme.outline, CircleShape))
            null -> Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun AdminDashboard(onGo: (String) -> Unit, onLogout: () -> Unit) {
    val vm: AdminDashboardViewModel = viewModel()
    val allDriven = vm.vans.isNotEmpty() && vm.vans.all { it.driverId.isNotEmpty() }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item {
            ScreenHeader("Administrator")
            vm.error?.let { ErrorBanner(friendlyError(it)); Spacer(Modifier.height(8.dp)) }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(Icons.Filled.Place, vm.vans.size, "Vans", Modifier.weight(1f))
                StatCard(Icons.Filled.Person, vm.drivers.size, "Drivers", Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(Icons.Filled.Face, vm.students.size, "Students", Modifier.weight(1f))
                StatCard(Icons.Filled.AccountCircle, vm.parents.size, "Parents", Modifier.weight(1f))
            }
            SectionTitle("Setup checklist")
            InfoCard {
                ChecklistRow(vm.vans.isNotEmpty(), "Add the vans")
                ChecklistRow(allDriven, "Assign a driver to every van")
                ChecklistRow(vm.students.isNotEmpty(), "Add the students and link their parents")
                ChecklistRow(null, "Set the pickup order for each van (Setup, then Routes)")
            }
            SectionTitle("Quick actions")
            ActionCard(Icons.Filled.LocationOn, "Live view", "See which vans are on a trip") { onGo("live") }
            ActionCard(Icons.Filled.List, "Trips and reports", "Trip history, stops and absences") { onGo("reports") }
            ActionCard(Icons.Filled.Place, "Vans and drivers", "Add vans and assign drivers") { onGo("vans") }
            ActionCard(Icons.Filled.Face, "Students", "Add students, parents and pickup points") { onGo("students") }
            ActionCard(Icons.Filled.ArrowForward, "Routes", "Set the order of stops for each van") { onGo("routes") }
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

@Composable
private fun SetupMenu(onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        ScreenHeader("Setup")
        Text("Do these in order when you start with a new school.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        ActionCard(Icons.Filled.Place, "1. Vans and drivers", "Add vans and assign drivers") { onOpen("vans") }
        ActionCard(Icons.Filled.Face, "2. Students", "Add students, parents and pickup points") { onOpen("students") }
        ActionCard(Icons.Filled.ArrowForward, "3. Routes", "Set the order of stops for each van") { onOpen("routes") }
    }
}