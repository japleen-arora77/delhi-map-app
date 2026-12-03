package com.example.delhimapapp
import android.graphics.Color
import android.location.Geocoder
import android.location.Location
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.util.Locale
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {

    private lateinit var mapView: MapView
    private lateinit var etSource: EditText
    private lateinit var etDestination: EditText
    private lateinit var btnCalculate: Button
    private lateinit var cardResult: CardView
    private lateinit var tvDistance: TextView
    private lateinit var tvApproxTime: TextView

    // coordinates of New Delhi (28.6139 N, 77.2090 E)
    private val delhiCenter = GeoPoint(28.6139, 77.2090)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Required by osmdroid before loading MapView
        Configuration.getInstance().userAgentValue = packageName
        setContentView(R.layout.activity_main)
        mapView = findViewById(R.id.delhiMapView)
        etSource = findViewById(R.id.etSource)
        etDestination = findViewById(R.id.etDestination)
        btnCalculate = findViewById(R.id.btnCalculate)
        cardResult = findViewById(R.id.cardResult)
        tvDistance = findViewById(R.id.tvDistance)
        tvApproxTime = findViewById(R.id.tvApproxTime)
        initDelhiMap()
        btnCalculate.setOnClickListener {
            val sourceText = etSource.text.toString().trim()
            val destText = etDestination.text.toString().trim()
            if (sourceText.isEmpty() || destText.isEmpty()) {
                Toast.makeText(this, "Enter both source and destination", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            calculateRoute(sourceText, destText)
        }
    }


    
    private fun initDelhiMap() {
        mapView.setTileSource(TileSourceFactory.MAPNIK)
        mapView.setMultiTouchControls(true)
        mapView.controller.setZoom(12.0)
        mapView.controller.setCenter(delhiCenter)
        val defaultMarker = Marker(mapView)
        defaultMarker.position = delhiCenter
        defaultMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        defaultMarker.title = "New Delhi"
        mapView.overlays.add(defaultMarker)
    }

    private fun calculateRoute(sourceName: String, destName: String) {
        lifecycleScope.launch {
            // Append Delhi so Geocoder stays focused inside the city
            val sourceCoords = fetchCoordinates("$sourceName, Delhi, India")
            val destCoords = fetchCoordinates("$destName, Delhi, India")
            if (sourceCoords == null || destCoords == null) {
                Toast.makeText(
                    this@MainActivity,
                    "Location not found in Delhi. Try a known landmark.",
                    Toast.LENGTH_LONG
                ).show()
                return@launch
            }
            showMarkersAndDistance(sourceName, sourceCoords, destName, destCoords)
        }
    }


    
    // Run address lookup on background IO thread
    private suspend fun fetchCoordinates(addressQuery: String): GeoPoint? =
        withContext(Dispatchers.IO) {
            try {
                val geocoder = Geocoder(this@MainActivity, Locale.getDefault())
                @Suppress("DEPRECATION")
                val list = geocoder.getFromLocationName(addressQuery, 1)
                if (!list.isNullOrEmpty()) {
                    GeoPoint(list[0].latitude, list[0].longitude)
                } else {
                    null
                }
            } catch (e: Exception) {
                null
            }
        }

    private fun showMarkersAndDistance(
        sourceTitle: String,
        source: GeoPoint,
        destTitle: String,
        destination: GeoPoint
    ) {
        mapView.overlays.clear()
        // Source marker
        val startMarker = Marker(mapView)
        startMarker.position = source
        startMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        startMarker.title = "Source: $sourceTitle"
        mapView.overlays.add(startMarker)
        // Destination marker
        val endMarker = Marker(mapView)
        endMarker.position = destination
        endMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        endMarker.title = "Destination: $destTitle"
        mapView.overlays.add(endMarker)
        // Straight line connecting source and destination
        val line = Polyline(mapView)
        line.setPoints(listOf(source, destination))
        line.outlinePaint.color = Color.BLUE
        line.outlinePaint.strokeWidth = 8f
        mapView.overlays.add(line)
        // Center map between both points
        val centerLat = (source.latitude + destination.latitude) / 2.0
        val centerLon = (source.longitude + destination.longitude) / 2.0
        mapView.controller.setCenter(GeoPoint(centerLat, centerLon))
        mapView.controller.setZoom(12.5)
        mapView.invalidate()
        // Distance in meters -----> kilometers
        val results = FloatArray(1)
        Location.distanceBetween(
            source.latitude, source.longitude,
            destination.latitude, destination.longitude,
            results
        )
        val distanceKm = results[0] / 1000.0
        // Approx travel time assuming 30 km/h average Delhi traffic speed
        val avgSpeed = 30.0
        val totalMins = ((distanceKm / avgSpeed) * 60.0).roundToInt()
        val hrs = totalMins / 60
        val mins = totalMins % 60
        val timeText = if (hrs > 0) "$hrs hr $mins mins" else "$mins mins"
        cardResult.visibility = View.VISIBLE
        tvDistance.text = String.format(Locale.getDefault(), "Distance: %.2f km", distanceKm)
        tvApproxTime.text = "Approx. Time: $timeText"
    }

    
    override fun onResume() {
        super.onResume()
        mapView.onResume()
    }

    override fun onPause() {
        super.onPause()
        mapView.onPause()
    }
}
