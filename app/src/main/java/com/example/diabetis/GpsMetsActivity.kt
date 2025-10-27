package com.example.diabetis

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.location.Location
import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.diabetis.databinding.ActivityGpsMetsBinding
import com.google.android.gms.location.*
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Polyline
import com.google.android.gms.maps.model.PolylineOptions
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max

class GpsMetsActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var binding: ActivityGpsMetsBinding
    private var googleMap: GoogleMap? = null

    // Ubicación
    private lateinit var fused: FusedLocationProviderClient
    private lateinit var locationRequest: LocationRequest
    private var locationCallback: LocationCallback? = null
    private var lastLocation: Location? = null
    private var trackPolyline: Polyline? = null

    // Estado
    private var tracking = false
    private var startTime = 0L
    private var kcalTotal = 0.0
    private var weightKg = 70.0
    private var uiTickerJob: Job? = null

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val fine = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarse = grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fine || coarse) {
            enableMyLocation()
        } else {
            Toast.makeText(this, "Permiso de ubicación denegado", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityGpsMetsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Mapa
        (supportFragmentManager.findFragmentById(R.id.mapFragment) as SupportMapFragment)
            .getMapAsync(this)

        // Fused Location
        fused = LocationServices.getFusedLocationProviderClient(this)
        locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000)
            .setMinUpdateIntervalMillis(1000)
            .setMinUpdateDistanceMeters(2f)
            .build()

        binding.btnIniciar.setOnClickListener { startTracking() }
        binding.btnDetener.setOnClickListener { stopTracking() }
    }

    override fun onMapReady(map: GoogleMap) {
        googleMap = map
        googleMap?.uiSettings?.isMyLocationButtonEnabled = true
        checkLocationPermission()
    }

    private fun checkLocationPermission() {
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED) {
            enableMyLocation()
        } else {
            permissionLauncher.launch(arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ))
        }
    }

    @SuppressLint("MissingPermission")
    private fun enableMyLocation() {
        googleMap?.isMyLocationEnabled = true
    }

    private fun startTracking() {
        if (tracking) return
        weightKg = binding.etPeso.text?.toString()?.toDoubleOrNull() ?: 70.0
        tracking = true
        startTime = SystemClock.elapsedRealtime()
        kcalTotal = 0.0
        lastLocation = null
        trackPolyline?.remove()
        trackPolyline = googleMap?.addPolyline(PolylineOptions().width(8f))

        startLocationUpdates()
        startUiTicker()

        Toast.makeText(this, "Seguimiento iniciado", Toast.LENGTH_SHORT).show()
    }

    private fun stopTracking() {
        if (!tracking) return
        tracking = false
        stopLocationUpdates()
        uiTickerJob?.cancel()
        Toast.makeText(this, "Seguimiento detenido", Toast.LENGTH_SHORT).show()
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        if (locationCallback != null) return
        locationCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                for (loc in result.locations) {
                    onNewLocation(loc)
                }
            }
        }
        fused.requestLocationUpdates(locationRequest, locationCallback as LocationCallback, mainLooper)
    }

    private fun stopLocationUpdates() {
        locationCallback?.let { fused.removeLocationUpdates(it) }
        locationCallback = null
    }

    private fun onNewLocation(loc: Location) {
        // Centrar cámara suavemente al inicio
        if (lastLocation == null) {
            googleMap?.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(loc.latitude, loc.longitude), 16f))
        }

        // Dibujar ruta
        trackPolyline?.let { poly ->
            val points = poly.points
            points.add(LatLng(loc.latitude, loc.longitude))
            poly.points = points
        }

        // Calcular velocidad (km/h)
        // Android Location.getSpeed() viene en m/s; si no viene, calculamos por distancia/tiempo.
        val kmh = if (loc.hasSpeed()) {
            max(0.0f, loc.speed) * 3.6 // m/s -> km/h
        } else {
            lastLocation?.let { prev ->
                val dt = (loc.time - prev.time) / 1000.0 // segundos
                val dMeters = prev.distanceTo(loc) // metros
                if (dt > 0) (dMeters / dt) * 3.6 else 0.0
            } ?: 0.0
        }

        // Mapear a MET
        val met = speedToMet(kmh.toDouble())

        // Sumar kcal del intervalo desde la última actualización (aprox. 2s)
        // Fórmula: Kcal = MET × 3.5 × peso(kg) / 200 × minutos
        val minutes = 2.0 / 60.0
        kcalTotal += met * 3.5 * weightKg / 200.0 * minutes

        // Actualizar UI inmediata de velocidad/MET/kcal parcial
        binding.tvVelocidad.text = "Velocidad: %.1f km/h".format(kmh)
        binding.tvMet.text = "MET: %.1f".format(met)
        binding.tvKcal.text = "Calorías: %.0f kcal".format(kcalTotal)

        lastLocation = loc
    }

    private fun startUiTicker() {
        uiTickerJob?.cancel()
        uiTickerJob = lifecycleScope.launch {
            while (tracking) {
                val elapsedMin = (SystemClock.elapsedRealtime() - startTime) / 60000.0
                val mm = elapsedMin.toInt()
                val ss = ((elapsedMin % 1) * 60).toInt()
                binding.tvTiempo.text = "Tiempo: %02d:%02d".format(mm, ss)
                delay(1000)
            }
        }
    }

    private fun speedToMet(kmh: Double): Double = when {
        kmh < 3.0 -> 2.0          // paseo muy lento
        kmh < 5.0 -> 3.5
        kmh < 7.0 -> 5.0
        kmh < 9.0 -> 7.0
        else -> 9.0
    }

    override fun onResume() {
        super.onResume()
        if (tracking) startLocationUpdates()
    }

    override fun onPause() {
        super.onPause()
        if (tracking) stopLocationUpdates()
    }
}
