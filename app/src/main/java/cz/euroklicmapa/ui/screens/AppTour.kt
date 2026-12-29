package cz.euroklicmapa.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.euroklicmapa.data.prefs.AppModules
import cz.euroklicmapa.rideguide.RideVoice
import cz.euroklicmapa.ui.theme.EuroklicTheme
import cz.euroklicmapa.util.t

/** One step of "Jak aplikace funguje". */
enum class TourStep { FIND, CARD, NAVIGATE, RIDE_GUIDE, TRANSPORT }

/** Only the parts the person has switched on (the ride guide opens from a toilet's "Spojení MHD"). */
fun tourSteps(modules: AppModules): List<TourStep> = when (modules) {
    AppModules.TOILETS -> listOf(TourStep.FIND, TourStep.CARD, TourStep.NAVIGATE, TourStep.RIDE_GUIDE)
    AppModules.TRANSPORT -> listOf(TourStep.TRANSPORT)
    AppModules.BOTH -> TourStep.entries
}

/** Asked right after the first-run choice: the tour never starts by itself. */
@Composable
fun TourQuestionScreen(onYes: () -> Unit, onNo: () -> Unit) {
    TourPage {
        Text(
            t("Chcete ukázat, jak to funguje?"),
            style = MaterialTheme.typography.headlineLarge,
            color = EuroklicTheme.extended.textStrong,
            modifier = Modifier.semantics { heading() },
        )
        Text(t("Zabere to asi minutu. Ukázku najdete kdykoli i v Nastavení."), style = MaterialTheme.typography.bodyLarge)
        TourMainButton(t("Ano, ukázat"), onYes)
        OutlinedButton(
            onClick = onNo,
            shape = EuroklicTheme.shapes.pill,
            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
        ) { Text(t("Ne, rovnou začít"), style = MaterialTheme.typography.titleMedium) }
    }
}

/** Short tour with small pictures of the real buttons. Asks for no permission and sends nothing. */
@Composable
fun AppTourScreen(modules: AppModules, onDone: () -> Unit) {
    val steps = remember(modules) { tourSteps(modules) }
    var index by rememberSaveable { mutableIntStateOf(0) }
    val step = steps[index.coerceIn(steps.indices)]
    BackHandler { if (index > 0) index-- else onDone() }

    TourPage(scrollKey = index) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                t("Krok %s ze %s", index + 1, steps.size),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            if (index < steps.lastIndex) {
                TextButton(onClick = onDone, modifier = Modifier.heightIn(min = 48.dp)) { Text(t("Přeskočit")) }
            }
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            Text(
                step.title(),
                style = MaterialTheme.typography.headlineMedium,
                color = EuroklicTheme.extended.textStrong,
                modifier = Modifier.semantics { heading() },
            )
            Text(step.text(), style = MaterialTheme.typography.bodyLarge)
        }
        StepPicture(step)
        if (step == TourStep.RIDE_GUIDE) VoiceSample()
        TourMainButton(if (index == steps.lastIndex) t("Hotovo") else t("Další")) {
            if (index == steps.lastIndex) onDone() else index++
        }
        if (index > 0) {
            TextButton(onClick = { index-- }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(t("Zpět")) }
        }
    }
}

private fun TourStep.title(): String = when (this) {
    TourStep.FIND -> t("Najděte nejbližší WC")
    TourStep.CARD -> t("Podívejte se, co je to za místo")
    TourStep.NAVIGATE -> t("Nechte se dovést")
    TourStep.RIDE_GUIDE -> t("Průvodce vám řekne, kdy vystoupit")
    TourStep.TRANSPORT -> t("Odjezdy a vozidla")
}

private fun TourStep.text(): String = when (this) {
    TourStep.FIND -> t("Na mapě klepněte na modré tlačítko se šipkou. Aplikace se zeptá na polohu a najde nejbližší toaletu. Nechcete polohu povolit? Napište nahoru adresu.")
    TourStep.CARD -> t("Dole se ukáže karta místa: jak je daleko a jestli ostatním klíč fungoval. Víc najdete pod „Zobrazit podrobnosti“.")
    TourStep.NAVIGATE -> t("„Navigovat“ otevře mapy v telefonu a ty vás dovedou pěšky. Autobusem, tramvají nebo vlakem? V podrobnostech místa zvolte „Spojení MHD“.")
    TourStep.RIDE_GUIDE -> t("U nalezeného spojení zapněte „Průvodce během jízdy“. Sleduje cestu a před vaší zastávkou vás upozorní i hlasem.")
    TourStep.TRANSPORT -> t("V záložce Doprava klepněte na zastávku a uvidíte nejbližší odjezdy. Na mapě jsou i vozidla, která právě jedou.")
}

