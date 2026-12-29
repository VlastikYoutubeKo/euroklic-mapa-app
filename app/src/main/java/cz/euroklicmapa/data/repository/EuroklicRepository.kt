package cz.euroklicmapa.data.repository

import cz.euroklicmapa.util.t
import android.util.Log
import cz.euroklicmapa.data.local.EuroklicDao
import cz.euroklicmapa.data.local.PickupPointEntity
import cz.euroklicmapa.data.local.SyncMetadataEntity
import cz.euroklicmapa.data.local.WcLocationEntity
import cz.euroklicmapa.data.location.LocationRepository
import cz.euroklicmapa.data.mapper.toEntity
import cz.euroklicmapa.data.model.ApiResult
import cz.euroklicmapa.data.model.PostCommentRequest
import cz.euroklicmapa.data.model.WcComment
import cz.euroklicmapa.data.remote.EuroklicApi
import cz.euroklicmapa.util.nowUtcTimestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.osmdroid.util.GeoPoint
import retrofit2.HttpException

object SyncKeys {
    const val LOCATIONS = "locations"
    const val PICKUP_POINTS = "pickup_points"
}

sealed interface PostCommentResult {
    data object Success : PostCommentResult
    data class Error(val message: String) : PostCommentResult
}

sealed interface ReportResult {
    data object Success : ReportResult
    data class Error(val message: String) : ReportResult
}

sealed interface VoteOutcome {
    /** New authoritative counts from the server (fall back to optimistic if either is -1). */
    data class Success(val likes: Int, val dislikes: Int) : VoteOutcome
    /** Server said no — e.g. "Už jste takto hlasovali." */
    data class Rejected(val message: String) : VoteOutcome
    data object Failed : VoteOutcome
}

interface EuroklicRepository {
    fun getLocations(): Flow<List<WcLocationEntity>>
    fun getPickupPoints(): Flow<List<PickupPointEntity>>
    /** Epoch millis of the last successful `/api_locations.php` fetch, or null if never. */
    fun observeLocationsSync(): Flow<Long?>
    suspend fun getLocation(id: Int): WcLocationEntity?
    fun observeLocation(id: Int): Flow<WcLocationEntity?>
    /** Fetch one WC into the cache without replacing the feed or changing its sync timestamp. */
    suspend fun fetchLocation(id: Int): Boolean
    suspend fun getPickupPoint(id: Int): PickupPointEntity?
    /** One-shot ids of every cached WC (no refresh side effect) — for the notification poll worker. */
    suspend fun getAllLocationIds(): List<Int>
    /** One-shot snapshot of the cached toilets (widgets; no network, no refresh side effect). */
    suspend fun getAllLocationsOnce(): List<WcLocationEntity>
    /** One-shot fetch of the cached WC rows for [ids] (no refresh side effect). */
    suspend fun getLocationsByIds(ids: List<Int>): List<WcLocationEntity>
    /** True while the first/next places download is running: "nothing here yet" is not "offline". */
    val refreshing: kotlinx.coroutines.flow.StateFlow<Boolean>
    suspend fun refreshLocations()
    suspend fun refreshPickupPoints()
    /** Anonymous vote via `/api_csrf.php` + `/api_vote.php`. Updates the Room row on success. */
    suspend fun vote(locationId: Int, like: Boolean): VoteOutcome

    /** Community notes (`GET /api_comments.php`, approved only). Empty list on any failure. */
    suspend fun getComments(locationId: Int): List<WcComment>

    /**
     * Post a comment (`POST /api_comments.php`, Bearer). Server-side it goes to a moderation
     * queue — success means "queued", not "visible". Maps HTTP codes to Czech messages.
     */
    suspend fun postComment(locationId: Int, text: String): PostCommentResult

    /** Structured problem report (`POST /api_report.php`, Bearer). Queues a moderation item. */
    suspend fun reportProblem(locationId: Int, reason: cz.euroklicmapa.data.model.ReportReason, note: String?): ReportResult
}

