package cz.euroklicmapa

import android.app.Application
import androidx.room.Room
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.SvgDecoder
import cz.euroklicmapa.data.auth.AuthRepository
import cz.euroklicmapa.data.auth.AuthTokenHolder
import cz.euroklicmapa.data.auth.SecureTokenStore
import cz.euroklicmapa.data.location.LocationRepository
import cz.euroklicmapa.data.local.EuroklicDatabase
import cz.euroklicmapa.data.prefs.NotificationPrefs
import cz.euroklicmapa.data.prefs.ThemeRepository
import cz.euroklicmapa.data.prefs.VotePrefs
import cz.euroklicmapa.data.remote.AuthInterceptor
import cz.euroklicmapa.data.remote.EuroklicApi
import cz.euroklicmapa.data.remote.GeocodingRepository
import cz.euroklicmapa.data.repository.AddPlaceRepository
import cz.euroklicmapa.data.repository.AdminRepository
import cz.euroklicmapa.data.repository.EuroklicRepository
import cz.euroklicmapa.data.repository.EuroklicRepositoryImpl
import cz.euroklicmapa.data.repository.FavoritesRepository
import cz.euroklicmapa.notifications.NotificationChannels
import cz.euroklicmapa.notifications.QueuePollWorker
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Manual DI container. The app is small enough that a ViewModelProvider.Factory per screen
 * pulling from here is simpler than a DI framework.
 */
class EuroklicApplication : Application(), ImageLoaderFactory {

    /** Adds SVG support (station floor plans, `api_floorplan.php`) to every `AsyncImage` in the
     *  app — a no-op decoder step for the ordinary JPEG/PNG photo uploads. */
    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .components { add(SvgDecoder.Factory()) }
            .build()

    lateinit var repository: EuroklicRepository
        private set

    lateinit var locationRepository: LocationRepository
        private set

    lateinit var favoritesRepository: FavoritesRepository
        private set

    lateinit var authRepository: AuthRepository
        private set

    lateinit var addPlaceRepository: AddPlaceRepository
        private set

    lateinit var adminRepository: AdminRepository
        private set

    /** Exposed for [QueuePollWorker] (no ViewModel layer in a background worker). */
    lateinit var api: EuroklicApi
        private set

    val announcementRepository: cz.euroklicmapa.data.announcements.AnnouncementRepository by lazy {
        cz.euroklicmapa.data.announcements.AnnouncementRepository(applicationContext, api, appScope)
    }
    val geocodingRepository: GeocodingRepository by lazy { GeocodingRepository() }
    val themeRepository: ThemeRepository by lazy { ThemeRepository(applicationContext) }
    val notificationPrefs: NotificationPrefs by lazy { NotificationPrefs(applicationContext) }
    val votePrefs: VotePrefs by lazy { VotePrefs(applicationContext) }

    /**
     * Set by the "Nejbližší WC" launcher shortcut (static intent action handled in
     * MainActivity); consumed once by MapScreen, which runs the nearest-place flow.
     */
    private val _pendingNearestShortcut = MutableStateFlow(false)
    val pendingNearestShortcut: StateFlow<Boolean> = _pendingNearestShortcut.asStateFlow()

    fun requestNearestShortcut() {
        _pendingNearestShortcut.value = true
    }

    fun consumeNearestShortcut() {
        _pendingNearestShortcut.value = false
    }

    /**
     * Set when the "Čeká na schválení" notification is tapped (routed through [MainActivity] with
     * an `nav=admin_queue` extra); consumed once by [ui.screens.MainScreen], which pushes
     * [ui.navigation.Destinations.AdminQueue].
     */
    private val _pendingAdminQueueNav = MutableStateFlow(false)
    val pendingAdminQueueNav: StateFlow<Boolean> = _pendingAdminQueueNav.asStateFlow()

    fun requestAdminQueueNav() {
        _pendingAdminQueueNav.value = true
    }

    fun consumeAdminQueueNav() {
        _pendingAdminQueueNav.value = false
    }

    /** Set by the Doprava screen's "Nastavení" tab: settings live in the toilet root, so switch there and open them. */
    private val _pendingSettingsNav = MutableStateFlow(false)
    val pendingSettingsNav: StateFlow<Boolean> = _pendingSettingsNav.asStateFlow()

    fun requestSettingsNav() {
        _pendingSettingsNav.value = true
    }

    fun consumeSettingsNav() {
        _pendingSettingsNav.value = false
    }

    /**
     * Set when a `euroklicmapa://detail?id=…&type=…` deep link is opened (routed through
     * [MainActivity]); consumed once by [ui.screens.MainScreen], which pushes
     * [ui.navigation.Destinations.Detail]. Mirrors [pendingAdminQueueNav].
     */
    private val _pendingDetailNav = MutableStateFlow<PendingDetail?>(null)
    val pendingDetailNav: StateFlow<PendingDetail?> = _pendingDetailNav.asStateFlow()

