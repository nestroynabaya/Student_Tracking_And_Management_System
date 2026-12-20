package com.nestroy.student_transport_tracking.ui.admin

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nestroy.student_transport_tracking.data.*
import com.nestroy.student_transport_tracking.ui.components.*
import com.nestroy.student_transport_tracking.utils.currentLocation
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

class StudentsViewModel(
    private val repo: StudentRepository = StudentRepository(),
    users: UserRepository = UserRepository(),
    vanRepo: VanRepository = VanRepository()
) : ViewModel() {
    var students by mutableStateOf<List<Student>>(emptyList()); private set
    var parents by mutableStateOf<List<Parent>>(emptyList()); private set
    var vans by mutableStateOf<List<Van>>(emptyList()); private set
    var error by mutableStateOf<String?>(null); private set

    init {
        viewModelScope.launch { repo.allStudents().catch { error = it.message }.collect { students = it } }
        viewModelScope.launch { users.parents().catch { error = it.message }.collect { parents = it } }
        viewModelScope.launch { vanRepo.vans().catch { error = it.message }.collect { vans = it } }
    }

    fun add(
        name: String, parent: Parent?, van: Van?,
        pickup: Pair<Double, Double>?, dropoff: Pair<Double, Double>?, onDone: () -> Unit
    ) {
        if (name.isBlank() || parent == null || van == null || pickup == null) {
            error = "Enter the name, choose a parent and a van, and capture the pickup point"; return
        }
        val drop = dropoff ?: pickup
        viewModelScope.launch {
            try {
                error = null
                repo.addStudent(Student("", name.trim(), parent.id, parent.name, van.id,
                    pickup.first, pickup.second, drop.first, drop.second))
                onDone()
            } catch (e: Exception) { error = e.message }
        }
    }

    fun delete(s: Student) {
        viewModelScope.launch {
            try { repo.deleteStudent(s) } catch (e: Exception) { error = e.message }
        }
    }
}

@Composable
private fun SelectorRow(label: String, value: String?, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value ?: "Choose", style = MaterialTheme.typography.titleMedium,
                color = if (value == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
        }
        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
    }
}

@Composable
private fun <T> PickerDialog(
    title: String, items: List<T>, empty: String,
    label: (T) -> String, sub: (T) -> String, onPick: (T) -> Unit, onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (items.isEmpty()) Text(empty)
                items.forEach { item ->
                    Column(Modifier.fillMaxWidth().clickable { onPick(item) }.padding(vertical = 10.dp)) {
                        Text(label(item), style = MaterialTheme.typography.titleMedium)
                        val s = sub(item)
                        if (s.isNotEmpty()) Text(s, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    HorizontalDivider()
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun LocationCapture(
    title: String, point: Pair<Double, Double>?, busy: Boolean, onCapture: () -> Unit
) {
    Text(title, style = MaterialTheme.typography.labelLarge)
    Spacer(Modifier.height(6.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (point == null) StatusChip("Not captured", ChipKind.WARNING) else StatusChip("Captured", ChipKind.SUCCESS)
        if (point != null) {
            Spacer(Modifier.width(8.dp))
            Text("%.5f, %.5f".format(point.first, point.second), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Spacer(Modifier.height(8.dp))
    AppOutlinedButton(if (busy) "Getting location..." else "Use my current location", onCapture, enabled = !busy)
}

@Composable
fun StudentsScreen(onBack: () -> Unit, vm: StudentsViewModel = viewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var name by remember { mutableStateOf("") }
    var parent by remember { mutableStateOf<Parent?>(null) }
    var van by remember { mutableStateOf<Van?>(null) }
    var pickup by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var dropoff by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var sameDrop by remember { mutableStateOf(true) }
    var pickParent by remember { mutableStateOf(false) }
    var pickVan by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var capturing by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf("pickup") }
    var deleting by remember { mutableStateOf<Student?>(null) }

    fun capture(target: String) {
        scope.launch {
            capturing = true
            val loc = try { currentLocation(context) } catch (e: Exception) { null }
            capturing = false
            if (loc == null) message = "Could not get the location. Turn on GPS and try again."
            else { if (target == "pickup") pickup = loc else dropoff = loc; message = null }
        }
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) capture(pending) else message = "Location permission is needed."
    }
    fun requestCapture(target: String) {
        pending = target
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (granted) capture(target) else permLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    if (pickParent) PickerDialog(
        "Choose parent", vm.parents, "No parents have registered yet.",
        { it.name }, { it.email }, { parent = it; pickParent = false }, { pickParent = false }
    )
    if (pickVan) PickerDialog(
        "Choose van", vm.vans, "Add a van first.",
        { it.plateNumber }, { if (it.driverName.isEmpty()) "No driver" else "Driver: ${it.driverName}" },
        { van = it; pickVan = false }, { pickVan = false }
    )
    deleting?.let { s ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete ${s.name}?") },
            text = { Text("The student is removed. Re-save the van's route afterwards so the stop list is updated.") },
            confirmButton = {
                TextButton({ vm.delete(s); deleting = null }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton({ deleting = null }) { Text("Cancel") } }
        )
    }

    LazyColumn(Modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp)) {
        item {
            ScreenHeader("Students", onBack)
            InfoCard {
                Text("Add a student", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(name, { name = it }, label = { Text("Student name") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                SelectorRow("Parent", parent?.name) { focus.clearFocus(); pickParent = true }
                Spacer(Modifier.height(10.dp))
                SelectorRow("Van", van?.plateNumber) { focus.clearFocus(); pickVan = true }
                Spacer(Modifier.height(16.dp))
                LocationCapture("Pickup point", pickup, capturing && pending == "pickup") { requestCapture("pickup") }
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth().clickable { sameDrop = !sameDrop },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(sameDrop, { sameDrop = it })
                    Text("Drop-off is the same as pickup")
                }
                if (!sameDrop) {
                    Spacer(Modifier.height(8.dp))
                    LocationCapture("Drop-off point", dropoff, capturing && pending == "dropoff") { requestCapture("dropoff") }
                }
                (message ?: vm.error?.let { friendlyError(it) })?.let {
                    Spacer(Modifier.height(12.dp)); ErrorBanner(it)
                }
                notice?.let { Spacer(Modifier.height(12.dp)); Text(it, color = MaterialTheme.colorScheme.primary) }
                Spacer(Modifier.height(16.dp))
                AppButton("Add student", {
                    focus.clearFocus(); notice = null
                    vm.add(name, parent, van, pickup, if (sameDrop) null else dropoff) {
                        notice = "${name.trim()} was added."
                        name = ""; parent = null; van = null; pickup = null; dropoff = null
                    }
                })
            }
            SectionTitle("Students (${vm.students.size})")
            if (vm.students.isEmpty()) EmptyState(Icons.Filled.Face, "No students yet",
                "Add a student above. The parent must have registered in the app first.")
        }
        items(vm.students, key = { it.id }) { s ->
            val plate = vm.vans.find { it.id == s.vanId }?.plateNumber
            InfoCard(Modifier.padding(vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Filled.Face)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(s.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("Parent: ${s.parentName}", style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton({ deleting = s }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete student",
                            tint = MaterialTheme.colorScheme.error)
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (plate != null) StatusChip("Van $plate", ChipKind.INFO) else StatusChip("No van", ChipKind.WARNING)
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}