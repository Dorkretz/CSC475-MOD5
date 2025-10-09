package com.example.mod5

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp // Added import for dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.work.*
import com.example.mod5.ui.theme.Mod5Theme
import com.google.android.gms.maps.CameraUpdateFactory // Added import for CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*

class MainActivity : ComponentActivity() {

    private val requestPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        // Handle permission results
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Request permissions
        requestLocationPermissions()

        setContent {
            Mod5Theme {
                LocationTrackingApp()
            }
        }
    }

    private fun requestLocationPermissions() {
        val permissionsList = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            permissionsList.add(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        }

        val permissionsArray = permissionsList.toTypedArray()

        if (permissionsArray.any { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }) {
            requestPermissionsLauncher.launch(permissionsArray)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class) // Added OptIn for TopAppBar
@Composable
fun LocationTrackingApp(viewModel: LocationViewModel = viewModel()) {
    val context = LocalContext.current
    val locationState by viewModel.locationState.collectAsState()
    val isTracking by viewModel.isTracking.collectAsState()
    val geofences by viewModel.geofences.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.initialize(context)
    }

    val defaultLocation = LatLng(37.7749, -122.4194) // San Francisco
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(defaultLocation, 10f)
    }

    LaunchedEffect(locationState.currentLocation) {
        locationState.currentLocation?.let { location ->
            val latLng = LatLng(location.latitude, location.longitude)
            cameraPositionState.animate(
                CameraUpdateFactory.newLatLngZoom(latLng, 15f) // Corrected usage
            )
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("Location Tracker") }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Map
            GoogleMap(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                cameraPositionState = cameraPositionState,
                properties = MapProperties(
                    isMyLocationEnabled = true
                )
            ) {
                // Add markers for geofences
                geofences.forEach { geofence ->
                    Circle(
                        center = LatLng(geofence.latitude, geofence.longitude),
                        radius = geofence.radius.toDouble(),
                        strokeColor = androidx.compose.ui.graphics.Color.Red,
                        fillColor = androidx.compose.ui.graphics.Color.Red.copy(alpha = 0.1f)
                    )
                }
            }

            // Controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { viewModel.toggleTracking(context) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isTracking) "Stop Tracking" else "Start Tracking")
                    }

                    Button(
                        onClick = { viewModel.startBackgroundTracking(context) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Background Tracking")
                    }
                }

                Button(
                    onClick = { viewModel.addGeofence(context) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Add Geofence at Current Location")
                }

                Text(
                    text = "Current Location: ${locationState.currentLocation?.let { "${it.latitude}, ${it.longitude}" } ?: "Unknown"}",
                    style = MaterialTheme.typography.bodyMedium
                )

                Text(
                    text = "Geofences: ${geofences.size}",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}