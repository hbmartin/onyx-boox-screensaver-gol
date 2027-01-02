package me.haroldmartin.golwallpaper.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.core.graphics.createBitmap
import me.haroldmartin.golwallpaper.R
import me.haroldmartin.golwallpaper.domain.OverlayCorner
import me.haroldmartin.golwallpaper.domain.calculateOverlayBox

fun createCompositeBitmap(
    width: Int,
    height: Int,
    backgroundColor: Int,
    layers: List<RenderLayer>,
): Bitmap {
    val bitmap = createBitmap(width, height, Bitmap.Config.ARGB_8888)
    renderCompositeBitmap(
        bitmap = bitmap,
        backgroundColor = backgroundColor,
        layers = layers,
    )
    return bitmap
}

fun renderCompositeBitmap(
    bitmap: Bitmap,
    backgroundColor: Int,
    layers: List<RenderLayer>,
) {
    val canvas = Canvas(bitmap)
    canvas.drawColor(backgroundColor)
    val paint = Paint()
    val width = bitmap.width
    val height = bitmap.height

    layers.forEach { layer ->
        val numRows = layer.grid.size
        val numCols = layer.grid.firstOrNull()?.size ?: 0
        if (numRows == 0 || numCols == 0) return@forEach
        paint.color = layer.fgColor

        layer.grid.forEachIndexed { row, cells ->
            cells.forEachIndexed { col, isAlive ->
                if (isAlive) {
                    canvas.drawRect(
                        ((col * width) / numCols).toFloat(),
                        ((row * height) / numRows).toFloat(),
                        (((col + 1) * width) / numCols).toFloat(),
                        (((row + 1) * height) / numRows).toFloat(),
                        paint,
                    )
                }
            }
        }
    }
}

fun renderDeviceBitmap(
    context: Context,
    bitmap: Bitmap,
    backgroundColor: Int,
    layers: List<RenderLayer>,
    overlays: DeviceOverlays,
) {
    renderCompositeBitmap(
        bitmap = bitmap,
        backgroundColor = backgroundColor,
        layers = layers,
    )
    val agenda = overlays.calendarAgenda?.takeIf { overlays.calendarSettings.isEnabled }
    val afterCalendar = if (agenda != null) {
        val bounds = drawCalendarOverlay(
            context = context,
            bitmap = bitmap,
            agenda = agenda,
            settings = overlays.calendarSettings,
            backgroundColor = backgroundColor,
        )
        val stackGap = calculateOverlayBox(
            bitmapWidth = bitmap.width,
            bitmapHeight = bitmap.height,
            size = overlays.calendarSettings.size,
        ).stackGap
        CornerLayoutState().withCornerUsed(
            corner = overlays.calendarSettings.corner,
            nextOffset = bounds.height() + stackGap,
        )
    } else {
        CornerLayoutState()
    }
    val afterExternals = overlays.externalOverlays.fold(afterCalendar) { layoutState, externalOverlay ->
        val placement = drawExternalOverlay(
            bitmap = bitmap,
            overlay = externalOverlay,
            backgroundColor = backgroundColor,
            cornerVerticalOffset = layoutState.offsetFor(externalOverlay.corner),
        )
        layoutState.withCornerUsed(
            corner = externalOverlay.corner,
            nextOffset = placement.nextCornerOffset,
        )
    }
    if (overlays.stats != null) {
        drawStatsOverlay(
            bitmap = bitmap,
            text = context.getString(
                R.string.stats_overlay,
                overlays.stats.generation,
                overlays.stats.population,
            ),
            textColor = backgroundColor.inverseRgb(),
            backgroundColor = backgroundColor,
            position = afterExternals.statsPosition(),
        )
    }
}

fun createBitmapFromBooleanArray(
    width: Int,
    height: Int,
    trueColor: Int,
    falseColor: Int,
    grid: Array<BooleanArray>,
): Bitmap {
    val bitmap = createCompositeBitmap(
        width = width,
        height = height,
        backgroundColor = falseColor,
        layers = listOf(RenderLayer(grid = grid, fgColor = trueColor)),
    )
    return bitmap
}

private data class CornerLayoutState(
    val offsets: Map<OverlayCorner, Float> = emptyMap(),
    val occupiedCorners: Set<OverlayCorner> = emptySet(),
)

private fun CornerLayoutState.offsetFor(corner: OverlayCorner): Float = offsets[corner] ?: 0f

private fun CornerLayoutState.withCornerUsed(
    corner: OverlayCorner,
    nextOffset: Float,
): CornerLayoutState = copy(
    offsets = offsets + (corner to nextOffset),
    occupiedCorners = occupiedCorners + corner,
)

private fun CornerLayoutState.statsPosition(): StatsOverlayPosition =
    if (
        OverlayCorner.BOTTOM_LEFT in occupiedCorners &&
        OverlayCorner.BOTTOM_RIGHT !in occupiedCorners
    ) {
        StatsOverlayPosition.BOTTOM_RIGHT
    } else {
        StatsOverlayPosition.BOTTOM_LEFT
    }
