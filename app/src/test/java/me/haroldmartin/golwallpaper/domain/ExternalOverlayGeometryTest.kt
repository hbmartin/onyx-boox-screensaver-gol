package me.haroldmartin.golwallpaper.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExternalOverlayGeometryTest {
    @Test
    fun `overlay box uses configured width and height fractions`() {
        val small = calculateOverlayBox(bitmapWidth = 1000, bitmapHeight = 1000, size = OverlaySize.SMALL)
        val medium = calculateOverlayBox(bitmapWidth = 1000, bitmapHeight = 1000, size = OverlaySize.MEDIUM)
        val large = calculateOverlayBox(bitmapWidth = 1000, bitmapHeight = 1000, size = OverlaySize.LARGE)

        assertEquals(550f, small.maxCardWidth, 0.1f)
        assertEquals(250f, small.maxCardHeight, 0.1f)
        assertEquals(700f, medium.maxCardWidth, 0.1f)
        assertEquals(350f, medium.maxCardHeight, 0.1f)
        assertEquals(850f, large.maxCardWidth, 0.1f)
        assertEquals(450f, large.maxCardHeight, 0.1f)
    }

    @Test
    fun `placement preserves aspect ratio and fits within all corners`() {
        OverlayCorner.entries.forEach { corner ->
            val placement = calculateOverlayPlacement(
                OverlayPlacementRequest(
                    bitmapWidth = 1200,
                    bitmapHeight = 1600,
                    imageWidth = 800,
                    imageHeight = 400,
                    corner = corner,
                    size = OverlaySize.MEDIUM,
                    hasFrame = true,
                ),
            )
            val contentWidth = placement.contentRect.right - placement.contentRect.left
            val contentHeight = placement.contentRect.bottom - placement.contentRect.top

            assertEquals(2f, contentWidth / contentHeight, 0.02f)
            assertTrue(placement.cardRect.left >= 0f)
            assertTrue(placement.cardRect.top >= 0f)
            assertTrue(placement.cardRect.right <= 1200f)
            assertTrue(placement.cardRect.bottom <= 1600f)
        }
    }

    @Test
    fun `top corner stacking advances downward and bottom corner stacking advances upward`() {
        val firstTop = calculateOverlayPlacement(
            OverlayPlacementRequest(
                bitmapWidth = 1000,
                bitmapHeight = 1000,
                imageWidth = 400,
                imageHeight = 200,
                corner = OverlayCorner.TOP_LEFT,
                size = OverlaySize.SMALL,
                hasFrame = true,
                cornerVerticalOffset = 0f,
            ),
        )
        val secondTop = calculateOverlayPlacement(
            OverlayPlacementRequest(
                bitmapWidth = 1000,
                bitmapHeight = 1000,
                imageWidth = 400,
                imageHeight = 200,
                corner = OverlayCorner.TOP_LEFT,
                size = OverlaySize.SMALL,
                hasFrame = true,
                cornerVerticalOffset = firstTop.nextCornerOffset,
            ),
        )
        assertTrue(secondTop.cardRect.top > firstTop.cardRect.bottom)

        val firstBottom = calculateOverlayPlacement(
            OverlayPlacementRequest(
                bitmapWidth = 1000,
                bitmapHeight = 1000,
                imageWidth = 400,
                imageHeight = 200,
                corner = OverlayCorner.BOTTOM_RIGHT,
                size = OverlaySize.SMALL,
                hasFrame = true,
                cornerVerticalOffset = 0f,
            ),
        )
        val secondBottom = calculateOverlayPlacement(
            OverlayPlacementRequest(
                bitmapWidth = 1000,
                bitmapHeight = 1000,
                imageWidth = 400,
                imageHeight = 200,
                corner = OverlayCorner.BOTTOM_RIGHT,
                size = OverlaySize.SMALL,
                hasFrame = true,
                cornerVerticalOffset = firstBottom.nextCornerOffset,
            ),
        )
        assertTrue(secondBottom.cardRect.bottom < firstBottom.cardRect.top)
    }

    @Test
    fun `max content dimensions reduce when card frame is enabled`() {
        val framed = calculateMaxContentDimensions(
            bitmapWidth = 1000,
            bitmapHeight = 1000,
            size = OverlaySize.MEDIUM,
            hasFrame = true,
        )
        val frameless = calculateMaxContentDimensions(
            bitmapWidth = 1000,
            bitmapHeight = 1000,
            size = OverlaySize.MEDIUM,
            hasFrame = false,
        )

        assertTrue(framed.width < frameless.width)
        assertTrue(framed.height < frameless.height)
    }
}
