package cz.euroklicmapa.odjezdy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JourneyParserTest {

    @Test fun parsesRideAndOldStringWalk() {
        val body = """
            {"apiVersion":2,"journeys":[{"departure":"13:43","arrival":"13:49","transfers":0,"totalSeconds":1358,
            "walkToStart":{"meters":386,"seconds":322},"walkFromEnd":{"meters":483,"seconds":402},
            "legs":[{"kind":"ride","line":"582504","lineLabel":"504","mode":"bus","headsign":"Louny",
            "from":{"name":"A","lat":50.1,"lng":14.4},"to":{"name":"B","lat":50.2,"lng":14.5},
            "departure":"13:43","arrival":"13:49","stopCount":4},
            {"kind":"walk","from":"Praha","to":"Praha hl. n.","seconds":274}]}]}
        """.trimIndent()
        val result = parseJourneyResponse(body)
        assertNull(result.errorCode)
        val journey = result.journeys.single()
        assertEquals(2, journey.legs.size)
        val ride = journey.legs[0] as JourneyLeg.Ride
        assertEquals("504", ride.lineLabel)
        assertEquals("bus", ride.mode)
        assertNull(ride.wheelchairAccessible)
        assertEquals("Praha", (journey.legs[1] as JourneyLeg.Walk).from.name)
        assertEquals(386.0, journey.walkToStart.meters, 0.01)
    }

    @Test fun lineLabelFallsBackToLine() {
        val body = """{"journeys":[{"departure":"8:00","arrival":"8:10","legs":[{"kind":"ride","line":"R 607","mode":"train",
            "from":{"name":"A"},"to":{"name":"B"},"departure":"8:00","arrival":"8:10"}]}]}"""
        val ride = parseJourneyResponse(body).journeys.single().legs.single() as JourneyLeg.Ride
        assertEquals("R 607", ride.lineLabel)
    }

    @Test fun errorAsStringAndAsObject() {
        val old = parseJourneyResponse("""{"error":"NO_STOPS_NEARBY","side":"to","journeys":[]}""")
        assertEquals("NO_STOPS_NEARBY", old.errorCode)
        assertEquals("to", old.side)
        val new = parseJourneyResponse("""{"error":{"code":"SCHEDULE_NOT_AVAILABLE","message":"x"},"journeys":[]}""")
        assertEquals("SCHEDULE_NOT_AVAILABLE", new.errorCode)
        assertTrue(new.journeys.isEmpty())
    }

    @Test fun clockHandlesMidnight() {
        assertEquals(24 * 60 + 3, JourneyClock.minutes("24:03"))
        // An older server sent 00:03 after midnight: arrival before departure means the next day.
        assertEquals(23 * 60 + 56 to 24 * 60 + 3, JourneyClock.span("23:56", "00:03"))
        assertEquals("0:03 +1", JourneyClock.format(24 * 60 + 3))
        assertEquals("13:05", JourneyClock.format(13 * 60 + 5))
    }

    private fun ride(mode: String, stops: String = ""): Journey = parseJourneyResponse(
        """{"journeys":[{"departure":"23:56","arrival":"24:03","walkToStart":{"meters":100,"seconds":80},
        "walkFromEnd":{"meters":200,"seconds":170},"legs":[{"kind":"ride","line":"135","mode":"$mode",
        "headsign":"Florenc","from":{"name":"A"},"to":{"name":"C"},"departure":"23:56","arrival":"24:03",
        "stopCount":2,"delaySeconds":185$stops}]}]}""",
    ).journeys.single()

    @Test fun stopBeforeExitOnlyFromList() {
        val with = ride("bus", ""","stops":[{"name":"A"},{"name":"B"},{"name":"C"}]""").legs.single() as JourneyLeg.Ride
        assertEquals("B", with.stopBeforeExit)
        assertEquals(185.0, with.delaySeconds!!, 0.01)
        assertNull((ride("bus").legs.single() as JourneyLeg.Ride).stopBeforeExit)
    }

    @Test fun guideMentionsStopButtonOnlyForRoadVehicles() {
        assertEquals(5, journeyGuide(ride("bus")).size)
        assertEquals(4, journeyGuide(ride("metro")).size)
        assertTrue(journeyGuide(ride("tram")).any { it.contains("STOP") })
        assertTrue(journeyGuide(ride("train")).none { it.contains("STOP") })
    }

    @Test fun favoriteNameRepairNeedsSameIdAndPlace() {
        val stored = ODStop("CIS-1", "Foreign name", 50.08, 14.43)
        assertEquals("Na Smetance", repairedFavorite(stored, listOf(ODStop("CIS-1", "Na Smetance", 50.0801, 14.4301)))?.name)
        assertNull(repairedFavorite(stored, listOf(ODStop("CIS-1", "Elsewhere", 49.8, 18.2))))
        assertNull(repairedFavorite(stored, listOf(ODStop("CIS-2", "Na Smetance", 50.08, 14.43))))
    }

    @Test fun transferWalkIsFoundAndSameStopSkipped() {
        val body = """{"journeys":[{"departure":"4:01","arrival":"4:27","legs":[
            {"kind":"ride","line":"Sp 1941","mode":"train","from":{"name":"Bílina"},"to":{"name":"Teplice v Čechách"},"departure":"4:01","arrival":"4:16"},
            {"kind":"walk","from":{"name":"Teplice v Čechách"},"to":{"name":"Teplice, Hlavní nádraží"},"seconds":60},
            {"kind":"ride","line":"582804","lineLabel":"804","mode":"bus","from":{"name":"Teplice, Hlavní nádraží"},"to":{"name":"B"},"departure":"4:25","arrival":"4:27"},
            {"kind":"walk","from":{"name":"B"},"to":{"name":"B"},"seconds":30},
            {"kind":"ride","line":"9","from":{"name":"B"},"to":{"name":"C"},"departure":"4:30","arrival":"4:35"}]}]}"""
        val journey = parseJourneyResponse(body).journeys.single()
        assertNull(journey.transferWalkBefore(0))
        assertEquals("Teplice, Hlavní nádraží", journey.transferWalkBefore(1)?.to?.name)
        assertNull(journey.transferWalkBefore(2))
    }

    @Test fun mapyWalkingUrl() {
        val url = mapyWalkingUrl(50.0, 14.0, 50.1, 14.1)
        assertTrue(url.startsWith("https://mapy.com/fnc/v1/route?"))
        assertTrue(url.contains("routeType=foot_fast"))
        assertTrue(url.contains("start=14.000000,50.000000"))
        assertTrue(url.contains("end=14.100000,50.100000"))
    }
}

