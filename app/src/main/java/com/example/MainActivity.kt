package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.ThemeAppearanceMode
import com.example.media.StreamExceptionGuard
import com.example.ui.navigation.SentraAppShell
import com.example.ui.theme.SentraCamTheme
import com.example.ui.viewmodel.CmsViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        StreamExceptionGuard.install()
        enableEdgeToEdge()
        setContent {
            val viewModel: CmsViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            val isDark = when (settings.appearanceMode) {
                ThemeAppearanceMode.DARK -> true
                ThemeAppearanceMode.LIGHT -> false
                ThemeAppearanceMode.SYSTEM -> isSystemInDarkTheme()
            }

            LaunchedEffect(isDark) {
                val style = if (isDark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            SentraCamTheme(
                appearanceMode = settings.appearanceMode,
                themeAccent = settings.themeAccent,
                useDynamicColor = settings.useDynamicColor
            ) {
                SentraAppShell(viewModel = viewModel)
            }
        }
    }
}
