package cat.ruteta.desktop

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import cat.ruteta.desktop.navigation.MainScaffold
import cat.ruteta.desktop.ui.theme.RutetaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            RutetaTheme {
                MainScaffold()
            }
        }
    }
}
