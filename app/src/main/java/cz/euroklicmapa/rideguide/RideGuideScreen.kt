package cz.euroklicmapa.rideguide

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.euroklicmapa.odjezdy.JourneyClock
import cz.euroklicmapa.odjezdy.JourneyLeg
import cz.euroklicmapa.odjezdy.transferWalkBefore
import cz.euroklicmapa.ui.map.RideRouteMap
import cz.euroklicmapa.ui.theme.EuroklicTheme
import cz.euroklicmapa.ui.theme.contrastBorder
import cz.euroklicmapa.util.formatDistance
import cz.euroklicmapa.util.t
import kotlinx.coroutines.delay

/** App-wide host: the full-screen guide when requested, and a pill to get back to a running guide. */
@Composable
fun RideGuideHost() {
    val request by RideGuide.screen.collectAsStateWithLifecycle()
    val running by RideGuide.state.collectAsStateWithLifecycle()

    if (running != null && request == null) {
        Box(Modifier.fillMaxSize().statusBarsPadding().padding(top = 4.dp), contentAlignment = Alignment.TopCenter) {
            Button(
                onClick = RideGuide::showRunning,
                modifier = Modifier.heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EuroklicTheme.extended.brandButton,
                    contentColor = EuroklicTheme.extended.onBrandButton,
                ),
            ) { Text(t("Průvodce běží, klepnutím ho otevřete")) }
        }
    }

    request?.let { req ->
        Dialog(onDismissRequest = RideGuide::hide, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    TextButton(onClick = RideGuide::hide, modifier = Modifier.heightIn(min = 48.dp)) { Text(t("Zavřít")) }
                    Text(t("Průvodce"), style = MaterialTheme.typography.titleLarge)
                    Text(t("Cíl: %s", req.placeName), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val state = running
                    if (state != null && state.journey == req.journey) Running(state) else Intro(req, otherRunning = state != null)
                }
            }
        }
    }
}

@Composable
private fun Panel(content: @Composable () -> Unit) {
    Surface(
        shape = EuroklicTheme.shapes.card,
        color = EuroklicTheme.extended.cardSurface,
        border = contrastBorder(),
        modifier = Modifier.fillMaxWidth(),
    ) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() } }
}

