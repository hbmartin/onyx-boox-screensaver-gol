package me.haroldmartin.golwallpaper.utils

import me.haroldmartin.golwallpaper.domain.OverlayImageDimensions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ImageHeaderValidatorTest {
    @Test
    fun `parses valid png header dimensions`() {
        val png = fakePngHeader(width = 640, height = 360)

        assertEquals(
            OverlayImageDimensions(width = 640, height = 360),
            parseOverlayImageDimensions(png),
        )
    }

    @Test
    fun `parses valid webp vp8x vp8l and vp8 headers`() {
        assertEquals(
            OverlayImageDimensions(width = 800, height = 450),
            parseOverlayImageDimensions(fakeVp8xHeader(width = 800, height = 450)),
        )
        assertEquals(
            OverlayImageDimensions(width = 320, height = 180),
            parseOverlayImageDimensions(fakeVp8lHeader(width = 320, height = 180)),
        )
        assertEquals(
            OverlayImageDimensions(width = 500, height = 250),
            parseOverlayImageDimensions(fakeVp8Header(width = 500, height = 250)),
        )
    }

    @Test
    fun `rejects oversized zero or unsupported payloads`() {
        assertNull(parseOverlayImageDimensions(fakePngHeader(width = 4097, height = 100)))
        assertNull(parseOverlayImageDimensions(fakePngHeader(width = 0, height = 100)))
        assertNull(parseOverlayImageDimensions("not an image".toByteArray()))
        assertNull(parseOverlayImageDimensions(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())))
        assertNull(parseOverlayImageDimensions(ByteArray(0)))
    }
}

internal fun fakePngHeader(width: Int, height: Int): ByteArray = byteArrayOf(
    0x89.toByte(),
    0x50,
    0x4E,
    0x47,
    0x0D,
    0x0A,
    0x1A,
    0x0A,
    0x00,
    0x00,
    0x00,
    0x0D,
    0x49,
    0x48,
    0x44,
    0x52,
    ((width ushr 24) and 0xFF).toByte(),
    ((width ushr 16) and 0xFF).toByte(),
    ((width ushr 8) and 0xFF).toByte(),
    (width and 0xFF).toByte(),
    ((height ushr 24) and 0xFF).toByte(),
    ((height ushr 16) and 0xFF).toByte(),
    ((height ushr 8) and 0xFF).toByte(),
    (height and 0xFF).toByte(),
)

private fun fakeVp8xHeader(width: Int, height: Int): ByteArray {
    val w = width - 1
    val h = height - 1
    return ByteArray(30).apply {
        "RIFF".toByteArray().copyInto(this, destinationOffset = 0)
        "WEBP".toByteArray().copyInto(this, destinationOffset = 8)
        "VP8X".toByteArray().copyInto(this, destinationOffset = 12)
        this[24] = (w and 0xFF).toByte()
        this[25] = ((w ushr 8) and 0xFF).toByte()
        this[26] = ((w ushr 16) and 0xFF).toByte()
        this[27] = (h and 0xFF).toByte()
        this[28] = ((h ushr 8) and 0xFF).toByte()
        this[29] = ((h ushr 16) and 0xFF).toByte()
    }
}

private fun fakeVp8lHeader(width: Int, height: Int): ByteArray {
    val bits = (width - 1) or ((height - 1) shl 14)
    return ByteArray(25).apply {
        "RIFF".toByteArray().copyInto(this, destinationOffset = 0)
        "WEBP".toByteArray().copyInto(this, destinationOffset = 8)
        "VP8L".toByteArray().copyInto(this, destinationOffset = 12)
        this[20] = 0x2F
        this[21] = (bits and 0xFF).toByte()
        this[22] = ((bits ushr 8) and 0xFF).toByte()
        this[23] = ((bits ushr 16) and 0xFF).toByte()
        this[24] = ((bits ushr 24) and 0xFF).toByte()
    }
}

private fun fakeVp8Header(width: Int, height: Int): ByteArray = ByteArray(30).apply {
    "RIFF".toByteArray().copyInto(this, destinationOffset = 0)
    "WEBP".toByteArray().copyInto(this, destinationOffset = 8)
    "VP8 ".toByteArray().copyInto(this, destinationOffset = 12)
    this[23] = 0x9D.toByte()
    this[24] = 0x01
    this[25] = 0x2A
    this[26] = (width and 0xFF).toByte()
    this[27] = ((width ushr 8) and 0xFF).toByte()
    this[28] = (height and 0xFF).toByte()
    this[29] = ((height ushr 8) and 0xFF).toByte()
}
