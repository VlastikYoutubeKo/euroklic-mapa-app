package cz.euroklicmapa.ui.screens

import cz.euroklicmapa.util.t
import androidx.compose.foundation.background
import cz.euroklicmapa.ui.theme.VariantStatusBar
import cz.euroklicmapa.ui.theme.variantFabModifier
import cz.euroklicmapa.ui.theme.variantFabElevation

import cz.euroklicmapa.ui.theme.contrastBorder
import android.Manifest
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.material3.rememberStandardBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import cz.euroklicmapa.EuroklicApplication
import cz.euroklicmapa.data.auth.AuthState
import cz.euroklicmapa.ui.components.DataFreshnessBanner
import cz.euroklicmapa.ui.components.LoginDialog
import cz.euroklicmapa.ui.components.PlaceCard
import cz.euroklicmapa.ui.components.SourceBadge
import cz.euroklicmapa.ui.components.StatusBadge
import cz.euroklicmapa.ui.map.CameraPos
import cz.euroklicmapa.ui.map.EuroklicMap
import cz.euroklicmapa.ui.map.MapMarker
import cz.euroklicmapa.ui.map.OfflineDownloadResult
import cz.euroklicmapa.ui.map.startOfflineDownload
import cz.euroklicmapa.ui.theme.EuroklicTheme
import cz.euroklicmapa.ui.viewmodel.MapViewModel
import cz.euroklicmapa.ui.viewmodel.MapViewModelFactory
import cz.euroklicmapa.ui.viewmodel.NearestResult
import cz.euroklicmapa.ui.viewmodel.PlaceCategory
import cz.euroklicmapa.ui.viewmodel.PlaceListItem
import cz.euroklicmapa.util.PlaceStatus
import cz.euroklicmapa.util.distanceBetween
import cz.euroklicmapa.util.formatDistance
import cz.euroklicmapa.util.formatWalkingTime
import cz.euroklicmapa.util.launchNavigation
import cz.euroklicmapa.util.openUrl
import cz.euroklicmapa.util.placesCount
import kotlinx.coroutines.launch
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView

