package com.example.ruteta

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.example.ruteta.navigation.MainScaffold
import com.example.ruteta.ui.theme.RutetaTheme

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
