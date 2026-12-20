package com.example.unility

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.graphics.Color
import android.location.Location
import android.os.Bundle
import android.os.Looper
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.unility.databinding.ActivityMapBinding
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import org.maplibre.android.MapLibre
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min

class MapActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMapBinding
    private lateinit var fusedLocationClient: FusedLocationProviderClient

    private var mapView: MapView? = null
    private var mapLibreMap: MapLibreMap? = null
    private var activeStyleUrl: String? = null

    // Koordinat fallback di area kampus SV/UGM jika lokasi perangkat belum tersedia
    private val defaultCampusLatLng = LatLng(-7.7746625, 110.374640625)
    private var currentUserLatLng: LatLng = LatLng(-7.7746625, 110.374640625)
    private lateinit var targetItem: SarprasItem
    private var isRequestingLocationUpdates: Boolean = false

    private val routeSourceId = "kampuspot-route-source"
    private val routeLayerId = "kampuspot-route-layer"

    private val locationRequest: LocationRequest by lazy {
        LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3000L)
            .setMinUpdateIntervalMillis(1500L)
            .build()
    }

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val latestLocation: Location = result.lastLocation ?: return
            if (isValidCoordinate(latestLocation.latitude, latestLocation.longitude)) {
                currentUserLatLng = LatLng(latestLocation.latitude, latestLocation.longitude)
                renderMarkersAndRoute(animateCamera = true)
            }
        }
    }

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        fetchUserLocationAndRenderRoute(animateCamera = true)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Wajib dipanggil sebelum setContentView() agar MapLibre siap menginisialisasi MapView
        MapLibre.getInstance(this)

        enableEdgeToEdge()

        binding = ActivityMapBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.mainMap) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        targetItem = extractTargetFromIntent()

        val activeBasemap = AppPreferences.getBasemap(this)
        activeStyleUrl = activeBasemap.styleUrl

        setupControls(activeBasemap.label)
        setupMapView(savedInstanceState, activeBasemap.styleUrl)
    }

    private fun isValidCoordinate(lat: Double, lng: Double): Boolean {
        if (lat.isNaN() || lng.isNaN()) return false
        if (abs(lat) < 0.0001 && abs(lng) < 0.0001) return false
        if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return false
        return lat in -9.0..-6.5 && lng in 109.0..112.0
    }

    private fun defaultFallbackItem(): SarprasItem {
        return DummySarprasData.getSarprasList(this).firstOrNull() ?: SarprasItem(
            id = "UTL-BIKE-SV-01",
            name = "Stasiun Sepeda Kampus Vokasi",
            category = SarprasCategories.UTILITAS,
            locationName = "Sekip Unit I / Jl. Vokasi, Sekolah Vokasi UGM",
            description = "Titik layanan peminjaman dan pengembalian sepeda kampus untuk mobilitas internal UGM.",
            latitude = -7.7746625,
            longitude = 110.374640625
        )
    }

    // Membaca extra item sarana yang dipilih pengguna di MainActivity
    private fun extractTargetFromIntent(): SarprasItem {
        val defaultItem = defaultFallbackItem()
        val id = intent.getStringExtra("EXTRA_ID") ?: return defaultItem
        val name = intent.getStringExtra("EXTRA_NAME") ?: defaultItem.name
        val category = intent.getStringExtra("EXTRA_CATEGORY") ?: defaultItem.category
        val locationName = intent.getStringExtra("EXTRA_LOCATION") ?: defaultItem.locationName
        val description = intent.getStringExtra("EXTRA_DESCRIPTION") ?: defaultItem.description
        val lat = intent.getDoubleExtra("EXTRA_LAT", defaultItem.latitude)
        val lng = intent.getDoubleExtra("EXTRA_LNG", defaultItem.longitude)

        if (!isValidCoordinate(lat, lng)) {
            return defaultItem
        }

        return SarprasItem(
            id = id,
            name = name,
            category = category,
            locationName = locationName,
            description = description,
            latitude = lat,
            longitude = lng
        )
    }

    private fun setupControls(basemapLabel: String) {
        binding.btnBackFromMap.setOnClickListener {
            finish()
        }
        binding.tvMapBasemapInfo.text = "Basemap: $basemapLabel"
        binding.tvTargetName.text = targetItem.name
        binding.tvTargetLocation.text = "${targetItem.category} • ${targetItem.locationName}"
        updateRouteSummaryText()

        binding.btnDrawRoute.setOnClickListener {
            requestLocationPermissionOrRender(animateCamera = true)
        }
    }

    private fun updateRouteSummaryText() {
        val destination = LatLng(targetItem.latitude, targetItem.longitude)
        val distanceResult = FloatArray(1)
        Location.distanceBetween(
            currentUserLatLng.latitude,
            currentUserLatLng.longitude,
            destination.latitude,
            destination.longitude,
            distanceResult
        )
        val meters = distanceResult[0]
        val distanceLabel = if (meters >= 1000f) {
            String.format(Locale.getDefault(), "%.2f km", meters / 1000f)
        } else {
            String.format(Locale.getDefault(), "%.0f m", meters)
        }
        binding.tvRouteSummary.text = "Jarak garis lurus ke tujuan: $distanceLabel"
    }

    private fun setupMapView(savedInstanceState: Bundle?, styleUrl: String) {
        val createdMapView = MapView(this).apply {
            onCreate(savedInstanceState)
            getMapAsync { map ->
                mapLibreMap = map
                val destinationLatLng = LatLng(targetItem.latitude, targetItem.longitude)
                map.cameraPosition = CameraPosition.Builder()
                    .target(destinationLatLng)
                    .zoom(16.0)
                    .build()

                map.setStyle(Style.Builder().fromUri(styleUrl)) { _ ->
                    requestLocationPermissionOrRender(animateCamera = true)
                }
            }
        }

        mapView = createdMapView
        binding.mapViewContainer.removeAllViews()
        binding.mapViewContainer.addView(createdMapView)
    }

    private fun hasLocationPermission(): Boolean {
        val fineGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fineGranted || coarseGranted
    }

    private fun requestLocationPermissionOrRender(animateCamera: Boolean) {
        if (hasLocationPermission()) {
            fetchUserLocationAndRenderRoute(animateCamera = animateCamera)
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    @SuppressLint("MissingPermission")
    private fun fetchUserLocationAndRenderRoute(animateCamera: Boolean) {
        if (!hasLocationPermission()) {
            renderMarkersAndRoute(animateCamera = animateCamera)
            return
        }

        fusedLocationClient.lastLocation.addOnSuccessListener { location: Location? ->
            if (location != null && isValidCoordinate(location.latitude, location.longitude)) {
                currentUserLatLng = LatLng(location.latitude, location.longitude)
            } else if (!isValidCoordinate(currentUserLatLng.latitude, currentUserLatLng.longitude)) {
                currentUserLatLng = defaultCampusLatLng
            }
            renderMarkersAndRoute(animateCamera = animateCamera)
        }

        if (!isRequestingLocationUpdates) {
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                Looper.getMainLooper()
            )
            isRequestingLocationUpdates = true
        }
    }

    private fun stopLocationUpdates() {
        if (isRequestingLocationUpdates) {
            fusedLocationClient.removeLocationUpdates(locationCallback)
            isRequestingLocationUpdates = false
        }
    }

    private fun renderMarkersAndRoute(animateCamera: Boolean) {
        val map = mapLibreMap ?: return
        val style = map.style ?: return
        if (!isValidCoordinate(targetItem.latitude, targetItem.longitude)) return
        if (!isValidCoordinate(currentUserLatLng.latitude, currentUserLatLng.longitude)) {
            currentUserLatLng = defaultCampusLatLng
        }

        val destinationLatLng = LatLng(targetItem.latitude, targetItem.longitude)
        updateRouteSummaryText()

        map.clear()
        map.addMarker(
            MarkerOptions()
                .position(currentUserLatLng)
                .title("Posisi Perangkat")
        )
        map.addMarker(
            MarkerOptions()
                .position(destinationLatLng)
                .title(targetItem.name)
                .snippet(targetItem.locationName)
        )

        style.removeLayer(routeLayerId)
        style.removeSource(routeSourceId)

        // Urutan GeoJSON wajib: longitude dulu, baru latitude
        val lineString = LineString.fromLngLats(
            listOf(
                Point.fromLngLat(currentUserLatLng.longitude, currentUserLatLng.latitude),
                Point.fromLngLat(destinationLatLng.longitude, destinationLatLng.latitude)
            )
        )
        val routeSource = GeoJsonSource(
            routeSourceId,
            FeatureCollection.fromFeature(Feature.fromGeometry(lineString))
        )
        style.addSource(routeSource)

        val routeLayer = LineLayer(routeLayerId, routeSourceId).withProperties(
            PropertyFactory.lineColor(Color.parseColor("#1E88E5")),
            PropertyFactory.lineWidth(5f)
        )
        style.addLayer(routeLayer)

        if (animateCamera) {
            updateDynamicCameraForTwoPoints(currentUserLatLng, destinationLatLng)
        }
    }

    private fun updateDynamicCameraForTwoPoints(origin: LatLng, destination: LatLng) {
        val map = mapLibreMap ?: return
        if (!isValidCoordinate(origin.latitude, origin.longitude) ||
            !isValidCoordinate(destination.latitude, destination.longitude)
        ) {
            return
        }

        val distanceResult = FloatArray(1)
        Location.distanceBetween(
            origin.latitude,
            origin.longitude,
            destination.latitude,
            destination.longitude,
            distanceResult
        )
        val distanceMeters = distanceResult[0]

        if (distanceMeters < 8f) {
            val midLat = (origin.latitude + destination.latitude) / 2.0
            val midLng = (origin.longitude + destination.longitude) / 2.0
            val closePos = CameraPosition.Builder()
                .target(LatLng(midLat, midLng))
                .zoom(17.2)
                .build()
            map.animateCamera(CameraUpdateFactory.newCameraPosition(closePos), 600)
            return
        }

        val padding = when {
            distanceMeters > 1000f -> 80
            distanceMeters > 250f -> 100
            else -> 120
        }
        val durationMs = min(900, 350 + (distanceMeters / 2f).toInt())

        try {
            val bounds = LatLngBounds.Builder()
                .include(origin)
                .include(destination)
                .build()
            map.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, padding), durationMs)
        } catch (_: Exception) {
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(destination, 16.0))
        }
    }

    override fun onStart() {
        super.onStart()
        mapView?.onStart()
    }

    override fun onResume() {
        super.onResume()
        mapView?.onResume()

        if (hasLocationPermission()) {
            fetchUserLocationAndRenderRoute(animateCamera = false)
        }

        val latestBasemap = AppPreferences.getBasemap(this)
        binding.tvMapBasemapInfo.text = "Basemap: ${latestBasemap.label}"
        if (activeStyleUrl != null && activeStyleUrl != latestBasemap.styleUrl) {
            activeStyleUrl = latestBasemap.styleUrl
            mapLibreMap?.setStyle(Style.Builder().fromUri(latestBasemap.styleUrl)) { _ ->
                renderMarkersAndRoute(animateCamera = false)
            }
        }
    }

    override fun onPause() {
        stopLocationUpdates()
        super.onPause()
        mapView?.onPause()
    }

    override fun onStop() {
        super.onStop()
        mapView?.onStop()
    }

    override fun onLowMemory() {
        super.onLowMemory()
        mapView?.onLowMemory()
    }

    override fun onDestroy() {
        stopLocationUpdates()
        super.onDestroy()
        mapView?.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        mapView?.onSaveInstanceState(outState)
    }
}