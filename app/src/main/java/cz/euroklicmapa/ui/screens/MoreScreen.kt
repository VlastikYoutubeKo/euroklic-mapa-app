package cz.euroklicmapa.ui.screens

import cz.euroklicmapa.util.t
import cz.euroklicmapa.ui.theme.contrastBorder
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import cz.euroklicmapa.EuroklicApplication
import cz.euroklicmapa.data.auth.AuthState
import cz.euroklicmapa.data.prefs.ThemeMode
import cz.euroklicmapa.data.prefs.DesignVariant
import cz.euroklicmapa.ui.theme.designPalette
import cz.euroklicmapa.ui.components.ChangelogDialog
import cz.euroklicmapa.ui.components.LoginDialog
import cz.euroklicmapa.data.prefs.AppMode
import cz.euroklicmapa.data.prefs.AppModePrefs
import cz.euroklicmapa.util.Changelog
import cz.euroklicmapa.widget.requestNearestWidget
import cz.euroklicmapa.ui.components.brandChipColors
import cz.euroklicmapa.ui.theme.EuroklicTheme
import cz.euroklicmapa.util.appVersionName
import cz.euroklicmapa.util.openUrl
import kotlinx.coroutines.launch

private const val URL_SITE = "https://euroklic.odjezdy.online/"
private const val URL_PRIVACY = "https://euroklic.odjezdy.online/soukromi.php"
private const val URL_TERMS = "https://euroklic.odjezdy.online/podminky"

/**
 * Kept deliberately short — this used to stack the full disclaimer + "co je Euroklíč" +
 * NRZP warning as three always-visible cards before any actionable content. That's now one tap
 * away via [AboutScreen]; everything here is either a setting or a destination.
 */
