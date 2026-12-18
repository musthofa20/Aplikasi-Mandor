package com.mandor.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.mandor.app.ui.MandorApp
import com.mandor.app.ui.theme.MandorTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as MandorApplication).container
        setContent {
            MandorTheme {
                MandorApp(appContainer = appContainer)
            }
        }
    }
}
