package cz.euroklicmapa.odjezdy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleLabelTest {
    private fun v(
        id: String,
        provider: String,
        type: String = "train",
        line: String? = "U1",
        lat: Double = 50.64,
        lng: Double = 13.78,
        tripId: String? = null,
        evc: String? = null,
        spz: String? = null,
        destination: String? = "Děčín",
        trainNumber: String? = null,
    ) = ODVehicle(
        id = id, provider = provider, type = type, line = line, destination = destination,
        location = ODLocation(lat, lng), attributes = ODAttributes(evc = evc, spz = spz, tripId = tripId, trainNumber = trainNumber),
    )

    @Test
    fun trainNumbers() {
        assertEquals("6557", v("CZPTT-train:6557", "CZPTT", line = "6557").trainNumber)
        assertEquals("6557", v("DUK-20015", "DUK", tripId = "U1/6557").trainNumber)
        assertEquals("689", v("PID-1120_689_251214", "PID", line = "R20").trainNumber)
        assertEquals("1330", v("IDOL-1106-R1330", "IDOL", line = "R14").trainNumber)
        assertEquals("3606", v("IDSOK-K-3606", "IDSOK", line = "").trainNumber)
        // DÚK without a run: the id is the vehicle, not the train.
        assertNull(v("DUK-20015", "DUK").trainNumber)
        assertNull(v("DUK-807", "DUK", type = "bus", tripId = "485/140").trainNumber)
    }

    @Test
    fun trainNumberFromServerField() {
        // The line is the regional one, the id is the vehicle: only the field knows the number.
        val odis = v("ODIS-1", "ODIS", line = "S3", trainNumber = "3302")
        assertEquals("3302", odis.trainNumber)
        assertEquals("S3", odis.displayLine)
        // A train name in the plate field is not a plate.
        assertNull(v("ZLIN-1", "ZLIN", line = "S6", spz = "Os 4131").plate)
        assertEquals("8961", v("JIKORD-7", "JIKORD", line = "", trainNumber = "Os8961").badgeText)
        // A blank or senseless field falls back to the id.
        assertEquals("6557", v("CZPTT-train:6557", "CZPTT", trainNumber = "").trainNumber)
        assertNull(v("BUS-1", "ODIS", type = "bus", trainNumber = "3302").trainNumber)
    }

    @Test
    fun trainNameBecomesNumber() {
        assertEquals("143", v("CZPTT-train:143", "CZPTT", line = "VLASTIMIL").displayLine)
        assertEquals("U1", v("CZPTT-train:6557", "CZPTT", line = "U1").displayLine)
        assertEquals("Ex", v("CZPTT-train:5", "CZPTT", line = "Ex").displayLine)
        // A train without a line but with a number and destination is in service.
        val idsok = v("IDSOK-K-3606", "IDSOK", line = "")
        assertTrue(idsok.inService)
        assertEquals("3606", idsok.badgeText)
    }

    @Test
    fun grappDuplicateHiddenOnlyNearby() {
        val duk = v("DUK-20015", "DUK", tripId = "U1/6557")
        val grappNear = v("CZPTT-train:6557", "CZPTT", line = "6557", lat = 50.66, lng = 13.80)
        val grappFar = v("CZPTT-train:6557b", "CZPTT", line = "6557", lat = 49.5, lng = 15.0)
        val other = v("CZPTT-train:1308", "CZPTT", line = "1308")
        val out = dropGrappDuplicates(listOf(duk, grappNear, other))
        assertEquals(listOf(duk, other), out)
        assertTrue(grappFar.trainNumber == null || dropGrappDuplicates(listOf(duk, grappFar)).size == 2)
    }

    @Test
    fun fleetNumberIsNotTheLine() {
        val bus = v("DUK-807", "DUK", type = "bus", line = "485", evc = "807", spz = "2UC 7340", tripId = "485/140")
        assertEquals("485", bus.badgeText)
        assertEquals("807", bus.fleetNo)
        assertEquals("2UC 7340", bus.plate)
        val depot = v("DPMD-234", "DPMD", type = "bus", line = "N/A", evc = "234")
        assertFalse(depot.inService)
        assertEquals("234", depot.badgeText)
    }
}
