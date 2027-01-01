package com.example.cycloneconnect

import androidx.compose.runtime.LaunchedEffect
import com.example.cycloneconnect.data.location.hasLocationPermission
import com.example.cycloneconnect.viewmodel.HomeViewModel
import com.example.cycloneconnect.viewmodel.WindViewModel
import kotlinx.coroutines.flow.first
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.Color
import com.example.cycloneconnect.ui.theme.LocalReduceAnimations
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier

@Suppress("DEPRECATION")
@OptIn(ExperimentalSharedTransitionApi::class)
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.example.cycloneconnect.data.sync.RescueSync.enqueue(this)
        com.example.cycloneconnect.data.demo.DemoSeeder.install(this) // DEMO-ONLY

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

                val reduceAnimations = LocalReduceAnimations.current

                // Fade the system bars along with the splash background.
                val systemBarColor = animateColorAsState(
                    targetValue = if (showSplash) Color.Transparent
                    else MaterialTheme.colorScheme.surface,
                    animationSpec = if (reduceAnimations) snap() else tween(350),
                    label = "system_bar_color"
                ).value.toArgb()

                SideEffect {
                    val window = this@MainActivity.window

                    WindowCompat.setDecorFitsSystemWindows(window, false)

                    // Keep both system bars identical to the app bar surface in
                    // both light and dark themes (rather than transparent overlays).
                    window.statusBarColor = systemBarColor
                    window.navigationBarColor = systemBarColor

                    val controller = WindowInsetsControllerCompat(
                        window,
                        window.decorView
                    )

                    // White icons on the navy splash and in dark theme, dark
                    // icons on light screens. The value changes when the splash
                    // ends, so it is applied again once Home is showing.
                    val darkIcons = !showSplash && !isDarkTheme
                    controller.isAppearanceLightStatusBars = darkIcons
                    controller.isAppearanceLightNavigationBars = darkIcons

                    if (android.os.Build.VERSION.SDK_INT >=
                        android.os.Build.VERSION_CODES.Q
                    ) {
                        window.isNavigationBarContrastEnforced = false
                        window.isStatusBarContrastEnforced = false
                    }
                }

                // Load Home's location and weather while the splash plays.
                val homeViewModel: HomeViewModel = viewModel()
                val windViewModel: WindViewModel = viewModel()

                LaunchedEffect(Unit) {
                    val preferences =
                        settingsDataStore.locationSafetyPreferences.first()

                    // Without permission, Home asks for it as before.
                    if (showSplash && preferences.useDeviceLocation &&
                        hasLocationPermission(context)
                    ) {
                        homeViewModel.preloadLocation()
                    }
                }

                val coordinates by homeViewModel.selectedCoordinates.collectAsState()

                LaunchedEffect(coordinates, connectivityState.isOnline) {
                    val fix = coordinates ?: return@LaunchedEffect
                    val isOnline = connectivityState.isOnline ?: return@LaunchedEffect

                    if (showSplash) {
                        windViewModel.fetchWindIfNeeded(fix.lat, fix.lon, isOnline)
                    }
                }

                // Where the splash logo was when it handed over to Home.
                var logoRotation by remember { mutableFloatStateOf(0f) }
                var logoScale by remember { mutableFloatStateOf(1f) }

                SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
                    AnimatedContent(
                        targetState = showSplash,
                        transitionSpec = {
                            if (reduceAnimations) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                // Home sits underneath while the navy fades away.
                                (EnterTransition.None togetherWith
                                        fadeOut(tween(350))).apply {
                                    targetContentZIndex = -1f
                                } using null
                            }
                        },
                        label = "splash_to_app"
                    ) { splash ->
                        val sharedLogo = if (reduceAnimations) Modifier
                        else Modifier.sharedElement(
                            rememberSharedContentState(key = "app_logo"),
                            this@AnimatedContent,
                            boundsTransform = { _, _ ->
                                tween(700, easing = FastOutSlowInEasing)
                            }
                        )

                        if (splash) {
                            CycloneConnectTheme(
                                darkTheme = true,
                                accessibilityPreferences = accessibilityPreferences
                            ) {
                                SplashScreen(
                                    onSplashFinished = { rotation, scale ->
                                        logoRotation = rotation
                                        logoScale = scale
                                        showSplash = false
                                    },
                                    logoModifier = sharedLogo
                                )
                            }
                        } else {
                            // 0 at take-off, 1 on landing. Eases out so the spin
                            // and pulse die down in flight.
                            val landing by transition.animateFloat(
                                transitionSpec = {
                                    tween(700, easing = CubicBezierEasing(0.33f, 0.66f, 0.66f, 1f))
                                },
                                label = "logo_landing"
                            ) { state -> if (state == EnterExitState.PreEnter) 0f else 1f }

                            AppNavigation(
                                isDarkTheme = isDarkTheme,
                                onThemeChange = { enabled ->
                                    coroutineScope.launch {
                                        settingsDataStore.updateDarkTheme(enabled)
                                    }
                                },
                                connectivityState = connectivityState,
                                modifier = sharedLogo.graphicsLayer {
                                    // Coasts about 25 degrees further, then rests. The
                                    // blades repeat, so it need not return to upright.
                                    rotationZ = logoRotation + 25f * landing
                                    val scale = logoScale + (1f - logoScale) * landing
                                    scaleX = scale
                                    scaleY = scale
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}