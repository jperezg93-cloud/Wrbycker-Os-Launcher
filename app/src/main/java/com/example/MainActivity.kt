package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.wrbycker.os.domain.LauncherViewModel
import com.wrbycker.os.ui.WrbyckerOsApp

class MainActivity : ComponentActivity() {

    private val launcherViewModel: LauncherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        setContent {
            WrbyckerOsApp(viewModel = launcherViewModel)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        launcherViewModel.onHomePressed()
    }

    override fun onStart() {
        super.onStart()
        launcherViewModel.onStartLauncher()
    }

    override fun onResume() {
        super.onResume()
        launcherViewModel.onResumeLauncher()
    }

    override fun onStop() {
        launcherViewModel.onStopLauncher()
        super.onStop()
    }
}