@OptIn(ExperimentalPermissionsApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    onMarkerClick: (String, String) -> Unit,
    onAddPlace: () -> Unit = {},
    onOpenList: () -> Unit = {},
    viewModel: MapViewModel = viewModel(
        factory = with(LocalContext.current.applicationContext as EuroklicApplication) {
            MapViewModelFactory(repository, locationRepository, geocodingRepository)
        },
    ),
) {
    val context = LocalContext.current
    val app = context.applicationContext as EuroklicApplication
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    val authState by app.authRepository.state.collectAsStateWithLifecycle()
    val loggedIn = authState is AuthState.LoggedIn
    var showLoginDialog by remember { mutableStateOf(false) }

    val markers by viewModel.markers.collectAsStateWithLifecycle()
    val nearby by viewModel.nearbyPlaces.collectAsStateWithLifecycle()
    val userLocation by viewModel.userLocation.collectAsStateWithLifecycle()
    val recenterTarget by viewModel.recenterTarget.collectAsStateWithLifecycle()
    val category by viewModel.category.collectAsStateWithLifecycle()
    val dataSync by viewModel.dataSync.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val isSearching by viewModel.isSearching.collectAsStateWithLifecycle()
    val searchError by viewModel.searchError.collectAsStateWithLifecycle()
    val shortcutPending by app.pendingNearestShortcut.collectAsStateWithLifecycle()
    val nearestResult by viewModel.nearestResult.collectAsStateWithLifecycle()

    var selectedMarker by remember { mutableStateOf<MapMarker?>(null) }
    var showRationale by remember { mutableStateOf(false) }
    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    // Offline mode: without a network the map reads only the on-disk tile cache (no failing
    // downloads, no blank-tile flicker); it flips back automatically when the network returns.
    val online by cz.euroklicmapa.util.rememberIsOnline()
    LaunchedEffect(mapViewRef, online) { mapViewRef?.setUseDataConnection(online) }
    var downloadState by remember { mutableStateOf<OfflineDownloadResult?>(null) }
    val downloading = downloadState is OfflineDownloadResult.Started || downloadState is OfflineDownloadResult.Progress
    var secondaryActionsExpanded by remember { mutableStateOf(false) }

    // The map camera the user last left — persisted through onSaveInstanceState (config change
    // *and* process death) so a cold start restores the view instead of snapping to the CZ/SK
    // default. An explicit recenterTarget (search / FAB / nearest) still wins; see EuroklicMap.
    val cameraPosSaver = remember {
        listSaver<CameraPos?, Double>(
            save = { pos -> pos?.let { listOf(it.lat, it.lon, it.zoom) } ?: emptyList() },
            restore = { list -> list.takeIf { it.size == 3 }?.let { CameraPos(it[0], it[1], it[2]) } },
        )
    }
    var savedCamera by rememberSaveable(stateSaver = cameraPosSaver) { mutableStateOf<CameraPos?>(null) }

    val sheetState = rememberStandardBottomSheetState(
        initialValue = SheetValue.PartiallyExpanded,
        skipHiddenState = true,
    )
    val scaffoldState = rememberBottomSheetScaffoldState(bottomSheetState = sheetState)

    // Ask for fine location (better distance accuracy), but a coarse-only grant still counts —
    // the system may hand back either depending on what the user picks in its own dialog.
    val locationPermissions = rememberMultiplePermissionsState(
        listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
    )
    val hasLocationPermission = locationPermissions.permissions.any { it.status.isGranted }
    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission) viewModel.locateUser()
    }

    // "Nejbližší WC" quick action result (from the map FAB or the launcher shortcut).
    // StateFlow-consume pattern (same as recenterTarget) so the result can never be dropped
    // mid-recomposition the way a replay-less SharedFlow emit could.
    LaunchedEffect(nearestResult) {
        when (val result = nearestResult) {
            is NearestResult.Found -> {
                selectedMarker = result.marker
                scope.launch { sheetState.partialExpand() }
                viewModel.onNearestResultHandled()
            }
            NearestResult.NoLocation -> {
                Toast.makeText(
                    context,
                    t("Poloha není známá. Povolte polohu a zkuste to znovu."),
                    Toast.LENGTH_LONG,
                ).show()
                viewModel.onNearestResultHandled()
            }
            NearestResult.NoPlaces -> {
                Toast.makeText(
                    context,
                    t("Zatím nejsou stažená žádná místa."),
                    Toast.LENGTH_LONG,
                ).show()
                viewModel.onNearestResultHandled()
            }
            null -> {}
        }
    }

    // Consumed-once flag set by the static launcher shortcut (res/xml/shortcuts.xml).
    LaunchedEffect(shortcutPending, hasLocationPermission) {
        if (shortcutPending) {
            app.consumeNearestShortcut()
            if (hasLocationPermission) viewModel.findNearest() else showRationale = true
        }
    }

    if (showRationale) {
        AlertDialog(
            onDismissRequest = { showRationale = false },
            title = { Text(t("Přístup k poloze")) },
            text = {
                Text(
                    t("Polohu použijeme jen k seřazení míst podle vzdálenosti a k vycentrování ") +
                        t("mapy na vás. Našemu serveru ji pošleme jen k vyhledání míst, zastávek a spojení ve vašem okolí."),
                )
            },
            confirmButton = {
                TextButton(shape = EuroklicTheme.shapes.pill, onClick = {
                    showRationale = false
                    locationPermissions.launchMultiplePermissionRequest()
                }) { Text(t("Povolit polohu")) }
            },
            dismissButton = { TextButton(shape = EuroklicTheme.shapes.pill, onClick = { showRationale = false }) { Text(t("Teď ne")) } },
        )
    }

    BottomSheetScaffold(
        sheetShape = EuroklicTheme.shapes.sheetTop,
        scaffoldState = scaffoldState,
        // The selected-place card is taller than a couple of list rows — give it enough peek
        // that "Navigovat" and "Zobrazit podrobnosti" are both visible without dragging.
        sheetPeekHeight = if (selectedMarker != null) 340.dp else 232.dp,
        sheetContainerColor = MaterialTheme.colorScheme.surface,
        sheetContent = {
            val selected = selectedMarker
            if (selected != null) {
                SelectedPlaceCard(
                    marker = selected,
                    userLocation = userLocation,
                    context = context,
                    onOpenDetail = {
                        val type = if (selected.isPickup) "PICKUP" else "WC"
                        selectedMarker = null
                        onMarkerClick(selected.id.substringAfter("_"), type)
                    },
                    onBackToList = { selectedMarker = null },
                )
            } else {
                NearbySheetList(
                    places = nearby,
                    hasLocation = userLocation != null,
                    refreshing = refreshing,
                    onAllowLocation = if (hasLocationPermission) null else ({ showRationale = true }),
                    onOpen = { item -> onMarkerClick(item.id.toString(), item.navType) },
                    onRetry = viewModel::retry,
                )
            }
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            EuroklicMap(
                modifier = Modifier.fillMaxSize(),
                markers = markers,
                userLocation = userLocation,
                recenterTarget = recenterTarget,
                selectedMarkerId = selectedMarker?.id,
                initialCamera = savedCamera,
                onRecenterHandled = viewModel::onRecenterHandled,
                onMarkerClick = {
                    selectedMarker = it
                    scope.launch { sheetState.partialExpand() }
                },
                onMapClick = { selectedMarker = null },
                onCameraIdle = { lat, lon, zoom -> savedCamera = CameraPos(lat, lon, zoom) },
                onMapReady = { mapViewRef = it },
            )

            VariantStatusBar()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .background(if (EuroklicTheme.variant == cz.euroklicmapa.data.prefs.DesignVariant.ZNACENI)
                        EuroklicTheme.extended.navBackground else Color.Transparent)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    SearchField(
                        value = query,
                        onValueChange = viewModel::onSearchQueryChange,
                        onSearch = {
                            keyboard?.hide()
                            viewModel.submitSearch()
                        },
                        onClear = { viewModel.onSearchQueryChange("") },
                        loading = isSearching,
                        modifier = Modifier.weight(1f),
                    )
                    cz.euroklicmapa.ui.components.MapListButton(onClick = onOpenList)
                }
                CategoryChipRow(category = category, onSelect = viewModel::setCategory)
                searchError?.let { PillNotice(it) }
                // The very first download is in progress: that is not a failure yet.
                if (dataSync != null || !refreshing) DataFreshnessBanner(dataSync)
            }

            // Above the sheet, otherwise the mandatory credit would be hidden under it.
            cz.euroklicmapa.ui.map.MapyAttribution(
                Modifier.align(Alignment.BottomStart).padding(bottom = innerPadding.calculateBottomPadding()),
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp)
                    .padding(bottom = innerPadding.calculateBottomPadding() + 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Two secondary actions (offline download, add place) collapse behind one toggle
                // — three permanently-stacked FABs read as clutter next to the primary one below.
                AnimatedVisibility(visible = secondaryActionsExpanded) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Offline-tile download for the current viewport — a deliberate, bounded
                        // action (see startOfflineDownload's MAX_TILES guard), not a "cache
                        // everything" toggle.
                        SmallFloatingActionButton(
                    modifier = variantFabModifier(),
                    elevation = variantFabElevation(),
                    shape = if (EuroklicTheme.variant == cz.euroklicmapa.data.prefs.DesignVariant.SOUCASNY) EuroklicTheme.shapes.small else EuroklicTheme.shapes.fab,
                            onClick = {
                                val mv = mapViewRef
                                if (mv == null || downloading) return@SmallFloatingActionButton
                                secondaryActionsExpanded = false
                                if (!online) {
                                    Toast.makeText(
                                        context,
                                        t("Jste offline. Mapu jde stáhnout jen s připojením."),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                    return@SmallFloatingActionButton
                                }
                                startOfflineDownload(mv, context) { result ->
                                    downloadState = result
                                    when (result) {
                                        is OfflineDownloadResult.TooLarge -> Toast.makeText(
                                            context,
                                            t("Vybraná oblast je na stažení moc velká. Přibližte ") +
                                                t("mapu na menší oblast a zkuste to znovu."),
                                            Toast.LENGTH_LONG,
                                        ).show()
                                        is OfflineDownloadResult.Done -> Toast.makeText(
                                            context,
                                            t("Mapa téhle oblasti je stažená pro offline použití."),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                        is OfflineDownloadResult.Failed -> Toast.makeText(
                                            context,
                                            t("Stahování mapy se nezdařilo. Zkuste to znovu s ") +
                                                t("lepším připojením."),
                                            Toast.LENGTH_LONG,
                                        ).show()
                                        else -> {}
                                    }
                                }
                            },
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ) {
                            if (downloading) {
                                val percent = (downloadState as? OfflineDownloadResult.Progress)?.percent ?: 0
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .semantics {
                                            contentDescription = t("Stahuji mapu pro offline použití, %s %%", percent)
                                        },
                                )
                            } else {
                                Icon(Icons.Rounded.CloudDownload, contentDescription = t("Stáhnout mapu pro offline použití"))
                            }
                        }
                        // Same "Přidat místo" action as More, just reachable without leaving
                        // the map.
                        SmallFloatingActionButton(
                    modifier = variantFabModifier(),
                    elevation = variantFabElevation(),
                    shape = if (EuroklicTheme.variant == cz.euroklicmapa.data.prefs.DesignVariant.SOUCASNY) EuroklicTheme.shapes.small else EuroklicTheme.shapes.fab,
                            onClick = {
                                secondaryActionsExpanded = false
                                if (loggedIn) onAddPlace() else showLoginDialog = true
                            },
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = t("Přidat místo"))
                        }
                    }
                }
                SmallFloatingActionButton(
                    modifier = variantFabModifier(),
                    elevation = variantFabElevation(),
                    shape = if (EuroklicTheme.variant == cz.euroklicmapa.data.prefs.DesignVariant.SOUCASNY) EuroklicTheme.shapes.small else EuroklicTheme.shapes.fab,
                    onClick = { secondaryActionsExpanded = !secondaryActionsExpanded },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ) {
                    Icon(
                        if (secondaryActionsExpanded) Icons.Rounded.Close else Icons.Rounded.MoreHoriz,
                        contentDescription = if (secondaryActionsExpanded) t("Zavřít další akce") else t("Další akce"),
                    )
                }
                // The app's one question, one tap away — mirrors the website's
                // "Najít nejbližší WC (GPS)". Refreshes the fix, recentres on the nearest
                // place and selects it. The old separate "recenter on me" FAB is folded in:
                // selecting the nearest place always brings the camera back to your area,
                // and the you-are-here dot stays visible on the map anyway.
                FloatingActionButton(
                    modifier = variantFabModifier(),
                    elevation = variantFabElevation(),
                    shape = EuroklicTheme.shapes.fab,
                    onClick = {
                        if (hasLocationPermission) viewModel.findNearest() else showRationale = true
                    },
                    containerColor = EuroklicTheme.extended.brandButton,
                    contentColor = EuroklicTheme.extended.onBrandButton,
                ) {
                    Icon(Icons.Rounded.NearMe, contentDescription = t("Najít nejbližší WC"))
                }
            }
        }
    }

    if (showLoginDialog) {
        LoginDialog(
            onDismiss = { showLoginDialog = false },
            onContinue = { openUrl(context, app.authRepository.buildLoginUri().toString()) },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    onSearch: () -> Unit,
    onClear: () -> Unit,
    loading: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        border = contrastBorder(),
        shape = EuroklicTheme.shapes.sheet,
        color = EuroklicTheme.extended.cardSurface,
        shadowElevation = 6.dp,
        modifier = modifier,
    ) {
        TextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            placeholder = { Text(t("Hledat adresu"), maxLines = 1) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                when {
                    loading -> CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                    value.isNotEmpty() -> IconButton(onClick = onClear) {
                        Icon(Icons.Rounded.Close, contentDescription = t("Vymazat"))
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun CategoryChipRow(category: PlaceCategory, onSelect: (PlaceCategory) -> Unit) {
    // Deliberately NOT wrapped in its own pill Surface: sharing SearchField's exact shape,
    // color and elevation made the two read as one merged blob. Each chip now floats on its
    // own — a light border for the unselected ones keeps them legible over the map tiles,
    // and the selected chip uses the same brandButton blue as the FAB/Navigate CTA elsewhere,
    // instead of a pale primaryContainer that barely showed which filter was active.
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        cz.euroklicmapa.ui.components.MapFilterChip(t("Vše"), category == PlaceCategory.ALL) { onSelect(PlaceCategory.ALL) }
        cz.euroklicmapa.ui.components.MapFilterChip(t("Toalety"), category == PlaceCategory.TOILET) { onSelect(PlaceCategory.TOILET) }
        cz.euroklicmapa.ui.components.MapFilterChip(t("Výdejní místa"), category == PlaceCategory.PICKUP) { onSelect(PlaceCategory.PICKUP) }
        cz.euroklicmapa.ui.components.MapFilterChip(t("Plošiny a výtahy"), category == PlaceCategory.RAMP) { onSelect(PlaceCategory.RAMP) }
    }
}

@Composable
private fun PillNotice(text: String) {
    Surface(
        border = contrastBorder(),
        shape = EuroklicTheme.shapes.pill,
        color = MaterialTheme.colorScheme.errorContainer,
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
        )
    }
}

/** Peek/expanded content when nothing is selected: the distance-sorted list of nearby places. */
@Composable
private fun NearbySheetList(
    places: List<PlaceListItem>,
    hasLocation: Boolean,
    refreshing: Boolean,
    onAllowLocation: (() -> Unit)?,
    onOpen: (PlaceListItem) -> Unit,
    onRetry: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Without a location the list is just alphabetical, so asking for it comes first.
        if (onAllowLocation != null) {
            item {
                Button(
                    onClick = onAllowLocation,
                    shape = EuroklicTheme.shapes.pill,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EuroklicTheme.extended.brandButton,
                        contentColor = EuroklicTheme.extended.onBrandButton,
                    ),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) { Text(t("Najít toalety poblíž mě")) }
            }
        }
        if (places.isNotEmpty()) item {
            Text(
                text = placesCount(places.size) + if (hasLocation) t(", nejbližší první") else "",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp, bottom = 2.dp),
            )
        }
        items(places, key = { "${it.navType}_${it.id}" }) { item ->
            PlaceCard(
                title = item.title,
                subtitle = item.subtitle,
                distance = item.distanceMeters?.let(::formatDistance),
                walk = item.distanceMeters?.let(::formatWalkingTime),
                source = item.source,
                isPickup = item.isPickup,
                status = item.status,
                country = item.country,
                likes = item.likes ?: 0,
                dislikes = item.dislikes ?: 0,
                onClick = { onOpen(item) },
            )
        }
        if (places.isEmpty() && refreshing) {
            item {
                Row(
                    modifier = Modifier.padding(vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    Text(t("Stahuji místa…"), style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else if (places.isEmpty()) {
            item {
                Column(
                    modifier = Modifier.padding(vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        t("Zatím tu nic není. Zkuste to znovu, až budete online."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(shape = EuroklicTheme.shapes.pill, onClick = onRetry) { Text(t("Zkusit znovu")) }
                }
            }
        }
    }
}

/** Peek content when a marker is tapped: the one place, its state, and the primary action. */
@Composable
private fun SelectedPlaceCard(
    marker: MapMarker,
    userLocation: GeoPoint?,
    context: Context,
    onOpenDetail: () -> Unit,
    onBackToList: () -> Unit,
) {
    val meters = userLocation?.let { distanceBetween(marker.position, it) }
    // A11 (sheet mirror of DetailScreen.VerifyPresenceCard): user is standing at a WC that's
    // flagged broken — nudge them into the detail to re-check. REPORTED depends only on
    // likes/dislikes, so lastVerified = null is fine here (MapMarker carries no lastVerified).
    val showVerifyNudge = !marker.isPickup &&
        marker.status == PlaceStatus.REPORTED &&
        meters != null && meters <= 75.0
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 12.dp)
            .padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                marker.title,
                style = MaterialTheme.typography.headlineSmall,
                color = EuroklicTheme.extended.textStrong,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(top = 8.dp),
            )
            IconButton(onClick = onBackToList) {
                Icon(Icons.Rounded.Close, contentDescription = t("Zpět na seznam"))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SourceBadge(source = marker.source, isPickup = marker.isPickup)
            StatusBadge(likes = marker.likes, dislikes = marker.dislikes, isCd = marker.source == "cd")
        }
        if (meters != null) {
            Text(
                t("%s · %s pěšky (vzdušnou čarou)", formatDistance(meters), formatWalkingTime(meters)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.size(2.dp))
        Button(
            shape = EuroklicTheme.shapes.pill,
            onClick = {
                launchNavigation(context, marker.position.latitude, marker.position.longitude, marker.title)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = EuroklicTheme.extended.brandButton,
                contentColor = EuroklicTheme.extended.onBrandButton,
            ),
        ) {
            Icon(Icons.Rounded.Directions, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(t("Navigovat"))
        }
        if (showVerifyNudge) {
            VerifyNudge(onVerify = onOpenDetail)
        }
        TextButton(
            shape = EuroklicTheme.shapes.pill,
            onClick = onOpenDetail,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) { Text(t("Zobrazit podrobnosti")) }
    }
}

/**
 * A11 — lightweight mirror of `DetailScreen.VerifyPresenceCard` for the map sheet. The map only
 * nudges; the actual vote flow lives on the Detail screen, so the button just opens it.
 */
@Composable
private fun VerifyNudge(onVerify: () -> Unit) {
    Surface(
        border = contrastBorder(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = EuroklicTheme.shapes.tile,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                t("Jste na místě? Ověřte, jestli WC funguje."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Surface(
                border = contrastBorder(),
                onClick = onVerify,
                shape = EuroklicTheme.shapes.small,
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                contentColor = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .semantics { contentDescription = t("Otevřít detail a ověřit funkčnost WC") },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(t("Ověřit"), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
