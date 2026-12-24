package com.kilotube.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.kilotube.app.ui.navigation.KiloTubeNavHost
import com.kilotube.app.ui.theme.KiloTubeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KiloTubeTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    KiloTubeNavHost()
                }
            }
        }
    }
}