/** Decorative: TalkBack reads the text above, the pictures are not real buttons. */
@Composable
private fun StepPicture(step: TourStep) {
    Surface(
        shape = EuroklicTheme.shapes.tile,
        color = EuroklicTheme.extended.cardSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            when (step) {
                TourStep.FIND -> {
                    PictureRow(Icons.Rounded.NearMe, t("Najde nejbližší WC"), filled = true)
                    PictureRow(Icons.Rounded.Search, t("Hledat adresu"))
                }
                TourStep.CARD -> {
                    Text(t("WC v nákupním centru"), style = MaterialTheme.typography.titleLarge)
                    Text("✓ " + t("Ověřeno · %s👍", 4), style = MaterialTheme.typography.titleSmall, color = EuroklicTheme.extended.success)
                    Text("350 m", style = MaterialTheme.typography.bodyLarge)
                }
                TourStep.NAVIGATE -> {
                    PicturePill(t("Navigovat"), filled = true)
                    PicturePill(t("Spojení MHD"), filled = false)
                }
                TourStep.RIDE_GUIDE -> {
                    Text(t("Příští zastávka je vaše: %s", t("Náměstí")), style = MaterialTheme.typography.titleLarge)
                    Text(t("Připravte se na výstup."), style = MaterialTheme.typography.bodyLarge)
                }
                TourStep.TRANSPORT -> {
                    PictureRow(Icons.Rounded.DirectionsBus, "12 · " + t("Náměstí") + " · 3 min", filled = true)
                    PictureRow(Icons.Rounded.DirectionsBus, "5 · " + t("Nádraží") + " · 8 min", filled = true)
                }
            }
        }
    }
}

@Composable
private fun PictureRow(icon: ImageVector, text: String, filled: Boolean = false) {
    val background = if (filled) EuroklicTheme.extended.brandButton else Color.Transparent
    val tint = if (filled) EuroklicTheme.extended.onBrandButton else MaterialTheme.colorScheme.onSurface
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(
            Modifier.background(background, EuroklicTheme.shapes.tile).padding(12.dp),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp)) }
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun PicturePill(text: String, filled: Boolean) {
    Surface(
        shape = EuroklicTheme.shapes.pill,
        color = if (filled) EuroklicTheme.extended.brandButton else Color.Transparent,
        contentColor = if (filled) EuroklicTheme.extended.onBrandButton else MaterialTheme.colorScheme.onSurface,
        border = if (filled) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(Modifier.padding(12.dp), contentAlignment = Alignment.Center) {
            Text(text, style = MaterialTheme.typography.titleSmall)
        }
    }
}

/** Speaks only after a tap, with the same voice the ride guide uses. */
@Composable
private fun VoiceSample() {
    val context = LocalContext.current
    var played by remember { mutableIntStateOf(0) }
    var voice by remember { mutableStateOf<RideVoice?>(null) }
    var failed by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { voice?.shutdown() } }
    LaunchedEffect(played) {
        if (played == 0) return@LaunchedEffect
        voice?.shutdown()
        failed = false
        voice = RideVoice(context, onUnavailable = { failed = true }).also {
            it.speak(t("Příští zastávka je vaše: %s", t("Náměstí")) + ". " + t("Připravte se na výstup."))
        }
    }
    OutlinedButton(
        onClick = { played++ },
        shape = EuroklicTheme.shapes.pill,
        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
    ) {
        Icon(Icons.Rounded.VolumeUp, contentDescription = null)
        Text(t("Přehrát ukázku hlasu"), modifier = Modifier.padding(start = 10.dp), fontWeight = FontWeight.SemiBold)
    }
    if (failed) {
        Text(
            t("Telefon nemá nastavený hlas pro čtení textu."),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

@Composable
private fun TourMainButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = EuroklicTheme.shapes.pill,
        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = EuroklicTheme.extended.brandButton,
            contentColor = EuroklicTheme.extended.onBrandButton,
        ),
    ) { Text(text, style = MaterialTheme.typography.titleMedium) }
}

@Composable
private fun TourPage(scrollKey: Any = Unit, content: @Composable () -> Unit) {
    val scroll = rememberScrollState()
    LaunchedEffect(scrollKey) { scroll.scrollTo(0) }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.safeDrawingPadding().verticalScroll(scroll).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) { content() }
    }
}
