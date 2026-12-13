package com.example.cycloneconnect.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.cycloneconnect.ui.screens.HomeScreen
import com.example.cycloneconnect.ui.screens.ComingSoonScreen
import com.example.cycloneconnect.ui.screens.MapScreen
import com.example.cycloneconnect.ui.screens.sidemenu.VolunteerScreen
import com.example.cycloneconnect.ui.screens.sidemenu.PrivacyScreen
import com.example.cycloneconnect.ui.screens.sos.EmergencyInformationScreen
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
import com.example.cycloneconnect.ui.screens.sos.EmergencyHelpScreen
import com.example.cycloneconnect.ui.screens.sos.SosScreen
import com.example.cycloneconnect.ui.screens.sos.VolunteerAssistanceScreen
import com.example.cycloneconnect.ui.screens.sidemenu.SettingsScreen
import com.example.cycloneconnect.ui.screens.sidemenu.settings.CycloneAlertSettingsScreen
import com.example.cycloneconnect.ui.screens.sidemenu.settings.LocationSafetySettingsScreen
import com.example.cycloneconnect.ui.screens.sidemenu.settings.OfflineConnectivitySettingsScreen
import com.example.cycloneconnect.ui.screens.sidemenu.settings.AccessibilitySettingsScreen
import com.example.cycloneconnect.ui.screens.sidemenu.CharitiesScreen
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.LaunchedEffect
import com.example.cycloneconnect.viewmodel.AuthViewModel
import androidx.compose.runtime.collectAsState
import com.example.cycloneconnect.viewmodel.ConnectivityState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import com.example.cycloneconnect.ui.screens.ContactsScreen
import com.example.cycloneconnect.ui.screens.sos.FamilyFriendsScreen
import com.example.cycloneconnect.ui.screens.sidemenu.settings.AccountSecuritySettingsScreen

// Stores the names of all app destinations.
object AppRoutes {
    const val HOME = "home"
    const val EMERGENCY = "emergency"
    const val FAMILY = "family"
    const val VOLUNTEER = "volunteer"
    const val VOLUNTEER_ASSISTANCE = "volunteer_assistance"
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
    const val EMERGENCY_HELP = "emergency_help"
    const val REGIONAL_NEWS = "regional_news"
    const val CONTACTS = "contacts"
    const val MAP = "map"
}

// Safely navigates to another screen.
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

// Safely returns to the previous screen.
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

        enterTransition = {
            fadeIn(
                animationSpec = tween(180)
            )
        },

        exitTransition = {
            fadeOut(
                animationSpec = tween(120)
            )
        },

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

        // HOME SCREEN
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

        // CYCLONE MAP SCREEN
        composable(AppRoutes.MAP) {

            MapScreen(
                onBackClick = {
                    navController.popBackSafely()
                }
            )
        }

        // EMERGENCY
        composable(AppRoutes.EMERGENCY) {
            EmergencyInformationScreen(
                onBackClick = { navController.popBackSafely() }
            )
        }

        // FAMILY
        composable(AppRoutes.FAMILY) {
            FamilyFriendsScreen(
                onBackClick = {
                    navController.popBackSafely()
                },
                isOnline = connectivityState.isOnline == true
            )
        }

        // EMERGENCY HELP HUB (SOS, safety information and support resources)
        composable(AppRoutes.EMERGENCY_HELP) {
            EmergencyHelpScreen(
                onBackClick = {
                    navController.popBackSafely()
                },
                onNavigate = { route ->
                    navController.navigateSafely(route)
                }
            )
        }

        // SOS MESSAGE CLASSIFICATION AND LOCAL QUEUE
        composable(AppRoutes.SOS) {
            SosScreen(
                onBackClick = {
                    navController.popBackSafely()
                }
            )
        }

        // CONTACTS
        composable(AppRoutes.CONTACTS) {
            ContactsScreen(
                onBackClick = {
                    navController.popBackSafely()
                },
                isOnline = connectivityState.isOnline == true
            )
        }

        // REGIONAL NEWS
        composable(AppRoutes.REGIONAL_NEWS) {

            RegionalNewsScreen(
                onBackClick = {
                    navController.popBackSafely()
                }
            )
        }

        // VOLUNTEER REGISTRATION
        composable(AppRoutes.VOLUNTEER) {

            VolunteerScreen(
                onBackClick = {
                    navController.popBackSafely()
                }
            )
        }

        // VOLUNTEER ASSISTANCE — for people requesting help, not registering to volunteer
        composable(AppRoutes.VOLUNTEER_ASSISTANCE) {
            VolunteerAssistanceScreen(
                onBackClick = {
                    navController.popBackSafely()
                }
            )
        }

        // DONATE
        composable(AppRoutes.DONATE) {

            CharitiesScreen(
                onBackClick = {
                    navController.popBackSafely()
                }
            )
        }

        // PRIVACY
        composable(AppRoutes.PRIVACY) {
            PrivacyScreen(
                onBackClick = { navController.popBackSafely() }
            )
        }

        // HELP
        composable(AppRoutes.HELP) {

            HelpSupportScreen(
                onBackClick = {
                    navController.popBackSafely()
                }
            )
        }

        // SETTINGS
        composable(AppRoutes.SETTINGS) {

            SettingsScreen(

                onBackClick = {
                    navController.popBackSafely()
                },

                onSettingClick = { settingKey ->

                    navController.navigateSafely(
                        AppRoutes.SETTINGS_DETAIL.replace(
                            "{settingKey}",
                            settingKey
                        )
                    )
                }
            )
        }

        // SETTINGS DETAILS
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
                        onBackClick = {
                            navController.popBackSafely()
                        },
                        connectivityState = connectivityState
                    )
                }

                "accessibility" -> {

                    AccessibilitySettingsScreen(
                        onBackClick = {
                            navController.popBackSafely()
                        }
                    )
                }

                "account_security" -> {
                    AccountSecuritySettingsScreen(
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

        // ABOUT
        composable(AppRoutes.ABOUT) {

            AboutScreen(
                onBackClick = {
                    navController.popBackSafely()
                }
            )
        }

        // PROFILE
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

        // LOGIN
        composable(AppRoutes.LOGIN) {

            val authState by authViewModel.uiState.collectAsState()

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

        // REGISTER
        composable(AppRoutes.REGISTER) {

            val authState by authViewModel.uiState.collectAsState()

            LaunchedEffect(Unit) {
                authViewModel.resetState()
            }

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
