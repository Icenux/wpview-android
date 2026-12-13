package app.icenux.wpview.edit

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.exifinterface.media.ExifInterface
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EditorImagesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun target(budget: Long = 1L shl 30) = RenderTarget(folder.newFolder(), "photo.jpg", budget)

    /** A JPEG of [width] × [height]: red with a blue top left quarter. */
    private fun jpeg(name: String, width: Int = 80, height: Int = 60): File = folder.newFile(name).also { file ->
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.RED)
        for (y in 0 until height / 2) for (x in 0 until width / 2) bitmap.setPixel(x, y, Color.BLUE)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 100, it) }
    }

    private fun isBlue(color: Int) = Color.blue(color) > 180 && Color.red(color) < 80
    private fun isRed(color: Int) = Color.red(color) > 180 && Color.blue(color) < 80

    @Test
    fun `a 12000 x 9000 photo has a preview of at most 2048 px decoded at a quarter`() {
        assertEquals(4, previewSampleSize(12_000, 9_000))
        assertEquals(2048 to 1536, previewSize(12_000 / 4, 9_000 / 4))
        // Decoding at that sample takes 3000 × 2250, never the whole photo.
        assertTrue(12_000 / 4 * (9_000 / 4) * 4L < 30_000_000)
        assertEquals(1, previewSampleSize(1600, 1200))
        assertEquals(1600 to 1200, previewSize(1600, 1200))
        assertEquals(1536 to 2048, previewSize(3000, 4000))
    }

    @Test
    fun `the full render keeps the full size when it fits and halves it when it does not`() {
        // Source plus result of 12000 × 9000 in ARGB: 864 MB.
        assertEquals(864_000_000L, renderBytes(12_000, 9_000, 1))
        assertEquals(1, fullSampleSize(12_000, 9_000, budgetBytes = 1L shl 30))
        assertEquals(2, fullSampleSize(12_000, 9_000, budgetBytes = 512L shl 20))
        assertEquals(4, fullSampleSize(12_000, 9_000, budgetBytes = 100L shl 20))
        assertTrue(renderBytes(12_000, 9_000, fullSampleSize(12_000, 9_000, 100L shl 20)) <= 100L shl 20)
        assertEquals(1, fullSampleSize(4000, 3000, budgetBytes = 100L shl 20))
    }

    @Test
    fun `a quick turn renders a JPEG 95 with the EXIF of the original and an upright orientation`() {
        val original = jpeg("original.jpg")
        ExifInterface(original).apply {
            setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, "2026:07:03 10:15:00")
            setAttribute(ExifInterface.TAG_MAKE, "Camera Co")
            setAttribute(ExifInterface.TAG_ARTIST, "User")
            setLatLong(46.02, 7.75)
            saveAttributes()
        }
        val image = assertNotNull(renderToFile(EditSource.Bytes(original, false), EditState(quarterTurns = 1), target(), GifOp.Rotate(90)))
        assertEquals(JPEG, image.mimeType)
        assertEquals("photo_edit.jpg", image.file.name)
        val bitmap = BitmapFactory.decodeFile(image.file.path)
        assertEquals(60 to 80, bitmap.width to bitmap.height)
        // Clockwise: the blue top left quarter goes to the top right.
        assertTrue(isBlue(bitmap.getPixel(50, 5)))
        assertTrue(isRed(bitmap.getPixel(5, 5)))
        val exif = ExifInterface(image.file)
        assertEquals("2026:07:03 10:15:00", exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL))
        assertEquals("Camera Co", exif.getAttribute(ExifInterface.TAG_MAKE))
        assertEquals("User", exif.getAttribute(ExifInterface.TAG_ARTIST))
        assertEquals(46.02, exif.latLong!![0], 0.001)
        assertEquals(ExifInterface.ORIENTATION_NORMAL, exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, -1))
    }

    @Test
    fun `a photo stored sideways is edited the way it is shown`() {
        val original = jpeg("sideways.jpg")
        ExifInterface(original).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
            saveAttributes()
        }
        val source = EditSource.Bytes(original, false)
        assertEquals(60 to 80, shownSize(source))
        val preview = assertNotNull(loadPreview(source))
        assertEquals(60 to 80, preview.width to preview.height)
        assertTrue(isBlue(preview.getPixel(50, 5)))
        // Cropping the shown right half keeps the blue top.
        val crop = CropRect(0.5f, 0f, 1f, 1f)
        val image = assertNotNull(renderToFile(source, EditState(crop = crop), target()))
        val bitmap = BitmapFactory.decodeFile(image.file.path)
        assertEquals(30 to 80, bitmap.width to bitmap.height)
        assertTrue(isBlue(bitmap.getPixel(15, 5)))
        assertTrue(isRed(bitmap.getPixel(15, 70)))
        assertEquals(androidx.compose.ui.unit.IntRect(30, 0, 60, 80), cropPixels(crop, source))
    }

    @Test
    fun `S-48 straightening by 30 degrees leaves no empty corners`() {
        val red = Bitmap.createBitmap(120, 80, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        val result = renderEdited(red, EditState(straighten = 30))
        assertEquals(120 to 80, result.width to result.height)
        for ((x, y) in listOf(0 to 0, 119 to 0, 0 to 79, 119 to 79, 60 to 40)) {
            val pixel = result.getPixel(x, y)
            assertEquals(255, Color.alpha(pixel), "alpha at $x,$y")
            assertTrue(isRed(pixel), "red at $x,$y")
        }
    }

    @Test
    fun `a GIF is edited frame by frame and stays an animated GIF`() {
        val gif = folder.newFile("anim.gif").apply {
            writeBytes(checkNotNull(this@EditorImagesTest.javaClass.classLoader!!.getResourceAsStream("edit/anim.gif")).use { it.readBytes() })
        }
        assertTrue(isGifFile(gif))
        val source = EditSource.Bytes(gif, isGif = true)
        assertEquals(12 to 8, shownSize(source))
        val turned = assertNotNull(renderToFile(source, EditState(quarterTurns = 1), target(), GifOp.Rotate(90)))
        assertEquals(GIF, turned.mimeType)
        assertTrue(turned.file.name.endsWith(".gif"))
        val frames = readGifFrames(turned.file.readBytes())
        assertEquals(8 to 12, frames.width to frames.height)
        assertEquals(4, frames.frames.size)
        // The editor's other edits are drawn on every frame as well.
        val filtered = assertNotNull(renderToFile(source, EditState(filter = app.icenux.wpview.contract.FilterName.Bw), target()))
        val mono = readGifFrames(filtered.file.readBytes())
        assertEquals(4, mono.frames.size)
        val pixel = mono.frames[0].argb[0]
        assertEquals(Color.red(pixel).toFloat(), Color.blue(pixel).toFloat(), 2f)
    }
}
