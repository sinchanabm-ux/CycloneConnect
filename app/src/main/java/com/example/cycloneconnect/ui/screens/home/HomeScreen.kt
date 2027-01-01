package com.example.cycloneconnect.ui.screens.home

import com.example.cycloneconnect.ui.components.SkeletonLine
import androidx.activity.ComponentActivity
import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.cycloneconnect.R
import kotlinx.coroutines.launch
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.cycloneconnect.navigation.AppRoutes
import com.example.cycloneconnect.ui.theme.emergencyRed
import com.example.cycloneconnect.ui.theme.onEmergencyRed
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import kotlin.math.roundToInt
import java.util.Locale
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import com.example.cycloneconnect.data.location.LOCATION_PERMISSIONS
import com.example.cycloneconnect.data.location.hasLocationPermission
import com.example.cycloneconnect.data.weather.WindResponse
import com.example.cycloneconnect.viewmodel.WindViewModel
import com.example.cycloneconnect.ui.components.LocationSearch
import com.example.cycloneconnect.ui.components.CycloneMapPreview
import androidx.compose.foundation.lazy.rememberLazyListState
import com.example.cycloneconnect.ui.theme.AppTopBar
import com.example.cycloneconnect.viewmodel.HomeViewModel
import com.example.cycloneconnect.viewmodel.LocationUiState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.cycloneconnect.viewmodel.ConnectivityState
import java.text.SimpleDateFormat
import java.util.Date
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.activity.compose.BackHandler
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.example.cycloneconnect.data.preferences.SettingsDataStore
import com.example.cycloneconnect.data.preferences.LocationSafetyPreferences
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import com.example.cycloneconnect.ui.theme.LocalReduceAnimations
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.example.cycloneconnect.data.weather.HorizonForecast
import com.example.cycloneconnect.data.weather.forecastAt
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Remove
import androidx.compose.ui.draw.clip
import com.example.cycloneconnect.ui.theme.highContrastCardBorder
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onNavigate: (String) -> Unit,
    isDarkTheme: Boolean,
    onThemeChange: (Boolean) -> Unit,
    connectivityState: ConnectivityState,
    logoModifier: Modifier = Modifier
) {

    val reduceAnimations = LocalReduceAnimations.current

    // Controls whether the navigation drawer is open or closed.
    val drawerState = rememberDrawerState(
        initialValue = DrawerValue.Closed
    )

    // Allows us to open and close the drawer using coroutines.
    val scope = rememberCoroutineScope()

    val context = LocalContext.current

    val settingsDataStore = remember {
        SettingsDataStore(context.applicationContext)
    }

    val locationSafetyPreferences by
    settingsDataStore.locationSafetyPreferences.collectAsState(
        initial = LocationSafetyPreferences()
    )

    // Activity-scoped: MainActivity starts loading these during the splash.
    val activity = context as ComponentActivity
    val windViewModel: WindViewModel = viewModel(activity)
    val homeViewModel: HomeViewModel = viewModel(activity)

    val listState = rememberLazyListState()

    var isSearchMode by rememberSaveable {
        mutableStateOf(false)
    }

    LaunchedEffect(isSearchMode, reduceAnimations) {
        if (!isSearchMode) {
            if (reduceAnimations) {
                listState.scrollToItem(0)
            } else {
                listState.animateScrollToItem(0)
            }
        }
    }

    BackHandler(enabled = isSearchMode) {
        isSearchMode = false
    }

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    // Observe wind data
    val windData by windViewModel.windData.collectAsState()
    val isWindLoading by windViewModel.isLoading.collectAsState()
    val windError by windViewModel.error.collectAsState()
    val localWindIntensity by windViewModel.localWindIntensity.collectAsState()

    // Observe live versus cached data
    val isLiveData by windViewModel.isLiveData.collectAsState()
    val lastUpdatedMillis by windViewModel.lastUpdatedMillis.collectAsState()

    // Observe location data
    val locationState by homeViewModel.locationState.collectAsState()
    val isViewingSearchedLocation by
    homeViewModel.isViewingSearchedLocation.collectAsState()
    val selectedCoordinates by
    homeViewModel.selectedCoordinates.collectAsState()

    // Dashboard refresh indicator
    val isDashboardRefreshing =
        locationState is LocationUiState.Loading || isWindLoading

    // Fetch wind when the location or internet connectivity changes.
    // When internet returns, this automatically refreshes the weather.
    LaunchedEffect(selectedCoordinates, connectivityState.isOnline) {
        val isOnline = connectivityState.isOnline

        if (isOnline != null) {
            selectedCoordinates?.let { fix ->
                windViewModel.fetchWindIfNeeded(
                    latitude = fix.lat,
                    longitude = fix.lon,
                    isOnline = isOnline
                )
            }
        }
    }

    // Handle Android location permissions
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (!locationSafetyPreferences.useDeviceLocation) {
            homeViewModel.disableDeviceLocation()
        } else if (result.values.any { it }) {
            homeViewModel.refreshLocation()
        } else {
            homeViewModel.onPermissionDenied()
        }
    }

    // Initial location check — run only once per HomeViewModel lifetime
    LaunchedEffect(locationSafetyPreferences.useDeviceLocation) {
        if (homeViewModel.consumePreload()) return@LaunchedEffect

        if (!homeViewModel.shouldRunInitialLocationCheck()) {
            if (!locationSafetyPreferences.useDeviceLocation) {
                homeViewModel.disableDeviceLocation()
            } else if (hasLocationPermission(context)) {
                homeViewModel.refreshLocation()
            }
            return@LaunchedEffect
        }

        if (locationSafetyPreferences.useDeviceLocation) {
            if (hasLocationPermission(context)) {
                homeViewModel.refreshLocation()
            } else {
                permissionLauncher.launch(LOCATION_PERMISSIONS)
            }
        } else {
            homeViewModel.disableDeviceLocation()
        }
    }