@Composable
private fun MainButton(text: String, onClick: () -> Unit) {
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
private fun Intro(request: RideGuideScreenRequest, otherRunning: Boolean) {
    val context = LocalContext.current
    var denied by remember { mutableStateOf(false) }

    fun startGuide() {
        if (RideGuide.begin(request.journey, request.placeName, request.destination)) RideGuideService.start(context)
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        // Location is a must; a refused notification permission only gets a warning in the running guide.
        if (RideGuideService.hasLocationPermission(context)) startGuide() else denied = true
    }

    Panel {
        Text(t("Průvodce během jízdy sleduje polohu telefonu a upozorní vás, než budete vystupovat."), style = MaterialTheme.typography.bodyLarge)
        Text(t("Polohu sleduje jen po spuštění a do ukončení, i se zhasnutou obrazovkou. Z telefonu ji nikam neposílá."), style = MaterialTheme.typography.bodyMedium)
        Text(t("Na výstup upozorní oznámením. Povolte je, až se aplikace zeptá."), style = MaterialTheme.typography.bodyMedium)
        Text(t("Je to jen pomůcka. Poloha bývá nepřesná a pod zemí nefunguje, upozornění může přijít pozdě nebo vůbec. Sledujte i hlášení ve vozidle."), style = MaterialTheme.typography.bodyMedium)
        Text(t("Upozornění řekne nahlas jako navigace, ztlumí hudbu a ozve se i se zhasnutou obrazovkou. Hlas jde vypnout."), style = MaterialTheme.typography.bodyMedium)
        VoiceSwitch()
        Text(t("Některé telefony aplikace na pozadí uspávají. Pro jistotu nechte aplikaci v nastavení baterie bez omezení."), style = MaterialTheme.typography.bodyMedium)
    }
    if (otherRunning) {
        Text(t("Spuštěním se ukončí průvodce, který teď běží."), style = MaterialTheme.typography.bodySmall)
    }
    if (denied) {
        Text(t("Bez přístupu k poloze průvodce nejde spustit. Povolte polohu v nastavení aplikace."), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
    }
    MainButton(t("Spustit průvodce")) {
        val wanted = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val missing = wanted.filter { ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) startGuide() else launcher.launch(wanted.toTypedArray())
    }
}

@Composable
private fun Running(state: RideGuideState) {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(5_000)
        }
    }
    val ride = state.currentRide

    if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
        Warning(t("Oznámení jsou vypnutá. Upozornění uvidíte, jen když budete mít průvodce otevřeného."))
    }
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
        Warning(t("Je zapnutá jen přibližná poloha. Pro upozornění na výstup povolte v Nastavení přesnou polohu."))
    }
    if (state.journey.incomplete) {
        Warning(t("Jízdní řády pro tento den jsou neúplné. Spojení může být zastaralé, sledujte hlášení ve vozidle."))
    }
    if (ride != null && (state.lastFix == null || now - state.lastFix > 60_000)) {
        Warning(t("Čekám na polohu. Řiďte se hlášením ve vozidle."))
    }

    if (ride == null) {
        Panel {
            Text(t("Dojděte pěšky k cíli"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            if (state.journey.walkFromEnd.meters > 0) Text(formatDistance(state.journey.walkFromEnd.meters))
            Text(t("Sledování polohy je už vypnuté."), style = MaterialTheme.typography.bodySmall)
        }
        RouteMap(state)
    } else {
        RidePanel(state, ride, now)
        RouteMap(state)
        StopTimeline(state, ride)
        if (state.phase == RidePhase.WAITING) MainButton(t("Jsem ve vozidle")) { RideGuideService.boarded(context) }
        else MainButton(t("Jsem venku, další krok")) { RideGuideService.exited(context) }
    }
    VoiceSwitch()
    OutlinedButton(
        onClick = {
            RideGuideService.stop(context)
            RideGuide.hide()
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) { Text(t("Ukončit průvodce")) }
}

@Composable
private fun Warning(text: String) {
    Panel { Text("⚠ $text", style = MaterialTheme.typography.bodyMedium) }
}

@Composable
private fun RidePanel(state: RideGuideState, ride: JourneyLeg.Ride, now: Long) {
    Panel {
        val headline = when (state.phase) {
            RidePhase.WAITING -> t("Nastupte na zastávce %s", ride.from.name)
            RidePhase.RIDING ->
                if (state.prepared) t("Blíží se váš výstup: %s", ride.to.name) else t("Jedete linkou %s", ride.lineLabel)
            RidePhase.ARRIVED -> t("Jste na zastávce %s", ride.to.name)
        }
        Text(
            headline,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        when (state.phase) {
            RidePhase.WAITING -> {
                approachText(state, ride)?.let { Text(it, fontWeight = FontWeight.SemiBold) }
                Text(t("Linka %s směr %s, odjezd %s.", ride.lineLabel, ride.headsign, JourneyClock.display(ride.departure)))
                Text(t("Vystoupíte na zastávce %s.", ride.to.name), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            RidePhase.RIDING -> if (state.prepared) {
                Text(exitAdvice(ride), fontWeight = FontWeight.SemiBold)
            } else {
                Text(t("Vystoupíte na zastávce %s, příjezd %s.", ride.to.name, JourneyClock.display(ride.arrival)))
                state.nextStopName?.let {
                    Text(t("Další zastávka: %s. Zbývá zastávek: %s.", it, state.stopsLeft.toString()), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                exitSummary(state, now)?.let { Text(it, fontWeight = FontWeight.SemiBold) }
                val previous = ride.stopBeforeExit
                if (previous != null && ride.mayNeedStopButton) {
                    Text(t("Po odjezdu ze zastávky %s stiskněte tlačítko STOP, pokud je vaše zastávka na znamení.", previous))
                }
            }
            RidePhase.ARRIVED -> Text(t("Vystupte tady."), fontWeight = FontWeight.SemiBold)
        }
        if (state.phase == RidePhase.RIDING) {
            Text(delayText(state) ?: t("Zpoždění zatím neznáme."), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!state.canTrack) {
            Text(t("U tohoto úseku nejde jízdu sledovat podle polohy. Řiďte se časy a hlášením ve vozidle."), style = MaterialTheme.typography.bodySmall)
        } else if (ride.mode == "metro") {
            Text(t("V metru poloha obvykle nefunguje. Připomínka přijde podle jízdního řádu a je jen odhad."), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun RouteMap(state: RideGuideState) {
    var follow by remember { mutableStateOf(false) }
    var full by remember { mutableStateOf(false) }
    Box {
        RideRouteMap(
            journey = state.journey,
            rideIndex = state.rideIndex,
            destination = state.destination,
            phonePosition = state.position,
            follow = follow,
            interactive = false,
            modifier = Modifier.fillMaxWidth().height(300.dp).clip(EuroklicTheme.shapes.card),
        )
        Column(Modifier.align(Alignment.TopEnd).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.End) {
            MapChip(if (follow) t("Ukázat celou trasu") else t("Sledovat mou polohu")) { follow = !follow }
            MapChip(t("Zvětšit mapu")) { full = true }
        }
    }
    if (full) FullMap(state) { full = false }
}

@Composable
private fun MapChip(text: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 48.dp),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.surface),
    ) { Text(text) }
}

/** The map over the whole screen: pan and zoom allowed, follows the phone by default. */
@Composable
private fun FullMap(state: RideGuideState, onClose: () -> Unit) {
    var follow by remember { mutableStateOf(true) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize()) {
                RideRouteMap(
                    journey = state.journey,
                    rideIndex = state.rideIndex,
                    destination = state.destination,
                    phonePosition = state.position,
                    follow = follow,
                    interactive = true,
                    modifier = Modifier.fillMaxSize(),
                )
                Column(
                    Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    MapChip(t("Zavřít"), onClose)
                    MapChip(if (follow) t("Ukázat celou trasu") else t("Sledovat mou polohu")) { follow = !follow }
                }
            }
        }
    }
}

/** Stops of the ride with timetable times: passed ones grey, the next one highlighted, the exit marked. */
@Composable
private fun StopTimeline(state: RideGuideState, ride: JourneyLeg.Ride) {
    if (ride.stops.size < 2) return
    val reached = if (state.phase == RidePhase.WAITING) -1 else state.reached
    val delayMinutes = Math.round((state.delayMs ?: 0L) / 60_000.0).toInt()
    Panel {
        Text(t("Zastávky na trase"), style = MaterialTheme.typography.titleMedium)
        ride.stops.forEachIndexed { index, stop ->
            val isExit = index == ride.stops.lastIndex
            val passed = index <= reached && !isExit
            val isNext = index == reached + 1
            val marker = when {
                isExit -> "⚑"
                passed -> "✓"
                isNext -> "➤"
                else -> "○"
            }
            val time = stop.time?.let { planned ->
                val shown = JourneyClock.display(planned)
                val minutes = JourneyClock.minutes(planned)
                if (!passed && delayMinutes >= 1 && minutes != null) "$shown → ${JourneyClock.format(minutes + delayMinutes)}" else shown
            }
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 32.dp).semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(marker, color = if (isExit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    stop.name,
                    modifier = Modifier.weight(1f),
                    fontWeight = if (isNext || isExit) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (passed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                )
                if (time != null) Text(time, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun VoiceSwitch() {
    val context = LocalContext.current
    var on by remember { mutableStateOf(RideVoicePrefs.enabled(context)) }
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(t("Hlasová upozornění"), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = on, onCheckedChange = {
            on = it
            RideVoicePrefs.set(context, it)
        })
    }
}

/** Walk before boarding: to the first stop, or the transfer between stops. */
private fun approachText(state: RideGuideState, ride: JourneyLeg.Ride): String? {
    if (state.rideIndex == 0) {
        val walk = state.journey.walkToStart
        if (walk.seconds <= 0) return null
        return t("Nejdřív dojděte pěšky na zastávku %s (%s · %s).", ride.from.name, formatDistance(walk.meters), "~${JourneyClock.ceilMinutes(walk.seconds)} min")
    }
    val walk = state.journey.transferWalkBefore(state.rideIndex) ?: return null
    return t("Přejděte pěšky na zastávku %s (%s).", ride.from.name, "~${JourneyClock.ceilMinutes(walk.seconds)} min")
}
