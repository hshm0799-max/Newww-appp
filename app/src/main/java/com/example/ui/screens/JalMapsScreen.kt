package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.location.Geocoder
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ElectricCar
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Traffic
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.data.JalMapsEngine
import com.example.data.MapLayerMode
import com.example.data.MapPoint
import com.example.data.RideBooking
import com.example.data.RideStatus
import com.example.data.RideVehicleType
import com.example.data.SavedPlaceLabel
import com.example.ui.JalMapsSnapshot
import com.example.ui.JalMapsViewModel
import com.example.ui.UiState
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private enum class JalMapsPanelTab(val label: String) {
    RIDE("Ride"),
    SAVED("Saved"),
    TRIPS("Trips")
}

private fun vehicleIcon(type: RideVehicleType): ImageVector = when (type) {
    RideVehicleType.BIKE -> Icons.Filled.TwoWheeler
    RideVehicleType.AUTO -> Icons.Filled.LocalTaxi
    RideVehicleType.MINI -> Icons.Filled.DirectionsCar
    RideVehicleType.SEDAN -> Icons.Filled.DirectionsCar
    RideVehicleType.EV_CAB -> Icons.Filled.ElectricCar
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JalMapsScreen(
    viewModel: JalMapsViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsState()
    val isBusy by viewModel.isBusy.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.events.collect { snackbarHostState.showSnackbar(it) }
    }

    val snapshot = (uiState as? UiState.Success)?.data ?: JalMapsSnapshot()
    val hasMapsKey = remember { JalMapsEngine.hasValidMapsApiKey(BuildConfig.MAPS_API_KEY) }

    var mapLayer by remember { mutableStateOf(MapLayerMode.HYBRID) }
    var trafficEnabled by remember { mutableStateOf(true) }
    var buildingsEnabled by remember { mutableStateOf(true) }
    var pickup by remember { mutableStateOf(JalMapsEngine.defaultCenter) }
    var drop by remember { mutableStateOf(JalMapsEngine.defaultDrop) }
    var selectedVehicle by remember { mutableStateOf(RideVehicleType.BIKE) }
    var applyPointsDiscount by remember { mutableStateOf(true) }
    var panelTab by remember { mutableStateOf(JalMapsPanelTab.RIDE) }

    var showLayersSheet by remember { mutableStateOf(false) }
    var showSavePlaceSheet by remember { mutableStateOf(false) }
    var pickerTarget by remember { mutableStateOf<String?>(null) } // "PICKUP" or "DROP"

    val estimate = remember(pickup, drop, selectedVehicle, snapshot.walletPoints, applyPointsDiscount) {
        JalMapsEngine.estimateRide(selectedVehicle, pickup, drop, snapshot.walletPoints, applyPointsDiscount)
    }
    val activeRide = remember(snapshot.rides) {
        snapshot.rides.firstOrNull { !RideStatus.fromRaw(it.status).isTerminal }
    }

    val hasLocationPerm = remember {
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }
    var locationGranted by remember { mutableStateOf(hasLocationPerm) }

    val locPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val ok = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        locationGranted = ok
        if (ok) {
            fetchCurrentGpsLocation(
                context = context,
                onSuccess = { point ->
                    pickup = point
                    scope.launch { snackbarHostState.showSnackbar("Pickup set to live GPS location!") }
                },
                onError = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
            )
        } else {
            scope.launch { snackbarHostState.showSnackbar("Location permission denied. Pick a place from search.") }
        }
    }

    val cameraState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(LatLng(pickup.lat, pickup.lng), 13.5f)
    }

    LaunchedEffect(pickup, drop) {
        if (hasMapsKey) {
            val midLat = (pickup.lat + drop.lat) / 2.0
            val midLng = (pickup.lng + drop.lng) / 2.0
            runCatching {
                cameraState.animate(CameraUpdateFactory.newLatLngZoom(LatLng(midLat, midLng), 13f))
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { _ ->
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Full-Bleed Map Area (~50% screen height)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.50f)
            ) {
                if (hasMapsKey) {
                    val gMapType = when (mapLayer) {
                        MapLayerMode.NORMAL -> MapType.NORMAL
                        MapLayerMode.SATELLITE -> MapType.SATELLITE
                        MapLayerMode.HYBRID -> MapType.HYBRID
                        MapLayerMode.TERRAIN -> MapType.TERRAIN
                    }
                    GoogleMap(
                        modifier = Modifier.fillMaxSize(),
                        cameraPositionState = cameraState,
                        properties = MapProperties(
                            mapType = gMapType,
                            isTrafficEnabled = trafficEnabled,
                            isBuildingEnabled = buildingsEnabled,
                            isIndoorEnabled = true,
                            isMyLocationEnabled = locationGranted
                        ),
                        uiSettings = MapUiSettings(
                            compassEnabled = true,
                            zoomControlsEnabled = false,
                            myLocationButtonEnabled = false,
                            mapToolbarEnabled = true
                        ),
                        onMapClick = { latLng ->
                            drop = MapPoint(
                                label = "Pinned Destination",
                                address = JalMapsEngine.formatCoords(latLng.latitude, latLng.longitude),
                                lat = latLng.latitude,
                                lng = latLng.longitude
                            )
                        }
                    ) {
                        Marker(
                            state = MarkerState(position = LatLng(pickup.lat, pickup.lng)),
                            title = "Pickup: ${pickup.label}",
                            snippet = pickup.address,
                            icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)
                        )
                        Marker(
                            state = MarkerState(position = LatLng(drop.lat, drop.lng)),
                            title = "Drop: ${drop.label}",
                            snippet = drop.address,
                            icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)
                        )
                        Polyline(
                            points = listOf(LatLng(pickup.lat, pickup.lng), LatLng(drop.lat, drop.lng)),
                            color = MaterialTheme.colorScheme.primary,
                            width = 12f
                        )
                    }
                } else {
                    InteractiveSatellitePreviewCanvas(
                        mapLayer = mapLayer,
                        trafficEnabled = trafficEnabled,
                        pickup = pickup,
                        drop = drop,
                        distanceKm = estimate.distanceKm,
                        etaMins = estimate.etaMins,
                        onTapMapPoint = { dLat, dLng ->
                            drop = drop.copy(
                                label = "Pinned Spot",
                                address = JalMapsEngine.formatCoords(pickup.lat + dLat, pickup.lng + dLng),
                                lat = (pickup.lat + dLat).coerceIn(-89.0, 89.0),
                                lng = (pickup.lng + dLng).coerceIn(-179.0, 179.0)
                            )
                        }
                    )
                }

                // Floating Top Pickup/Drop Card
                Card(
                    shape = RoundedCornerShape(18.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("jalmaps_back_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { pickerTarget = "PICKUP" }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                    .testTag("jalmaps_pickup_selector")
                            ) {
                                Text("PICKUP", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                Text(pickup.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(
                                onClick = {
                                    val tmp = pickup
                                    pickup = drop
                                    drop = tmp
                                },
                                modifier = Modifier.testTag("jalmaps_swap_button")
                            ) {
                                Icon(Icons.Filled.SwapVert, contentDescription = "Swap pickup and drop")
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { openInGoogleMapsDirections(context, pickup, drop, selectedVehicle) },
                                modifier = Modifier.testTag("jalmaps_open_google_maps_dir")
                            ) {
                                Icon(Icons.Filled.Directions, contentDescription = "Open directions in Google Maps", tint = MaterialTheme.colorScheme.error)
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { pickerTarget = "DROP" }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                    .testTag("jalmaps_drop_selector")
                            ) {
                                Text("DROP DESTINATION", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                                Text(drop.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(
                                onClick = { openInGoogleMapsPlace(context, drop.lat, drop.lng, drop.label) },
                                modifier = Modifier.testTag("jalmaps_open_external_button")
                            ) {
                                Icon(Icons.Filled.OpenInNew, contentDescription = "Open location in Google Maps")
                            }
                        }
                    }
                }

                // Floating Right Map Controls Column (Layers, GPS, Share, Save)
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MapControlFab(Icons.Filled.Layers, "Map layers & satellite", "jalmaps_layers_button") {
                        showLayersSheet = true
                    }
                    MapControlFab(Icons.Filled.BookmarkAdd, "Save drop location", "jalmaps_save_place_fab") {
                        showSavePlaceSheet = true
                    }
                    MapControlFab(Icons.Filled.Share, "Share location", "jalmaps_share_location_fab") {
                        shareMapLocation(context, drop)
                    }
                    MapControlFab(Icons.Filled.MyLocation, "Use live GPS", "jalmaps_gps_button") {
                        if (locationGranted) {
                            fetchCurrentGpsLocation(
                                context = context,
                                onSuccess = { pt ->
                                    pickup = pt
                                    scope.launch { snackbarHostState.showSnackbar("Updated to live GPS!") }
                                },
                                onError = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                        } else {
                            locPermLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    }
                }
            }

            // Bottom Rapido / Ola / Uber Control Sheet
            Surface(
                tonalElevation = 4.dp,
                shadowElevation = 10.dp,
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.50f)
                    .navigationBarsPadding()
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    TabRow(selectedTabIndex = panelTab.ordinal) {
                        JalMapsPanelTab.entries.forEach { tab ->
                            Tab(
                                selected = panelTab == tab,
                                onClick = { panelTab = tab },
                                text = { Text(tab.label, fontWeight = FontWeight.Bold) },
                                modifier = Modifier.testTag("jalmaps_tab_${tab.name.lowercase()}")
                            )
                        }
                    }

                    when (panelTab) {
                        JalMapsPanelTab.RIDE -> RideBookingPanel(
                            activeRide = activeRide,
                            pickup = pickup,
                            drop = drop,
                            selectedVehicle = selectedVehicle,
                            walletPoints = snapshot.walletPoints,
                            applyPointsDiscount = applyPointsDiscount,
                            estimate = estimate,
                            isBusy = isBusy,
                            onSelectVehicle = { selectedVehicle = it },
                            onTogglePoints = { applyPointsDiscount = it },
                            onBookRide = {
                                viewModel.bookRide(estimate, pickup, drop) {}
                            },
                            onAdvanceRide = { viewModel.advanceRideStatus(it) },
                            onCancelRide = { viewModel.cancelRide(it) },
                            onOpenGoogleNav = { p, d, v -> openInGoogleMapsDirections(context, p, d, v) }
                        )
                        JalMapsPanelTab.SAVED -> SavedPlacesPanel(
                            places = snapshot.savedPlaces,
                            onSetDrop = { pt ->
                                drop = pt
                                panelTab = JalMapsPanelTab.RIDE
                            },
                            onOpenExternal = { pt -> openInGoogleMapsPlace(context, pt.lat, pt.lng, pt.label) },
                            onDelete = { viewModel.deletePlace(it) },
                            onAddNew = { showSavePlaceSheet = true }
                        )
                        JalMapsPanelTab.TRIPS -> TripsHistoryPanel(
                            rides = snapshot.rides,
                            onOpenExternal = { r ->
                                openInGoogleMapsDirections(
                                    context,
                                    MapPoint(r.pickupLabel, r.pickupLabel, r.pickupLat, r.pickupLng),
                                    MapPoint(r.dropLabel, r.dropLabel, r.dropLat, r.dropLng),
                                    RideVehicleType.fromRaw(r.vehicleType)
                                )
                            },
                            onCancelRide = { viewModel.cancelRide(it) }
                        )
                    }
                }
            }
        }
    }

    // Satellite & Layers Sheet
    if (showLayersSheet) {
        ModalBottomSheet(onDismissRequest = { showLayersSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Google Map Type & Layers", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MapLayerMode.entries.forEach { mode ->
                        FilterChip(
                            selected = mapLayer == mode,
                            onClick = { mapLayer = mode },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("jalmaps_layer_${mode.name.lowercase()}")
                        )
                    }
                }
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.Traffic, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Live Traffic Overlay", style = MaterialTheme.typography.bodyLarge)
                    }
                    Switch(checked = trafficEnabled, onCheckedChange = { trafficEnabled = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("3D Buildings", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = buildingsEnabled, onCheckedChange = { buildingsEnabled = it })
                }
            }
        }
    }

    // Place Search Picker Sheet (Real Android Geocoder + Landmarks + Saved Places)
    pickerTarget?.let { target ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var searchText by remember { mutableStateOf("") }
        var geoResults by remember { mutableStateOf<List<MapPoint>>(emptyList()) }
        ModalBottomSheet(onDismissRequest = { pickerTarget = null }, sheetState = sheetState) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (target == "PICKUP") "Choose Pickup Point" else "Where to?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    placeholder = { Text("Search address, city, airport, hotel...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        TextButton(onClick = {
                            if (searchText.trim().length >= 3) {
                                scope.launch {
                                    val found = withContext(Dispatchers.IO) {
                                        runCatching {
                                            @Suppress("DEPRECATION")
                                            Geocoder(context, Locale.getDefault())
                                                .getFromLocationName(searchText.trim(), 4)
                                                ?.map {
                                                    MapPoint(
                                                        label = it.featureName ?: searchText.trim(),
                                                        address = it.getAddressLine(0) ?: searchText.trim(),
                                                        lat = it.latitude,
                                                        lng = it.longitude
                                                    )
                                                }.orEmpty()
                                        }.getOrDefault(emptyList())
                                    }
                                    geoResults = found
                                }
                            }
                        }) { Text("Find") }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                val q = searchText.trim().lowercase()
                val matches = (geoResults + JalMapsEngine.presetPlaces.filter {
                    q.isEmpty() || it.label.lowercase().contains(q) || it.address.lowercase().contains(q)
                }).distinctBy { "${it.label}_${it.lat}" }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(matches) { pt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    if (target == "PICKUP") pickup = pt else drop = pt
                                    pickerTarget = null
                                }
                                .padding(vertical = 10.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pt.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(pt.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }

    // Save Place Sheet
    if (showSavePlaceSheet) {
        var placeTitle by remember(drop) { mutableStateOf(drop.label) }
        var placeLabel by remember { mutableStateOf(SavedPlaceLabel.HOME) }
        ModalBottomSheet(onDismissRequest = { showSavePlaceSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Save Place to JalMaps", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = placeTitle,
                    onValueChange = { if (it.length <= 60) placeTitle = it },
                    label = { Text("Place Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(drop.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SavedPlaceLabel.entries.forEach { l ->
                        FilterChip(selected = placeLabel == l, onClick = { placeLabel = l }, label = { Text(l.label) })
                    }
                }
                Button(
                    onClick = {
                        viewModel.savePlace(placeLabel, placeTitle, drop.address, drop.lat, drop.lng) {
                            showSavePlaceSheet = false
                        }
                    },
                    enabled = placeTitle.trim().isNotEmpty() && !isBusy,
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) { Text("Save Place", fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun MapControlFab(
    icon: ImageVector,
    description: String,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        shadowElevation = 4.dp,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun RideBookingPanel(
    activeRide: RideBooking?,
    pickup: MapPoint,
    drop: MapPoint,
    selectedVehicle: RideVehicleType,
    walletPoints: Int,
    applyPointsDiscount: Boolean,
    estimate: com.example.data.RideFareEstimate,
    isBusy: Boolean,
    onSelectVehicle: (RideVehicleType) -> Unit,
    onTogglePoints: (Boolean) -> Unit,
    onBookRide: () -> Unit,
    onAdvanceRide: (RideBooking) -> Unit,
    onCancelRide: (RideBooking) -> Unit,
    onOpenGoogleNav: (MapPoint, MapPoint, RideVehicleType) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (activeRide != null) {
            val st = RideStatus.fromRaw(activeRide.status)
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("${activeRide.rideCode} • ${st.label}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "${RideVehicleType.fromRaw(activeRide.vehicleType).title} • ₹${activeRide.finalFareInr}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (activeRide.driverName.isNotBlank()) {
                                Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surface) {
                                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                                        Text(activeRide.driverName, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        Text(activeRide.vehicleNo, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                        val progress = when (st) {
                            RideStatus.SEARCHING -> 0.2f
                            RideStatus.DRIVER_ASSIGNED -> 0.45f
                            RideStatus.ARRIVING -> 0.7f
                            RideStatus.ON_TRIP -> 0.9f
                            else -> 1f
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp))
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onAdvanceRide(activeRide) },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) { Text(if (st == RideStatus.ON_TRIP) "Finish Trip" else "Next Status") }
                            OutlinedButton(
                                onClick = {
                                    onOpenGoogleNav(
                                        MapPoint(activeRide.pickupLabel, activeRide.pickupLabel, activeRide.pickupLat, activeRide.pickupLng),
                                        MapPoint(activeRide.dropLabel, activeRide.dropLabel, activeRide.dropLat, activeRide.dropLng),
                                        RideVehicleType.fromRaw(activeRide.vehicleType)
                                    )
                                },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Filled.Navigation, contentDescription = "Open Google Maps", modifier = Modifier.size(18.dp))
                            }
                        }
                        if (st != RideStatus.ON_TRIP) {
                            TextButton(
                                onClick = { onCancelRide(activeRide) },
                                modifier = Modifier.align(Alignment.End)
                            ) { Text("Cancel & Refund Points", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RideVehicleType.entries.forEach { v ->
                    val est = JalMapsEngine.estimateRide(v, pickup, drop, walletPoints, applyPointsDiscount)
                    val selected = v == selectedVehicle
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            if (selected) 2.dp else 1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .width(126.dp)
                            .clickable { onSelectVehicle(v) }
                            .testTag("jalmaps_vehicle_${v.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(vehicleIcon(v), contentDescription = v.title, tint = MaterialTheme.colorScheme.primary)
                            Text(v.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text("${est.etaMins} min • ${est.distanceKm} km", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("₹${est.finalFareInr}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.tertiaryContainer)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.size(18.dp))
                    Text(
                        text = if (estimate.maxUsablePoints > 0) "Reel pts: save ₹${estimate.maxUsablePoints / 2}" else "Earn Reel pts for up to 50% off",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
                Switch(
                    checked = applyPointsDiscount && estimate.maxUsablePoints > 0,
                    onCheckedChange = onTogglePoints,
                    enabled = estimate.maxUsablePoints > 0
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onBookRide,
                    enabled = !isBusy && activeRide == null,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary
                    ),
                    modifier = Modifier.weight(1f).height(50.dp).testTag("jalmaps_book_ride_button")
                ) {
                    Text(
                        text = if (activeRide != null) "Ride Active" else "Book ${selectedVehicle.title} • ₹${estimate.finalFareInr}",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
                OutlinedButton(
                    onClick = { onOpenGoogleNav(pickup, drop, selectedVehicle) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(50.dp).testTag("jalmaps_navigate_button")
                ) {
                    Icon(Icons.Filled.Navigation, contentDescription = "Open Google Maps navigation")
                }
            }
        }
    }
}

@Composable
private fun SavedPlacesPanel(
    places: List<com.example.data.SavedPlace>,
    onSetDrop: (MapPoint) -> Unit,
    onOpenExternal: (MapPoint) -> Unit,
    onDelete: (String) -> Unit,
    onAddNew: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            OutlinedButton(onClick = onAddNew, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                Icon(Icons.Filled.BookmarkAdd, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save Current Drop Location")
            }
        }
        if (places.isEmpty()) {
            item {
                Text(
                    "Save your Home, Hotel, or Work addresses for one-tap ride booking and Google Maps opening.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(8.dp)
                )
            }
        } else {
            items(places, key = { it.id }) { p ->
                val icon = when (SavedPlaceLabel.fromRaw(p.label)) {
                    SavedPlaceLabel.HOME -> Icons.Filled.Home
                    SavedPlaceLabel.HOTEL -> Icons.Filled.Hotel
                    SavedPlaceLabel.WORK -> Icons.Filled.Work
                    SavedPlaceLabel.FAVORITE -> Icons.Filled.LocationOn
                }
                val pt = MapPoint(p.title, p.address, p.lat, p.lng)
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth().clickable { onSetDrop(pt) }
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(p.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(p.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { onOpenExternal(pt) }) {
                            Icon(Icons.Filled.OpenInNew, contentDescription = "Open in Google Maps")
                        }
                        IconButton(onClick = { onDelete(p.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete saved place", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TripsHistoryPanel(
    rides: List<RideBooking>,
    onOpenExternal: (RideBooking) -> Unit,
    onCancelRide: (RideBooking) -> Unit
) {
    if (rides.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
                "No rides booked yet. Pick a destination and tap Book Bike / Auto / Cab!",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(rides, key = { it.id }) { r ->
            val st = RideStatus.fromRaw(r.status)
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(vehicleIcon(RideVehicleType.fromRaw(r.vehicleType)), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${r.rideCode} • ${st.label}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("${r.pickupLabel} → ${r.dropLabel}", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("₹${r.finalFareInr} • ${r.distanceKm} km", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { onOpenExternal(r) }) {
                        Icon(Icons.Filled.OpenInNew, contentDescription = "Open route in Google Maps")
                    }
                    if (!st.isTerminal) {
                        TextButton(onClick = { onCancelRide(r) }) { Text("Cancel", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
    }
}