    fun requestDetailNav(id: Int, type: String) {
        _pendingDetailNav.value = PendingDetail(id, type)
    }

    fun consumeDetailNav() {
        _pendingDetailNav.value = null
    }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        cz.euroklicmapa.data.analytics.Analytics.init(this)
        // Older versions stored Mapy.com tiles, which the terms forbid. A no-op once they are gone.
        kotlin.concurrent.thread(name = "delete-tiles") { cz.euroklicmapa.ui.map.deleteStoredTiles(this) }

        val database = Room.databaseBuilder(
            this,
            EuroklicDatabase::class.java,
            "euroklic.db",
        )
            .addMigrations(
                EuroklicDatabase.MIGRATION_3_4,
                EuroklicDatabase.MIGRATION_4_5,
                EuroklicDatabase.MIGRATION_5_6,
                EuroklicDatabase.MIGRATION_6_7,
                EuroklicDatabase.MIGRATION_7_8,
                EuroklicDatabase.MIGRATION_8_9,
                EuroklicDatabase.MIGRATION_9_10,
                EuroklicDatabase.MIGRATION_10_11,
                EuroklicDatabase.MIGRATION_11_12,
            )
            // Fallback for the un-migrated v1/v2/v3 gaps; from v4 on `favorites` is preserved.
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

        val tokenHolder = AuthTokenHolder()
        val secureTokenStore = SecureTokenStore()

        val json = Json { ignoreUnknownKeys = true }
        val client = OkHttpClient.Builder()
            // The feeds are single large GeoJSON payloads built on the fly by a PHP+SQLite
            // backend; the default 10 s read timeout is too tight on a slow link.
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .callTimeout(90, TimeUnit.SECONDS)
            // `/api_locations.php` + `/api_pickup_points.php` send `ETag` + `Cache-Control:
            // no-cache` (revalidate every time). OkHttp's cache turns each refresh into a
            // conditional GET (`If-None-Match: "<etag>"`); on `304` it replays the stored body
            // so the repository still gets a full FeatureCollection but nothing crossed the
            // wire. The cache key is the full URL incl. query string, so the `near=`/`bbox=`
            // variants each keep their own ETag, exactly as the backend computes them. Other
            // endpoints send no cache headers, so nothing else is stored.
            .cache(Cache(File(cacheDir, "http_cache"), 20L * 1024 * 1024))
            // Voting keeps an anonymous PHPSESSID across /api_csrf.php → /api_vote.php.
            .cookieJar(SessionCookieJar())
            // Adds `Authorization: Bearer` when signed in; clears the token on a 401; swaps in a
            // fresher token when the server returns one via `X-Refreshed-Token`.
            .addInterceptor(
                AuthInterceptor(
                    tokenHolder,
                    onUnauthorized = { if (::authRepository.isInitialized) authRepository.onUnauthorized() },
                    onTokenRefreshed = { if (::authRepository.isInitialized) authRepository.onTokenRefreshed(it) },
                ),
            )
            // Debug builds only: log method + URL + status + timing (BASIC — no headers, no
            // bodies, so the Bearer token never hits logcat). Enough to see e.g. whether a
            // comment POST returned 200 or an error.
            .apply {
                if (BuildConfig.DEBUG) {
                    addInterceptor(
                        HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC },
                    )
                }
            }
            .build()
        val retrofit = Retrofit.Builder()
            .baseUrl(EuroklicApi.BASE_URL)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()

        api = retrofit.create(EuroklicApi::class.java)

        locationRepository = LocationRepository(applicationContext)
        repository = EuroklicRepositoryImpl(api, database.dao(), locationRepository)
        favoritesRepository = FavoritesRepository(database.dao())
        authRepository = AuthRepository(applicationContext, api, tokenHolder, secureTokenStore, appScope)
        addPlaceRepository = AddPlaceRepository(api, applicationContext)
        adminRepository = AdminRepository(api)

        NotificationChannels.register(this)
        schedulePolling()
    }

    /**
     * One periodic worker (15 min). All the gating — prefs on/off, admin vs. not, location known —
     * lives inside [QueuePollWorker.doWork], so login/logout needs no reschedule; KEEP keeps the
     * existing schedule across restarts.
     */
    private fun schedulePolling() {
        val request = PeriodicWorkRequestBuilder<QueuePollWorker>(15, TimeUnit.MINUTES)
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(),
            )
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "queue_poll",
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }
}

/** A pending deep-link navigation to a place detail (`euroklicmapa://detail?id=…&type=…`). */
data class PendingDetail(val id: Int, val type: String)

/** In-memory cookie jar, per host, merged by name. Enough to hold one session cookie. */
private class SessionCookieJar : CookieJar {
    private val byHost = HashMap<String, MutableMap<String, Cookie>>()

    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val jar = byHost.getOrPut(url.host) { HashMap() }
        for (c in cookies) jar[c.name] = c
    }

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        val jar = byHost[url.host] ?: return emptyList()
        jar.values.removeAll { it.expiresAt < now }
        return jar.values.toList()
    }
}
