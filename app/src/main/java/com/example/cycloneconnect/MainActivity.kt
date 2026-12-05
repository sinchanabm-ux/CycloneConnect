
package com.example.cycloneconnect

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.cycloneconnect.data.preferences.SettingsDataStore
import com.example.cycloneconnect.navigation.AppNavigation
import com.example.cycloneconnect.ui.theme.CycloneConnectTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        setContent {
            val context = LocalContext.current

            val settingsDataStore = remember {
                SettingsDataStore(context.applicationContext)
            }

            val isDarkTheme by settingsDataStore.darkTheme.collectAsState(
                initial = false
            )

            val coroutineScope = rememberCoroutineScope()

            CycloneConnectTheme(darkTheme = isDarkTheme) {

                SideEffect {
                    val window = this@MainActivity.window

                    WindowCompat.setDecorFitsSystemWindows(window, false)

                    window.statusBarColor = android.graphics.Color.TRANSPARENT
                    window.navigationBarColor = android.graphics.Color.TRANSPARENT

                    val controller = WindowInsetsControllerCompat(
                        window,
                        window.decorView
                    )

                    // White status bar icons for the dark navy header.
                    controller.isAppearanceLightStatusBars = false

                    // Navigation bar icons follow the selected app theme.
                    controller.isAppearanceLightNavigationBars = !isDarkTheme

                    if (android.os.Build.VERSION.SDK_INT >=
                        android.os.Build.VERSION_CODES.Q
                    ) {
                        window.isNavigationBarContrastEnforced = false
                        window.isStatusBarContrastEnforced = false
                    }
                }

                AppNavigation(
                    isDarkTheme = isDarkTheme,
                    onThemeChange = { enabled ->
                        coroutineScope.launch {
                            settingsDataStore.updateDarkTheme(enabled)
                        }
                    }
                )
            }
        }
    }
}
