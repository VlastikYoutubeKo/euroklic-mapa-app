package cz.euroklicmapa.rideguide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Stops on a line along a meridian, about 556 m apart; `m` = metres from the boarding stop. */
class RideTrackerTest {
    private val departure = 1_000_000_000L
    private val arrival = departure + 600_000
    private val perDegree = 111_195.0
    private val gap = 556.0

    private fun tracker(count: Int = 4) = RideTracker(
        List(count) { TrackStop("S$it", 50 + it * gap / perDegree, 14.0) }, departure, arrival,
    )

    private fun fix(m: Double, accuracy: Double = 10.0) = Fix(50 + m / perDegree, 14.0, accuracy)

    private val none = emptyList<RideEvent>()

    @Test fun warnsOnlyAfterLeavingThePreviousStopAndOnce() {
        val t = tracker()
        assertEquals(none, t.update(fix(0.0), departure))
        assertEquals(listOf(RideEvent.Boarded), t.update(fix(260.0), departure + 60_000))
        assertEquals(none, t.update(fix(gap), departure + 120_000))
        // 70 m BEFORE the previous stop and right at it: still silent.
        assertEquals(none, t.update(fix(2 * gap - 70), departure + 200_000))
        assertEquals(none, t.update(fix(2 * gap), departure + 210_000))
        assertEquals(listOf(RideEvent.PrepareToExit(true)), t.update(fix(2 * gap + 100), departure + 230_000))
        assertEquals(none, t.update(fix(2 * gap + 200), departure + 240_000))
        assertEquals(listOf(RideEvent.Arrived), t.update(fix(3 * gap - 20), departure + 300_000))
        assertEquals(RidePhase.ARRIVED, t.phase)
    }

    @Test fun walkingBeforeDepartureDoesNotBoard() {
        val t = tracker()
        t.update(fix(0.0), departure - 600_000)
        assertEquals(none, t.update(fix(260.0), departure - 500_000))
        assertEquals(RidePhase.WAITING, t.phase)
    }

    @Test fun inaccurateFixIsIgnored() {
        val t = tracker()
        t.board()
        assertEquals(none, t.update(fix(2 * gap + 100, 900.0), arrival))
        assertFalse(t.prepared)
    }

    @Test fun gapInGpsStillWarnsNearTheExit() {
        val t = tracker()
        t.board()
        t.update(fix(gap), departure + 120_000)
        assertEquals(listOf(RideEvent.PrepareToExit(false)), t.update(fix(3 * gap - 300), departure + 300_000))
    }

    @Test fun twoStopsWarnRightAfterBoarding() {
        assertEquals(listOf(RideEvent.Boarded, RideEvent.PrepareToExit(true)), tracker(2).board())
    }

    @Test fun missingCoordinatesCannotBeTracked() {
        val t = RideTracker(listOf(TrackStop("A", null, null), TrackStop("B", null, null)), departure, arrival)
        assertFalse(t.canTrack)
        assertEquals(none, t.update(fix(0.0), departure))
        assertTrue(RideTracker(emptyList(), departure, arrival).apply { board() }.stopsLeft == 0)
    }
}
