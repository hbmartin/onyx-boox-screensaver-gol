package me.haroldmartin.golwallpaper.data

import me.haroldmartin.golwallpaper.domain.ExternalOverlay
import me.haroldmartin.golwallpaper.domain.OverlayCorner
import me.haroldmartin.golwallpaper.domain.OverlayRenderMode
import me.haroldmartin.golwallpaper.domain.OverlaySize
import me.haroldmartin.golwallpaper.domain.sanitizeOverlayLabel
import me.haroldmartin.golwallpaper.domain.sanitizeSlotId
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

object ExternalOverlaySerializer {
    private const val PACKAGE_NAME = "packageName"
    private const val SLOT_ID = "slotId"
    private const val LABEL = "label"
    private const val ENABLED = "enabled"
    private const val CORNER = "corner"
    private const val SIZE = "size"
    private const val RENDER_MODE = "renderMode"
    private const val HAS_FRAME = "hasFrame"
    private const val UPDATED_AT = "updatedAtMillis"
    private const val EXPIRES_AT = "expiresAtMillis"
    private const val IMAGE_WIDTH = "imageWidth"
    private const val IMAGE_HEIGHT = "imageHeight"
    private const val HAS_IMAGE = "hasImage"
    private const val CONTENT_VERSION = "contentVersion"

    fun encode(overlays: List<ExternalOverlay>): String {
        val array = JSONArray()
        overlays.forEach { overlay ->
            array.put(
                JSONObject()
                    .put(PACKAGE_NAME, overlay.packageName)
                    .put(SLOT_ID, overlay.slotId)
                    .put(LABEL, overlay.label)
                    .put(ENABLED, overlay.isEnabled)
                    .put(CORNER, overlay.corner.name)
                    .put(SIZE, overlay.size.name)
                    .put(RENDER_MODE, overlay.renderMode.name)
                    .put(HAS_FRAME, overlay.hasFrame)
                    .put(UPDATED_AT, overlay.updatedAtMillis)
                    .put(EXPIRES_AT, overlay.expiresAtMillis ?: JSONObject.NULL)
                    .put(IMAGE_WIDTH, overlay.imageWidth)
                    .put(IMAGE_HEIGHT, overlay.imageHeight)
                    .put(HAS_IMAGE, overlay.hasImage)
                    .put(CONTENT_VERSION, overlay.contentVersion),
            )
        }
        return array.toString()
    }

    @Suppress("SwallowedException")
    fun decode(value: String?): List<ExternalOverlay> = if (value.isNullOrBlank()) {
        emptyList()
    } else {
        try {
            val array = JSONArray(value)
            buildList {
                for (index in 0 until array.length()) {
                    array.optJSONObject(index)?.toOverlay()?.let(::add)
                }
            }
        } catch (exception: JSONException) {
            emptyList()
        }
    }

    private fun JSONObject.toOverlay(): ExternalOverlay? {
        val packageName = optString(PACKAGE_NAME).trim()
        val slotId = sanitizeSlotId(optString(SLOT_ID))
        if (packageName.isEmpty() || slotId == null) return null
        val expiresAt = if (isNull(EXPIRES_AT)) null else optLong(EXPIRES_AT)
        return ExternalOverlay(
            packageName = packageName,
            slotId = slotId,
            label = sanitizeOverlayLabel(optString(LABEL), fallback = slotId),
            isEnabled = optBoolean(ENABLED, false),
            corner = optString(CORNER).toEnumOrDefault(OverlayCorner.TOP_LEFT),
            size = optString(SIZE).toEnumOrDefault(OverlaySize.MEDIUM),
            renderMode = optString(RENDER_MODE).toEnumOrDefault(OverlayRenderMode.RGBA),
            hasFrame = optBoolean(HAS_FRAME, true),
            updatedAtMillis = optLong(UPDATED_AT, 0L).coerceAtLeast(0L),
            expiresAtMillis = expiresAt?.takeIf { it > 0L },
            imageWidth = optInt(IMAGE_WIDTH, 0).coerceAtLeast(0),
            imageHeight = optInt(IMAGE_HEIGHT, 0).coerceAtLeast(0),
            hasImage = optBoolean(HAS_IMAGE, false),
            contentVersion = optLong(CONTENT_VERSION, 0L).coerceAtLeast(0L),
        )
    }

    private inline fun <reified T : Enum<T>> String?.toEnumOrDefault(default: T): T =
        enumValues<T>().firstOrNull { entry -> entry.name == this } ?: default
}
