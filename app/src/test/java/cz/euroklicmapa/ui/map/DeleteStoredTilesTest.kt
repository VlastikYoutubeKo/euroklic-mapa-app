package cz.euroklicmapa.ui.map

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DeleteStoredTilesTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun deletesOnlyTheTiles() {
        val tiles = File(tmp.root, "osmdroid/tiles").apply { mkdirs() }
        File(tiles, "cache.db").writeText("x")
        val other = File(tmp.root, "datastore").apply { mkdirs() }
        File(other, "settings").writeText("y")

        deleteStoredTilesIn(tmp.root)
        deleteStoredTilesIn(tmp.root) // the next start finds nothing

        assertFalse(File(tmp.root, "osmdroid").exists())
        assertTrue(File(other, "settings").exists())
    }
}
