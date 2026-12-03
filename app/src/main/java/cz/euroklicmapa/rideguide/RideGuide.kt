package cz.euroklicmapa.rideguide

import cz.euroklicmapa.odjezdy.Journey
import cz.euroklicmapa.odjezdy.JourneyClock
import cz.euroklicmapa.odjezdy.JourneyLeg
import cz.euroklicmapa.odjezdy.JourneyPoint
import cz.euroklicmapa.util.formatDistance
import cz.euroklicmapa.util.t
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Calendar

/** What the screen shows about the ride being followed. */
data class RideGuideState(
    val journey: Journey,
    val placeName: String,
    val rideIndex: Int = 0,
    val phase: RidePhase = RidePhase.WAITING,
    val prepared: Boolean = false,
    val canTrack: Boolean = false,
    val nextStopName: String? = null,
    val stopsLeft: Int = 0,
    /** When the last usable location arrived (epoch ms). */
    val lastFix: Long? = null,
    /** Destination for the walk on the map; null when the opening screen did not know it. */
    val destination: JourneyPoint? = null,
    /** Index of the last confirmed stop of the current ride, -1 = none. */
    val reached: Int = -1,
    val distanceToExit: Double? = null,
    val expectedArrival: Long? = null,
    val delayMs: Long? = null,
    val delayFromPosition: Boolean = false,
    /** Last usable position, for the dot on the map. */
    val position: JourneyPoint? = null,
) {
    val rides: List<JourneyLeg.Ride> get() = journey.legs.filterIsInstance<JourneyLeg.Ride>()
    val currentRide: JourneyLeg.Ride? get() = rides.getOrNull(rideIndex)
}

/** Which connection the guide screen is showing: the intro for a new one, or the running guide. */
data class RideGuideScreenRequest(val journey: Journey, val placeName: String, val destination: JourneyPoint? = null)

data class RideAlert(val title: String, val body: String)

fun exitAdvice(ride: JourneyLeg.Ride): String =
    if (ride.mayNeedStopButton) t("Připravte se na výstup. Je-li zastávka na znamení, stiskněte tlačítko STOP.")
    else t("Připravte se na výstup.")

/** "Do výstupu zhruba 1,2 km · zastávek: 7 · ~11 min" (only while riding and with a known position). */
fun exitSummary(state: RideGuideState, now: Long): String? {
    val meters = state.distanceToExit ?: return null
    if (state.phase != RidePhase.RIDING) return null
    val seconds = maxOf(((state.expectedArrival ?: now) - now) / 1000.0, 0.0)
    return t("Do výstupu zhruba %s · zastávek: %s · %s", formatDistance(meters), state.stopsLeft.toString(), "~${JourneyClock.ceilMinutes(seconds)} min")
}

/** Delay in plain words; null = nothing known yet. */
fun delayText(state: RideGuideState): String? {
    val delay = state.delayMs ?: return null
    val minutes = Math.round(Math.abs(delay) / 60_000.0).toString()
    val text = when {
        delay >= 60_000 -> t("Zpoždění +%s min", minutes)
        delay <= -120_000 -> t("O %s min před jízdním řádem", minutes)
        else -> t("Jede podle jízdního řádu")
    }
    return text + " " + if (state.delayFromPosition) t("(podle polohy)") else t("(údaj ze serveru při hledání spojení)")
}

/** "HH:MM" (also 24:03) as epoch ms relative to the day the guide started. */
fun timeOnDay(text: String, dayStart: Long): Long? = JourneyClock.minutes(text)?.let { dayStart + it * 60_000L }

fun makeTracker(ride: JourneyLeg.Ride, dayStart: Long): RideTracker {
    var stops = ride.stops.map { TrackStop(it.name, it.lat, it.lng, it.time?.let { time -> timeOnDay(time, dayStart) }) }
    // Without a stop list we cannot tell the "previous stop"; a two-stop stand-in would warn right after boarding.
    if (stops.size < 2) {
        stops = if ((ride.stopCount ?: 0) > 1) emptyList()
        else listOf(ride.from to ride.departure, ride.to to ride.arrival).map { (s, time) -> TrackStop(s.name, s.lat, s.lng, timeOnDay(time, dayStart)) }
    }
    val delay = ((ride.delaySeconds ?: 0.0) * 1000).toLong()
    val departure = (timeOnDay(ride.departure, dayStart) ?: dayStart) + delay
    val arrival = timeOnDay(ride.arrival, dayStart)?.plus(delay) ?: departure
    return RideTracker(stops, departure, arrival, ride.delaySeconds?.let { (it * 1000).toLong() })
}

/**
 * State of the ride guide, kept for the whole process so it survives screens. The location comes from
 * [RideGuideService], which runs only between start and stop. Nothing about the location leaves the phone.
 */
