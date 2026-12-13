package app.icenux.wpview.io

import app.icenux.wpview.video.frameName
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SafeFilesTest {
    private inline fun withDir(block: (java.io.File) -> Unit) {
        val dir = kotlin.io.path.createTempDirectory("safe").toFile()
        try {
            block(dir)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `a file is written only inside its directory`() = withDir { dir ->
        for (name in listOf("../../evil.jpg", "a/b\\c.png", "..", "", "my trip.mov")) {
            val file = safeFile(dir, frameName(name, 0))
            assertEquals(dir.canonicalFile, file?.canonicalFile?.parentFile, name)
        }
        // A name that would escape is refused even when it was not made safe first.
        assertNull(safeFile(dir, "../escape.jpg"))
        assertNull(safeFile(dir, "sub/inner.jpg"))
    }

    @Test
    fun `an editor result gets a safe new name and never overwrites an earlier one`() = withDir { dir ->
        val first = assertNotNull(newSafeFile(dir, "../../trip:day 1.JPG", "_edit", "jpg", fallback = "photo"))
        assertEquals("trip_day_1_edit.jpg", first.name)
        assertEquals(dir.canonicalFile, first.canonicalFile.parentFile)
        first.writeText("held by the host")
        val second = assertNotNull(newSafeFile(dir, "trip:day 1.jpg", "_edit", "jpg", fallback = "photo"))
        assertEquals("trip_day_1_edit-2.jpg", second.name)
        assertNotEquals(first, second)
        assertEquals("held by the host", first.readText())
        assertEquals("photo_edit.gif", newSafeFile(dir, "/", "_edit", "gif", fallback = "photo")?.name)
    }
}
