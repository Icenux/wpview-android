package app.icenux.wpview.edit

import org.junit.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ToneMathTest {
    private fun gray(level: Int, alpha: Int = 255) = (alpha shl 24) or (level shl 16) or (level shl 8) or level

    private fun level(pixel: Int) = pixel and 0xFF

    @Test
    fun `only shadows highlights and sharpness need the pixels`() {
        assertFalse(ToneMath.isActive(Adjustments(brightness = 40, contrast = -20, saturation = 10, warmth = 5)))
        assertTrue(ToneMath.isActive(Adjustments(shadows = 1)))
        assertTrue(ToneMath.isActive(Adjustments(highlights = -1)))
        assertTrue(ToneMath.isActive(Adjustments(sharpness = 1)))
        assertNull(ToneMath.curve(0, 0))
        assertFalse(EditState(adjustments = Adjustments(sharpness = 10)).isOriginal)
    }

    @Test
    fun `shadows move dark tones and highlights move light tones`() {
        val lifted = assertNotNull(ToneMath.curve(shadows = 100, highlights = 0))
        assertEquals(0, lifted[0])
        assertEquals(255, lifted[255])
        assertTrue(lifted[64] - 64 > 25, "dark tones are lifted: ${lifted[64]}")
        assertTrue(lifted[220] - 220 < 3, "light tones stay: ${lifted[220]}")
        val dimmed = assertNotNull(ToneMath.curve(shadows = 0, highlights = -100))
        assertTrue(191 - dimmed[191] > 25, "light tones are dimmed: ${dimmed[191]}")
        assertTrue(35 - dimmed[35] < 3, "dark tones stay: ${dimmed[35]}")
        for (shadows in listOf(-100, 100)) {
            for (highlights in listOf(-100, 100)) {
                val curve = assertNotNull(ToneMath.curve(shadows, highlights))
                assertTrue((1..255).all { curve[it] >= curve[it - 1] }, "monotonic for $shadows/$highlights")
            }
        }
    }

    @Test
    fun `the curve changes colours and keeps transparency`() {
        val curve = assertNotNull(ToneMath.curve(shadows = 100, highlights = 0))
        val pixels = intArrayOf(gray(64, alpha = 128), gray(64), gray(64))
        ToneMath.applyCurve(pixels, 0, 2, curve)
        assertEquals(gray(curve[64], alpha = 128), pixels[0])
        assertEquals(gray(curve[64]), pixels[1])
        assertEquals(gray(64), pixels[2])
    }

    @Test
    fun `sharpening widens an edge softening narrows it and flat areas stay`() {
        val row = intArrayOf(gray(100), gray(100), gray(160), gray(160))
        val source = row + row + row
        val sharp = IntArray(4)
        ToneMath.sharpen(source, width = 4, rows = 3, fromRow = 1, toRow = 2, radius = 1, amount = 1f, target = sharp)
        assertEquals(100, level(sharp[0]))
        assertEquals(85, level(sharp[1]))
        assertEquals(175, level(sharp[2]))
        assertEquals(160, level(sharp[3]))
        val soft = IntArray(4)
        ToneMath.sharpen(source, width = 4, rows = 3, fromRow = 1, toRow = 2, radius = 1, amount = -1f, target = soft)
        assertContentEquals(listOf(100, 115, 145, 160), soft.map(::level))
        val same = IntArray(4)
        ToneMath.sharpen(source, width = 4, rows = 3, fromRow = 1, toRow = 2, radius = 1, amount = 0f, target = same)
        assertContentEquals(row, same)
    }

    @Test
    fun `the colour matrix on pixels matches the matrix maths`() {
        val matrix = ColorMath.matrixOf(EditState(adjustments = Adjustments(brightness = 30, saturation = -40)))
        val pixels = intArrayOf((255 shl 24) or (200 shl 16) or (100 shl 8) or 50)
        ToneMath.applyMatrix(pixels, 1, matrix)
        val (red, green, blue) = ColorMath.apply(matrix, 200f, 100f, 50f)
        assertEquals(Math.round(red), (pixels[0] shr 16) and 0xFF)
        assertEquals(Math.round(green), (pixels[0] shr 8) and 0xFF)
        assertEquals(Math.round(blue), pixels[0] and 0xFF)
        assertEquals(255, pixels[0] ushr 24)
    }
}
