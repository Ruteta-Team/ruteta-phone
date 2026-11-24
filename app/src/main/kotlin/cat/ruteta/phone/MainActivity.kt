package cat.ruteta.phone

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import cat.ruteta.phone.navigation.MainScaffold
import cat.ruteta.phone.ui.theme.RutetaTheme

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