object RideGuide {
    private val _state = MutableStateFlow<RideGuideState?>(null)
    val state: StateFlow<RideGuideState?> = _state.asStateFlow()

    private val _screen = MutableStateFlow<RideGuideScreenRequest?>(null)
    val screen: StateFlow<RideGuideScreenRequest?> = _screen.asStateFlow()

    private var tracker: RideTracker? = null
    private var dayStart = 0L

    fun show(journey: Journey, placeName: String, destination: JourneyPoint? = null) {
        _screen.value = RideGuideScreenRequest(journey, placeName, destination)
    }

    fun showRunning() {
        _state.value?.let { show(it.journey, it.placeName, it.destination) }
    }

    fun hide() {
        _screen.value = null
    }

    fun begin(journey: Journey, placeName: String, destination: JourneyPoint? = null, now: Long = System.currentTimeMillis()): Boolean {
        if (journey.legs.none { it is JourneyLeg.Ride }) return false
        dayStart = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        _state.value = RideGuideState(journey, placeName, destination = destination)
        prepare(0)
        return true
    }

    fun end() {
        tracker = null
        _state.value = null
    }

    /** Manual "I am on board". */
    fun confirmBoarded(): List<RideAlert> = apply { it.board() }

    /** Manual "I got off": the next ride (works without GPS too). */
    fun confirmExited() {
        val s = _state.value ?: return
        if (s.rideIndex < s.rides.size) prepare(s.rideIndex + 1)
    }

    fun onFix(fix: Fix, now: Long = System.currentTimeMillis()): List<RideAlert> {
        if (_state.value == null || fix.accuracy > RideTracker.MAX_ACCURACY) return emptyList()
        _state.update { it?.copy(lastFix = now) }
        val alerts = apply { it.update(fix, now) }
        // After arriving with a transfer ahead, move on once we walk away from the exit stop.
        val t = tracker
        val s = _state.value
        if (t != null && s != null && t.phase == RidePhase.ARRIVED && s.rideIndex + 1 < s.rides.size &&
            (t.distance(fix, t.stops.size - 1) ?: 0.0) > 60
        ) {
            prepare(s.rideIndex + 1)
        }
        return alerts
    }

    /** When to remind by timetable where GPS cannot help (metro, missing coordinates), else null. */
    fun timetableReminder(): Pair<Long, RideAlert>? {
        val ride = _state.value?.currentRide ?: return null
        val t = tracker ?: return null
        if (ride.mode != "metro" && t.canTrack) return null
        val previous = ride.stops.getOrNull(ride.stops.size - 2)?.time?.let { timeOnDay(it, dayStart) }
        val delay = ((ride.delaySeconds ?: 0.0) * 1000).toLong()
        val at = previous?.plus(delay) ?: (t.arrival - 120_000)
        return at to RideAlert(
            t("Podle jízdního řádu se blíží výstup"),
            t("Vystupujete na zastávce %s. Je to jen odhad, sledujte hlášení ve vozidle.", ride.to.name),
        )
    }

    private fun prepare(index: Int) {
        val s = _state.value ?: return
        tracker = s.rides.getOrNull(index)?.let { makeTracker(it, dayStart) }
        _state.value = s.copy(rideIndex = index)
        publish()
    }

    private fun publish() {
        val t = tracker
        _state.update {
            it?.copy(
                phase = t?.phase ?: RidePhase.WAITING,
                prepared = t?.prepared == true,
                canTrack = t?.canTrack == true,
                nextStopName = t?.takeIf { x -> x.canTrack }?.nextStopName,
                stopsLeft = t?.stopsLeft ?: 0,
                reached = t?.reached ?: -1,
                distanceToExit = t?.distanceToExit,
                expectedArrival = t?.expectedArrival,
                delayMs = t?.delayMs,
                delayFromPosition = t?.delayFromPosition == true,
                position = t?.lastFix?.let { f -> JourneyPoint(f.lat, f.lng) },
            )
        }
    }

    private fun apply(step: (RideTracker) -> List<RideEvent>): List<RideAlert> {
        val t = tracker ?: return emptyList()
        val ride = _state.value?.currentRide ?: return emptyList()
        val events = step(t)
        publish()
        return events.mapNotNull { event ->
            when (event) {
                RideEvent.Boarded -> null
                is RideEvent.PrepareToExit -> RideAlert(
                    if (event.afterPreviousStop) t("Příští zastávka je vaše: %s", ride.to.name)
                    else t("Blížíte se k zastávce %s", ride.to.name),
                    exitAdvice(ride),
                )
                RideEvent.Arrived -> RideAlert(t("Jste na zastávce %s", ride.to.name), t("Vystupte tady."))
            }
        }
    }
}
