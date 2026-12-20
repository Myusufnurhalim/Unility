package com.example.unility

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.location.Location
import android.os.Bundle
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.unility.databinding.ActivityMainBinding
import com.example.unility.databinding.ItemSarprasBinding
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.material.chip.Chip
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

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var fusedLocationClient: FusedLocationProviderClient

    // Menyimpan kategori aktif dan item sarana yang sedang dipilih di panel Utility Detail
    private var selectedCategory: String = SarprasCategories.ALL
    private var selectedSarpras: SarprasItem? = null
    private lateinit var sarprasAdapter: SarprasAdapter

    // Komponen peta MapLibre di dalam mapContainer
    private var mainMapView: MapView? = null
    private var mainMapLibreMap: MapLibreMap? = null
    private var activeStyleUrl: String? = null

    // Koordinat fallback di area kampus SV/UGM sebelum lokasi realtime perangkat diterima
    private val defaultCampusLatLng = LatLng(-7.7746625, 110.374640625)
    private var currentDeviceLatLng: LatLng = LatLng(-7.7746625, 110.374640625)
    private var hasRealtimeLocation: Boolean = false
    private var isRequestingLocationUpdates: Boolean = false
    private var shouldFollowDynamically: Boolean = true

    private val mainRouteSourceId = "kampuspot-main-route-source"
    private val mainRouteLayerId = "kampuspot-main-route-layer"

    private val locationRequest: LocationRequest by lazy {
        LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2500L)
            .setMinUpdateIntervalMillis(1500L)
            .build()
    }

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val latestLocation: Location = result.lastLocation ?: return
            onDeviceLocationProcessed(latestLocation, animateCamera = shouldFollowDynamically)
        }
    }

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions.values.any { it }
        if (granted) {
            startRealtimeLocationAndRoute(animateCamera = true)
        } else {
            hasRealtimeLocation = false
            Toast.makeText(
                this,
                "Izin lokasi ditolak, memakai titik awal kampus UGM",
                Toast.LENGTH_SHORT
            ).show()
            drawCurrentLocationAndRoute(animateCamera = true)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Wajib dipanggil sebelum setContentView() agar MapLibre siap menginisialisasi MapView
        MapLibre.getInstance(this)
        enableEdgeToEdge()

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        setupNavigationButtons()
        setupCategoryChips()
        setupSarprasList()

        // Muat daftar fasilitas dari JSON assets dan tampilkan item pertama di Utility Detail
        val initialList = DummySarprasData.filterSarpras(this, selectedCategory)
        val firstItem = initialList.firstOrNull()
        sarprasAdapter.updateData(initialList)
        updateUtilityDetail(firstItem)

        // Pasang peta MapLibre langsung ke dalam mapContainer
        setupMapInMain(savedInstanceState, firstItem)
    }

    // Menolak (0.0, 0.0), NaN, atau koordinat di luar rentang wajar Yogyakarta/sekitarnya
    private fun isValidCoordinate(lat: Double, lng: Double): Boolean {
        if (lat.isNaN() || lng.isNaN()) return false
        if (abs(lat) < 0.0001 && abs(lng) < 0.0001) return false
        if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return false
        return lat in -9.0..-6.5 && lng in 109.0..112.0
    }

    // Menghubungkan tombol di kanan atas ke MapActivity, UserActivity, dan SettingsActivity
    private fun setupNavigationButtons() {
        binding.btnOpenMapActivity.setOnClickListener {
            openMapActivity(selectedSarpras)
        }
        binding.btnOpenUserActivity.setOnClickListener {
            openUserActivity()
        }
        binding.btnOpenSettingsActivity.setOnClickListener {
            openSettingsActivity()
        }
    }

    // Membuat chip kategori secara dinamis dari SarprasCategories
    private fun setupCategoryChips() {
        binding.chipGroupCategories.removeAllViews()

        SarprasCategories.getFilterCategories().forEachIndexed { index, category ->
            val chip = Chip(this).apply {
                text = category
                isCheckable = true
                isChecked = index == 0
                setOnClickListener {
                    selectedCategory = category
                    val filtered = DummySarprasData.filterSarpras(this@MainActivity, selectedCategory)
                    sarprasAdapter.updateData(filtered)
                    updateUtilityDetail(filtered.firstOrNull())
                    shouldFollowDynamically = true
                    drawCurrentLocationAndRoute(animateCamera = true)
                }
            }
            binding.chipGroupCategories.addView(chip)
        }
    }

    // Mengatur RecyclerView untuk menampilkan daftar sarana dari JSON
    private fun setupSarprasList() {
        sarprasAdapter = SarprasAdapter(emptyList()) { item ->
            updateUtilityDetail(item)
            shouldFollowDynamically = true
            drawCurrentLocationAndRoute(animateCamera = true)
        }
        binding.rvSarprasList.layoutManager = LinearLayoutManager(this)
        binding.rvSarprasList.adapter = sarprasAdapter
    }

    // Memperbarui informasi di panel Utility Detail sesuai item terpilih
    private fun updateUtilityDetail(item: SarprasItem?) {
        selectedSarpras = item
        if (item == null) {
            binding.tvDetailName.text = "Tidak ada data fasilitas"
            binding.tvDetailMeta.text = selectedCategory
            binding.tvDetailDescription.text =
                "Pastikan UniLity_UGM_Facility_Coordinates.json ada di folder assets."
            return
        }

        binding.tvDetailName.text = item.name
        binding.tvDetailMeta.text = String.format(
            Locale.US,
            "%s • %s (%.5f, %.5f)",
            item.category,
            item.locationName,
            item.latitude,
            item.longitude
        )
        binding.tvDetailDescription.text = item.description
    }

    // Membuat MapView di dalam binding.mapContainer dengan style aktif dari AppPreferences
    private fun setupMapInMain(savedInstanceState: Bundle?, initialItem: SarprasItem?) {
        val styleUrl = AppPreferences.getBasemap(this).styleUrl
        activeStyleUrl = styleUrl

        val fallbackItem = initialItem ?: DummySarprasData.getSarprasList(this).firstOrNull()
        val startLatLng = if (fallbackItem != null && isValidCoordinate(fallbackItem.latitude, fallbackItem.longitude)) {
            LatLng(fallbackItem.latitude, fallbackItem.longitude)
        } else {
            defaultCampusLatLng
        }

        binding.tvMapStatus.text = "Memuat peta..."
        binding.tvMapStatus.visibility = View.VISIBLE

        val createdMapView = MapView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            onCreate(savedInstanceState)

            addOnDidFailLoadingMapListener { errorMessage ->
                runOnUiThread {
                    binding.tvMapStatus.visibility = View.VISIBLE
                    binding.tvMapStatus.text = "Gagal memuat peta:\n$errorMessage"
                }
            }

            getMapAsync { map ->
                mainMapLibreMap = map
                map.setMinZoomPreference(4.0)
                map.setMaxZoomPreference(18.0)
                map.cameraPosition = CameraPosition.Builder()
                    .target(startLatLng)
                    .zoom(16.0)
                    .build()

                map.setStyle(Style.Builder().fromUri(styleUrl)) { _ ->
                    runOnUiThread {
                        binding.tvMapStatus.visibility = View.GONE
                    }
                    requestLocationPermissionAndStartUpdates(animateCamera = true)
                }
            }
        }

        mainMapView = createdMapView
        binding.mapContainer.removeAllViews()
        binding.mapContainer.addView(createdMapView)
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

    // Meminta izin lokasi user bila belum ada, lalu mulai pemrosesan lokasi realtime
    private fun requestLocationPermissionAndStartUpdates(animateCamera: Boolean) {
        if (hasLocationPermission()) {
            startRealtimeLocationAndRoute(animateCamera = animateCamera)
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    // Memulai update lokasi realtime dan menggambar ulang rute dari posisi berangkat user
    @SuppressLint("MissingPermission")
    private fun startRealtimeLocationAndRoute(animateCamera: Boolean) {
        if (!hasLocationPermission()) {
            drawCurrentLocationAndRoute(animateCamera = animateCamera)
            return
        }

        fusedLocationClient.lastLocation.addOnSuccessListener { lastLoc ->
            if (lastLoc != null && isValidCoordinate(lastLoc.latitude, lastLoc.longitude)) {
                onDeviceLocationProcessed(lastLoc, animateCamera = animateCamera)
            } else {
                drawCurrentLocationAndRoute(animateCamera = animateCamera)
            }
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

    private fun stopRealtimeLocationUpdates() {
        if (isRequestingLocationUpdates) {
            fusedLocationClient.removeLocationUpdates(locationCallback)
            isRequestingLocationUpdates = false
        }
    }

    // Memproses koordinat lokasi user yang diterima menjadi titik berangkat
    private fun onDeviceLocationProcessed(location: Location, animateCamera: Boolean) {
        if (!isValidCoordinate(location.latitude, location.longitude)) return

        val updatedLatLng = LatLng(location.latitude, location.longitude)
        val movedMeters = FloatArray(1)
        Location.distanceBetween(
            currentDeviceLatLng.latitude,
            currentDeviceLatLng.longitude,
            updatedLatLng.latitude,
            updatedLatLng.longitude,
            movedMeters
        )

        currentDeviceLatLng = updatedLatLng
        hasRealtimeLocation = true

        // Gambar ulang rute & sesuaikan kamera secara berkala saat posisi berubah
        if (movedMeters[0] >= 1.5f || animateCamera) {
            drawCurrentLocationAndRoute(animateCamera = animateCamera && shouldFollowDynamically)
        }
    }

    // Menggambar marker titik berangkat user, marker tujuan, garis rute, dan framing kamera dinamis
    private fun drawCurrentLocationAndRoute(animateCamera: Boolean) {
        val map = mainMapLibreMap ?: return
        val style = map.style ?: return
        val assetList = DummySarprasData.getSarprasList(this)
        val targetItem = selectedSarpras ?: assetList.firstOrNull() ?: return

        if (!isValidCoordinate(currentDeviceLatLng.latitude, currentDeviceLatLng.longitude)) {
            currentDeviceLatLng = defaultCampusLatLng
        }
        if (!isValidCoordinate(targetItem.latitude, targetItem.longitude)) return

        val destinationLatLng = LatLng(targetItem.latitude, targetItem.longitude)

        map.clear()
        map.addMarker(
            MarkerOptions()
                .position(currentDeviceLatLng)
                .title(if (hasRealtimeLocation) "Titik Berangkat (Realtime)" else "Titik Awal (Kampus)")
                .snippet(
                    String.format(
                        Locale.US,
                        "%.6f, %.6f",
                        currentDeviceLatLng.latitude,
                        currentDeviceLatLng.longitude
                    )
                )
        )
        map.addMarker(
            MarkerOptions()
                .position(destinationLatLng)
                .title(targetItem.name)
                .snippet(targetItem.locationName)
        )

        style.removeLayer(mainRouteLayerId)
        style.removeSource(mainRouteSourceId)

        // Urutan GeoJSON: longitude dulu, baru latitude
        val lineString = LineString.fromLngLats(
            listOf(
                Point.fromLngLat(currentDeviceLatLng.longitude, currentDeviceLatLng.latitude),
                Point.fromLngLat(destinationLatLng.longitude, destinationLatLng.latitude)
            )
        )
        val routeSource = GeoJsonSource(
            mainRouteSourceId,
            FeatureCollection.fromFeature(Feature.fromGeometry(lineString))
        )
        style.addSource(routeSource)

        val routeLayer = LineLayer(mainRouteLayerId, mainRouteSourceId).withProperties(
            PropertyFactory.lineColor(Color.parseColor("#E53935")),
            PropertyFactory.lineWidth(4.5f)
        )
        style.addLayer(routeLayer)

        if (shouldFollowDynamically) {
            updateDynamicCameraForTwoPoints(
                origin = currentDeviceLatLng,
                destination = destinationLatLng,
                animate = animateCamera
            )
        }
    }

    // Menyesuaikan zoom & posisi kamera agar titik berangkat dan tujuan selalu tampak seiring jarak berubah
    private fun updateDynamicCameraForTwoPoints(
        origin: LatLng,
        destination: LatLng,
        animate: Boolean
    ) {
        val map = mainMapLibreMap ?: return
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

        // Jika sudah sangat dekat (< 8 meter), pusatkan di tengah kedua titik dengan zoom nyaman
        if (distanceMeters < 8f) {
            val midLat = (origin.latitude + destination.latitude) / 2.0
            val midLng = (origin.longitude + destination.longitude) / 2.0
            val closePosition = CameraPosition.Builder()
                .target(LatLng(midLat, midLng))
                .zoom(17.2)
                .build()
            if (animate) {
                map.animateCamera(CameraUpdateFactory.newCameraPosition(closePosition), 600)
            } else {
                map.moveCamera(CameraUpdateFactory.newCameraPosition(closePosition))
            }
            return
        }

        // Padding adaptif: makin jauh jaraknya, ruang tepi makin proporsional agar kedua marker tidak terpotong
        val adaptivePadding = when {
            distanceMeters > 1000f -> 48
            distanceMeters > 250f -> 56
            else -> 64
        }
        val durationMs = min(900, 350 + (distanceMeters / 2f).toInt())

        try {
            val bounds = LatLngBounds.Builder()
                .include(origin)
                .include(destination)
                .build()
            val cameraUpdate = CameraUpdateFactory.newLatLngBounds(bounds, adaptivePadding)
            if (animate) {
                map.animateCamera(cameraUpdate, durationMs)
            } else {
                map.moveCamera(cameraUpdate)
            }
        } catch (_: Exception) {
            val fallbackPos = CameraPosition.Builder()
                .target(destination)
                .zoom(16.0)
                .build()
            map.moveCamera(CameraUpdateFactory.newCameraPosition(fallbackPos))
        }
    }

    fun openMapActivity(targetItem: SarprasItem? = null) {
        val intent = Intent(this, MapActivity::class.java).apply {
            if (targetItem != null) {
                putExtra("EXTRA_ID", targetItem.id)
                putExtra("EXTRA_NAME", targetItem.name)
                putExtra("EXTRA_CATEGORY", targetItem.category)
                putExtra("EXTRA_LOCATION", targetItem.locationName)
                putExtra("EXTRA_DESCRIPTION", targetItem.description)
                putExtra("EXTRA_LAT", targetItem.latitude)
                putExtra("EXTRA_LNG", targetItem.longitude)
            }
        }
        startActivity(intent)
    }

    fun openUserActivity() {
        startActivity(Intent(this, UserActivity::class.java))
    }

    fun openSettingsActivity() {
        startActivity(Intent(this, SettingsActivity::class.java))
    }

    override fun onStart() {
        super.onStart()
        mainMapView?.onStart()
    }

    override fun onResume() {
        super.onResume()
        mainMapView?.onResume()

        if (hasLocationPermission()) {
            startRealtimeLocationAndRoute(animateCamera = false)
        }

        val latestStyleUrl = AppPreferences.getBasemap(this).styleUrl
        if (activeStyleUrl != null && activeStyleUrl != latestStyleUrl) {
            activeStyleUrl = latestStyleUrl
            binding.tvMapStatus.visibility = View.VISIBLE
            binding.tvMapStatus.text = "Memperbarui basemap..."
            mainMapLibreMap?.setStyle(Style.Builder().fromUri(latestStyleUrl)) { _ ->
                runOnUiThread {
                    binding.tvMapStatus.visibility = View.GONE
                }
                drawCurrentLocationAndRoute(animateCamera = false)
            }
        }
    }

    override fun onPause() {
        stopRealtimeLocationUpdates()
        super.onPause()
        mainMapView?.onPause()
    }

    override fun onStop() {
        super.onStop()
        mainMapView?.onStop()
    }

    override fun onLowMemory() {
        super.onLowMemory()
        mainMapView?.onLowMemory()
    }

    override fun onDestroy() {
        stopRealtimeLocationUpdates()
        super.onDestroy()
        mainMapView?.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        mainMapView?.onSaveInstanceState(outState)
    }

    // Adapter sederhana untuk daftar SarprasItem
    private class SarprasAdapter(
        private var items: List<SarprasItem>,
        private val onItemClick: (SarprasItem) -> Unit
    ) : RecyclerView.Adapter<SarprasAdapter.SarprasViewHolder>() {

        inner class SarprasViewHolder(val binding: ItemSarprasBinding) :
            RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SarprasViewHolder {
            val inflater = LayoutInflater.from(parent.context)
            val itemBinding = ItemSarprasBinding.inflate(inflater, parent, false)
            return SarprasViewHolder(itemBinding)
        }

        override fun onBindViewHolder(holder: SarprasViewHolder, position: Int) {
            val item = items[position]
            holder.binding.tvItemName.text = item.name
            holder.binding.tvItemCategoryLocation.text = "${item.category} • ${item.locationName}"
            holder.itemView.setOnClickListener { onItemClick(item) }
        }

        override fun getItemCount(): Int = items.size

        fun updateData(newItems: List<SarprasItem>) {
            items = newItems
            notifyDataSetChanged()
        }
    }
}