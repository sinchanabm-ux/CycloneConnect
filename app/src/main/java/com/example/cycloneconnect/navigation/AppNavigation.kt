package com.example.cycloneconnect.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.cycloneconnect.ui.screens.HomeScreen
import com.example.cycloneconnect.ui.screens.ComingSoonScreen
import com.example.cycloneconnect.ui.screens.sidemenu.ProfileScreen
import com.example.cycloneconnect.ui.screens.auth.LoginScreen
import com.example.cycloneconnect.ui.screens.auth.RegisterScreen
import com.google.firebase.auth.FirebaseAuth
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.example.cycloneconnect.auth.GoogleAuthManager
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.CredentialManager
import androidx.navigation.NavController
import androidx.credentials.ClearCredentialStateRequest
import com.example.cycloneconnect.ui.screens.sidemenu.AboutScreen
import com.example.cycloneconnect.ui.screens.sidemenu.HelpSupportScreen
import com.example.cycloneconnect.ui.screens.news.RegionalNewsScreen
import com.example.cycloneconnect.ui.screens.EmergencyHelpScreen
import com.example.cycloneconnect.ui.screens.sidemenu.SettingsScreen
import com.example.cycloneconnect.ui.screens.sidemenu.settings.CycloneAlertSettingsScreen
import com.example.cycloneconnect.ui.screens.sidemenu.settings.LocationSafetySettingsScreen
import com.example.cycloneconnect.ui.screens.sidemenu.settings.OfflineConnectivitySettingsScreen
import com.example.cycloneconnect.ui.screens.sidemenu.AccessibilitySettingsScreen
import com.example.cycloneconnect.ui.screens.sidemenu.CharitiesScreen
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.LaunchedEffect
import com.example.cycloneconnect.viewmodel.AuthViewModel
import androidx.compose.runtime.collectAsState
import com.example.cycloneconnect.viewmodel.ConnectivityState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween

// Stores the names of all app destinations.
object AppRoutes {
    const val HOME = "home"
    const val EMERGENCY = "emergency"
    const val FAMILY = "family"
    const val SEARCH = "search/{city}"
    const val NOTIFICATIONS = "notifications"
    const val VOLUNTEER = "volunteer"
    const val DONATE = "donate"
    const val PRIVACY = "privacy"
    const val HELP = "help"
    const val SETTINGS = "settings"
    const val SETTINGS_DETAIL = "settings_detail/{settingKey}"
    const val ABOUT = "about"
    const val PROFILE = "profile"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val SOS = "sos"
    const val OFFICIAL_ALERTS = "official_alerts"
    const val REGIONAL_NEWS = "regional_news"

}

private fun NavController.navigateSafely(
    route: String,
    builder: androidx.navigation.NavOptionsBuilder.() -> Unit = {
        launchSingleTop = true
    }
) {
    val currentEntry = currentBackStackEntry ?: return

    if (currentEntry.lifecycle.currentState !=
        androidx.lifecycle.Lifecycle.State.RESUMED
    ) {
        return
    }

    if (currentDestination?.route == route) {
        return
    }

    navigate(route, builder)
}

// Pops the current screen only when it is safe to do so.
// Rapid taps on a back button would otherwise pop the start destination
// (HOME) too, leaving an empty back stack and a blank screen.
private fun NavController.popBackSafely() {
    val currentEntry = currentBackStackEntry ?: return

    if (currentEntry.lifecycle.currentState !=
        androidx.lifecycle.Lifecycle.State.RESUMED
    ) {
        return
    }

    if (previousBackStackEntry == null) {
        return
    }

    popBackStack()
}

