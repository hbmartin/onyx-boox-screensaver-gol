package me.haroldmartin.golwallpaper.domain

import kotlin.math.min
import kotlin.math.roundToInt

private const val SMALL_WIDTH_FRACTION = 0.55f
private const val MEDIUM_WIDTH_FRACTION = 0.70f
private const val LARGE_WIDTH_FRACTION = 0.85f
private const val SMALL_HEIGHT_FRACTION = 0.25f
private const val MEDIUM_HEIGHT_FRACTION = 0.35f
private const val LARGE_HEIGHT_FRACTION = 0.45f
private const val MARGIN_HEIGHT_FRACTION = 0.023f
private const val PADDING_MULTIPLIER = 0.6f
private const val BORDER_DIVISOR = 12f
private const val MIN_BORDER_WIDTH = 1f
private const val STACK_GAP_MULTIPLIER = 0.5f

data class OverlayRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

data class OverlayBoxSpec(
    val maxCardWidth: Float,
    val maxCardHeight: Float,
    val margin: Float,
    val padding: Float,
    val strokeWidth: Float,
    val stackGap: Float,
)

data class OverlayPlacement(
    val cardRect: OverlayRect,
    val contentRect: OverlayRect,
    val nextCornerOffset: Float,
)

data class OverlayPlacementRequest(
    val bitmapWidth: Int,
    val bitmapHeight: Int,
    val imageWidth: Int,
    val imageHeight: Int,
    val corner: OverlayCorner,
    val size: OverlaySize,
    val hasFrame: Boolean,
    val cornerVerticalOffset: Float = 0f,
)

fun calculateOverlayBox(
    bitmapWidth: Int,
    bitmapHeight: Int,
    size: OverlaySize,
): OverlayBoxSpec {
    val safeWidth = bitmapWidth.coerceAtLeast(1).toFloat()
    val safeHeight = bitmapHeight.coerceAtLeast(1).toFloat()
    val margin = safeHeight * MARGIN_HEIGHT_FRACTION
    val padding = margin * PADDING_MULTIPLIER
    val maxCardWidth = (safeWidth * size.externalWidthFraction())
        .coerceAtMost((safeWidth - margin * 2).coerceAtLeast(1f))
    val maxCardHeight = (safeHeight * size.externalHeightFraction())
        .coerceAtMost((safeHeight - margin * 2).coerceAtLeast(1f))
    return OverlayBoxSpec(
        maxCardWidth = maxCardWidth,
        maxCardHeight = maxCardHeight,
        margin = margin,
        padding = padding,
        strokeWidth = maxOf(MIN_BORDER_WIDTH, margin / BORDER_DIVISOR),
        stackGap = margin * STACK_GAP_MULTIPLIER,
    )
}

fun calculateMaxContentDimensions(
    bitmapWidth: Int,
    bitmapHeight: Int,
    size: OverlaySize,
    hasFrame: Boolean,
): OverlayImageDimensions {
    val box = calculateOverlayBox(
        bitmapWidth = bitmapWidth,
        bitmapHeight = bitmapHeight,
        size = size,
    )
    val frameInset = if (hasFrame) box.padding * 2 else 0f
    return OverlayImageDimensions(
        width = (box.maxCardWidth - frameInset).roundToInt().coerceAtLeast(1),
        height = (box.maxCardHeight - frameInset).roundToInt().coerceAtLeast(1),
    )
}

fun calculateOverlayPlacement(request: OverlayPlacementRequest): OverlayPlacement {
    val box = calculateOverlayBox(
        bitmapWidth = request.bitmapWidth,
        bitmapHeight = request.bitmapHeight,
        size = request.size,
    )
    val framePadding = if (request.hasFrame) box.padding else 0f
    val availableWidth = (box.maxCardWidth - framePadding * 2).coerceAtLeast(1f)
    val availableHeight = (box.maxCardHeight - framePadding * 2).coerceAtLeast(1f)
    val safeImageWidth = request.imageWidth.coerceAtLeast(1).toFloat()
    val safeImageHeight = request.imageHeight.coerceAtLeast(1).toFloat()
    val scale = min(availableWidth / safeImageWidth, availableHeight / safeImageHeight)
    val contentWidth = (safeImageWidth * scale).coerceAtLeast(1f)
    val contentHeight = (safeImageHeight * scale).coerceAtLeast(1f)
    val cardWidth = contentWidth + framePadding * 2
    val cardHeight = contentHeight + framePadding * 2
    val cardRect = anchoredCardRect(
        request = request,
        margin = box.margin,
        cardWidth = cardWidth,
        cardHeight = cardHeight,
    )
    val contentRect = OverlayRect(
        left = cardRect.left + framePadding,
        top = cardRect.top + framePadding,
        right = cardRect.right - framePadding,
        bottom = cardRect.bottom - framePadding,
    )
    return OverlayPlacement(
        cardRect = cardRect,
        contentRect = contentRect,
        nextCornerOffset = request.cornerVerticalOffset + cardHeight + box.stackGap,
    )
}

private fun anchoredCardRect(
    request: OverlayPlacementRequest,
    margin: Float,
    cardWidth: Float,
    cardHeight: Float,
): OverlayRect {
    val bitmapWidth = request.bitmapWidth.toFloat()
    val bitmapHeight = request.bitmapHeight.toFloat()
    val left = when (request.corner) {
        OverlayCorner.TOP_LEFT, OverlayCorner.BOTTOM_LEFT -> margin
        OverlayCorner.TOP_RIGHT, OverlayCorner.BOTTOM_RIGHT -> bitmapWidth - margin - cardWidth
    }.coerceIn(0f, (bitmapWidth - cardWidth).coerceAtLeast(0f))
    val bottomEdgeTop = bitmapHeight - margin - request.cornerVerticalOffset - cardHeight
    val rawTop = when (request.corner) {
        OverlayCorner.TOP_LEFT, OverlayCorner.TOP_RIGHT -> margin + request.cornerVerticalOffset
        OverlayCorner.BOTTOM_LEFT, OverlayCorner.BOTTOM_RIGHT -> bottomEdgeTop
    }
    val top = rawTop.coerceIn(0f, (bitmapHeight - cardHeight).coerceAtLeast(0f))
    return OverlayRect(
        left = left,
        top = top,
        right = left + cardWidth,
        bottom = top + cardHeight,
    )
}

private fun OverlaySize.externalWidthFraction(): Float = when (this) {
    OverlaySize.SMALL -> SMALL_WIDTH_FRACTION
    OverlaySize.MEDIUM -> MEDIUM_WIDTH_FRACTION
    OverlaySize.LARGE -> LARGE_WIDTH_FRACTION
}

private fun OverlaySize.externalHeightFraction(): Float = when (this) {
    OverlaySize.SMALL -> SMALL_HEIGHT_FRACTION
    OverlaySize.MEDIUM -> MEDIUM_HEIGHT_FRACTION
    OverlaySize.LARGE -> LARGE_HEIGHT_FRACTION
}
