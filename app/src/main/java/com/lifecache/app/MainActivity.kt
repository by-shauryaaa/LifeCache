package com.lifecache.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.lifecache.app.designsystem.LifeCacheTheme
import com.lifecache.app.ui.navigation.AppNavHost

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Android 16 (targetSdk 36) always draws edge-to-edge; screens handle insets via LcScreen.
        enableEdgeToEdge()
        setContent {
            LifeCacheTheme {
                AppNavHost()
            }
        }
    }
}
