package cz.euroklicmapa.ui.viewmodel

import cz.euroklicmapa.util.t
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.euroklicmapa.data.local.PickupPointEntity
import cz.euroklicmapa.data.local.WcLocationEntity
import cz.euroklicmapa.data.location.LocationRepository
import cz.euroklicmapa.data.model.WcComment
import cz.euroklicmapa.data.prefs.VotePrefs
import cz.euroklicmapa.data.repository.AddPhotoResult
import cz.euroklicmapa.data.repository.AddPlaceRepository
import cz.euroklicmapa.data.repository.EuroklicRepository
import cz.euroklicmapa.data.repository.FavoritesRepository
import cz.euroklicmapa.data.repository.PostCommentResult
import cz.euroklicmapa.data.repository.ReportResult
import cz.euroklicmapa.data.mapper.toPickupPointEntity
import cz.euroklicmapa.data.mapper.toWcLocationEntity
import cz.euroklicmapa.data.repository.VoteOutcome
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.osmdroid.util.GeoPoint

sealed interface DetailState {
    data object Loading : DetailState
    data class WcDetail(val wc: WcLocationEntity) : DetailState
    data class PickupDetail(val pp: PickupPointEntity) : DetailState
    data object Error : DetailState
}

class DetailViewModel(
    private val repository: EuroklicRepository,
    locationRepository: LocationRepository,
    private val favorites: FavoritesRepository,
    private val addPlaceRepository: AddPlaceRepository,
    private val votePrefs: VotePrefs,
    private val id: Int,
    private val type: String,
) : ViewModel() {

    private val isPickup = type == "PICKUP"

    val isFavorite: StateFlow<Boolean> = favorites.observeIsFavorite(id, isPickup)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun toggleFavorite() {
        viewModelScope.launch {
            if (isFavorite.value) {
                favorites.remove(id, isPickup)
            } else {
                when (val s = state.value) {
                    is DetailState.WcDetail -> favorites.add(s.wc)
                    is DetailState.PickupDetail -> favorites.add(s.pp)
                    else -> {}
                }
            }
        }
    }

    // WC detail observes Room so a successful vote (which writes back the new counts) reflects
    // immediately here and on the map/list. When the live row is absent (feed scoped it out,
    // removed server-side, never synced) but the place is favourited, fall back to the stored
    // full-detail snapshot so it still opens offline. With neither row, fetch this WC once
    // by id (reports may refer to places outside the scoped feed). Pickup detail is a
    // one-shot lookup with the same snapshot fallback.
    private var locationFetchStarted = false
    private val locationFetchFailed = MutableStateFlow(false)

    val state: StateFlow<DetailState> =
        if (type == "WC") {
            combine(
                repository.observeLocation(id),
                favorites.observeFavorite(id, false),
                locationFetchFailed,
            ) { live, fav, fetchFailed ->
                when {
                    live != null -> DetailState.WcDetail(live)
                    fav != null -> DetailState.WcDetail(fav.toWcLocationEntity())
                    fetchFailed -> DetailState.Error
                    else -> {
                        if (!locationFetchStarted) {
                            locationFetchStarted = true
                            // Survives WhileSubscribed stopping/restarting the Room collector.
                            viewModelScope.launch {
                                locationFetchFailed.value = !repository.fetchLocation(id)
                            }
                        }
                        DetailState.Loading
                    }
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DetailState.Loading)
        } else {
            combine(
                flow { emit(repository.getPickupPoint(id)) },
                favorites.observeFavorite(id, true),
            ) { live, fav ->
                when {
                    live != null -> DetailState.PickupDetail(live)
                    fav != null -> DetailState.PickupDetail(fav.toPickupPointEntity())
                    else -> DetailState.Error
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DetailState.Loading)
        }

    val userLocation: StateFlow<GeoPoint?> = locationRepository.lastKnown

    /** Ask "Co se stalo?" — only once the server has really counted a negative vote. */
    private val _askWhy = MutableStateFlow(false)
    val askWhy: StateFlow<Boolean> = _askWhy.asStateFlow()

    fun onWhyHandled() { _askWhy.value = false }

    private val _voting = MutableStateFlow(false)
    val voting: StateFlow<Boolean> = _voting.asStateFlow()

    /**
     * This device's own vote on this place, for button highlight. Persisted via [VotePrefs] —
     * used to reset to `null` on every fresh process (app update, force-stop, reboot), silently
     * inviting a repeat vote even though the server would reject/skew it. Loaded once on init.
     */
    private val _myVote = MutableStateFlow<Boolean?>(null)
    val myVote: StateFlow<Boolean?> = _myVote.asStateFlow()

    init {
        if (type == "WC") {
            viewModelScope.launch {
                _myVote.value = votePrefs.getVote(id)
            }
        }
    }

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _photoUploading = MutableStateFlow(false)
    val photoUploading: StateFlow<Boolean> = _photoUploading.asStateFlow()

    /** Community notes; null while loading, empty when none / on any failure. WC only. */
    private val _comments = MutableStateFlow<List<WcComment>?>(null)
    val comments: StateFlow<List<WcComment>?> = _comments.asStateFlow()

    private val _commentPosting = MutableStateFlow(false)
    val commentPosting: StateFlow<Boolean> = _commentPosting.asStateFlow()

    private val _reportSending = MutableStateFlow(false)
    val reportSending: StateFlow<Boolean> = _reportSending.asStateFlow()

    init {
        cz.euroklicmapa.data.analytics.Analytics.track(cz.euroklicmapa.data.analytics.AnalyticsEvent.PLACE_OPEN)
        locationRepository.refresh()
        if (type == "WC") loadComments()
    }

    private fun loadComments() {
        viewModelScope.launch { _comments.value = repository.getComments(id) }
    }

    fun consumeMessage() {
        _message.value = null
    }

    /**
     * Post a community comment for this WC. Server-side it goes to a moderation queue, so on
     * success we just tell the user it's queued and re-load the (approved-only) list — the
     * pending one won't appear yet, which is expected.
     */
    fun postComment(text: String) {
        if (type != "WC" || _commentPosting.value) return
        if (text.trim().length !in 3..2000) return
        viewModelScope.launch {
            _commentPosting.value = true
            try {
                when (val r = repository.postComment(id, text)) {
                    PostCommentResult.Success -> {
                        cz.euroklicmapa.data.analytics.Analytics.track(cz.euroklicmapa.data.analytics.AnalyticsEvent.COMMENT_ADD)
                        _message.value = t("Komentář odeslán ke schválení.")
                        loadComments()
                    }
                    is PostCommentResult.Error -> _message.value = r.message
                }
            } finally {
                _commentPosting.value = false
            }
        }
    }

    /** Structured problem report ("2.0" spec §23/29) — queues a moderation item server-side. */
    fun reportProblem(reason: cz.euroklicmapa.data.model.ReportReason, note: String?, onDone: (Boolean) -> Unit) {
        if (_reportSending.value || type != "WC") return
        viewModelScope.launch {
            _reportSending.value = true
            val result = repository.reportProblem(id, reason, note)
            _reportSending.value = false
            _message.value = when (result) {
                ReportResult.Success -> {
                    cz.euroklicmapa.data.analytics.Analytics.track(cz.euroklicmapa.data.analytics.AnalyticsEvent.REPORT)
                    t("Děkujeme, hlášení jsme přijali.")
                }
                is ReportResult.Error -> result.message
            }
            onDone(result is ReportResult.Success)
        }
    }

    /** Upload a user-supplied photo for this place. Goes through the moderation queue server-side. */
    fun uploadPhoto(uri: Uri) {
        if (_photoUploading.value || type != "WC") return
        viewModelScope.launch {
            _photoUploading.value = true
            _message.value = when (val r = addPlaceRepository.submitPhoto(id, uri)) {
                AddPhotoResult.Success -> t("Fotka odeslána ke schválení.")
                is AddPhotoResult.Error -> r.message
            }
            _photoUploading.value = false
        }
    }

    fun vote(like: Boolean) {
        if (_voting.value || type != "WC") return
        viewModelScope.launch {
            _voting.value = true
            val previous = _myVote.value
            _myVote.value = like
            when (val outcome = repository.vote(id, like)) {
                is VoteOutcome.Success -> {
                    cz.euroklicmapa.data.analytics.Analytics.track(cz.euroklicmapa.data.analytics.AnalyticsEvent.VOTE)
                    votePrefs.setVote(id, like)
                    _message.value = if (like) t("Díky, zaznamenáno jako funguje.") else t("Díky, zaznamenáno.")
                    if (!like) _askWhy.value = true
                }
                is VoteOutcome.Rejected -> {
                    // Server already had a vote from this IP — persist locally too, so a fresh
                    // process (app update, force-stop) doesn't forget it and offer to vote again.
                    // Any other refusal is not a vote and must not be remembered as one.
                    if (outcome.message.contains("hlasoval", ignoreCase = true)) votePrefs.setVote(id, like)
                    else _myVote.value = previous
                    _message.value = outcome.message // e.g. "Už jste takto hlasovali." — keep highlight
                }
                VoteOutcome.Failed -> {
                    _myVote.value = previous
                    _message.value = t("Hlas se teď nepodařilo odeslat. Zkuste to znovu.")
                }
            }
            _voting.value = false
        }
    }
}
