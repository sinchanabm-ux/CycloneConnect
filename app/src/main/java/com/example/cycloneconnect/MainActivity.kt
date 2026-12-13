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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.cycloneconnect.data.preferences.SettingsDataStore
import com.example.cycloneconnect.navigation.AppNavigation
import com.example.cycloneconnect.ui.screens.splash.SplashScreen
import com.example.cycloneconnect.ui.theme.CycloneConnectTheme
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.cycloneconnect.data.preferences.AccessibilityPreferences
import com.example.cycloneconnect.viewmodel.ConnectivityViewModel

@Suppress("DEPRECATION")
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        setContent {
            val context = LocalContext.current

            val settingsDataStore = remember {
                SettingsDataStore(context.applicationContext)
            }

            val accessibilityPreferences by
            settingsDataStore.accessibilityPreferences.collectAsState(
                initial = AccessibilityPreferences()
            )

            val connectivityViewModel: ConnectivityViewModel = viewModel()

            val connectivityState by connectivityViewModel.connectivityState
                .collectAsState()

            // Wait for the saved theme preference to load.
            val darkThemeFlow = remember(settingsDataStore) {
                settingsDataStore.darkTheme.map { it as Boolean? }
            }

            val darkThemePreference by darkThemeFlow.collectAsState(
                initial = null
            )

            // Do not render the app with a temporary light theme.
            if (darkThemePreference == null) {
                return@setContent
            }

            val isDarkTheme = darkThemePreference == true

            val coroutineScope = rememberCoroutineScope()

            CycloneConnectTheme(
                darkTheme = isDarkTheme,
                accessibilityPreferences = accessibilityPreferences
            ) {

                var showSplash by rememberSaveable {
                    mutableStateOf(savedInstanceState == null)
                }

                SideEffect {
                    val window = this@MainActivity.window

                    WindowCompat.setDecorFitsSystemWindows(window, false)

                    window.statusBarColor =
                        android.graphics.Color.TRANSPARENT

                    window.navigationBarColor =
                        android.graphics.Color.TRANSPARENT

                    val controller = WindowInsetsControllerCompat(
                        window,
                        window.decorView
                    )

                    // Status bar icons follow the selected app theme.
                    controller.isAppearanceLightStatusBars = !isDarkTheme

                    // Navigation bar icons follow the selected app theme.
                    controller.isAppearanceLightNavigationBars = !isDarkTheme

                    if (android.os.Build.VERSION.SDK_INT >=
                        android.os.Build.VERSION_CODES.Q
                    ) {
                        window.isNavigationBarContrastEnforced = false
                        window.isStatusBarContrastEnforced = false
                    }
                }

                if (showSplash) {
                    SplashScreen(
                        onSplashFinished = {
                            showSplash = false
                        }
                    )
                } else {
                    AppNavigation(
                        isDarkTheme = isDarkTheme,
                        onThemeChange = { enabled ->
                            coroutineScope.launch {
                                settingsDataStore.updateDarkTheme(enabled)
                            }
                        },
                        connectivityState = connectivityState
                    )
                }
            }
        }
    }
}
