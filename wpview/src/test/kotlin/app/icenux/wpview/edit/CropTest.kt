package app.icenux.wpview.edit

import app.icenux.wpview.contract.CropAspect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import org.junit.Test
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class CropTest {
    private fun assertCrop(expected: CropRect, actual: CropRect) {
        val close = abs(expected.left - actual.left) < 0.001f && abs(expected.top - actual.top) < 0.001f &&
            abs(expected.right - actual.right) < 0.001f && abs(expected.bottom - actual.bottom) < 0.001f
        assertTrue(close, "expected $expected, got $actual")
    }

    @Test
    fun `the whole photo is the default and an empty or outside crop is refused`() {
        assertTrue(CropRect.FULL.isFull)
        assertTrue(EditState().isOriginal)
        assertTrue(!EditState(crop = CropRect(0.1f, 0f, 1f, 1f)).isOriginal)
        assertFailsWith<IllegalArgumentException> { CropRect(0.5f, 0f, 0.5f, 1f) }
        assertFailsWith<IllegalArgumentException> { CropRect(-0.1f, 0f, 1f, 1f) }
        assertFailsWith<IllegalArgumentException> { CropRect(0f, 0f, 1f, 1.1f) }
    }

    @Test
    fun `the crop turns and mirrors with the photo`() {
        val crop = CropRect(0f, 0f, 0.4f, 0.2f)
        assertCrop(CropRect(0.8f, 0f, 1f, 0.4f), crop.rotated())
        assertCrop(crop, crop.rotated().rotated().rotated().rotated())
        assertCrop(CropRect(0.6f, 0f, 1f, 0.2f), crop.mirrored())
        assertCrop(crop, crop.mirrored().mirrored())
        assertCrop(crop.rotated(), EditState(crop = crop).rotated().crop)
        assertCrop(crop.mirrored(), EditState(crop = crop).mirrored().crop)
        assertCrop(crop.rotated().mirrored(), EditState(crop = crop).rotated().mirrored().crop)
    }

    @Test
    fun `moving stops at the edge and keeps the size`() {
        val crop = CropRect(0.2f, 0.2f, 0.6f, 0.5f)
        assertCrop(CropRect(0.3f, 0.1f, 0.7f, 0.4f), crop.moved(0.1f, -0.1f))
        assertCrop(CropRect(0.6f, 0.7f, 1f, 1f), crop.moved(5f, 5f))
        assertCrop(CropRect(0f, 0f, 0.4f, 0.3f), crop.moved(-5f, -5f))
    }

    @Test
    fun `dragging a corner keeps the opposite one in place and respects the smallest size`() {
        val crop = CropRect(0.2f, 0.2f, 0.8f, 0.8f)
        assertCrop(CropRect(0.2f, 0.2f, 0.9f, 0.7f), crop.resized(CropRect.Corner.BOTTOM_RIGHT, 0.1f, -0.1f))
        assertCrop(CropRect(0.1f, 0.3f, 0.8f, 0.8f), crop.resized(CropRect.Corner.TOP_LEFT, -0.1f, 0.1f))
        // Za okraj fotky to nejde.
        assertCrop(CropRect(0.2f, 0f, 1f, 0.8f), crop.resized(CropRect.Corner.TOP_RIGHT, 5f, -5f))
        val tiny = crop.resized(CropRect.Corner.BOTTOM_RIGHT, -5f, -5f)
        assertCrop(CropRect(0.2f, 0.2f, 0.3f, 0.3f), tiny)
    }

    @Test
    fun `a fixed ratio is kept while dragging and the crop stays inside the photo`() {
        val square = CropRect(0.25f, 0.25f, 0.75f, 0.75f)
        val grown = square.resized(CropRect.Corner.BOTTOM_RIGHT, 0.2f, 0f, ratio = 1f)
        assertCrop(CropRect(0.25f, 0.25f, 0.95f, 0.95f), grown)
        val most = square.resized(CropRect.Corner.BOTTOM_RIGHT, 5f, 0f, ratio = 1f)
        assertCrop(CropRect(0.25f, 0.25f, 1f, 1f), most)
        val wide = CropRect(0f, 0f, 0.4f, 0.2f).resized(CropRect.Corner.BOTTOM_RIGHT, 0f, 0.1f, ratio = 2f)
        assertEquals(2f, wide.width / wide.height, 0.001f)
        assertCrop(CropRect(0f, 0f, 0.6f, 0.3f), wide)
    }

    @Test
    fun `aspect presets give the largest centred crop for the photo as it is seen`() {
        val landscape = 1.5f
        assertEquals(null, CropAspect.Free.normalized(landscape))
        assertCrop(CropRect.FULL, CropRect.centered(CropAspect.Original.normalized(landscape)!!))
        assertCrop(CropRect(1f / 6f, 0f, 5f / 6f, 1f), CropRect.centered(CropAspect.Square.normalized(landscape)!!))
        val wide = CropRect.centered(CropAspect.SixteenNine.normalized(landscape)!!)
        assertEquals(1f, wide.width, 0.001f)
        assertEquals(16f / 9f, wide.width * landscape / wide.height, 0.001f)
        val portrait = 2f / 3f
        val tall = CropRect.centered(CropAspect.FourThree.normalized(portrait)!!)
        assertEquals(3f / 4f, tall.width * portrait / tall.height, 0.001f)
        assertEquals(1f, tall.width, 0.001f)
    }

    @Test
    fun `the photo is fitted into the view and the crop is placed inside it`() {
        val frame = fitRect(IntSize(200, 100), IntSize(400, 400))
        assertEquals(Rect(0f, 100f, 400f, 300f), frame)
        assertEquals(Rect(100f, 100f, 300f, 200f), CropRect(0.25f, 0f, 0.75f, 0.5f).within(frame))
        assertEquals(Rect.Zero, fitRect(IntSize(0, 100), IntSize(400, 400)))
    }
}
