package com.example.ruteta

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.ruteta.gps.GpsTrackingManager
import com.example.ruteta.gps.LocationTrackingService
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView
    private lateinit var tvLocation: TextView
    private lateinit var webViewMap: WebView

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineLocationGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val notificationGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions[Manifest.permission.POST_NOTIFICATIONS] ?: false
        } else true

        if (fineLocationGranted && notificationGranted) {
            startTrackingService()
        } else {
            tvStatus.text = "Estado: Faltan permisos concedidos"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStatus = findViewById(R.id.tvStatus)
        tvLocation = findViewById(R.id.tvLocation)
        webViewMap = findViewById(R.id.webViewMap)

        setupMapWebView()

        findViewById<Button>(R.id.btnStart).setOnClickListener { checkPermissionsAndStart() }
        findViewById<Button>(R.id.btnPause).setOnClickListener { sendAction(LocationTrackingService.ACTION_PAUSE) }
        findViewById<Button>(R.id.btnStop).setOnClickListener { sendAction(LocationTrackingService.ACTION_STOP) }

        observeTrackingData()
    }

    private fun setupMapWebView() {
        webViewMap.settings.javaScriptEnabled = true
        webViewMap.settings.domStorageEnabled = true
        webViewMap.webViewClient = WebViewClient()
        webViewMap.loadUrl("file:///android_asset/site/index.html")
    }

    private fun checkPermissionsAndStart() {
        val permissionsToRequest = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionsToRequest.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        val allGranted = permissionsToRequest.all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }

        if (allGranted) {
            startTrackingService()
        } else {
            permissionLauncher.launch(permissionsToRequest.toTypedArray())
        }
    }

    private fun startTrackingService() {
        val intent = Intent(this, LocationTrackingService::class.java).apply {
            action = LocationTrackingService.ACTION_START
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    private fun sendAction(action: String) {
        val intent = Intent(this, LocationTrackingService::class.java).apply {
            this.action = action
        }
        startService(intent)
    }

    private fun observeTrackingData() {
        lifecycleScope.launch {
            GpsTrackingManager.status.collect { status ->
                tvStatus.text = "Estado: $status"
            }
        }

        lifecycleScope.launch {
            GpsTrackingManager.locationFlow.collect { loc ->
                val info = "Lat: ${loc.latitude}\nLon: ${loc.longitude}\nPrecisión: ${loc.accuracy}m\nAlt: ${loc.altitude}m"
                tvLocation.text = info
                Log.d("RUTETA_GPS", "Punto recibido: (${loc.latitude}, ${loc.longitude}) - Precisión: ${loc.accuracy}m")

                // Enviar la coordenada GPS de Patricio a tu mapa de teselas en JavaScript
                webViewMap.post {
                    webViewMap.evaluateJavascript(
                        "if (window.updateUserLocation) { window.updateUserLocation(${loc.latitude}, ${loc.longitude}, ${loc.accuracy}); }",
                        null
                    )
                }
            }
        }
    }
}