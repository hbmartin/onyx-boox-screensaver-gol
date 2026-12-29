package me.haroldmartin.golwallpaper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import me.haroldmartin.golwallpaper.domain.AgendaDay
import me.haroldmartin.golwallpaper.domain.AgendaEvent
import me.haroldmartin.golwallpaper.domain.AgendaTitle
import me.haroldmartin.golwallpaper.domain.CalendarAgenda
import me.haroldmartin.golwallpaper.domain.CalendarOverlaySettings
import me.haroldmartin.golwallpaper.domain.OverlayCorner
import me.haroldmartin.golwallpaper.domain.OverlayRenderMode
import me.haroldmartin.golwallpaper.domain.OverlaySize
import me.haroldmartin.golwallpaper.utils.DeviceOverlays
import me.haroldmartin.golwallpaper.utils.ExternalOverlayBitmap
import me.haroldmartin.golwallpaper.utils.RenderLayer
import me.haroldmartin.golwallpaper.utils.RenderStats
import me.haroldmartin.golwallpaper.utils.drawExternalOverlay
import me.haroldmartin.golwallpaper.utils.renderDeviceBitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class ExternalOverlayRendererTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun alphaMaskModeTintsOpaquePixelsToInverseBackgroundColor() {
        val canvasBitmap = Bitmap.createBitmap(1000, 1000, Bitmap.Config.ARGB_8888)
        canvasBitmap.eraseColor(Color.BLACK)
        val maskBitmap = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.TRANSPARENT)
            Canvas(this).drawRect(
                40f,
                40f,
                160f,
                160f,
                Paint().apply { color = Color.RED },
            )
        }

        val placement = drawExternalOverlay(
            bitmap = canvasBitmap,
            overlay = ExternalOverlayBitmap(
                bitmap = maskBitmap,
                corner = OverlayCorner.TOP_LEFT,
                size = OverlaySize.SMALL,
                renderMode = OverlayRenderMode.ALPHA_MASK,
                hasFrame = true,
            ),
            backgroundColor = Color.BLACK,
        )

        val centerX = ((placement.contentRect.left + placement.contentRect.right) / 2f).toInt()
        val centerY = ((placement.contentRect.top + placement.contentRect.bottom) / 2f).toInt()
        assertEquals(Color.WHITE, canvasBitmap.getPixel(centerX, centerY))
        maskBitmap.recycle()
        canvasBitmap.recycle()
    }

    @Test
    fun bottomLeftExternalOverlayMovesStatsToBottomRight() {
        val canvasBitmap = Bitmap.createBitmap(1000, 1000, Bitmap.Config.ARGB_8888)
        val overlayBitmap = Bitmap.createBitmap(200, 100, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.BLUE)
        }

        renderDeviceBitmap(
            context = context,
            bitmap = canvasBitmap,
            backgroundColor = Color.WHITE,
            layers = listOf(
                RenderLayer(
                    grid = arrayOf(booleanArrayOf(true)),
                    fgColor = Color.BLACK,
                ),
            ),
            overlays = DeviceOverlays(
                calendarAgenda = null,
                calendarSettings = CalendarOverlaySettings(isEnabled = false),
                stats = RenderStats(generation = 2, population = 8),
                externalOverlays = listOf(
                    ExternalOverlayBitmap(
                        bitmap = overlayBitmap,
                        corner = OverlayCorner.BOTTOM_LEFT,
                        size = OverlaySize.SMALL,
                        renderMode = OverlayRenderMode.RGBA,
                        hasFrame = true,
                    ),
                ),
            ),
        )

        assertEquals(Color.BLACK, canvasBitmap.getPixel(0, 999))
        assertEquals(Color.WHITE, canvasBitmap.getPixel(999, 999))
        overlayBitmap.recycle()
        canvasBitmap.recycle()
    }

    @Test
    fun externalOverlayStacksBelowCalendarInSameCorner() {
        val canvasBitmap = Bitmap.createBitmap(1000, 1000, Bitmap.Config.ARGB_8888)
        val overlayBitmap = Bitmap.createBitmap(200, 100, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.GREEN)
        }
        val today = LocalDate.of(2026, 7, 11)
        val agenda = CalendarAgenda(
            today = today,
            days = listOf(
                AgendaDay(
                    date = today,
                    events = listOf(
                        AgendaEvent(
                            eventId = 1,
                            calendarId = 1,
                            date = today,
                            startMillis = 0,
                            isAllDay = true,
                            title = AgendaTitle.BUSY,
                        ),
                    ),
                ),
            ),
            providedTitles = emptyMap(),
            overflowCount = 0,
        )

        renderDeviceBitmap(
            context = context,
            bitmap = canvasBitmap,
            backgroundColor = Color.WHITE,
            layers = emptyList(),
            overlays = DeviceOverlays(
                calendarAgenda = agenda,
                calendarSettings = CalendarOverlaySettings(
                    isEnabled = true,
                    corner = OverlayCorner.TOP_RIGHT,
                    size = OverlaySize.SMALL,
                ),
                stats = null,
                externalOverlays = listOf(
                    ExternalOverlayBitmap(
                        bitmap = overlayBitmap,
                        corner = OverlayCorner.TOP_RIGHT,
                        size = OverlaySize.SMALL,
                        renderMode = OverlayRenderMode.RGBA,
                        hasFrame = false,
                    ),
                ),
            ),
        )

        var firstGreenY = -1
        for (y in 0 until canvasBitmap.height) {
            if (canvasBitmap.getPixel(800, y) == Color.GREEN) {
                firstGreenY = y
                break
            }
        }
        assertTrue(firstGreenY > 80)
        overlayBitmap.recycle()
        canvasBitmap.recycle()
    }
}
