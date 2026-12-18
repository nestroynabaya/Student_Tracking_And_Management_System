package com.nestroy.student_transport_tracking.ui.admin

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nestroy.student_transport_tracking.data.*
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
fun StudentsScreen(onBack: () -> Unit, vm: StudentsViewModel = viewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var parent by remember { mutableStateOf<Parent?>(null) }
    var van by remember { mutableStateOf<Van?>(null) }
    var pickup by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var dropoff by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var sameDrop by remember { mutableStateOf(true) }
    var pickParent by remember { mutableStateOf(false) }
    var pickVan by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf("pickup") }

    fun capture(target: String) {
        scope.launch {
            val loc = currentLocation(context)
            if (loc == null) message = "Could not get the location. Turn on GPS and try again."
            else { if (target == "pickup") pickup = loc else dropoff = loc; message = null }
        }
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) capture(pending) else message = "Location permission is needed"
    }
    fun requestCapture(target: String) {
        pending = target
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (granted) capture(target) else permLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
    }
    fun fmt(p: Pair<Double, Double>?) = if (p == null) "not captured" else "%.5f, %.5f".format(p.first, p.second)

    if (pickParent) AlertDialog(
        onDismissRequest = { pickParent = false },
        title = { Text("Choose parent") },
        text = {
            Column {
                if (vm.parents.isEmpty()) Text("No parents have registered yet.")
                vm.parents.forEach { p ->
                    TextButton({ parent = p; pickParent = false }, Modifier.fillMaxWidth()) { Text("${p.name} (${p.email})") }
                }
            }
        },
        confirmButton = {}, dismissButton = { TextButton({ pickParent = false }) { Text("Cancel") } }
    )
    if (pickVan) AlertDialog(
        onDismissRequest = { pickVan = false },
        title = { Text("Choose van") },
        text = {
            Column {
                if (vm.vans.isEmpty()) Text("Add a van first.")
                vm.vans.forEach { v ->
                    TextButton({ van = v; pickVan = false }, Modifier.fillMaxWidth()) { Text(v.plateNumber) }
                }
            }
        },
        confirmButton = {}, dismissButton = { TextButton({ pickVan = false }) { Text("Cancel") } }
    )

    LazyColumn(Modifier.fillMaxSize().padding(24.dp)) {
        item {
            TextButton(onBack) { Text("Back") }
            Text("Students", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(name, { name = it }, label = { Text("Student name") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedButton({ pickParent = true }, Modifier.fillMaxWidth()) { Text("Parent: ${parent?.name ?: "choose"}") }
            OutlinedButton({ pickVan = true }, Modifier.fillMaxWidth()) { Text("Van: ${van?.plateNumber ?: "choose"}") }
            Spacer(Modifier.height(8.dp))
            Text("Pickup point: ${fmt(pickup)}")
            Button({ requestCapture("pickup") }) { Text("Use my current location as pickup") }
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Checkbox(sameDrop, { sameDrop = it })
                Text("Drop-off is the same as pickup")
            }
            if (!sameDrop) {
                Text("Drop-off point: ${fmt(dropoff)}")
                Button({ requestCapture("dropoff") }) { Text("Use my current location as drop-off") }
            }
            (message ?: vm.error)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Spacer(Modifier.height(8.dp))
            Button({
                vm.add(name, parent, van, pickup, if (sameDrop) null else dropoff) {
                    name = ""; parent = null; van = null; pickup = null; dropoff = null
                }
            }, Modifier.fillMaxWidth()) { Text("Add student") }
            Spacer(Modifier.height(16.dp))
            HorizontalDivider()
        }
        items(vm.students, key = { it.id }) { s ->
            val plate = vm.vans.find { it.id == s.vanId }?.plateNumber ?: "?"
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(s.name, style = MaterialTheme.typography.titleMedium)
                    Text("Parent: ${s.parentName}   Van: $plate")
                }
                TextButton({ vm.delete(s) }) { Text("Delete") }
            }
            HorizontalDivider()
        }
    }
}