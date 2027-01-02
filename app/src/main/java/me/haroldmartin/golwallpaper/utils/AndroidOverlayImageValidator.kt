package me.haroldmartin.golwallpaper.utils

import android.graphics.BitmapFactory
import me.haroldmartin.golwallpaper.domain.OverlayImageDimensions
import me.haroldmartin.golwallpaper.domain.OverlayImageValidator

/**
 * Validates incoming PNG/WebP overlay bytes by checking both the raw image header and
 * Android's [BitmapFactory] bounds decoder without allocating pixel memory.
 */
object AndroidOverlayImageValidator : OverlayImageValidator {
    override fun validate(bytes: ByteArray): OverlayImageDimensions? {
        val headerDimensions = parseOverlayImageDimensions(bytes) ?: return null
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        val decoded = OverlayImageDimensions(width = options.outWidth, height = options.outHeight)
        val isMatchingHeader = decoded.width == headerDimensions.width &&
            decoded.height == headerDimensions.height
        return decoded.takeIf { isMatchingHeader && isWithinOverlayDimensionLimits(decoded) }
    }
}