// Track connectivity changes and control the offline dialog.
    var startupConnectivityChecked by rememberSaveable {
        mutableStateOf(false)
    }

    var showStartupOfflineDialog by rememberSaveable {
        mutableStateOf(false)
    }

    var previousOnlineState by rememberSaveable {
        mutableStateOf<Boolean?>(null)
    }

    LaunchedEffect(connectivityState.isOnline) {

        val currentOnlineState = connectivityState.isOnline ?: return@LaunchedEffect

        // Wait until the initial connectivity state is available.

        if (!startupConnectivityChecked) {

            // Initial app launch: show the dialog if already offline.
            showStartupOfflineDialog = !currentOnlineState

            startupConnectivityChecked = true

        } else {

            // Show the same dialog when connectivity changes
            // from online to offline while the app is running.
            if (previousOnlineState == true && !currentOnlineState
            ) {
                showStartupOfflineDialog = true
            }
        }

        previousOnlineState = currentOnlineState
    }

    // Refresh dashboard data
    val refreshDashboard: () -> Unit = {
        if (isViewingSearchedLocation) {

            // Refresh weather for the currently searched city.
            selectedCoordinates?.let { coordinates ->
                windViewModel.fetchWind(
                    coordinates.lat,
                    coordinates.lon,
                    connectivityState.isOnline != false     // NEW third argument
                )
            }

        } else {

            // Refresh GPS location.
            if (hasLocationPermission(context)) {
                homeViewModel.refreshLocation()
            } else {
                permissionLauncher.launch(LOCATION_PERMISSIONS)
            }
        }
    }

    val locationSearchContent = remember {
        movableContentOf {
            LocationSearch(
                onLocationSelected = { location ->
                    homeViewModel.selectLocation(
                        name = location.name,
                        latitude = location.latitude,
                        longitude = location.longitude
                    )

                    isSearchMode = false
                },
                onSearchModeChange = { active ->
                    isSearchMode = active
                },
                isSearchMode = isSearchMode
            )
        }
    }

    // Main navigation drawer containing the app menu.
    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    Spacer(modifier = Modifier.height(24.dp))

                    Text(
                        text = "CycloneConnect",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(20.dp)
                    )

                    HorizontalDivider()

                    // Menu items are reusable composables.

                    DrawerItem("Home", Icons.Default.Home) {
                        scope.launch {
                            drawerState.close()
                            onNavigate(AppRoutes.HOME)
                        }
                    }

                    DrawerItem("My Profile", Icons.Default.Person) {
                        scope.launch {
                            drawerState.close()
                            onNavigate(AppRoutes.PROFILE)
                        }
                    }

                    DrawerItem("Volunteer", Icons.Default.VolunteerActivism) {
                        scope.launch {
                            drawerState.close()
                            onNavigate(AppRoutes.VOLUNTEER)
                        }
                    }

                    DrawerItem("Donate to verified charities", Icons.Default.Favorite) {
                        scope.launch {
                            drawerState.close()
                            onNavigate(AppRoutes.DONATE)
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    DrawerItem("Privacy", Icons.Default.PrivacyTip) {
                        scope.launch {
                            drawerState.close()
                            onNavigate(AppRoutes.PRIVACY)
                        }
                    }

                    DrawerItem("Help & Support", Icons.AutoMirrored.Filled.Help) {
                        scope.launch {
                            drawerState.close()
                            onNavigate(AppRoutes.HELP)
                        }
                    }

                    DrawerItem("Settings", Icons.Default.Settings) {
                        scope.launch {
                            drawerState.close()
                            onNavigate(AppRoutes.SETTINGS)
                        }
                    }

                    // Theme switcher.
                    // Separates the theme setting from the other drawer options.
                    HorizontalDivider(
                        modifier = Modifier.padding(top = 8.dp)
                    )

                    // Dark mode setting.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .padding(horizontal = 28.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {

                        // Dark mode icon.
                        Icon(
                            imageVector = Icons.Default.DarkMode,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp)
                        )

                        // Theme setting label.
                        Text(
                            text = "Dark Mode",
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 16.dp)
                        )

                        // Theme switch.
                        Switch(
                            checked = isDarkTheme,
                            onCheckedChange = onThemeChange
                        )
                    }

                    DrawerItem("About", Icons.Default.Info) {
                        scope.launch {
                            drawerState.close()
                            onNavigate(AppRoutes.ABOUT)
                        }
                    }
                }
            }
        }
    ) {

        if (showStartupOfflineDialog) {
            AlertDialog(
                onDismissRequest = {
                    showStartupOfflineDialog = false
                },
                icon = {
                    Icon(
                        imageVector = Icons.Default.WifiOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                },
                title = {
                    Text("You're offline")
                },
                text = {
                    Text(
                        "Internet connection is unavailable. " +
                                "CycloneConnect will display your previously " +
                                "saved weather data until you're connected again."
                    )
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            (context as? Activity)?.finish()
                        }
                    ) {
                        Text("Cancel")
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showStartupOfflineDialog = false
                        }
                    ) {
                        Text("Continue offline")
                    }
                },
                containerColor = MaterialTheme.colorScheme.surface
            )
        }

        Scaffold(

            topBar = {
                Column {
                    // Keep the status bar matching the app header.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .statusBarsPadding()
                    )

                    AppTopBar(
                        title = "CycloneConnect",
                        navigationIcon = {
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        drawerState.open()
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Menu,
                                    contentDescription = "Open menu"
                                )
                            }
                        },
                        actions = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                when (connectivityState.isOnline) {
                                    true -> {
                                        Surface(
                                            color = MaterialTheme.colorScheme.tertiaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = "ONLINE",
                                                modifier = Modifier.padding(
                                                    horizontal = 10.dp,
                                                    vertical = 5.dp
                                                ),
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }

                                    false -> {
                                        Surface(
                                            color = MaterialTheme.colorScheme.errorContainer,
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = "OFFLINE",
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(
                                                    horizontal = 10.dp,
                                                    vertical = 5.dp
                                                )
                                            )
                                        }
                                    }

                                    null -> Unit
                                }

                                Image(
                                    painter = painterResource(
                                        R.drawable.cyclone_connect_logo
                                    ),
                                    contentDescription = "CycloneConnect logo",
                                    // The splash logo lands here. Padding stays
                                    // outside so the flight ends on the artwork.
                                    modifier = Modifier
                                        .padding(horizontal = 8.dp)
                                        .then(logoModifier)
                                        .size(39.dp)
                                )
                            }
                        }
                    )
                }
            },

            containerColor = MaterialTheme.colorScheme.background
        ) { innerPadding ->

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isSearchMode) {

                    // Dedicated search screen. The app bar remains fixed.
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Search another location",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )

                            TextButton(
                                onClick = {
                                    keyboardController?.hide()
                                    focusManager.clearFocus()
                                    isSearchMode = false
                                }
                            ) {
                                Text("Cancel")
                            }
                        }

                        locationSearchContent()
                    }

                } else {

                    PullToRefreshBox(
                        isRefreshing = isDashboardRefreshing,
                        onRefresh = refreshDashboard,
                        modifier = Modifier.weight(1f)
                    ) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                horizontal = 16.dp,
                                vertical = 12.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            item {
                                SOSSection(
                                    onClick = { onNavigate(AppRoutes.EMERGENCY_HELP) },
                                    modifier = Modifier.padding(
                                        horizontal = 16.dp,
                                        vertical = 8.dp
                                    )
                                )
                            }

                            item {
                                LocationSection(
                                    state = locationState,
                                    onRequestPermission = {
                                        if (locationSafetyPreferences.useDeviceLocation) {
                                            permissionLauncher.launch(LOCATION_PERMISSIONS)
                                        }
                                    },
                                    onRetry = {
                                        if (locationSafetyPreferences.useDeviceLocation) {
                                            if (hasLocationPermission(context)) {
                                                homeViewModel.refreshLocation()
                                            } else {
                                                permissionLauncher.launch(LOCATION_PERMISSIONS)
                                            }
                                        }
                                    },
                                    onReturnToMyLocation = {
                                        if (locationSafetyPreferences.useDeviceLocation) {
                                            if (hasLocationPermission(context)) {
                                                homeViewModel.refreshLocation()
                                            } else {
                                                permissionLauncher.launch(LOCATION_PERMISSIONS)
                                            }
                                        }
                                    },
                                    isViewingSearchedLocation = isViewingSearchedLocation
                                )
                            }

                            item {
                                CycloneForecastCard(
                                    windData = windData,
                                    isLoading = isWindLoading,
                                    error = windError,
                                    localWindIntensity = localWindIntensity,
                                    isLiveData = isLiveData,
                                    lastUpdatedMillis = lastUpdatedMillis,
                                    onMapClick = {
                                        onNavigate(AppRoutes.MAP)
                                    }
                                )
                            }

                            item {
                                Column{
                                    Text(
                                        text = "Search for other locations",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.padding(bottom = 8.dp)
                                    )
                                    locationSearchContent()
                                }
                            }


                            item {
                                Column {
                                    Text(
                                        text = "Stay Connected",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.padding(bottom = 12.dp)
                                    )

                                    NewsCard(
                                        title = "Regional News Feed",
                                        description = "News and announcements from your area",
                                        icon = Icons.Default.Newspaper,
                                        onClick = {
                                            onNavigate(AppRoutes.REGIONAL_NEWS)
                                        }
                                    )

                                    Spacer(modifier = Modifier.height(12.dp))

                                    NewsCard(
                                        title = "Contacts",
                                        description = "Add, modify, delete your contacts",
                                        icon = Icons.Default.AddIcCall,
                                        onClick = {
                                            onNavigate(AppRoutes.CONTACTS)
                                        }
                                    )
                                }
                            }

                            item {
                                Spacer(modifier = Modifier.height(12.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
// <- end of HomeScreen

// --------------------------------------------------
// LOCATION SECTION
// Displays the user's current location.
// Actual GPS integration will be added later.
// --------------------------------------------------

@Composable
fun LocationSection(
    state: LocationUiState,
    onRequestPermission: () -> Unit,
    onRetry: () -> Unit,
    isViewingSearchedLocation: Boolean = false,
    onReturnToMyLocation: () -> Unit = {},
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)

        Column {
            Text(
                text = if (isViewingSearchedLocation) {
                    "VIEWING LOCATION"
                } else {
                    "YOUR LOCATION"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            when (state) {
                LocationUiState.Loading -> {
                    Text(
                        text = "Detecting location…",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                is LocationUiState.Found -> {
                    Text(
                        state.placeName ?: state.coords,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(state.coords, style = MaterialTheme.typography.bodySmall)
                    if (state.coastLabel != null && state.distanceKm != null) {
                        Text(
                            "Nearest coast: ${state.coastLabel} · ${state.distanceKm.roundToInt()} km",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (isViewingSearchedLocation) {
                        TextButton(
                            onClick = onReturnToMyLocation,
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MyLocation,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )

                            Spacer(modifier = Modifier.width(6.dp))

                            Text("Use my current location")
                        }
                    }
                }

                LocationUiState.Denied -> {
                    Text("Location permission needed", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = onRequestPermission, contentPadding = PaddingValues(0.dp)) {
                        Text("Allow location")
                    }
                }

                LocationUiState.Unavailable -> {
                    Text("Location not detected", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = onRetry, contentPadding = PaddingValues(0.dp)) {
                        Text("Try again")
                    }
                }

                LocationUiState.Disabled -> {
                    Text(
                        text = "Automatic location detection is off",
                        style = MaterialTheme.typography.titleMedium
                    )

                    Text(
                        text = "Turn on Use Device Location in Settings to detect your current location.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

// --------------------------------------------------
// CYCLONE FORECAST CARD
// Displays sample current and predicted conditions.
// --------------------------------------------------
@Composable
fun CycloneForecastCard(
    windData: WindResponse?,
    isLoading: Boolean,
    error: String?,
    localWindIntensity: String,
    isLiveData: Boolean?,
    lastUpdatedMillis: Long?,
    onMapClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        border = highContrastCardBorder(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            // CARD HEADER
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Weather & Cyclone",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Icon(
                    imageVector = Icons.Default.Cloud,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(23.dp)
                )
            }

            Text(
                text = "CURRENT CONDITIONS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Live / cached data indicator
            if (windData != null) {

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {

                    Surface(
                        color = if (isLiveData == true) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = if (isLiveData == true) {
                                "LIVE DATA"
                            } else {
                                "SAVED DATA"
                            },
                            modifier = Modifier.padding(
                                horizontal = 10.dp,
                                vertical = 5.dp
                            ),
                            color = if (isLiveData == true) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (lastUpdatedMillis != null) {
                        Text(
                            text = "Updated: ${formatSavedTimestamp(lastUpdatedMillis)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                // Same height as the LIVE/SAVED badge row
                SkeletonLine(
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier
                        .width(96.dp)
                        .padding(vertical = 4.dp)
                )
            }


            // WIND SPEED AND DIRECTION SIDE BY SIDE
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ForecastMetric(
                    title = "Wind speed",
                    value = when {
                        isLoading && windData == null -> "Loading..."
                        windData != null -> {
                            val speedKmh = windData.current.windSpeed
                            val speedKnots = speedKmh / 1.852

                            String.format(
                                Locale.US,
                                "%.1f km/h\n%.1f knots",
                                speedKmh,
                                speedKnots
                            )
                        }
                        else -> "--"
                    },
                    modifier = Modifier.weight(1f)
                )


                ForecastMetric(
                    title = "Wind direction",
                    value = when {
                        isLoading && windData == null -> "Loading..."
                        windData != null -> {
                            val degrees = windData.current.windDirection.roundToInt()
                            "$degrees° · ${getCompassDirection(degrees)}"
                        }
                        else -> "--"
                    },
                    modifier = Modifier.weight(1f)
                )

            }

            // FULL-WIDTH INTENSITY BOX WITH GUIDE
            IntensitySection(
                intensity = localWindIntensity
            )

            // Research-model horizons are shown as placeholders until the
            // trained model is connected to the Android app.
            PredictionHorizonSection(
                windData = windData,
                isLoading = isLoading
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Offline Map",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            // Small live MapLibre preview. Tapping it opens the full interactive map.
            Card(
                onClick = onMapClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp),
                shape = RoundedCornerShape(12.dp),
                border = highContrastCardBorder(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    CycloneMapPreview(modifier = Modifier.fillMaxSize())
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable { onMapClick() }
                    )
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Cyclone Map",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Tap to expand",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }



            // DATA SOURCE

            Text(
                text = buildString {
                    append("Wind data: Open-Meteo")
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )


            if (error != null) {
                Text(
                    text = "Unable to retrieve wind data.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}




// --------------------------------------------------
// REUSABLE FORECAST METRIC
// Used for wind speed and intensity values.
// --------------------------------------------------
@Composable
fun ForecastMetric(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .heightIn(min = 100.dp)
            .background(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(12.dp)
            )
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.Normal
            ),
            color = MaterialTheme.colorScheme.onSecondaryContainer
        )

        Text(
            text = value,
            minLines = 2,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onSecondaryContainer
        )
    }
}

fun getCompassDirection(degrees: Int): String {
    val directions = listOf(
        "N", "NE", "E", "SE",
        "S", "SW", "W", "NW"
    )

    val normalizedDegrees = ((degrees % 360) + 360) % 360
    val index = ((normalizedDegrees + 22.5) / 45).toInt() % 8

    return directions[index]
}

// --------------------------------------------------
// ACTION CARD
// Shared look for all tappable cards.
// --------------------------------------------------

// Shared look for everything that can be tapped: solid primary color,
// a drop shadow, and a small "press in" animation, so it never looks like a plain info card.
@Composable
fun ActionCard(
    shape: Shape,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val reduceAnimations = LocalReduceAnimations.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduceAnimations) 0.96f else 1f,
        label = "pressScale"
    )

    Card(
        onClick = onClick,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        shape = shape,
        border = highContrastCardBorder(),
        interactionSource = interactionSource,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 8.dp,
            pressedElevation = 2.dp
        ),
        content = content
    )
}

// Round badge behind the icon on tappable cards.
@Composable
private fun IconBadge(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .background(
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(26.dp)
        )
    }
}

// Reusable item displayed inside the navigation drawer.
@Composable
private fun DrawerItem(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    NavigationDrawerItem(
        label = { Text(text = title) },
        selected = false,
        onClick = onClick,
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = title
            )
        },
        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
    )
}

// Formats the last successful weather-data update time.
private fun formatSavedTimestamp(timestampMillis: Long): String {
    return SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(timestampMillis))
}


// --------------------------------------------------
// NEWS CARD
// Separates official alerts from general regional news.
// --------------------------------------------------
@Composable
fun NewsCard(
    title: String,
    description: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    ActionCard(
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(12.dp)
            ),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconBadge(icon)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Open"
            )
        }
    }
}

// --------------------------------------------------
// SOS SECTION
// A prominent emergency action.
// --------------------------------------------------
@Composable
fun SOSSection(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
            border = highContrastCardBorder(),
            shape = RoundedCornerShape(16.dp),
            elevation = ButtonDefaults.buttonElevation(
                defaultElevation = 10.dp,
                pressedElevation = 2.dp
            ),
            colors = ButtonDefaults.buttonColors(
                containerColor = emergencyRed,
                contentColor = onEmergencyRed
            )
        ) {
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "SOS - Emergency Services",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

// --------------------------------------------------
// INTENSITY SECTION AND WIND-SPEED REFERENCE
// --------------------------------------------------
@Composable
fun IntensitySection(intensity: String) {
    var expanded by remember { mutableStateOf(false) }
    val reduceAnimations = LocalReduceAnimations.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (expanded) Modifier else Modifier.heightIn(min = 84.dp))
            .background(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(12.dp)
            )
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .then(
                if (reduceAnimations) {
                    Modifier
                } else {
                    Modifier.animateContentSize()
                }
            )
    ) {
        Text(
            text = "Intensity",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = intensity,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            TextButton(
                onClick = { expanded = !expanded },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            ) {
                Text(
                    text = if (expanded) "Hide ↑" else "Guide ↓",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
        AnimatedVisibility(
            visible = expanded,
            enter = if (reduceAnimations) {
                EnterTransition.None
            } else {
                fadeIn()
            },
            exit = if (reduceAnimations) {
                ExitTransition.None
            } else {
                fadeOut()
            }
        ) {
            IntensityGuideTable()
        }
    }
}

@Composable
fun IntensityGuideTable() {
    val intensityRows = listOf(
        Triple("< 17 kt", "< 31.5 km/h", "Below Depression threshold"),
        Triple("17–27 kt", "31.5–50.0 km/h", "Depression (D)"),
        Triple("28–33 kt", "51.9–61.1 km/h", "Deep Depression (DD)"),
        Triple("34–47 kt", "63.0–87.0 km/h", "Cyclonic Storm (CS)"),
        Triple("48–63 kt", "88.9–116.7 km/h", "Severe Cyclonic Storm (SCS)"),
        Triple("64–89 kt", "118.5–164.8 km/h", "Very Severe Cyclonic Storm (VSCS)"),
        Triple("90–119 kt", "166.7–220.4 km/h", "Extremely Severe Cyclonic Storm (ESCS)"),
        Triple("≥ 120 kt", "≥ 222.2 km/h", "Super Cyclonic Storm (SuCS)")
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            text = "Wind speed reference",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSecondaryContainer
        )
        intensityRows.forEach { row ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = row.first,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = row.second,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Text(
                    text = row.third,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
    }
}


@Composable
private fun PredictionHorizonSection(
    windData: WindResponse?,
    isLoading: Boolean
) {
    val currentKmh = windData?.current?.windSpeed
    val shape = RoundedCornerShape(14.dp)
    val horizons = listOf(3, 6, 9)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Wind speed forecast",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.secondaryContainer, shape)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
        ) {
            horizons.forEachIndexed { index, hours ->
                if (index > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
                HorizonRow(
                    hours = hours,
                    forecast = windData?.forecastAt(hours),
                    currentKmh = currentKmh,
                    isLoading = isLoading && windData == null
                )
            }
        }
    }
}

@Composable
private fun HorizonRow(
    hours: Int,
    forecast: HorizonForecast?,
    currentKmh: Double?,
    isLoading: Boolean,
    modifier: Modifier = Modifier
) {
    val textColor = MaterialTheme.colorScheme.onSecondaryContainer
    val knots = forecast?.let { it.speedKmh / 1.852 }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // LEFT: horizon + clock time
        Column(modifier = Modifier.width(56.dp)) {
            Text(
                text = "+${hours}h",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = textColor
            )
            Text(
                text = forecast?.timeLabel ?: " ",
                style = MaterialTheme.typography.labelSmall,
                color = textColor.copy(alpha = 0.65f)
            )
        }

        if (forecast != null && knots != null) {

            // MIDDLE: value + km/h + gauge
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(
                                SpanStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            ) {
                                append(String.format(Locale.US, "%.1f", knots))
                            }
                            withStyle(SpanStyle(fontSize = 13.sp)) { append(" kt") }
                        },
                        color = textColor
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = String.format(Locale.US, "%.1f km/h", forecast.speedKmh),
                        modifier = Modifier.padding(bottom = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = textColor.copy(alpha = 0.65f)
                    )
                }

                // Gauge: full bar = 34 kt (cyclonic storm threshold)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(textColor.copy(alpha = 0.15f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth((knots / 34.0).toFloat().coerceIn(0.04f, 1f))
                            .background(severityColor(knots))
                    )
                }
            }

            // RIGHT: trend vs now
            if (currentKmh != null) {
                val deltaKnots = (forecast.speedKmh - currentKmh) / 1.852
                val (icon, tint) = when {
                    deltaKnots > 0.3 ->
                        Icons.Default.ArrowUpward to MaterialTheme.colorScheme.error
                    deltaKnots < -0.3 ->
                        Icons.Default.ArrowDownward to Color(0xFF66BB6A)
                    else ->
                        Icons.Default.Remove to textColor.copy(alpha = 0.6f)
                }
                Row(
                    modifier = Modifier.width(64.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = String.format(
                            Locale.US, "%.1f", abs(deltaKnots)
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = tint
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(64.dp))
            }

        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isLoading) {
                    SkeletonLine(
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp),
                        modifier = Modifier.fillMaxWidth(0.6f)
                    )
                } else {
                    Text(
                        text = "--",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp),
                        color = textColor
                    )
                }
                // Space taken by the gauge
                Spacer(modifier = Modifier.height(5.dp))
            }
            // Space taken by the trend column
            Spacer(modifier = Modifier.width(64.dp))
        }
    }
}

// Accent color that follows the IMD intensity scale (knots).
private fun severityColor(knots: Double): Color = when {
    knots < 17 -> Color(0xFF66BB6A)   // below depression
    knots < 34 -> Color(0xFFFFEE58)   // D / DD
    knots < 48 -> Color(0xFFFFB74D)   // CS
    knots < 64 -> Color(0xFFFF7043)   // SCS
    else -> Color(0xFFE53935)         // VSCS and above
}