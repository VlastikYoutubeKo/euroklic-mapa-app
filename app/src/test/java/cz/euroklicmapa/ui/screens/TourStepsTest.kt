package cz.euroklicmapa.ui.screens

import cz.euroklicmapa.data.prefs.AppModules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class TourStepsTest {
    @Test
    fun tourShowsOnlyTheChosenParts() {
        assertFalse(TourStep.TRANSPORT in tourSteps(AppModules.TOILETS))
        assertEquals(listOf(TourStep.TRANSPORT), tourSteps(AppModules.TRANSPORT))
        assertEquals(TourStep.entries.toList(), tourSteps(AppModules.BOTH))
    }
}
