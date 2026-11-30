package cat.ruteta.phone

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import cat.ruteta.phone.navigation.MainScaffold
import cat.ruteta.phone.recording.ActivityRecorder
import cat.ruteta.phone.sync.SyncScheduler
import cat.ruteta.phone.ui.theme.RutetaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Reintenta subir lo que quedara pendiente de otras sesiones.
        SyncScheduler.schedule(this)
        // Si la app se cerró en mitad de una grabación, la recupera en pausa.
        ActivityRecorder.restore(this)
        setContent {
            RutetaTheme {
                MainScaffold()
            }
        }
    }
}