class EuroklicRepositoryImpl internal constructor(
    private val api: EuroklicApi,
    private val dao: EuroklicDao,
    private val lastKnownLocation: () -> GeoPoint?,
) : EuroklicRepository {

    constructor(api: EuroklicApi, dao: EuroklicDao, locationRepository: LocationRepository) :
        this(api, dao, { locationRepository.lastKnown.value })

    /**
     * When we know where the user is, scope the fetch to 500 km — the whole CZ/SK area plus
     * every neighbouring region a road trip reaches, without downloading the global feed.
     * No location → the full feed (still correct, just larger).
     */
    private fun near(): String? = lastKnownLocation()
        ?.let { "%.5f,%.5f".format(java.util.Locale.US, it.latitude, it.longitude) }

    // Cache first: the stored places go out at once and the download runs beside them. With
    // `onStart { refresh() }` the list stayed empty until the server answered.
    override fun getLocations(): Flow<List<WcLocationEntity>> = channelFlow {
        launch { refreshLocations() }
        dao.getLocations().collect { send(it) }
    }

    override fun getPickupPoints(): Flow<List<PickupPointEntity>> = channelFlow {
        launch { refreshPickupPoints() }
        dao.getPickupPoints().collect { send(it) }
    }

    override fun observeLocationsSync(): Flow<Long?> =
        dao.observeLastSyncTimestamp(SyncKeys.LOCATIONS)

    override suspend fun getLocation(id: Int): WcLocationEntity? = dao.getLocationById(id)

    override fun observeLocation(id: Int): Flow<WcLocationEntity?> = dao.observeLocationById(id)

    override suspend fun fetchLocation(id: Int): Boolean {
        return try {
            val feature = api.getLocations(id = id).features.singleOrNull { it.properties.id == id }
                ?: return false
            val entity = feature.toEntity()
            if (!entity.latitude.isFinite() || !entity.longitude.isFinite()) return false
            // insertLocations uses REPLACE on the primary key: only this WC is upserted.
            dao.insertLocations(listOf(entity))
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // The detail shows its error state; leave the existing cache and freshness intact.
            false
        }
    }

    override suspend fun getPickupPoint(id: Int): PickupPointEntity? = dao.getPickupPointById(id)

    override suspend fun getAllLocationIds(): List<Int> = dao.getAllLocationIds()

    override suspend fun getAllLocationsOnce(): List<WcLocationEntity> = dao.getAllLocationsOnce()

    override suspend fun getLocationsByIds(ids: List<Int>): List<WcLocationEntity> =
        if (ids.isEmpty()) emptyList() else dao.getLocationsByIds(ids)

    private val _refreshing = kotlinx.coroutines.flow.MutableStateFlow(true)
    override val refreshing: kotlinx.coroutines.flow.StateFlow<Boolean> = _refreshing

    /** The map asks twice at once (markers + list): the second caller waits for the running download. */
    private class SingleRefresh {
        private val mutex = Mutex()
        @Volatile private var finished = 0

        suspend fun run(refresh: suspend () -> Unit) {
            val before = finished
            mutex.withLock {
                if (finished != before) return
                refresh()
                finished++
            }
        }
    }

    private val locationsRefresh = SingleRefresh()
    private val pickupsRefresh = SingleRefresh()

    override suspend fun refreshLocations() = locationsRefresh.run { downloadLocations() }

    override suspend fun refreshPickupPoints() = pickupsRefresh.run { downloadPickupPoints() }

    private suspend fun downloadLocations() {
        _refreshing.value = true
        try {
            val n = near()
            var raw = api.getLocations(near = n, radiusKm = n?.let { 500 }).features
            // User is outside the 500 km coverage (e.g. abroad) — fall back to the full feed.
            if (raw.isEmpty() && n != null) raw = api.getLocations().features
            val entities = raw.map { it.toEntity() }
                .filter { it.latitude.isFinite() && it.longitude.isFinite() }
            android.util.Log.i("EuroklicRepo", "locations: fetched ${raw.size}, kept ${entities.size}")
            // Guard against a 200-but-empty response wiping a good cache.
            if (entities.isEmpty()) return
            dao.replaceLocations(entities)
            dao.updateSyncMetadata(SyncMetadataEntity(SyncKeys.LOCATIONS, System.currentTimeMillis()))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Offline-first: keep serving the cache; the UI surfaces data age from sync_metadata.
            android.util.Log.w("EuroklicRepo", "refreshLocations failed", e)
        } finally {
            _refreshing.value = false
        }
    }

    private suspend fun downloadPickupPoints() {
        try {
            val n = near()
            var features = api.getPickupPoints(near = n, radiusKm = n?.let { 500 }).features
            if (features.isEmpty() && n != null) features = api.getPickupPoints().features
            val entities = features
                .map { it.toEntity() }
                .filter { it.latitude.isFinite() && it.longitude.isFinite() }
            if (entities.isEmpty()) return
            dao.replacePickupPoints(entities)
            dao.updateSyncMetadata(SyncMetadataEntity(SyncKeys.PICKUP_POINTS, System.currentTimeMillis()))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w("EuroklicRepo", "refreshPickupPoints failed", e)
        }
    }

    @Volatile private var csrfToken: String? = null

    private suspend fun ensureCsrf(force: Boolean): String? {
        if (!force) csrfToken?.let { return it }
        return runCatching { api.csrf().csrf.trim().takeIf { it.isNotEmpty() } }
            .getOrNull()
            ?.also { csrfToken = it }
    }

    override suspend fun vote(locationId: Int, like: Boolean): VoteOutcome {
        val type = if (like) "like" else "dislike"
        var forceToken = false
        repeat(2) { attempt ->
            val token = ensureCsrf(forceToken) ?: return VoteOutcome.Failed
            val resp = try {
                api.vote(locationId, type, token)
            } catch (e: HttpException) {
                if (e.code() == 403 && attempt == 0) { forceToken = true; return@repeat }
                android.util.Log.w("EuroklicRepo", "vote HTTP ${e.code()}", e)
                return VoteOutcome.Failed
            } catch (e: Exception) {
                android.util.Log.w("EuroklicRepo", "vote failed", e)
                return VoteOutcome.Failed
            }

            return when {
                resp.success -> {
                    val likes = resp.likes ?: -1
                    val dislikes = resp.dislikes ?: -1
                    if (likes >= 0 && dislikes >= 0) persistVote(locationId, likes, dislikes, like)
                    VoteOutcome.Success(likes, dislikes)
                }
                !resp.message.isNullOrBlank() -> VoteOutcome.Rejected(resp.message)
                !resp.error.isNullOrBlank() -> VoteOutcome.Rejected(resp.error)
                else -> VoteOutcome.Failed
            }
        }
        return VoteOutcome.Failed
    }

    private suspend fun persistVote(locationId: Int, likes: Int, dislikes: Int, upvote: Boolean) {
        val current = dao.getLocationById(locationId) ?: return
        dao.insertLocations(
            listOf(
                current.copy(
                    likes = likes,
                    dislikes = dislikes,
                    lastVerified = if (upvote) nowUtcTimestamp() else current.lastVerified,
                ),
            ),
        )
    }

    override suspend fun getComments(locationId: Int): List<WcComment> = try {
        val resp = api.comments(locationId)
        if (resp.status == "success") resp.comments else emptyList()
    } catch (e: Exception) {
        // Read-only nicety — offline, or a missing endpoint serving homepage HTML with 200
        // (kotlinx turns that into a parse exception). Either way: no comments, not a crash.
        Log.w("EuroklicRepo", "getComments failed", e)
        emptyList()
    }

    private val errorJson = Json { ignoreUnknownKeys = true }

    /** Best-effort pull of the server's own message out of a non-2xx JSON error body. */
    private fun serverMessage(e: HttpException): String? = try {
        e.response()?.errorBody()?.string()
            ?.takeIf { it.isNotBlank() }
            ?.let { errorJson.decodeFromString<ApiResult>(it) }
            ?.let { it.error ?: it.message }
            ?.takeIf { it.isNotBlank() }
    } catch (_: Exception) {
        null
    }

    override suspend fun postComment(locationId: Int, text: String): PostCommentResult = try {
        val resp = api.postComment(PostCommentRequest(locationId, text.trim()))
        when {
            resp.success -> PostCommentResult.Success
            !resp.error.isNullOrBlank() -> PostCommentResult.Error(resp.error)
            !resp.message.isNullOrBlank() -> PostCommentResult.Error(resp.message)
            else -> PostCommentResult.Error(t("Komentář se nepodařilo odeslat."))
        }
    } catch (e: HttpException) {
        PostCommentResult.Error(
            when (e.code()) {
                401, 403 -> t("Přihlášení vypršelo. Přihlaste se prosím znovu.")
                400 -> serverMessage(e)
                    ?: t("Komentář se nepodařilo odeslat (zkontrolujte délku 3–2000 znaků, max 1 odkaz).")
                404 -> t("Tohle místo se nepodařilo najít.")
                409 -> t("Tenhle komentář jste už přidali.")
                429 -> t("Za poslední dobu jste přidali hodně příspěvků. Zkuste to později.")
                else -> "Chyba serveru (${e.code()})."
            },
        )
    } catch (e: SerializationException) {
        PostCommentResult.Error(t("Odpověď serveru se nepodařilo zpracovat."))
    } catch (e: Exception) {
        PostCommentResult.Error(t("Bez připojení. Zkuste to znovu, až budete online."))
    }

    override suspend fun reportProblem(
        locationId: Int,
        reason: cz.euroklicmapa.data.model.ReportReason,
        note: String?,
    ): ReportResult = try {
        val resp = api.reportProblem(
            cz.euroklicmapa.data.model.PostReportRequest(
                location_id = locationId,
                reason = reason.wireValue,
                note = note?.trim()?.takeIf { it.isNotBlank() },
            ),
        )
        when {
            resp.success -> ReportResult.Success
            !resp.error.isNullOrBlank() -> ReportResult.Error(resp.error)
            !resp.message.isNullOrBlank() -> ReportResult.Error(resp.message)
            else -> ReportResult.Error(t("Hlášení se nepodařilo odeslat."))
        }
    } catch (e: HttpException) {
        ReportResult.Error(
            when (e.code()) {
                401, 403 -> t("Přihlášení vypršelo. Přihlaste se prosím znovu.")
                400 -> serverMessage(e) ?: t("Hlášení se nepodařilo odeslat (zkontrolujte vyplněná pole).")
                404 -> t("Tohle místo se nepodařilo najít.")
                409 -> t("Tohle místo jste už nahlásili.")
                429 -> t("Za poslední hodinu jste toho nahlásili hodně. Zkuste to později.")
                else -> "Chyba serveru (${e.code()})."
            },
        )
    } catch (e: SerializationException) {
        ReportResult.Error(t("Odpověď serveru se nepodařilo zpracovat."))
    } catch (e: Exception) {
        ReportResult.Error(t("Bez připojení. Zkuste to znovu, až budete online."))
    }
}