// Controls navigation between app screens.
@Composable
fun AppNavigation(
    isDarkTheme: Boolean,
    onThemeChange: (Boolean) -> Unit,
    connectivityState: ConnectivityState
) {
    val navController = rememberNavController()

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val auth = remember {
        FirebaseAuth.getInstance()
    }

    var currentUser by remember {
        mutableStateOf(auth.currentUser)
    }

    val authViewModel: AuthViewModel = viewModel()

    DisposableEffect(auth) {
        val authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }

        auth.addAuthStateListener(authStateListener)

        onDispose {
            auth.removeAuthStateListener(authStateListener)
        }
    }

    NavHost(
        navController = navController,
        startDestination = AppRoutes.HOME,

        // Entering a screen
        enterTransition = {
            fadeIn(
                animationSpec = tween(180)
            )
        },

        // Leaving a screen
        exitTransition = {
            fadeOut(
                animationSpec = tween(120)
            )
        },

        // Returning to a previous screen
        popEnterTransition = {
            fadeIn(
                animationSpec = tween(180)
            )
        },

        popExitTransition = {
            fadeOut(
                animationSpec = tween(120)
            )
        }
    ) {
        // Home screen
        composable(AppRoutes.HOME) {
            HomeScreen(
                onNavigate = { route ->
                    navController.navigateSafely(route) {
                        popUpTo(AppRoutes.HOME) {
                            inclusive = false
                        }
                        launchSingleTop = true
                    }
                },
                isDarkTheme = isDarkTheme,
                onThemeChange = onThemeChange,
                connectivityState = connectivityState
            )
        }

        // Emergency-related screens
        composable(AppRoutes.EMERGENCY) {
            ComingSoonScreen("Emergency Information") {
                navController.popBackSafely()
            }
        }

        composable(AppRoutes.FAMILY) {
            ComingSoonScreen("Family & Friends") {
                navController.popBackSafely()
            }
        }

        composable(AppRoutes.SOS) {
            EmergencyHelpScreen(
                onBackClick = {
                    navController.popBackSafely()
                },
                onNavigate = { route ->
                    navController.navigateSafely(route)
                }
            )
        }

        // Search screen
        composable(AppRoutes.SEARCH) { backStackEntry ->
            val city = backStackEntry.arguments?.getString("city") ?: "Search Locations"
            ComingSoonScreen(city) {
                navController.popBackSafely()
            }
        }

        // News and notification screens
        composable(AppRoutes.NOTIFICATIONS) {
            ComingSoonScreen("Notifications") {
                navController.popBackSafely()
            }
        }

        composable(AppRoutes.OFFICIAL_ALERTS) {
            ComingSoonScreen("Official Cyclone Alerts") {
                navController.popBackSafely()
            }
        }

        composable(AppRoutes.REGIONAL_NEWS) {
            RegionalNewsScreen(
                onBackClick = {
                    navController.popBackSafely()
                }
            )
        }

        // Other app screens
        composable(AppRoutes.VOLUNTEER) {
            ComingSoonScreen("Volunteer") {
                navController.popBackSafely()
            }
        }

        composable(AppRoutes.DONATE) {
            CharitiesScreen(
                onBackClick = {
                    navController.popBackSafely()
                }
            )
        }

        composable(AppRoutes.PRIVACY) {
            ComingSoonScreen("Privacy") {
                navController.popBackSafely()
            }
        }

        composable(AppRoutes.HELP) {
            HelpSupportScreen(
                onBackClick = {
                    navController.popBackSafely()
                }
            )
        }

        composable(AppRoutes.SETTINGS) {
            SettingsScreen(
                onBackClick = {
                    navController.popBackSafely()
                },
                onSettingClick = { settingKey ->
                    navController.navigateSafely(
                        AppRoutes.SETTINGS_DETAIL.replace("{settingKey}", settingKey)
                    )
                }
            )
        }

        composable(AppRoutes.SETTINGS_DETAIL) { backStackEntry ->

            val settingKey = backStackEntry.arguments
                ?.getString("settingKey")

            val settingTitle = when (settingKey) {
                "cyclone_alerts" -> "Cyclone Alerts"
                "location_safety" -> "Location & Safety"
                "offline_connectivity" -> "Offline & Connectivity"
                "notifications" -> "Notifications"
                "language" -> "Language"
                "accessibility" -> "Accessibility"
                "permissions" -> "Permissions"
                "account_security" -> "Account Security"
                "data_privacy" -> "Data & Privacy"
                else -> "Settings"
            }

            when (settingKey) {

                "cyclone_alerts" -> {
                    CycloneAlertSettingsScreen(
                        onBackClick = {
                            navController.popBackSafely()
                        }
                    )
                }

                "location_safety" -> {
                    LocationSafetySettingsScreen(
                        onBackClick = {
                            navController.popBackSafely()
                        }
                    )
                }

                "offline_connectivity" -> {
                    OfflineConnectivitySettingsScreen(
                        onBackClick = { navController.popBackSafely() }
                    )
                }

                "accessibility" -> {
                    AccessibilitySettingsScreen(
                        onBackClick = {
                            navController.popBackSafely()
                        }
                    )
                }

                else -> {
                    ComingSoonScreen(
                        title = settingTitle,
                        onBackClick = {
                            navController.popBackSafely()
                        }
                    )
                }
            }
        }

        composable(AppRoutes.ABOUT) {
            AboutScreen(
                onBackClick = {
                    navController.popBackSafely()
                }
            )
        }

        composable(AppRoutes.PROFILE) {
            ProfileScreen(
                userName = currentUser?.displayName,
                userEmail = currentUser?.email,
                onLoginClick = {
                    navController.navigateSafely(AppRoutes.LOGIN)
                },
                onRegisterClick = {
                    navController.navigateSafely(AppRoutes.REGISTER)
                },
                onBackClick = {
                    navController.popBackSafely()
                },
                onLogoutClick = {
                    auth.signOut()

                    coroutineScope.launch {
                        try {
                            CredentialManager.create(context)
                                .clearCredentialState(
                                    ClearCredentialStateRequest()
                                )
                        } catch (_: Exception) {
                            // Firebase logout has already succeeded.
                            // Credential cleanup failure should not block logout.
                        }
                    }

                    navController.navigate(AppRoutes.HOME) {
                        popUpTo(AppRoutes.HOME) {
                            inclusive = false
                        }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(AppRoutes.LOGIN) {

            val authState by authViewModel.uiState.collectAsState()

            // Navigate only after successful authentication.
            LaunchedEffect(authState.isSuccess) {
                if (authState.isSuccess) {
                    navController.navigate(AppRoutes.HOME) {
                        popUpTo(AppRoutes.HOME) {
                            inclusive = false
                        }
                        launchSingleTop = true
                    }

                    authViewModel.resetState()
                }
            }

            LoginScreen(
                authViewModel = authViewModel,

                onGoogleSignInClick = {
                    coroutineScope.launch {
                        try {
                            val idToken = GoogleAuthManager()
                                .getGoogleIdToken(context)

                            authViewModel.signInWithGoogle(idToken)

                        } catch (_: GetCredentialCancellationException) {
                            // User canceled Google Sign-In.

                        } catch (exception: Exception) {
                            // Display Google credential errors.
                            authViewModel.reportError(
                                exception.localizedMessage
                                    ?: "Google Sign-In failed. Please try again."
                            )
                        }
                    }
                },

                onRegisterClick = {
                    authViewModel.resetState()
                    navController.navigateSafely(AppRoutes.REGISTER)
                },

                onBackClick = {
                    authViewModel.resetState()
                    navController.popBackSafely()
                }
            )
        }

        composable(AppRoutes.REGISTER) {

            val authState by authViewModel.uiState.collectAsState()

            // Reset any previous authentication result when entering registration.
            LaunchedEffect(Unit) {
                authViewModel.resetState()
            }

            // Navigate when registration or Google Sign-In succeeds.
            LaunchedEffect(authState.isSuccess) {
                if (authState.isSuccess) {
                    navController.navigate(AppRoutes.HOME) {
                        popUpTo(AppRoutes.HOME) {
                            inclusive = false
                        }
                        launchSingleTop = true
                    }

                    authViewModel.resetState()
                }
            }

            RegisterScreen(
                authViewModel = authViewModel,

                onGoogleSignInClick = {
                    coroutineScope.launch {
                        try {
                            val idToken = GoogleAuthManager()
                                .getGoogleIdToken(context)

                            authViewModel.signInWithGoogle(idToken)

                        } catch (_: GetCredentialCancellationException) {
                            // User canceled Google Sign-In.

                        } catch (exception: Exception) {
                            authViewModel.reportError(
                                exception.localizedMessage
                                    ?: "Google Sign-In failed. Please try again."
                            )
                        }
                    }
                },

                onLoginClick = {
                    authViewModel.resetState()
                    navController.navigateSafely(AppRoutes.LOGIN)
                },

                onBackClick = {
                    authViewModel.resetState()
                    navController.popBackSafely()
                }
            )
        }
    }
}