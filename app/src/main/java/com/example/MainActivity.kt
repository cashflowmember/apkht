package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.ThemeMode
import com.example.ui.HomeTofyApp
import com.example.ui.HomeTofyViewModel
import com.example.ui.theme.HomeTofyTheme

class MainActivity : ComponentActivity() {

    private val viewModel: HomeTofyViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            handleDeepLink(intent)
        }
        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val syncedPalette = uiState.activeSyncedPalette
            val isDark = syncedPalette?.isDark ?: when (uiState.preferences.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            HomeTofyTheme(
                darkTheme = isDark,
                syncedPalette = syncedPalette,
            ) {
                HomeTofyApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        val dataUrl = intent?.dataString ?: return
        viewModel.handleIncomingDeepLink(dataUrl)
    }
}
