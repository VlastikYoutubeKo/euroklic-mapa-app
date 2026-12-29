package cz.euroklicmapa.ui.viewmodel

import cz.euroklicmapa.data.location.shortAddress
import cz.euroklicmapa.ui.map.MapMarker
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.osmdroid.util.GeoPoint

@OptIn(ExperimentalCoroutinesApi::class)
class NearestMarkerTest {
    private val here = GeoPoint(50.0, 14.0)
    private val pickup = MapMarker("pp_1", GeoPoint(50.001, 14.0), "Úřad", isPickup = true)
    private val lift = MapMarker("wc_2", GeoPoint(50.002, 14.0), "Výtah", isPickup = false, isAid = true)
    private val near = MapMarker("wc_3", GeoPoint(50.003, 14.0), "WC blízko", isPickup = false)
    private val far = MapMarker("wc_4", GeoPoint(50.1, 14.0), "WC daleko", isPickup = false)
    private val all = listOf(far, pickup, lift, near)

    @Test
    fun nearestToiletSkipsPickupPointsAndPlatforms() {
        assertEquals(near, nearestMarker(all, here, PlaceCategory.ALL))
        assertEquals(near, nearestMarker(all, here, PlaceCategory.TOILET))
    }

    @Test
    fun filterDecidesWhatIsNearest() {
        assertEquals(pickup, nearestMarker(all, here, PlaceCategory.PICKUP))
        assertEquals(lift, nearestMarker(all, here, PlaceCategory.RAMP))
    }

    @Test
    fun noToiletMeansNoResultInsteadOfAPickupPoint() {
        assertNull(nearestMarker(listOf(pickup, lift), here, PlaceCategory.ALL))
    }

    /** Key pickup points arrive first on a fresh install: that must not end the wait for toilets. */
    @Test
    fun waitsForToiletsEvenWhenPickupPointsArriveFirst() = runTest {
        val markers = MutableStateFlow(emptyList<MapMarker>())
        val refreshing = MutableStateFlow(true)
        val result = async { awaitNearest(markers, refreshing, here, PlaceCategory.ALL) }
        delay(2_000); markers.value = listOf(pickup)
        delay(6_000); assertFalse(result.isCompleted)
        refreshing.value = false // the rows follow a moment after the download ends
        delay(300); markers.value = all
        assertEquals(near, result.await())
    }

    @Test
    fun offlineWithNothingStoredEndsSoon() = runTest {
        assertNull(awaitNearest(MutableStateFlow(emptyList()), MutableStateFlow(false), here, PlaceCategory.ALL))
        assertTrue(currentTime < 3_000)
    }

    @Test
    fun addressIsShortened() {
        assertEquals("Praha hlavní nádraží, Wilsonova", shortAddress("Praha hlavní nádraží, Wilsonova, Vinohrady, Praha, Česko"))
        assertEquals("Teplice", shortAddress("Teplice"))
    }
}
