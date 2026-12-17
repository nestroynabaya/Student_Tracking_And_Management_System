package com.nestroy.student_transport_tracking.ui.driver

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.nestroy.student_transport_tracking.data.Van
import com.nestroy.student_transport_tracking.services.LocationService
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class DriverViewModel : ViewModel() {
    var van by mutableStateOf<Van?>(null); private set
    var loading by mutableStateOf(true); private set
    var error by mutableStateOf<String?>(null); private set

    init {
        viewModelScope.launch {
            try {
                val uid = FirebaseAuth.getInstance().currentUser?.uid
                if (uid != null) {
                    val snap = FirebaseFirestore.getInstance().collection("vans")
                        .whereEqualTo("driverId", uid).limit(1).get().await()
                    van = snap.documents.firstOrNull()?.let {
                        Van(
                            it.id,
                            it.getString("plateNumber") ?: "",
                            (it.getLong("capacity") ?: 0L).toInt(),
                            uid,
                            it.getString("driverName") ?: ""
                        )
                    }
                }
            } catch (e: Exception) { error = e.message }
            loading = false
        }
    }
}

@Composable
fun DriverScreen(onLogout: () -> Unit, vm: DriverViewModel = viewModel()) {
    val context = LocalContext.current
    var tracking by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val van = vm.van

    fun startTrip() {
        val v = van ?: return
        val intent = Intent(context, LocationService::class.java)
            .putExtra(LocationService.EXTRA_VAN_ID, v.id)
        ContextCompat.startForegroundService(context, intent)
        tracking = true
        message = null
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result[Manifest.permission.ACCESS_FINE_LOCATION] == true) startTrip()
        else message = "Location permission is needed to share the van's position"
    }

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Driver dashboard", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(16.dp))
        when {
            vm.loading -> CircularProgressIndicator()
            van == null -> Text("No van assigned yet. Ask the administrator.")
            else -> {
                Text("Van: ${van.plateNumber}", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(16.dp))
                if (!tracking) {
                    Button({
                        val granted = ContextCompat.checkSelfPermission(
                            context, Manifest.permission.ACCESS_FINE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) startTrip() else {
                            val perms = mutableListOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                            if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.POST_NOTIFICATIONS)
                            launcher.launch(perms.toTypedArray())
                        }
                    }) { Text("Start trip") }
                } else {
                    Text("Trip in progress: location is being shared")
                    Spacer(Modifier.height(8.dp))
                    Button({
                        context.stopService(Intent(context, LocationService::class.java))
                        tracking = false
                    }) { Text("End trip") }
                }
            }
        }
        (message ?: vm.error)?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(24.dp))
        OutlinedButton(onLogout, enabled = !tracking) { Text("Log out") }
    }
}
