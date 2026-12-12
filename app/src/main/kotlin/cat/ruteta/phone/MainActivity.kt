package cat.ruteta.phone

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import cat.ruteta.phone.data.fotos.Portadas
import cat.ruteta.phone.navigation.MainScaffold
import cat.ruteta.phone.recording.ActivityRecorder
import cat.ruteta.phone.routes.RouteSelectionManager
import cat.ruteta.phone.sync.SyncScheduler
import cat.ruteta.phone.ui.theme.RutetaTheme
import cat.ruteta.phone.wear.WearReceiveScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Recupera també DataItems idèntics que no hagin generat un esdeveniment nou.
        WearReceiveScheduler.schedule(this)
        // Las portadas guardadas, antes de que el servidor envíe las suyas.
        Portadas.init(this)
        // Reintenta subir lo que quedara pendiente de otras sesiones.
        SyncScheduler.schedule(this)
        // Si la app se cerró en mitad de una grabación, la recupera en pausa.
        ActivityRecorder.restore(this)
        // Si la app se cerró con una ruta seleccionada, la recupera de Room/SesionStore.
        CoroutineScope(Dispatchers.IO).launch {
            RouteSelectionManager.restore(applicationContext)
        }
        setContent {
            RutetaTheme {
                MainScaffold()
            }
        }
    }
}