class RouteShapeParserTest {
    @Test fun geometryIsReadAndFallsBackToStops() {
        val body = """{"incomplete":true,"warning":"x","journeys":[{"departure":"9:05","arrival":"9:11","legs":[
            {"kind":"ride","line":"135","mode":"bus","from":{"name":"A","lat":50.0,"lng":14.0},"to":{"name":"C","lat":50.2,"lng":14.2},
             "departure":"9:05","arrival":"9:11","geometry":[[50.0,14.0],[50.1,14.05],[50.2,14.2]],"geometrySource":"routed"},
            {"kind":"ride","line":"9","mode":"tram","from":{"name":"C","lat":50.2,"lng":14.2},"to":{"name":"E","lat":50.4,"lng":14.4},
             "departure":"9:15","arrival":"9:20","stops":[{"name":"C","lat":50.2,"lng":14.2},{"name":"D","lat":50.3,"lng":14.3},{"name":"E","lat":50.4,"lng":14.4}]}]}]}"""
        val journey = parseJourneyResponse(body).journeys.single()
        assertTrue(journey.incomplete)
        val first = journey.legs[0] as JourneyLeg.Ride
        val second = journey.legs[1] as JourneyLeg.Ride
        assertEquals(3, first.geometry.size)
        assertEquals("routed", first.geometrySource)
        assertEquals(3, first.routePoints.size)
        assertEquals(0, second.geometry.size)
        assertEquals(listOf(50.2, 50.3, 50.4), second.routePoints.map { it.lat })
    }

    @Test fun completeDataIsNotMarkedIncomplete() {
        val body = """{"journeys":[{"departure":"9:05","arrival":"9:11","legs":[
            {"kind":"ride","line":"1","from":{"name":"A"},"to":{"name":"B"},"departure":"9:05","arrival":"9:11"}]}]}"""
        assertFalse(parseJourneyResponse(body).journeys.single().incomplete)
    }
}