@Composable
fun MoreScreen(
    onAddPlace: () -> Unit = {},
    onOpenAdmin: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onOpenArticles: () -> Unit = {},
    onOpenFavorites: () -> Unit = {},
) {
    val context = LocalContext.current
    val app = context.applicationContext as EuroklicApplication
    val scope = rememberCoroutineScope()
    var showTour by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val themeMode by app.themeRepository.mode.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
    val designVariant by app.themeRepository.variant.collectAsStateWithLifecycle(initialValue = DesignVariant.SOUCASNY)

    val authState by app.authRepository.state.collectAsStateWithLifecycle()
    var showLoginDialog by remember { mutableStateOf(false) }
    var showChangelog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val loggedIn = authState is AuthState.LoggedIn
    val isAdmin = (authState as? AuthState.LoggedIn)?.me?.is_admin == true

    val version = remember(context) { appVersionName(context) }
    val update by cz.euroklicmapa.data.update.UpdateChecker.available(context)
        .collectAsStateWithLifecycle(initialValue = null)

    val nearbyNotif by app.notificationPrefs.nearbyEnabled.collectAsStateWithLifecycle(initialValue = false)
    val adminNotif by app.notificationPrefs.adminQueueEnabled.collectAsStateWithLifecycle(initialValue = true)
    val analyticsOn by cz.euroklicmapa.data.analytics.Analytics.enabled(context).collectAsStateWithLifecycle(initialValue = false)
    // POST_NOTIFICATIONS is requested lazily, only when a toggle is switched ON (API 33+).
    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* granted or not — the toggle keeps its state either way */ }
    fun maybeAskNotifPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                t("Nastavení"),
                style = MaterialTheme.typography.displaySmall,
                color = EuroklicTheme.extended.textStrong,
            )
        }

        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            update?.let { info ->
                UpdateCard(
                    version = info.version,
                    onDownload = { openUrl(context, info.page) },
                    onLater = { scope.launch { cz.euroklicmapa.data.update.UpdateChecker.dismiss(context, info.version) } },
                )
            }

            AuthCard(
                state = authState,
                onRequestLogin = { showLoginDialog = true },
                onLogout = { app.authRepository.logout() },
                onDeleteAccount = { showDeleteDialog = true },
            )

            SectionLabel(t("Co v aplikaci chcete"))
            ModulesChooser()

            SectionLabel(t("Vzhled"))
            Row(
                modifier = Modifier.selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = themeMode == mode,
                        onClick = { scope.launch { app.themeRepository.set(mode) } },
                        label = {
                            Text(
                                when (mode) {
                                    ThemeMode.SYSTEM -> t("Podle systému")
                                    ThemeMode.LIGHT -> t("Světlý")
                                    ThemeMode.DARK -> t("Tmavý")
                                },
                            )
                        },
                        colors = brandChipColors(),
                    )
                }
            }

            SectionLabel(t("Vzhled aplikace"))
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                DesignVariant.entries.forEach { variant ->
                    val preview = designPalette(variant, false)
                    val selected = designVariant == variant
                    val current = designVariant == DesignVariant.SOUCASNY
                    val selectedBackground = if (current) MaterialTheme.colorScheme.primaryContainer else EuroklicTheme.extended.selectedChip
                    val selectedText = if (selected) {
                        if (current) MaterialTheme.colorScheme.onPrimaryContainer else EuroklicTheme.extended.onSelectedChip
                    } else MaterialTheme.colorScheme.onSurface
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)
                            .selectable(
                                selected = designVariant == variant,
                                onClick = { scope.launch { app.themeRepository.setVariant(variant) } },
                                role = Role.RadioButton,
                            ).background(
                                if (selected) selectedBackground else Color.Transparent,
                                EuroklicTheme.shapes.card,
                            ).padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RadioButton(selected = selected, onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = selectedText))
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            listOf(preview.colors.primary, preview.extended.selectedChip).forEach { color ->
                                Box(Modifier.size(16.dp).clip(EuroklicTheme.shapes.small).background(color))
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            Text(when (variant) {
                                DesignVariant.SOUCASNY -> t("Současný")
                                DesignVariant.KONTRAST -> t("Kontrast")
                                DesignVariant.SVEZI -> t("Svěží")
                                DesignVariant.ZNACENI -> t("Značení")
                            }, style = MaterialTheme.typography.titleMedium, color = selectedText)
                            Text(when (variant) {
                                DesignVariant.SOUCASNY -> t("Původní modrý vzhled aplikace.")
                                DesignVariant.KONTRAST -> t("Větší písmo, výrazné obrysy a žlutý výběr.")
                                DesignVariant.SVEZI -> t("Zelené tóny a měkké zaoblené tvary.")
                                DesignVariant.ZNACENI -> t("Tmavě modré značení a hranatější tvary.")
                            }, style = MaterialTheme.typography.bodySmall,
                                color = if (selected) selectedText else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            SectionLabel(t("Soukromí"))
            SwitchRow(
                title = t("Pomoci vylepšit aplikaci anonymním měřením"),
                subtitle = t("Dobrovolné, ve výchozím stavu vypnuté. Posílá jen anonymní počty použití funkcí (např. otevření místa), nikdy polohu, hledaný text ani údaje o tobě."),
                checked = analyticsOn,
                onCheckedChange = { on -> scope.launch { cz.euroklicmapa.data.analytics.Analytics.setEnabled(context, on) } },
            )
            LinkRow(t("Zásady ochrany osobních údajů"), t("Co se měří a co ne")) { openUrl(context, URL_PRIVACY) }
            LinkRow(t("Podmínky použití"), t("Pravidla používání aplikace a webu")) { openUrl(context, URL_TERMS) }

            SectionLabel(t("Notifikace"))
            SwitchRow(
                title = t("Nové místo v okolí"),
                subtitle = t("Občas (max 1×/den) upozornění na nově přidané bezbariérové WC blízko tebe"),
                checked = nearbyNotif,
                onCheckedChange = { on ->
                    scope.launch { app.notificationPrefs.setNearbyEnabled(on) }
                    if (on) maybeAskNotifPermission()
                },
            )
            if (isAdmin) {
                SwitchRow(
                    title = t("Fronta ke schválení"),
                    subtitle = t("Když čeká nové místo nebo návrh fotky (kontrola každých 15 min)"),
                    checked = adminNotif,
                    onCheckedChange = { on ->
                        scope.launch { app.notificationPrefs.setAdminQueueEnabled(on) }
                        if (on) maybeAskNotifPermission()
                    },
                )
            }
            BatteryNote(
                onOpenSettings = {
                    runCatching {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null),
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                },
            )

            if (isAdmin) {
                SectionLabel(t("Moderace"))
                LinkRow(t("Ke schválení"), t("Fronta nových míst od uživatelů")) { onOpenAdmin() }
            }

            SectionLabel(t("Přispět"))
            LinkRow(
                t("Přidat místo"),
                if (loggedIn) t("Bezbariérové WC s Euroklíčem") else t("Nejdřív se přihlaste v kartě nahoře"),
            ) {
                if (loggedIn) onAddPlace() else showLoginDialog = true
            }

            SectionLabel(t("Odkazy"))
            LinkRow(t("Jak aplikace funguje"), t("Krátká ukázka krok za krokem")) { showTour = true }
            LinkRow(t("Články a návody"), t("Jak získat Euroklíč · Kde platí Euroklíč")) { onOpenArticles() }
            LinkRow("euroklic.odjezdy.online", t("Web, zdroje dat, nahlášení problému")) { openUrl(context, URL_SITE) }
            LinkRow(t("O projektu"), t("Nezávislý projekt, FAQ, podpora · verze %s", version)) { onOpenAbout() }
            LinkRow(t("Oblíbená místa"), t("Uložená místa na jednom místě")) { onOpenFavorites() }
            LinkRow(t("Widget na plochu"), t("Nejbližší WC jedním klepnutím")) { requestNearestWidget(context) }
            LinkRow(t("Co je nového"), t("Změny v jednotlivých verzích")) { showChangelog = true }

            Spacer(Modifier.padding(bottom = 24.dp))
        }
    }

    if (showTour) {
        val tourModules by remember { cz.euroklicmapa.data.prefs.ModulesPrefs(context).modules }
            .collectAsStateWithLifecycle(initialValue = cz.euroklicmapa.data.prefs.AppModules.BOTH)
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showTour = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        ) { AppTourScreen(tourModules, onDone = { showTour = false }) }
    }

    if (showChangelog) {
        val entries = remember(context) { Changelog.load(context) }
        ChangelogDialog(entries = entries, onDismiss = { showChangelog = false })
    }

    if (showLoginDialog) {
        LoginDialog(
            onDismiss = { showLoginDialog = false },
            onContinue = { openUrl(context, app.authRepository.buildLoginUri().toString()) },
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { if (!deleting) showDeleteDialog = false },
            title = { Text(t("Smazat účet a data?")) },
            text = {
                Text(
                    t("Odhlásíme tě a server smaže tvůj účet. Tvé jméno se odpojí od míst, komentářů, ") +
                        t("fotek a nahlášení, které jsi přidal — samotné příspěvky na mapě zůstanou. ") +
                        t("Tuto akci nelze vzít zpět."),
                )
            },
            confirmButton = {
                TextButton(
                    shape = EuroklicTheme.shapes.pill,
                    enabled = !deleting,
                    onClick = {
                        scope.launch {
                            deleting = true
                            val done = app.authRepository.deleteAccount()
                            deleting = false
                            if (done) showDeleteDialog = false
                        }
                    },
                ) {
                    if (deleting) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier
                                .size(18.dp)
                                .semantics { contentDescription = t("Mažu účet") },
                        )
                    } else {
                        Text(t("Smazat účet"), color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            dismissButton = {
                TextButton(shape = EuroklicTheme.shapes.pill, enabled = !deleting, onClick = { showDeleteDialog = false }) { Text(t("Zrušit")) }
            },
        )
    }
}

@Composable
private fun UpdateCard(version: String, onDownload: () -> Unit, onLater: () -> Unit) {
    Surface(
        border = contrastBorder(),
        color = EuroklicTheme.extended.cardSurface,
        shape = EuroklicTheme.shapes.card,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                t("Je dostupná nová verze %s", version),
                style = MaterialTheme.typography.titleMedium,
                color = EuroklicTheme.extended.textStrong,
            )
            Text(
                t("Nainstalujete ji ze stránky aplikace, stejně jako minule."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onDownload, modifier = Modifier.heightIn(min = 48.dp)) { Text(t("Stáhnout")) }
                TextButton(onClick = onLater, modifier = Modifier.heightIn(min = 48.dp)) { Text(t("Později")) }
            }
        }
    }
}

