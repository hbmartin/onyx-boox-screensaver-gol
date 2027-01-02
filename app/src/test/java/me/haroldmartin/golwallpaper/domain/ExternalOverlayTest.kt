package me.haroldmartin.golwallpaper.domain

import me.haroldmartin.golwallpaper.ExternalOverlayContract
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExternalOverlayTest {
    @Test
    fun `sanitizeSlotId accepts safe identifiers and rejects traversal or invalid characters`() {
        assertEquals("weather", sanitizeSlotId("weather"))
        assertEquals("reading_progress-1.0", sanitizeSlotId("  reading_progress-1.0  "))
        assertNull(sanitizeSlotId(null))
        assertNull(sanitizeSlotId(""))
        assertNull(sanitizeSlotId("   "))
        assertNull(sanitizeSlotId("."))
        assertNull(sanitizeSlotId(".."))
        assertNull(sanitizeSlotId("../escape"))
        assertNull(sanitizeSlotId("foo/bar"))
        assertNull(sanitizeSlotId("has space"))
        assertNull(sanitizeSlotId("a".repeat(65)))
    }

    @Test
    fun `sanitizeOverlayLabel collapses whitespace truncates and falls back`() {
        assertEquals("Now Reading", sanitizeOverlayLabel("  Now\n\tReading  ", fallback = "slot"))
        assertEquals("slot", sanitizeOverlayLabel("   ", fallback = "slot"))
        assertEquals("a".repeat(64), sanitizeOverlayLabel("a".repeat(80), fallback = "slot"))
    }

    @Test
    fun `computeExpirationMillis handles null non-positive and clamps to max ttl`() {
        val now = 1_000_000L
        assertNull(computeExpirationMillis(nowMillis = now, ttlMillis = null))
        assertNull(computeExpirationMillis(nowMillis = now, ttlMillis = 0L))
        assertNull(computeExpirationMillis(nowMillis = now, ttlMillis = -500L))
        assertEquals(now + 60_000L, computeExpirationMillis(nowMillis = now, ttlMillis = 60_000L))
        assertEquals(
            now + ExternalOverlayContract.MAX_TTL_MILLIS,
            computeExpirationMillis(
                nowMillis = now,
                ttlMillis = ExternalOverlayContract.MAX_TTL_MILLIS * 10L,
            ),
        )
    }

    @Test
    fun `first incoming overlay starts disabled with plugin hints`() {
        val overlay = mergeIncomingOverlay(
            existing = null,
            push = IncomingOverlayPush(
                packageName = "com.example.weather",
                slotId = "forecast",
                dimensions = OverlayImageDimensions(width = 400, height = 200),
                metadata = IncomingOverlayMetadata(
                    label = "Weather",
                    preferredCorner = OverlayCorner.BOTTOM_RIGHT,
                    preferredSize = OverlaySize.SMALL,
                    preferredRenderMode = OverlayRenderMode.ALPHA_MASK,
                    hasFrameHint = false,
                    ttlMillis = 3_600_000L,
                ),
            ),
            nowMillis = 10_000L,
        )

        assertFalse(overlay.isEnabled)
        assertEquals("Weather", overlay.label)
        assertEquals(OverlayCorner.BOTTOM_RIGHT, overlay.corner)
        assertEquals(OverlaySize.SMALL, overlay.size)
        assertEquals(OverlayRenderMode.ALPHA_MASK, overlay.renderMode)
        assertFalse(overlay.hasFrame)
        assertEquals(3_610_000L, overlay.expiresAtMillis)
        assertEquals(1L, overlay.contentVersion)
        assertTrue(overlay.hasImage)
    }

    @Test
    fun `subsequent incoming overlays preserve user settings and increment contentVersion`() {
        val existing = ExternalOverlay(
            packageName = "com.example.weather",
            slotId = "forecast",
            label = "Weather",
            isEnabled = true,
            corner = OverlayCorner.TOP_RIGHT,
            size = OverlaySize.LARGE,
            renderMode = OverlayRenderMode.ALPHA_MASK,
            hasFrame = true,
            updatedAtMillis = 10_000L,
            imageWidth = 300,
            imageHeight = 150,
            hasImage = true,
            contentVersion = 4L,
        )

        val updated = mergeIncomingOverlay(
            existing = existing,
            push = IncomingOverlayPush(
                packageName = existing.packageName,
                slotId = existing.slotId,
                dimensions = OverlayImageDimensions(width = 600, height = 300),
                metadata = IncomingOverlayMetadata(
                    label = "Local Weather",
                    preferredCorner = OverlayCorner.BOTTOM_LEFT,
                    preferredSize = OverlaySize.SMALL,
                    preferredRenderMode = OverlayRenderMode.RGBA,
                    hasFrameHint = false,
                    ttlMillis = null,
                ),
            ),
            nowMillis = 20_000L,
        )

        assertTrue(updated.isEnabled)
        assertEquals("Local Weather", updated.label)
        assertEquals(OverlayCorner.TOP_RIGHT, updated.corner)
        assertEquals(OverlaySize.LARGE, updated.size)
        assertEquals(OverlayRenderMode.ALPHA_MASK, updated.renderMode)
        assertTrue(updated.hasFrame)
        assertEquals(600, updated.imageWidth)
        assertEquals(300, updated.imageHeight)
        assertEquals(5L, updated.contentVersion)
        assertNull(updated.expiresAtMillis)
    }

    @Test
    fun `isRenderable requires enabled image and non-expired timestamp`() {
        val base = ExternalOverlay(
            packageName = "com.example.app",
            slotId = "card",
            label = "Card",
            isEnabled = true,
            hasImage = true,
            expiresAtMillis = 5_000L,
        )

        assertTrue(base.isRenderable(nowMillis = 4_999L))
        assertFalse(base.isRenderable(nowMillis = 5_000L))
        assertFalse(base.copy(isEnabled = false).isRenderable(nowMillis = 4_000L))
        assertFalse(base.copy(hasImage = false).isRenderable(nowMillis = 4_000L))
    }

    @Test
    fun `protocol enum parsers accept case-insensitive strings`() {
        assertEquals(OverlayRenderMode.RGBA, parseOverlayRenderMode("RGBA"))
        assertEquals(OverlayRenderMode.ALPHA_MASK, parseOverlayRenderMode(" alpha_mask "))
        assertNull(parseOverlayRenderMode("unknown"))

        assertEquals(OverlayCorner.TOP_LEFT, parseOverlayCorner("top_left"))
        assertEquals(OverlayCorner.BOTTOM_RIGHT, parseOverlayCorner("BOTTOM_RIGHT"))
        assertNull(parseOverlayCorner("center"))

        assertEquals(OverlaySize.SMALL, parseOverlaySize("small"))
        assertEquals(OverlaySize.LARGE, parseOverlaySize("LARGE"))
        assertNull(parseOverlaySize("huge"))
    }
}
