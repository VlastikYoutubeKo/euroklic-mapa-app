package cz.euroklicmapa.rideguide

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class TrackStop(val name: String, val lat: Double?, val lng: Double?)

data class Fix(val lat: Double, val lng: Double, val accuracy: Double)

enum class RidePhase { WAITING, RIDING, ARRIVED }

sealed interface RideEvent {
    data object Boarded : RideEvent

    /** The next stop is the exit stop ([afterPreviousStop]), or we are only getting close to it. */
    data class PrepareToExit(val afterPreviousStop: Boolean) : RideEvent

    data object Arrived : RideEvent
}

fun metres(aLat: Double, aLng: Double, bLat: Double, bLng: Double): Double {
    val dLat = Math.toRadians(bLat - aLat)
    val dLng = Math.toRadians(bLng - aLng)
    val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(aLat)) * cos(Math.toRadians(bLat)) * sin(dLng / 2).pow(2)
    return 2 * 6_371_000.0 * asin(sqrt(h))
}

/**
 * Follows one ride by the phone's location. Pure logic with the same rules as iOS `RideTracker.swift`:
 * rather silent than wrong. Inaccurate fixes are ignored, stops count only in travel order and the exit
 * warning comes once. Times are epoch milliseconds.
 */
class RideTracker(
    val stops: List<TrackStop>,
    val departure: Long,
    val arrival: Long,
) {
    var phase = RidePhase.WAITING
        private set

    /** Index of the last confirmed stop, -1 = none yet. */
    var reached = -1
        private set
    var prepared = false
        private set

    val canTrack: Boolean get() = stops.size >= 2 && stops.last().lat != null && stops.last().lng != null
    val nextStopName: String? get() = stops.getOrNull(max(reached, 0) + 1)?.name
    val stopsLeft: Int get() = max(stops.size - 1 - max(reached, 0), 0)

    /** Manual "I am on board". */
    fun board(): List<RideEvent> {
        if (phase != RidePhase.WAITING) return emptyList()
        phase = RidePhase.RIDING
        if (reached < 0) reached = 0
        return listOf(RideEvent.Boarded) + prepareIfNeeded(null, departure)
    }

    fun update(fix: Fix, now: Long): List<RideEvent> {
        if (phase == RidePhase.ARRIVED || !canTrack || fix.accuracy < 0 || fix.accuracy > MAX_ACCURACY) return emptyList()
        val radius = max(STOP_RADIUS, fix.accuracy)
        val events = mutableListOf<RideEvent>()

        if (phase == RidePhase.WAITING) {
            val first = distance(fix, 0)
            if (first != null && first <= radius) reached = 0
            if (reached != 0 || !hasDeparted(fix, now)) return emptyList()
            phase = RidePhase.RIDING
            events += RideEvent.Boarded
        }

        // Only forward and only a few stops (protects loop lines).
        val from = max(reached, 0)
        val upper = min(stops.size - 1, from + LOOK_AHEAD)
        for (i in upper downTo from + 1) {
            val d = distance(fix, i)
            if (d != null && d <= radius) {
                reached = i
                break
            }
        }

        events += prepareIfNeeded(fix, now)

        val toExit = distance(fix, stops.size - 1)
        if (prepared && toExit != null && toExit <= ARRIVED_RADIUS &&
            (reached >= stops.size - 2 || now >= arrival - 180_000)
        ) {
            reached = stops.size - 1
            phase = RidePhase.ARRIVED
            events += RideEvent.Arrived
        }
        return events
    }

    /** Distance from the fix to stop [i], null when the stop has no coordinates. */
    fun distance(fix: Fix, i: Int): Double? {
        val stop = stops.getOrNull(i) ?: return null
        return metres(fix.lat, fix.lng, stop.lat ?: return null, stop.lng ?: return null)
    }

    private fun between(a: Int, b: Int): Double? {
        val x = stops.getOrNull(a) ?: return null
        val y = stops.getOrNull(b) ?: return null
        return metres(x.lat ?: return null, x.lng ?: return null, y.lat ?: return null, y.lng ?: return null)
    }

    /** Have we left the boarding stop? Only around departure time and towards the next stop. */
    private fun hasDeparted(fix: Fix, now: Long): Boolean {
        if (now < departure - 120_000) return false
        val fromFirst = distance(fix, 0) ?: return false
        val toSecond = distance(fix, 1) ?: return false
        val leg = between(0, 1) ?: return false
        return fromFirst > 200 && toSecond < leg - 100
    }

    private fun prepareIfNeeded(fix: Fix?, now: Long): List<RideEvent> {
        if (phase != RidePhase.RIDING || prepared) return emptyList()
        val previous = stops.size - 2
        // Only two stops: the next one is the exit.
        if (stops.size == 2) return fire(true)
        if (fix == null || previous < 0) return emptyList()
        if (reached == stops.size - 1) return fire(false)
        val exit = stops.size - 1
        if (reached >= previous) {
            val fromPrevious = distance(fix, previous)
            val toExit = distance(fix, exit)
            val leg = between(previous, exit)
            // "We left it": farther than the stop and closer to the exit, not still approaching (250 m in a bend).
            if (fromPrevious != null && toExit != null && leg != null && fromPrevious > LEFT_STOP &&
                (toExit < leg - 40 || fromPrevious > 250)
            ) {
                return fire(true)
            }
        }
        // Safety net when GPS missed the previous stop.
        val toExit = distance(fix, exit)
        if (toExit != null && toExit <= NEAR_EXIT && reached < previous &&
            (reached >= stops.size - 3 || now >= arrival - 180_000)
        ) {
            return fire(false)
        }
        return emptyList()
    }

    private fun fire(afterPrevious: Boolean): List<RideEvent> {
        prepared = true
        return listOf(RideEvent.PrepareToExit(afterPrevious))
    }

    companion object {
        const val MAX_ACCURACY = 150.0
        const val STOP_RADIUS = 80.0
        const val LEFT_STOP = 60.0
        const val NEAR_EXIT = 400.0
        const val ARRIVED_RADIUS = 70.0
        const val LOOK_AHEAD = 3
    }
}
