package me.haroldmartin.golwallpaper.data

import me.haroldmartin.golwallpaper.domain.ExternalOverlay
import me.haroldmartin.golwallpaper.domain.OverlayCorner
import me.haroldmartin.golwallpaper.domain.OverlayRenderMode
import me.haroldmartin.golwallpaper.domain.OverlaySize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExternalOverlaySerializerTest {
    @Test
    fun `round trips overlay metadata including nullable expiry`() {
        val input = listOf(
            ExternalOverlay(
                packageName = "com.example.weather",
                slotId = "forecast",
                label = "Weather",
                isEnabled = true,
                corner = OverlayCorner.BOTTOM_LEFT,
                size = OverlaySize.LARGE,
                renderMode = OverlayRenderMode.ALPHA_MASK,
                hasFrame = false,
                updatedAtMillis = 123_456L,
                expiresAtMillis = 999_999L,
                imageWidth = 600,
                imageHeight = 300,
                hasImage = true,
                contentVersion = 7L,
            ),
            ExternalOverlay(
                packageName = "com.example.reader",
                slotId = "book",
                label = "Reading Progress",
                isEnabled = false,
                corner = OverlayCorner.TOP_LEFT,
                size = OverlaySize.SMALL,
                renderMode = OverlayRenderMode.RGBA,
                hasFrame = true,
                updatedAtMillis = 55_000L,
                expiresAtMillis = null,
                imageWidth = 400,
                imageHeight = 600,
                hasImage = true,
                contentVersion = 1L,
            ),
        )

        val decoded = ExternalOverlaySerializer.decode(ExternalOverlaySerializer.encode(input))

        assertEquals(input, decoded)
    }

    @Test
    fun `returns empty list on blank or malformed json`() {
        assertTrue(ExternalOverlaySerializer.decode(null).isEmpty())
        assertTrue(ExternalOverlaySerializer.decode("").isEmpty())
        assertTrue(ExternalOverlaySerializer.decode("{not-an-array").isEmpty())
    }
}
