package me.haroldmartin.golwallpaper.utils

import android.graphics.Bitmap
import me.haroldmartin.golwallpaper.domain.CalendarAgenda
import me.haroldmartin.golwallpaper.domain.CalendarOverlaySettings
import me.haroldmartin.golwallpaper.domain.OverlayCorner
import me.haroldmartin.golwallpaper.domain.OverlayRenderMode
import me.haroldmartin.golwallpaper.domain.OverlaySize

data class RenderLayer(
    val grid: Array<BooleanArray>,
    val fgColor: Int,
) {
    override fun equals(other: Any?): Boolean =
        this === other ||
            (other is RenderLayer && fgColor == other.fgColor && grid.contentDeepEquals(other.grid))

    override fun hashCode(): Int = 31 * grid.contentDeepHashCode() + fgColor
}

data class RenderStats(
    val generation: Int,
    val population: Int,
)

data class ExternalOverlayBitmap(
    val bitmap: Bitmap,
    val corner: OverlayCorner,
    val size: OverlaySize,
    val renderMode: OverlayRenderMode = OverlayRenderMode.RGBA,
    val hasFrame: Boolean = true,
)

data class DeviceOverlays(
    val calendarAgenda: CalendarAgenda?,
    val calendarSettings: CalendarOverlaySettings,
    val stats: RenderStats?,
    val externalOverlays: List<ExternalOverlayBitmap> = emptyList(),
)
