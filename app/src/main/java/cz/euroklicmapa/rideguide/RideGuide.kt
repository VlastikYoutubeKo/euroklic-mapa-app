package cz.euroklicmapa.rideguide

import cz.euroklicmapa.odjezdy.Journey
import cz.euroklicmapa.odjezdy.JourneyClock
import cz.euroklicmapa.odjezdy.JourneyLeg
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
) {
    val rides: List<JourneyLeg.Ride> get() = journey.legs.filterIsInstance<JourneyLeg.Ride>()
    val currentRide: JourneyLeg.Ride? get() = rides.getOrNull(rideIndex)
}

/** Which connection the guide screen is showing: the intro for a new one, or the running guide. */
data class RideGuideScreenRequest(val journey: Journey, val placeName: String)

data class RideAlert(val title: String, val body: String)

fun exitAdvice(ride: JourneyLeg.Ride): String =
    if (ride.mayNeedStopButton) t("Připravte se na výstup. Je-li zastávka na znamení, stiskněte tlačítko STOP.")
    else t("Připravte se na výstup.")

/** "HH:MM" (also 24:03) as epoch ms relative to the day the guide started. */
fun timeOnDay(text: String, dayStart: Long): Long? = JourneyClock.minutes(text)?.let { dayStart + it * 60_000L }

fun makeTracker(ride: JourneyLeg.Ride, dayStart: Long): RideTracker {
    var stops = ride.stops.map { TrackStop(it.name, it.lat, it.lng) }
    // Without a stop list we cannot tell the "previous stop"; a two-stop stand-in would warn right after boarding.
    if (stops.size < 2) {
        stops = if ((ride.stopCount ?: 0) > 1) emptyList()
        else listOf(ride.from, ride.to).map { TrackStop(it.name, it.lat, it.lng) }
    }
    val delay = ((ride.delaySeconds ?: 0.0) * 1000).toLong()
    val departure = (timeOnDay(ride.departure, dayStart) ?: dayStart) + delay
    val arrival = timeOnDay(ride.arrival, dayStart)?.plus(delay) ?: departure
    return RideTracker(stops, departure, arrival)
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

    fun show(journey: Journey, placeName: String) {
        _screen.value = RideGuideScreenRequest(journey, placeName)
    }

    fun showRunning() {
        _state.value?.let { show(it.journey, it.placeName) }
    }

    fun hide() {
        _screen.value = null
    }

    fun begin(journey: Journey, placeName: String, now: Long = System.currentTimeMillis()): Boolean {
        if (journey.legs.none { it is JourneyLeg.Ride }) return false
        dayStart = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        _state.value = RideGuideState(journey, placeName)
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
