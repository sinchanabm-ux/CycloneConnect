package com.example.cycloneconnect.ui.screens

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onNavigate: (String) -> Unit,
    isDarkTheme: Boolean,
    onThemeChange: (Boolean) -> Unit,
    connectivityState: ConnectivityState
) {

    // Controls whether the navigation drawer is open or closed.
    val drawerState = rememberDrawerState(
        initialValue = DrawerValue.Closed
    )

    // Allows us to open and close the drawer using coroutines.
    val scope = rememberCoroutineScope()

    val context = LocalContext.current

    val windViewModel: WindViewModel = viewModel()
    val homeViewModel: HomeViewModel = viewModel()

    val listState = rememberLazyListState()

    var isSearchMode by rememberSaveable {
        mutableStateOf(false)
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
        if (connectivityState.isOnline != null) {
            selectedCoordinates?.let { fix ->
                windViewModel.fetchWind(fix.lat, fix.lon)
            }
        }
    }

    // Handle Android location permissions
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.any { it }) {
            homeViewModel.refreshLocation()
        } else {
            homeViewModel.onPermissionDenied()
        }
    }

    // Initial location check
    LaunchedEffect(Unit) {
        if (hasLocationPermission(context)) {
            homeViewModel.refreshLocation()
        } else {
            permissionLauncher.launch(LOCATION_PERMISSIONS)
        }
    }

    // Show the offline warning only once when the app starts.
    var startupConnectivityChecked by rememberSaveable {
        mutableStateOf(false)
    }

    var showStartupOfflineDialog by rememberSaveable {
        mutableStateOf(false)
    }

    LaunchedEffect(connectivityState.isOnline) {
        if (!startupConnectivityChecked &&
            connectivityState.isOnline != null
        ) {
            showStartupOfflineDialog =
                connectivityState.isOnline == false

            startupConnectivityChecked = true
        }
    }

    // Refresh dashboard data
    val refreshDashboard: () -> Unit = {
        if (isViewingSearchedLocation) {

            // Refresh weather for the currently searched city.
            selectedCoordinates?.let { coordinates ->
                windViewModel.fetchWind(
                    coordinates.lat,
                    coordinates.lon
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
                                    modifier = Modifier
                                        .size(55.dp)
                                        .padding(start = 8.dp, end = 8.dp)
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
                                    onClick = { onNavigate(AppRoutes.SOS) },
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
                                        permissionLauncher.launch(LOCATION_PERMISSIONS)
                                    },
                                    onRetry = {
                                        homeViewModel.refreshLocation()
                                    },
                                    isViewingSearchedLocation = isViewingSearchedLocation,
                                    onReturnToMyLocation = {
                                        homeViewModel.refreshLocation()
                                    }
                                )
                            }

                            item {
                                CycloneForecastCard(
                                    windData = windData,
                                    isLoading = isWindLoading,
                                    error = windError,
                                    localWindIntensity = localWindIntensity,
                                    isLiveData = isLiveData,
                                    lastUpdatedMillis = lastUpdatedMillis
                                )
                            }

                            item {
                                locationSearchContent()
                            }

                            item {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    // Section heading
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = "Stay Connected",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold
                                        )

                                        Text(
                                            text = "News, updates and important contacts",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    // Action cards
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {

                                        // REGIONAL NEWS CARD
                                        Card(
                                            onClick = {
                                                onNavigate(AppRoutes.REGIONAL_NEWS)
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 145.dp),
                                            shape = RoundedCornerShape(18.dp),
                                            colors = CardDefaults.cardColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceTint,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ),
                                            elevation = CardDefaults.cardElevation(
                                                defaultElevation = 8.dp,
                                                pressedElevation = 12.dp,
                                                focusedElevation = 10.dp,
                                                hoveredElevation = 10.dp
                                            )
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(9.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Newspaper,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(28.dp)
                                                )

                                                Text(
                                                    text = "Regional News",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimary
                                                )

                                                Text(
                                                    text = "Explore local news and cyclone updates",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onPrimary.copy(
                                                        alpha = 0.8f
                                                    )
                                                )

                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.End
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                        contentDescription = "Open Regional News",
                                                        tint = MaterialTheme.colorScheme.onPrimary,
                                                        modifier = Modifier.size(24.dp)
                                                    )
                                                }
                                            }
                                        }

                                        // CONTACTS CARD
                                        Card(
                                            onClick = {
                                                onNavigate(AppRoutes.CONTACTS)
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 145.dp),
                                            shape = RoundedCornerShape(16.dp),
                                            colors = CardDefaults.cardColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceTint,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ),
                                            elevation = CardDefaults.cardElevation(
                                                defaultElevation = 8.dp,
                                                pressedElevation = 12.dp,
                                                focusedElevation = 10.dp,
                                                hoveredElevation = 10.dp
                                            )
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(9.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.AddIcCall,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(28.dp)
                                                )

                                                Text(
                                                    text = "Contacts",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimary
                                                )

                                                Text(
                                                    text = "Manage your emergency contacts",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onPrimary.copy(
                                                        alpha = 0.8f
                                                    )
                                                )

                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.End
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                        contentDescription = "Open Contacts",
                                                        tint = MaterialTheme.colorScheme.onPrimary,
                                                        modifier = Modifier.size(24.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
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
    onReturnToMyLocation: () -> Unit = {}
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
    lastUpdatedMillis: Long?
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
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
            }


            // WIND SPEED AND DIRECTION SIDE BY SIDE
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ForecastMetric(
                    title = "Wind speed",
                    value = when {
                        isLoading -> "Loading..."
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

            // MAP PLACEHOLDER
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
                    .background(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Map,
                        contentDescription = "Map placeholder",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp)
                    )

                    Text(
                        text = "Cyclone Map",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text(
                        text = "Map integration coming soon",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                text = "SOS - Emergency Help",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}


// --------------------------------------------------
// DRAWER ITEM
// Reusable navigation drawer menu item.
// --------------------------------------------------

@Composable
fun DrawerItem(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    NavigationDrawerItem(
        label = {
            Text(title)
        },
        selected = false,
        onClick = onClick,
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = null
            )
        },
        modifier = Modifier.padding(
            NavigationDrawerItemDefaults.ItemPadding
        )
    )
}



@Composable
fun IntensitySection(intensity: String) {
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (expanded) Modifier else Modifier.heightIn(min = 84.dp)
            )
            .background(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .animateContentSize()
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
                contentPadding = PaddingValues(
                    horizontal = 8.dp,
                    vertical = 0.dp
                )
            ) {
                Text(
                    text = if (expanded) "Hide ↑" else "Guide ↓",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        AnimatedVisibility(visible = expanded) {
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
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant
        )

        Text(
            text = "Wind speed reference",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSecondaryContainer
        )

        intensityRows.forEachIndexed { index, row ->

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
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }

            if (index != intensityRows.lastIndex) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(
                        alpha = 0.6f
                    )
                )
            }
        }

        Text(
            text = "Reference: IMD intensity categories. km/h values are approximate conversions from knots.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
fun formatSavedTimestamp(timestamp: Long): String {
    val formatter = SimpleDateFormat(
        "dd MMM yyyy, h:mm a",
        Locale.getDefault()
    )

    return formatter.format(Date(timestamp))
}