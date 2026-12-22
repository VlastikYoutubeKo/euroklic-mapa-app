package cz.euroklicmapa.ui.screens

import cz.euroklicmapa.data.prefs.WhatsNewPrefs
import cz.euroklicmapa.ui.components.AnnouncementBanner
import cz.euroklicmapa.ui.components.AppSection
import cz.euroklicmapa.data.prefs.AppMode
import cz.euroklicmapa.data.prefs.AppModePrefs
import kotlinx.coroutines.launch
import cz.euroklicmapa.ui.components.ChangelogDialog
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import cz.euroklicmapa.util.Changelog
import cz.euroklicmapa.util.ChangelogEntry
import cz.euroklicmapa.util.appVersionName
import cz.euroklicmapa.util.t
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import android.widget.Toast
import cz.euroklicmapa.EuroklicApplication
import cz.euroklicmapa.data.auth.AuthEvent
import cz.euroklicmapa.ui.navigation.Destinations
import cz.euroklicmapa.ui.theme.EuroklicTheme

@Composable
fun MainScreen() {
    val backStack = rememberNavBackStack(Destinations.Map)

    val context = LocalContext.current
    val app = context.applicationContext as EuroklicApplication
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val modules by remember { cz.euroklicmapa.data.prefs.ModulesPrefs(context).modules }
        .collectAsStateWithLifecycle(initialValue = cz.euroklicmapa.data.prefs.AppModules.BOTH)
    val transportOnly = modules == cz.euroklicmapa.data.prefs.AppModules.TRANSPORT
    // Without the toilet part, this root only exists to host Nastavení: open it, and let Back return to Doprava.
    LaunchedEffect(transportOnly) {
        // Nastavení is the root here, otherwise Back would land on the switched-off toilet map.
        if (transportOnly) {
            if (backStack.none { it is Destinations.More }) backStack.add(Destinations.More)
            while (backStack.first() !is Destinations.More) backStack.removeAt(0)
        } else if (backStack.first() is Destinations.More) {
            backStack.add(0, Destinations.Map)
        }
    }
    androidx.activity.compose.BackHandler(enabled = transportOnly) { scope.launch { AppModePrefs(context).set(AppMode.ODJEZDY) } }

    // Set by a tap on the "Čeká na schválení" notification (MainActivity → nav=admin_queue).
    // Consumed once here so warm-start re-navigation doesn't loop.
    val adminNavPending by app.pendingAdminQueueNav.collectAsStateWithLifecycle()
    LaunchedEffect(adminNavPending) {
        if (adminNavPending) {
            app.consumeAdminQueueNav()
            if (backStack.lastOrNull() !is Destinations.AdminQueue) backStack.add(Destinations.AdminQueue)
        }
    }

    // Set by the "Nastavení" tab of the Doprava screen: open settings straight away.
    val settingsNavPending by app.pendingSettingsNav.collectAsStateWithLifecycle()
    LaunchedEffect(settingsNavPending) {
        if (settingsNavPending) {
            app.consumeSettingsNav()
            if (backStack.lastOrNull() !is Destinations.More) backStack.add(Destinations.More)
        }
    }

    // Set by a `euroklicmapa://detail?id=…&type=…` deep link (MainActivity → requestDetailNav).
    // Consumed once here; the last-entry guard stops a re-add on rotation/recompose.
    val detailNavPending by app.pendingDetailNav.collectAsStateWithLifecycle()
    LaunchedEffect(detailNavPending) {
        val pending = detailNavPending ?: return@LaunchedEffect
        app.consumeDetailNav()
        val target = Destinations.Detail(pending.id.toString(), pending.type)
        if (backStack.lastOrNull() != target) backStack.add(target)
    }

    // "What's new" once after an update: nothing on a fresh install, the new version's notes after an upgrade.
    var whatsNew by remember { mutableStateOf<ChangelogEntry?>(null) }
    LaunchedEffect(Unit) {
        val prefs = WhatsNewPrefs(context)
        val current = appVersionName(context)
        val last = prefs.lastSeenVersion()
        if (last != current) {
            prefs.setLastSeenVersion(current)
            if (last.isNotEmpty()) whatsNew = Changelog.entryFor(current, Changelog.load(context))
        }
    }
    whatsNew?.let { entry -> ChangelogDialog(entries = listOf(entry), onDismiss = { whatsNew = null }) }

    LaunchedEffect(Unit) {
        cz.euroklicmapa.data.update.UpdateChecker.refreshIfDue(context)
        cz.euroklicmapa.data.update.UpdateChecker.takeAnnouncement(context)?.let { info ->
            Toast.makeText(context, t("Je dostupná nová verze %s (Nastavení)", info.version), Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(Unit) {
        app.authRepository.events.collect { ev ->
            val msg = when (ev) {
                is AuthEvent.SignedIn ->
                    if (ev.username.isBlank()) t("Přihlášeno") else t("Přihlášen jako %s", ev.username)
                is AuthEvent.Error -> ev.message
                is AuthEvent.Info -> ev.message
            }
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
        }
    }

    val itemColors = NavigationSuiteDefaults.itemColors(
        navigationBarItemColors = NavigationBarItemDefaults.colors(
            selectedIconColor = EuroklicTheme.extended.onNavIndicator,
            selectedTextColor = EuroklicTheme.extended.navActive,
            indicatorColor = EuroklicTheme.extended.navIndicator,
            unselectedIconColor = EuroklicTheme.extended.navText,
            unselectedTextColor = EuroklicTheme.extended.navText,
        ),
    )

    fun go(target: Destinations) {
        if (backStack.lastOrNull() != target) backStack.add(target)
    }

    NavigationSuiteScaffold(
        navigationSuiteColors = if (EuroklicTheme.variant == cz.euroklicmapa.data.prefs.DesignVariant.SOUCASNY)
            NavigationSuiteDefaults.colors() else NavigationSuiteDefaults.colors(
            navigationBarContainerColor = EuroklicTheme.extended.navBackground,
            navigationRailContainerColor = EuroklicTheme.extended.navBackground,
        ),
        containerColor = MaterialTheme.colorScheme.background,
        navigationSuiteItems = {
            val top = backStack.lastOrNull()
            val inSettings = top is Destinations.More || top is Destinations.About || top is Destinations.Articles ||
                top is Destinations.ArticleDetail || top is Destinations.AddPlace || top is Destinations.AdminQueue
            if (!transportOnly) item(
                selected = !inSettings,
                onClick = { while (backStack.size > 1) backStack.removeAt(backStack.size - 1) },
                icon = { Icon(AppSection.TOALETY.icon, contentDescription = null) },
                label = { Text(AppSection.TOALETY.label) },
                colors = itemColors,
            )
            if (modules != cz.euroklicmapa.data.prefs.AppModules.TOILETS) item(
                selected = false,
                onClick = { scope.launch { AppModePrefs(context).set(AppMode.ODJEZDY) } },
                icon = { Icon(AppSection.DOPRAVA.icon, contentDescription = null) },
                label = { Text(AppSection.DOPRAVA.label) },
                colors = itemColors,
            )
            item(
                selected = inSettings,
                onClick = {
                    while (backStack.size > 1 && backStack.lastOrNull() !is Destinations.More) backStack.removeAt(backStack.size - 1)
                    if (backStack.lastOrNull() !is Destinations.More) go(Destinations.More)
                },
                icon = { Icon(AppSection.NASTAVENI.icon, contentDescription = null) },
                label = { Text(AppSection.NASTAVENI.label) },
                colors = itemColors,
            )
        },
    ) {
        val announcements by app.announcementRepository.visible.collectAsState(initial = emptyList())
        LaunchedEffect(Unit) { app.announcementRepository.refresh() }
        val topLevel = backStack.lastOrNull().let {
            it is Destinations.Map || it is Destinations.List || it is Destinations.Favorites || it is Destinations.More
        }
        val notice = announcements.firstOrNull()?.takeIf { topLevel }
        Column(modifier = Modifier.fillMaxSize()) {
        if (notice != null) {
            AnnouncementBanner(
                announcement = notice,
                onDismiss = { app.announcementRepository.dismiss(notice.id) },
                onViewed = app.announcementRepository::trackViewed,
                modifier = Modifier.statusBarsPadding(),
            )
        }
        Box(modifier = Modifier.weight(1f).then(if (notice != null) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier)) {
        NavDisplay(
            backStack = backStack,
            // Default decorators don't scope ViewModels per entry; without this every Detail
            // entry would share one DetailViewModel (stale id).
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator<NavKey>(),
                rememberViewModelStoreNavEntryDecorator<NavKey>(),
            ),
        ) { key ->
            when (key) {
                is Destinations.Map -> NavEntry(key) {
                    MapScreen(
                        onMarkerClick = { id, type -> backStack.add(Destinations.Detail(id, type)) },
                        onAddPlace = { backStack.add(Destinations.AddPlace) },
                        onOpenList = { backStack.add(Destinations.List) },
                    )
                }

                is Destinations.List -> NavEntry(key) {
                    ListScreen(onItemClick = { id, type -> backStack.add(Destinations.Detail(id, type)) })
                }

                is Destinations.Favorites -> NavEntry(key) {
                    FavoritesScreen(onItemClick = { id, type -> backStack.add(Destinations.Detail(id, type)) })
                }

                is Destinations.More -> NavEntry(key) {
                    MoreScreen(
                        onAddPlace = { backStack.add(Destinations.AddPlace) },
                        onOpenAdmin = { backStack.add(Destinations.AdminQueue) },
                        onOpenAbout = { backStack.add(Destinations.About) },
                        onOpenArticles = { backStack.add(Destinations.Articles) },
                        onOpenFavorites = { backStack.add(Destinations.Favorites) },
                    )
                }

                is Destinations.About -> NavEntry(key) {
                    AboutScreen(
                        onBack = { if (backStack.size > 1) backStack.removeAt(backStack.size - 1) },
                    )
                }

                is Destinations.Articles -> NavEntry(key) {
                    ArticlesScreen(
                        onOpenArticle = { slug -> backStack.add(Destinations.ArticleDetail(slug)) },
                        onBack = { if (backStack.size > 1) backStack.removeAt(backStack.size - 1) },
                    )
                }

                is Destinations.ArticleDetail -> NavEntry(key) {
                    ArticleDetailScreen(
                        slug = key.slug,
                        onBack = { if (backStack.size > 1) backStack.removeAt(backStack.size - 1) },
                    )
                }

                is Destinations.AddPlace -> NavEntry(key) {
                    AddPlaceScreen(
                        onDone = { if (backStack.size > 1) backStack.removeAt(backStack.size - 1) },
                    )
                }

                is Destinations.AdminQueue -> NavEntry(key) {
                    AdminQueueScreen(
                        onBack = { if (backStack.size > 1) backStack.removeAt(backStack.size - 1) },
                        onOpenPlace = { id -> backStack.add(Destinations.Detail(id.toString(), "WC")) },
                    )
                }

                is Destinations.Detail -> NavEntry(key) {
                    DetailScreen(
                        id = key.id,
                        type = key.type,
                        onBack = { if (backStack.size > 1) backStack.removeAt(backStack.size - 1) },
                    )
                }

                else -> NavEntry(key) { Text(t("Neznámý cíl")) }
            }
        }
        }
        }
    }
}
