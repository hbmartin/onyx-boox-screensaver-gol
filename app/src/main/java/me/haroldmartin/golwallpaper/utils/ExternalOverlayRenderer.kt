package me.haroldmartin.golwallpaper.utils

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.util.Log
import me.haroldmartin.golwallpaper.data.FileExternalOverlayStore
import me.haroldmartin.golwallpaper.domain.ExternalOverlay
import me.haroldmartin.golwallpaper.domain.OverlayImageDimensions
import me.haroldmartin.golwallpaper.domain.OverlayPlacement
import me.haroldmartin.golwallpaper.domain.OverlayPlacementRequest
import me.haroldmartin.golwallpaper.domain.OverlayRect
import me.haroldmartin.golwallpaper.domain.OverlayRenderMode
import me.haroldmartin.golwallpaper.domain.calculateMaxContentDimensions
import me.haroldmartin.golwallpaper.domain.calculateOverlayBox
import me.haroldmartin.golwallpaper.domain.calculateOverlayPlacement
import me.haroldmartin.golwallpaper.domain.isRenderable
import java.io.File

private const val TAG = "ExternalOverlayRenderer"

fun drawExternalOverlay(
    bitmap: Bitmap,
    overlay: ExternalOverlayBitmap,
    backgroundColor: Int,
    cornerVerticalOffset: Float = 0f,
): OverlayPlacement {
    val box = calculateOverlayBox(
        bitmapWidth = bitmap.width,
        bitmapHeight = bitmap.height,
        size = overlay.size,
    )
    val placement = calculateOverlayPlacement(
        OverlayPlacementRequest(
            bitmapWidth = bitmap.width,
            bitmapHeight = bitmap.height,
            imageWidth = overlay.bitmap.width,
            imageHeight = overlay.bitmap.height,
            corner = overlay.corner,
            size = overlay.size,
            hasFrame = overlay.hasFrame,
            cornerVerticalOffset = cornerVerticalOffset,
        ),
    )
    val canvas = Canvas(bitmap)
    val inverseColor = backgroundColor.inverseRgb()
    if (overlay.hasFrame) {
        val cardRect = placement.cardRect.toRectF()
        canvas.drawRect(cardRect, Paint().apply { color = backgroundColor })
        canvas.drawRect(
            cardRect,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inverseColor
                style = Paint.Style.STROKE
                strokeWidth = box.strokeWidth
            },
        )
    }
    val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        if (overlay.renderMode == OverlayRenderMode.ALPHA_MASK) {
            colorFilter = PorterDuffColorFilter(inverseColor, PorterDuff.Mode.SRC_IN)
        }
    }
    canvas.drawBitmap(overlay.bitmap, null, placement.contentRect.toRectF(), bitmapPaint)
    return placement
}

fun decodeExternalOverlayBitmap(
    file: File,
    maxWidth: Int,
    maxHeight: Int,
): Bitmap? {
    val dimensions = if (file.isFile) {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, boundsOptions)
        OverlayImageDimensions(
            width = boundsOptions.outWidth,
            height = boundsOptions.outHeight,
        ).takeIf(::isWithinOverlayDimensionLimits)
    } else {
        null
    }
    if (dimensions == null) return null
    val decodeOptions = BitmapFactory.Options().apply {
        inSampleSize = calculateInSampleSize(
            imageWidth = dimensions.width,
            imageHeight = dimensions.height,
            reqWidth = maxWidth.coerceAtLeast(1),
            reqHeight = maxHeight.coerceAtLeast(1),
        )
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    return try {
        BitmapFactory.decodeFile(file.absolutePath, decodeOptions)
    } catch (error: OutOfMemoryError) {
        Log.e(TAG, "Out of memory decoding external overlay ${file.name}", error)
        null
    } catch (exception: IllegalArgumentException) {
        Log.e(TAG, "Invalid external overlay bitmap ${file.name}", exception)
        null
    }
}

fun loadRenderableExternalOverlays(
    store: FileExternalOverlayStore,
    bitmapWidth: Int,
    bitmapHeight: Int,
    nowMillis: Long = System.currentTimeMillis(),
): List<ExternalOverlayBitmap> = store
    .pruneExpiredImages()
    .filter { overlay -> overlay.isRenderable(nowMillis) }
    .mapNotNull { overlay ->
        decodeOverlayForCanvas(
            store = store,
            overlay = overlay,
            bitmapWidth = bitmapWidth,
            bitmapHeight = bitmapHeight,
        )
    }

internal fun decodeOverlayForCanvas(
    store: FileExternalOverlayStore,
    overlay: ExternalOverlay,
    bitmapWidth: Int,
    bitmapHeight: Int,
): ExternalOverlayBitmap? {
    val file = store.imageFileFor(packageName = overlay.packageName, slotId = overlay.slotId)
    val target = calculateMaxContentDimensions(
        bitmapWidth = bitmapWidth,
        bitmapHeight = bitmapHeight,
        size = overlay.size,
        hasFrame = overlay.hasFrame,
    )
    val decoded = file?.let { imageFile ->
        decodeExternalOverlayBitmap(
            file = imageFile,
            maxWidth = target.width,
            maxHeight = target.height,
        )
    } ?: return null
    return ExternalOverlayBitmap(
        bitmap = decoded,
        corner = overlay.corner,
        size = overlay.size,
        renderMode = overlay.renderMode,
        hasFrame = overlay.hasFrame,
    )
}

@Suppress("AvoidVarsExceptWithDelegate")
internal fun calculateInSampleSize(
    imageWidth: Int,
    imageHeight: Int,
    reqWidth: Int,
    reqHeight: Int,
): Int {
    var sampleSize = 1
    if (imageHeight > reqHeight || imageWidth > reqWidth) {
        val halfHeight = imageHeight / 2
        val halfWidth = imageWidth / 2
        while (halfHeight / sampleSize >= reqHeight && halfWidth / sampleSize >= reqWidth) {
            sampleSize *= 2
        }
    }
    return sampleSize.coerceAtLeast(1)
}

private fun OverlayRect.toRectF(): RectF = RectF(left, top, right, bottom)
