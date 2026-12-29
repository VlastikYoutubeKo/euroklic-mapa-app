package cz.euroklicmapa.ui.viewmodel

import cz.euroklicmapa.util.t
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.euroklicmapa.data.location.LocationRepository
import cz.euroklicmapa.data.location.SearchOrigin
import cz.euroklicmapa.data.location.shortAddress
import cz.euroklicmapa.data.remote.GeocodingRepository
import cz.euroklicmapa.data.repository.EuroklicRepository
import cz.euroklicmapa.ui.map.MapMarker
import cz.euroklicmapa.util.isAccessAid
import cz.euroklicmapa.util.placeStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.osmdroid.util.GeoPoint

class MapViewModel(
    private val repository: EuroklicRepository,
    private val locationRepository: LocationRepository,
    private val geocoding: GeocodingRepository,
) : ViewModel() {

    /** Same three-way filter as the Seznam tab; drives both the markers and the sheet list. */
    private val _category = MutableStateFlow(PlaceCategory.ALL)
    val category: StateFlow<PlaceCategory> = _category.asStateFlow()

    fun setCategory(c: PlaceCategory) {
        // A search for the nearest place still waiting for the download belongs to the old filter.
        if (c != _category.value) cancelNearest()
        _category.value = c
    }

    private var nearestJob: Job? = null

    /** Grows with every newer wish of the user, so a late GPS answer to an older one is ignored. */
    private var nearestRequest = 0

    private fun cancelNearest() {
        nearestRequest++
        nearestJob?.cancel()
    }

    private var searchJob: Job? = null

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _searchError = MutableStateFlow<String?>(null)
    val searchError: StateFlow<String?> = _searchError.asStateFlow()

    /** Set when the camera should move; the screen consumes it and calls [onRecenterHandled]. */
    private val _recenterTarget = MutableStateFlow<GeoPoint?>(null)
    val recenterTarget: StateFlow<GeoPoint?> = _recenterTarget.asStateFlow()

    val userLocation: StateFlow<GeoPoint?> = locationRepository.lastKnown

    /** One-shot result of the "Nejbližší WC" action; screen consumes it via [onNearestResultHandled]. */
    private val _nearestResult = MutableStateFlow<NearestResult?>(null)
    val nearestResult: StateFlow<NearestResult?> = _nearestResult.asStateFlow()

    /** Places are being downloaded right now. */
    val refreshing: StateFlow<Boolean> = repository.refreshing

    val dataSync: StateFlow<Long?> = repository.observeLocationsSync()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val markers: StateFlow<List<MapMarker>> = combine(
        repository.getLocations(),
        repository.getPickupPoints(),
        _category,
    ) { locations, pickupPoints, category ->
        val wc = if (category == PlaceCategory.PICKUP) emptyList() else locations.filter {
            when (category) {
                PlaceCategory.TOILET -> !isAccessAid(it.amenity)
                PlaceCategory.RAMP -> isAccessAid(it.amenity)
                else -> true
            }
        }.map {
            MapMarker(
                id = "wc_${it.id}",
                position = GeoPoint(it.latitude, it.longitude),
                title = it.name,
                isPickup = false,
                source = it.source,
                status = placeStatus(it.source, it.likes, it.dislikes, it.lastVerified),
                likes = it.likes,
                dislikes = it.dislikes,
                isAid = isAccessAid(it.amenity),
            )
        }
        val pp = if (category == PlaceCategory.TOILET || category == PlaceCategory.RAMP) emptyList() else pickupPoints.map {
            MapMarker("pp_${it.id}", GeoPoint(it.latitude, it.longitude), it.orgName, true, precision = it.precision)
        }
        wc + pp
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Set after an address search: the list is then sorted from that address. */
    val searchOrigin: StateFlow<SearchOrigin?> = locationRepository.searchOrigin.asStateFlow()

    /** The persistent bottom sheet's list — nearest first (from the searched address, else from the user). */
    val nearbyPlaces: StateFlow<List<PlaceListItem>> = combine(
        repository.getLocations(),
        repository.getPickupPoints(),
        locationRepository.lastKnown,
        _category,
        locationRepository.searchOrigin,
    ) { locations, pickupPoints, userLocation, category, origin ->
        flattenPlaces(locations, pickupPoints, origin?.point ?: userLocation, category)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun onSearchQueryChange(q: String) {
        _searchQuery.value = q
        _searchError.value = null
    }

    /** "Zpět k mé poloze" and clearing the search field: measure from the user again. */
    fun clearSearch() {
        // An answer still on its way must not bring the cleared address back.
        searchJob?.cancel()
        cancelNearest()
        _isSearching.value = false
        onSearchQueryChange("")
        if (locationRepository.searchOrigin.value == null) return
        locationRepository.searchOrigin.value = null
        locationRepository.lastKnown.value?.let { _recenterTarget.value = it }
    }

    fun submitSearch() {
        val q = _searchQuery.value.trim()
        if (q.isEmpty() || _isSearching.value) return
        cancelNearest()
        searchJob = viewModelScope.launch {
            _isSearching.value = true
            _searchError.value = null
            val result = geocoding.search(q)
            _isSearching.value = false
            cz.euroklicmapa.data.analytics.Analytics.track(cz.euroklicmapa.data.analytics.AnalyticsEvent.SEARCH)
            val hit = result.getOrNull()
            when {
                hit != null -> {
                    locationRepository.searchOrigin.value = SearchOrigin(shortAddress(hit.label), hit.point)
                    _recenterTarget.value = hit.point
                }
                result.isFailure -> _searchError.value = t("Nepodařilo se připojit. Zkuste to znovu.")
                else -> _searchError.value = t("Adresu jsme nenašli. Zkuste přidat město.")
            }
        }
    }

    /** Called once the location permission is granted, or from the FAB. */
    fun locateUser() {
        // A searched address keeps the camera: coming back from a detail must not jump home.
        locationRepository.refresh { point ->
            if (point != null && locationRepository.searchOrigin.value == null) _recenterTarget.value = point
        }
    }

    /**
     * The "Nejbližší WC" quick action: refresh the location fix, then recentre on and select
     * the nearest toilet (or pickup point / platform when that filter is on, see [nearestMarker]).
     * Always from the user, so it leaves the searched address. Emits exactly one [NearestResult].
     */
    fun findNearest() {
        cancelNearest()
        val request = nearestRequest
        val category = _category.value
        locationRepository.refresh { point ->
            if (request != nearestRequest) return@refresh
            if (point == null) {
                _nearestResult.value = NearestResult.NoLocation
                return@refresh
            }
            searchJob?.cancel()
            _isSearching.value = false
            onSearchQueryChange("")
            locationRepository.searchOrigin.value = null
            nearestJob = viewModelScope.launch {
                val nearest = awaitNearest(markers, repository.refreshing, point, category)
                if (nearest == null) {
                    _nearestResult.value = NearestResult.NoPlaces
                } else {
                    _recenterTarget.value = nearest.position
                    _nearestResult.value = NearestResult.Found(nearest)
                }
            }
        }
    }

    fun onNearestResultHandled() {
        _nearestResult.value = null
    }

    fun onRecenterHandled() {
        _recenterTarget.value = null
    }

    /** Manual re-fetch for the sheet's "Zkusit znovu" — mirrors ListViewModel.retry(). */
    fun retry() {
        viewModelScope.launch {
            repository.refreshLocations()
            repository.refreshPickupPoints()
        }
    }
}

/** "Nejbližší WC" never offers a key pickup point or a platform unless the user filtered for exactly that. */
fun nearestMarker(markers: List<MapMarker>, from: GeoPoint, category: PlaceCategory): MapMarker? = markers.filter {
    when (category) {
        PlaceCategory.PICKUP -> it.isPickup
        PlaceCategory.RAMP -> it.isAid
        PlaceCategory.ALL, PlaceCategory.TOILET -> !it.isPickup && !it.isAid
    }
}.minByOrNull { it.position.distanceToAsDouble(from) }

/**
 * Waits for the first suitable place while the first download is running. Toilets and pickup points
 * arrive separately, so "some marker is there" is not enough. Ends early once the download is over.
 */
suspend fun awaitNearest(
    markers: Flow<List<MapMarker>>,
    refreshing: Flow<Boolean>,
    from: GeoPoint,
    category: PlaceCategory,
): MapMarker? {
    val candidates = markers.map { nearestMarker(it, from, category) }
    val found = withTimeoutOrNull(20_000) {
        combine(candidates, refreshing) { nearest, loading -> nearest to loading }
            .first { (nearest, loading) -> nearest != null || !loading }.first
    }
    // The download just ended: the rows need a moment to get from the database here. [refreshing]
    // follows the toilets only, so the pickup points get longer.
    val grace = if (category == PlaceCategory.PICKUP) 6_000L else 1_500L
    return found ?: withTimeoutOrNull(grace) { candidates.first { it != null } }
}

/** Outcome of the "Nejbližší WC" quick action. */
sealed interface NearestResult {
    data class Found(val marker: MapMarker) : NearestResult
    data object NoLocation : NearestResult
    data object NoPlaces : NearestResult
}
