package com.example.locationservice

import android.content.Context
import android.location.Geocoder
import android.location.Location
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.viewModelScope
import com.google.android.gms.location.FusedLocationProviderClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.Locale
import android.app.Application
import androidx.lifecycle.AndroidViewModel

// 1️⃣ Data class untuk menyimpan hasil lokasi
data class LocationData(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val address: String = "Menunggu lokasi..."
)

// 2️⃣ Sealed class untuk state UI
sealed class LocationState {
    object Idle : LocationState()
    object Loading : LocationState()
    data class Success(val location: LocationData) : LocationState()
    data class Error(val message: String) : LocationState()
}

// 3️⃣ ViewModel utama untuk logika lokasi
class LocationViewModel(application: Application) : AndroidViewModel(application) {

    private val _locationState = mutableStateOf<LocationState>(LocationState.Idle)
    val locationState: State<LocationState> = _locationState

    private val _addressResult = mutableStateOf("Mencari alamat...")
    val addressResult: State<String> = _addressResult

    fun updateLocationStateToError(errorMessage: String) {
        _locationState.value = LocationState.Error(errorMessage)
    }

    // Mulai pengambilan lokasi
    fun startLocationFetch(fusedLocationClient: FusedLocationProviderClient) {
        if (_locationState.value == LocationState.Loading) return
        _locationState.value = LocationState.Loading
        fetchLastLocation(fusedLocationClient)
    }

    @Suppress("MissingPermission")
    private fun fetchLastLocation(fusedLocationClient: FusedLocationProviderClient) {
        fusedLocationClient.lastLocation.addOnSuccessListener { location: Location? ->
            if (location != null) {
                val locationData = LocationData(
                    latitude = location.latitude,
                    longitude = location.longitude
                )
                _locationState.value = LocationState.Success(locationData)

                // Jalankan reverse geocoding di coroutine
                viewModelScope.launch {
                    val context = getApplication<Application>().applicationContext
                    val address = getAddressFromCoordinates(context, location)
                    _addressResult.value = address
                }
            } else {
                _locationState.value =
                    LocationState.Error("Lokasi tidak ditemukan. Pastikan GPS aktif.")
            }
        }.addOnFailureListener { e ->
            _locationState.value = LocationState.Error("Gagal mengambil lokasi: ${e.message}")
        }
    }

    private suspend fun getAddressFromCoordinates(context: Context, location: Location): String =
        withContext(Dispatchers.IO) {
            val geocoder = Geocoder(context, Locale.getDefault())
            return@withContext try {
                val addresses = geocoder.getFromLocation(location.latitude, location.longitude, 1)
                if (!addresses.isNullOrEmpty()) {
                    addresses[0].getAddressLine(0) ?: "Alamat tidak dapat diurai"
                } else {
                    "Alamat tidak ditemukan (Internet mungkin bermasalah)"
                }
            } catch (e: IOException) {
                "Layanan Geocoder tidak tersedia atau koneksi Internet putus."
            } catch (e: Exception) {
                "Kesalahan Geocoding: ${e.message}"
            }
        }
}
