package com.sirezhakrutoi.fyp

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.sirezhakrutoi.fyp.ui.FypRoot
import com.sirezhakrutoi.fyp.ui.FypViewModel
import com.sirezhakrutoi.fyp.ui.theme.FypTheme

class MainActivity : ComponentActivity() {

    private val viewModel: FypViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        viewModel.handleIncomingIntent(intent)
        setContent {
            FypTheme {
                FypRoot(vm = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        viewModel.handleIncomingIntent(intent)
    }
}
