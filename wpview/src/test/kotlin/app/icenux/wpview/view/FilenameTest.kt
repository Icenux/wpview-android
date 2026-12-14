package app.icenux.wpview.view

import app.icenux.wpview.contract.ViewerItem
import org.junit.Test
import kotlin.test.assertEquals

class FilenameTest {
    private fun item(fullSrc: String, filename: String? = null, meta: Map<String, Any?> = emptyMap()) =
        ViewerItem(id = "x", thumbSrc = "t", fullSrc = fullSrc, filename = filename, meta = meta)

    @Test
    fun `S-56 prefers filename, then meta filename, then the end of the URL`() {
        assertEquals("a.png", displayFilename(item("https://e.com/u.jpg", "a.png", mapOf("filename" to "m.jpg"))))
        assertEquals("m.jpg", displayFilename(item("https://e.com/u.jpg", meta = mapOf("filename" to "m.jpg"))))
        assertEquals("my pic.JPG", displayFilename(item("https://e.com/d/my%20pic.JPG?v=1#x")))
        assertEquals("a+b.jpg", displayFilename(item("https://e.com/a+b.jpg")))
        assertEquals("", displayFilename(item("data:image/jpeg;base64,AA")))
    }

    @Test
    fun `S-56 empty filename falls through`() {
        assertEquals("u.jpg", displayFilename(item("/files/u.jpg", filename = "", meta = mapOf("filename" to 3))))
    }

    @Test
    fun `S-56 broken escape keeps the raw tail`() {
        assertEquals("a%zz.jpg", displayFilename(item("https://e.com/a%zz.jpg")))
    }
}
