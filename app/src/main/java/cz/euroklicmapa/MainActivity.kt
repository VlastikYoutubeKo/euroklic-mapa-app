package cz.euroklicmapa

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import cz.euroklicmapa.data.prefs.ThemeMode
import cz.euroklicmapa.data.prefs.DesignVariant
import androidx.compose.runtime.remember
import cz.euroklicmapa.data.prefs.AppMode
import cz.euroklicmapa.data.prefs.AppModePrefs
import cz.euroklicmapa.data.prefs.AppModules
import cz.euroklicmapa.data.prefs.ModulesPrefs
import cz.euroklicmapa.ui.screens.OnboardingScreen
import kotlinx.coroutines.flow.map
import androidx.compose.runtime.LaunchedEffect
import cz.euroklicmapa.odjezdy.OdjezdyRoot
import cz.euroklicmapa.rideguide.RideGuide
import cz.euroklicmapa.rideguide.RideGuideHost
import cz.euroklicmapa.rideguide.RideGuideService
import androidx.compose.foundation.layout.Box
import cz.euroklicmapa.ui.screens.MainScreen
import cz.euroklicmapa.ui.theme.EuroklicTheme

/** Static app-shortcut action — must match the intent in res/xml/shortcuts.xml. */
private const val ACTION_NEAREST_WC = "cz.euroklicmapa.action.NEAREST_WC"
private const val ACTION_ODJEZDY = "cz.euroklicmapa.action.ODJEZDY"

/** Notification tap routing — keys must match [cz.euroklicmapa.notifications.QueuePollWorker]. */
private const val EXTRA_NAV = "nav"
private const val NAV_ADMIN_QUEUE = "admin_queue"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) cz.euroklicmapa.data.analytics.Analytics.track(cz.euroklicmapa.data.analytics.AnalyticsEvent.APP_OPEN)
        handleAuthCallback(intent)
        handleDeepLink(intent)
        handleShortcutIntent(intent)
        handleNavIntent(intent)
        val themeRepository = (application as EuroklicApplication).themeRepository
        setContent {
            val mode by themeRepository.mode.collectAsState(initial = ThemeMode.SYSTEM)
            val variant by themeRepository.variant.collectAsState(initial = DesignVariant.SOUCASNY)
            val dark = when (mode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val appMode by remember { AppModePrefs(applicationContext).mode }.collectAsState(initial = AppMode.EUROKLIC)
            val modulesPrefs = remember { ModulesPrefs(applicationContext) }
            val modules by modulesPrefs.modules.collectAsState(initial = AppModules.BOTH)
            // null while the first read is still pending, so the first-run screen never flashes.
            val onboardingDone by modulesPrefs.onboardingDone.map<Boolean, Boolean?> { it }.collectAsState(initial = null)
            // A part that is switched off is never on screen.
            LaunchedEffect(modules) {
                when (modules) {
                    AppModules.TOILETS -> AppModePrefs(applicationContext).set(AppMode.EUROKLIC)
                    AppModules.TRANSPORT -> AppModePrefs(applicationContext).set(AppMode.ODJEZDY)
                    AppModules.BOTH -> {}
                }
            }
            EuroklicTheme(darkTheme = dark, variant = variant) {
                Box {
                    when {
                        onboardingDone == null -> {}
                        onboardingDone == false -> OnboardingScreen(
                            onChoose = { choice -> lifecycleScope.launch { modulesPrefs.set(choice) } },
                            onSkip = { lifecycleScope.launch { modulesPrefs.skipOnboarding() } },
                        )
                        appMode == AppMode.ODJEZDY -> OdjezdyRoot()
                        else -> MainScreen()
                    }
                    RideGuideHost()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAuthCallback(intent)
        handleDeepLink(intent)
        handleShortcutIntent(intent)
        handleNavIntent(intent)
    }

    /**
     * Web deep link `euroklicmapa://detail?id=<int>&type=WC|PICKUP` — opens a specific place.
     * A different host from the auth callback (`auth-callback`), so it never falls into
     * [handleAuthCallback]'s branch. A pending flag on the Application is consumed once by
     * [MainScreen], mirroring the `nav=admin_queue` pattern.
     */
    private fun handleDeepLink(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme != "euroklicmapa" || data.host != "detail") return
        val id = data.getQueryParameter("id")?.toIntOrNull() ?: return
        val type = data.getQueryParameter("type")?.uppercase()
            .takeIf { it == "WC" || it == "PICKUP" } ?: "WC"
        (application as EuroklicApplication).requestDetailNav(id, type)
    }

    /**
     * Notification tap routing. The "Čeká na schválení" notification carries `nav=admin_queue`;
     * a pending flag on the Application is consumed once by [MainScreen], mirroring the launcher
     * shortcut pattern above. The "nearby" notification has no extra — it just opens the app.
     */
    private fun handleNavIntent(intent: Intent?) {
        if (intent?.getStringExtra(EXTRA_NAV) == RideGuideService.NAV_RIDE_GUIDE) RideGuide.showRunning()
        if (intent?.getStringExtra(EXTRA_NAV) == NAV_ADMIN_QUEUE) {
            (application as EuroklicApplication).requestAdminQueueNav()
        }
    }

    /**
     * Static launcher shortcut "Nejbližší WC" (res/xml/shortcuts.xml) — cold start lands in
     * [intent] here, warm start in [onNewIntent]. MapScreen consumes the pending flag.
     */
    private fun handleShortcutIntent(intent: Intent?) {
        if (intent?.action == ACTION_NEAREST_WC) {
            // The nearest-toilet flow lives on the Euroklíč map — leave Odjezdy mode first.
            lifecycleScope.launch { AppModePrefs(applicationContext).set(AppMode.EUROKLIC) }
            (application as EuroklicApplication).requestNearestShortcut()
        }
        if (intent?.action == ACTION_ODJEZDY) {
            lifecycleScope.launch { AppModePrefs(applicationContext).set(AppMode.ODJEZDY) }
        }
    }

    /**
     * OAuth callback — either the verified App Link
     * `https://euroklic.odjezdy.online/app/auth-callback` or the `euroklicmapa://auth-callback`
     * custom-scheme fallback, carrying `?code=…&state=…`.
     */
    private fun handleAuthCallback(intent: Intent?) {
        val data = intent?.data ?: return
        val isCustomScheme = data.scheme == "euroklicmapa" && data.host == "auth-callback"
        val isAppLink = data.scheme == "https" &&
            data.host == "euroklic.odjezdy.online" &&
            data.path == "/app/auth-callback"
        if (isCustomScheme || isAppLink) {
            (application as EuroklicApplication).authRepository.handleCallback(data)
        }
    }
}
