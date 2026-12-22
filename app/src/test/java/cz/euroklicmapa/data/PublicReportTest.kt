package cz.euroklicmapa.data

import cz.euroklicmapa.data.model.ReportReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PublicReportTest {
    /** Only what the server shows publicly has a public text; unknown reasons stay hidden. */
    @Test fun `public text matches public reasons`() {
        ReportReason.entries.forEach { assertEquals(it.wireValue, it.isPublic, ReportReason.publicText(it.wireValue) != null) }
        assertNull(ReportReason.publicText(null))
        assertNull(ReportReason.publicText("something_new"))
    }
}
