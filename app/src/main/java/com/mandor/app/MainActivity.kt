package com.mandor.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mandor.app.notification.AttendanceReminderNotifier
import com.mandor.app.ui.MandorApp
import com.mandor.app.ui.theme.MandorTheme

class MainActivity : ComponentActivity() {
    private var requestedRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestedRoute = intent?.getStringExtra(AttendanceReminderNotifier.EXTRA_OPEN_DESTINATION)
        val appContainer = (application as MandorApplication).container
        setContent {
            MandorTheme {
                MandorApp(
                    appContainer = appContainer,
                    requestedRoute = requestedRoute,
                    onRequestedRouteHandled = { requestedRoute = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        requestedRoute = intent.getStringExtra(AttendanceReminderNotifier.EXTRA_OPEN_DESTINATION)
    }
}
