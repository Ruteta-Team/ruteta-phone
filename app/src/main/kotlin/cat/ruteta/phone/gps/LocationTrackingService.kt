package cat.ruteta.phone.gps

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Servicio GPS. Tiene dos modos:
 *
 * - Normal (ACTION_START / ACTION_STOP): lo usa el mapa para enseñar la ubicación.
 *   Android puede cortarlo si la app pasa a segundo plano.
 * - Primer plano (ACTION_START_FOREGROUND / ACTION_STOP_FOREGROUND): para grabar.
 *   Muestra una notificación fija y el GPS sigue con la pantalla apagada o en otra app.
 *   Al salir de este modo, el GPS sigue funcionando en modo normal para el mapa.
 *
 * Desde fuera, mejor usar startForegroundTracking() / stopForegroundTracking().
 */
class LocationTrackingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var locationCallback: LocationCallback

    private var isTracking = false
    private var isForeground = false

    companion object {
        const val ACTION_START = "ACTION_START"
        const val ACTION_STOP = "ACTION_STOP"
        const val ACTION_START_FOREGROUND = "ACTION_START_FOREGROUND"
        const val ACTION_STOP_FOREGROUND = "ACTION_STOP_FOREGROUND"

        private const val TAG = "RUTETA_GPS"
        private const val CHANNEL_ID = "ruteta_gps_recording"
        private const val NOTIFICATION_ID = 1001

        private const val INTERVAL_MILLIS = 3000L
        private const val MIN_UPDATE_INTERVAL = 1500L
        private const val MIN_DISTANCE_METERS = 1f

        /**
         * Pasa el GPS a primer plano (para grabar). Hay que llamarlo con la app visible
         * y con el permiso de ubicación concedido; si no, Android no lo permite.
         * @return false si Android no ha dejado arrancarlo.
         */
        fun startForegroundTracking(context: Context): Boolean = try {
            // Sin permiso, Android 14+ tumbaría el servicio: mejor no intentarlo.
            check(hasLocationPermission(context)) { "Falta el permiso de ubicación" }
            ContextCompat.startForegroundService(
                context,
                Intent(context, LocationTrackingService::class.java).setAction(ACTION_START_FOREGROUND)
            )
            true
        } catch (e: IllegalStateException) {
            // Android 12+: no se puede arrancar un servicio en primer plano desde segundo plano.
            Log.w(TAG, "No se pudo pasar el GPS a primer plano: ${e.message}")
            false
        }

        fun hasLocationPermission(context: Context): Boolean =
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED

        /** Quita la notificación y vuelve al modo normal. El GPS sigue para el mapa. */
        fun stopForegroundTracking(context: Context) {
            try {
                context.startService(
                    Intent(context, LocationTrackingService::class.java).setAction(ACTION_STOP_FOREGROUND)
                )
            } catch (e: IllegalStateException) {
                Log.w(TAG, "No se pudo salir del primer plano: ${e.message}")
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        createNotificationChannel()

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { location ->
                    serviceScope.launch {
                        GpsTrackingManager.emitLocation(location)
                    }
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startTracking()
            ACTION_STOP -> stopTracking()
            ACTION_START_FOREGROUND -> {
                // Con startForegroundService hay que llamar a startForeground en pocos segundos.
                enterForeground()
                startTracking()
            }
            ACTION_STOP_FOREGROUND -> exitForeground()
        }
        return START_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun startTracking() {
        if (isTracking) return

        try {
            fusedLocationClient.lastLocation.addOnSuccessListener { loc ->
                loc?.let {
                    serviceScope.launch { GpsTrackingManager.emitLocation(it) }
                }
            }
        } catch (_: SecurityException) {}

        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, INTERVAL_MILLIS)
            .setMinUpdateIntervalMillis(MIN_UPDATE_INTERVAL)
            .setMinUpdateDistanceMeters(MIN_DISTANCE_METERS)
            .setWaitForAccurateLocation(false)
            .build()

        try {
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                Looper.getMainLooper(),
            )
            isTracking = true
            GpsTrackingManager.updateStatus(TrackingStatus.Tracking)
        } catch (_: SecurityException) {
            GpsTrackingManager.updateStatus(TrackingStatus.Error("Permiso de ubicación revocado"))
            stopTracking()
        }
    }

    private fun enterForeground() {
        if (isForeground) return
        try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildNotification(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
            )
            isForeground = true
            Log.i(TAG, "GPS en primer plano (grabando)")
        } catch (e: SecurityException) {
            // Android 14+: sin permiso de ubicación no se puede arrancar un servicio de tipo location.
            GpsTrackingManager.updateStatus(TrackingStatus.Error("Sin permiso de ubicación para grabar"))
            Log.w(TAG, "No se pudo pasar a primer plano: ${e.message}")
            // Si se arrancó con startForegroundService y no llega a primer plano, Android
            // cerraría la app: se para el servicio antes de que pase.
            stopTracking()
        }
    }

    private fun exitForeground() {
        if (!isForeground) return
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        isForeground = false
        Log.i(TAG, "GPS fuera de primer plano")
    }

    private fun stopTracking() {
        fusedLocationClient.removeLocationUpdates(locationCallback)
        isTracking = false
        exitForeground()
        if (GpsTrackingManager.status.value !is TrackingStatus.Error) {
            GpsTrackingManager.updateStatus(TrackingStatus.Idle)
        }
        stopSelf()
    }

    private fun buildNotification(): Notification {
        // Tocar la notificación abre la app.
        val openApp = packageManager.getLaunchIntentForPackage(packageName)?.let {
            PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE)
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Ruteta")
            .setContentText("Grabando actividad…")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setOngoing(true)
            .setContentIntent(openApp)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Grabación de actividades",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Aviso fijo mientras se graba una actividad con el GPS"
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override fun onDestroy() {
        super.onDestroy()
        fusedLocationClient.removeLocationUpdates(locationCallback)
        serviceScope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
