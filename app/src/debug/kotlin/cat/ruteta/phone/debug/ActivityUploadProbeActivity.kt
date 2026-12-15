package cat.ruteta.phone.debug

import android.os.Bundle
import android.util.Log
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import cat.ruteta.phone.data.SesionStore
import cat.ruteta.phone.data.routing.RouteNetworkClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Executa la prova sota demanda, amb la sessió Azure activa del mòbil. */
class ActivityUploadProbeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val result = TextView(this).apply {
            setPadding(32, 32, 32, 32)
            text = "Provant la pujada a Azure…"
        }
        setContentView(result)
        lifecycleScope.launch {
            try {
                val session = SesionStore(applicationContext)
                val baseUrl = RouteNetworkClient.DEFAULT_BASE_URL
                val activityId = intent.getStringExtra("check_activity_id")
                if (activityId != null) {
                    val summary = ActivityUploadProbe.checkActivity(
                        baseUrl, session, java.util.UUID.fromString(activityId),
                    )
                    result.text = summary
                    Log.i(TAG, summary)
                } else if (intent.getBooleanExtra("consent_only", false)) {
                    val granted = ActivityUploadProbe.checkHealthConsent(baseUrl, session)
                    val status = if (granted) "atorgat" else "no atorgat"
                    result.text = "Azure · HTTP 200\nConsentiment de salut: $status"
                    Log.i(TAG, "GET /api/v1/consentimientos HTTP 200 · salut=$granted")
                } else if (intent.getBooleanExtra("session_only", false)) {
                    val id = ActivityUploadProbe.checkSession(baseUrl, session)
                    result.text = "GET /api/v1/yo HTTP 200 · ID: $id"
                    Log.i(TAG, "GET /api/v1/yo HTTP 200")
                } else {
                    val id = ActivityUploadProbe.run(baseUrl, session)
                    result.text = "PASS: $id"
                    Log.i(TAG, "PASS: $id")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                result.text = "FAIL: ${e.message}"
                Log.e(TAG, "FAIL: ${e.message}")
            }
        }
    }

    private companion object {
        const val TAG = "ActivityUploadProbe"
    }
}
