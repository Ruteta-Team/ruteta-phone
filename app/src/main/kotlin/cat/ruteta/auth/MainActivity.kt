package cat.ruteta.auth

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import cat.ruteta.auth.navigation.RutetaApp
import cat.ruteta.auth.ui.theme.RutetaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RutetaTheme {
                RutetaApp()
            }
        }
    }
}
