package com.example.mod5

import android.content.Context
import android.location.Location
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

data class LocationState(
    val currentLocation: Location? = null,
    val isLoading: Boolean = false
)

data class GeofenceData(
    val id: String,
    val latitude: Double,
    val longitude: Double,
    val radius: Float
)

class LocationViewModel : ViewModel() {

    private var locationManager: LocationManager? = null
    private var geofencingManager: GeofencingManager? = null

    private val _locationState = MutableStateFlow(LocationState())
    val locationState: StateFlow<LocationState> = _locationState

    private val _isTracking = MutableStateFlow(false)
    val isTracking: StateFlow<Boolean> = _isTracking

    private val _geofences = MutableStateFlow<List<GeofenceData>>(emptyList())
    val geofences: StateFlow<List<GeofenceData>> = _geofences

    private var locationJob: Job? = null

    fun initialize(context: Context) {
        locationManager = LocationManager(context)
        geofencingManager = GeofencingManager(context)
        getLastKnownLocation()
    }

    fun toggleTracking(context: Context) {
        if (_isTracking.value) {
            stopTracking()
        } else {
            startTracking()
        }
    }

    private fun startTracking() {
        _isTracking.value = true
        locationJob = viewModelScope.launch {
            locationManager?.getLocationUpdates()?.collect { location ->
                _locationState.update { it.copy(currentLocation = location) }
            }
        }
    }

    private fun stopTracking() {
        _isTracking.value = false
        locationJob?.cancel()
        locationJob = null
    }

    private fun getLastKnownLocation() {
        viewModelScope.launch {
            locationManager?.getLastKnownLocation()?.collect { location ->
                _locationState.update { it.copy(currentLocation = location) }
            }
        }
    }

    fun startBackgroundTracking(context: Context) {
        val workRequest = PeriodicWorkRequestBuilder<LocationWorker>(
            15, TimeUnit.MINUTES
        )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
                    .setRequiresBatteryNotLow(true)
                    .build()
            )
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "location_tracking",
            ExistingPeriodicWorkPolicy.REPLACE,
            workRequest
        )
    }

    fun addGeofence(context: Context) {
        val currentLocation = _locationState.value.currentLocation ?: return

        val geofenceId = "geofence_${System.currentTimeMillis()}"
        val geofenceData = GeofenceData(
            id = geofenceId,
            latitude = currentLocation.latitude,
            longitude = currentLocation.longitude,
            radius = 100f // 100 meters
        )

        geofencingManager?.addGeofence(
            id = geofenceId,
            latitude = currentLocation.latitude,
            longitude = currentLocation.longitude,
            radius = 100f,
            onSuccess = {
                _geofences.update { it + geofenceData }
            },
            onFailure = { exception ->
                // Handle error, e.g., show toast
            }
        )
    }

    override fun onCleared() {
        super.onCleared()
        stopTracking()
    }
}