@Composable
private fun AuthCard(
    state: AuthState,
    onRequestLogin: () -> Unit,
    onLogout: () -> Unit,
    onDeleteAccount: () -> Unit,
) {
    Surface(
        border = contrastBorder(),
        color = EuroklicTheme.extended.cardSurface,
        shape = EuroklicTheme.shapes.card,
        modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(16.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (state) {
                is AuthState.Loading -> {
                    Icon(
                        Icons.Rounded.AccountCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(40.dp),
                    )
                    Text(
                        t("Načítám…"),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                is AuthState.LoggedOut -> {
                    Icon(
                        Icons.Rounded.AccountCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(40.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            t("Nepřihlášen"),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            t("Přihlaste se pro přidávání míst."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(shape = EuroklicTheme.shapes.pill, onClick = onRequestLogin) { Text(t("Přihlásit se")) }
                }

                is AuthState.LoggedIn -> {
                    val me = state.me
                    val avatar = me.avatar_url
                    if (!avatar.isNullOrBlank()) {
                        AsyncImage(
                            model = avatar,
                            contentDescription = null,
                            modifier = Modifier.size(40.dp).clip(CircleShape),
                        )
                    } else {
                        Icon(
                            Icons.Rounded.AccountCircle,
                            contentDescription = null,
                            tint = EuroklicTheme.extended.brandButton,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            me.username?.takeIf { it.isNotBlank() } ?: t("Přihlášen"),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            if (me.is_admin) t("Přihlášen · administrátor") else t("Přihlášen"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(shape = EuroklicTheme.shapes.pill, onClick = onLogout) { Text(t("Odhlásit")) }
                }
            }
        }

        if (state is AuthState.LoggedIn) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(shape = EuroklicTheme.shapes.pill, onClick = onDeleteAccount) {
                    Text(t("Smazat účet a data"), color = MaterialTheme.colorScheme.error)
                }
            }
        }
      }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        border = contrastBorder(),
        color = EuroklicTheme.extended.cardSurface,
        shape = EuroklicTheme.shapes.tile,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                // Whole row is the 48dp+ touch target; the Text pair is the accessible label.
                .toggleable(
                    value = checked,
                    role = Role.Switch,
                    onValueChange = onCheckedChange,
                )
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.size(12.dp))
            Switch(checked = checked, onCheckedChange = null)
        }
    }
}

@Composable
private fun BatteryNote(onOpenSettings: () -> Unit) {
    Surface(
        border = contrastBorder(),
        onClick = onOpenSettings,
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = EuroklicTheme.shapes.tile,
        // Clickable Surface carries no role by default — announce it as a button; the
        // clickable already merges the title + body into one focus stop.
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .semantics { role = Role.Button },
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                t("Notifikace nechodí?"),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                t("Některé telefony (Honor, Xiaomi, Samsung) zastavují aplikace na pozadí. ") +
                    t("Klepnutím otevřeš nastavení aplikace — vypni tam pro Euroklíč Mapa optimalizaci baterie."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 10.dp, start = 4.dp),
    )
}

@Composable
private fun LinkRow(title: String, subtitle: String, onClick: () -> Unit) {
    Surface(
        border = contrastBorder(),
        onClick = onClick,
        color = EuroklicTheme.extended.cardSurface,
        shape = EuroklicTheme.shapes.tile,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}


/** Switch the toilet or the transport part off entirely (no tab, no screen) — for people who want just one. */
@Composable
private fun ModulesChooser() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { cz.euroklicmapa.data.prefs.ModulesPrefs(context) }
    val current by prefs.modules.collectAsStateWithLifecycle(initialValue = cz.euroklicmapa.data.prefs.AppModules.BOTH)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            cz.euroklicmapa.data.prefs.AppModules.BOTH to t("Toalety i doprava"),
            cz.euroklicmapa.data.prefs.AppModules.TOILETS to t("Jen toalety"),
            cz.euroklicmapa.data.prefs.AppModules.TRANSPORT to t("Jen doprava"),
        ).forEach { (value, label) ->
            Surface(
                onClick = { scope.launch { prefs.set(value) } },
                color = if (current == value) MaterialTheme.colorScheme.primaryContainer else EuroklicTheme.extended.cardSurface,
                shape = EuroklicTheme.shapes.tile,
                border = contrastBorder() ?: androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    .semantics { selected = current == value; role = androidx.compose.ui.semantics.Role.RadioButton },
            ) {
                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    if (current == value) Icon(Icons.Rounded.Check, contentDescription = null)
                }
            }
        }
    }
}
