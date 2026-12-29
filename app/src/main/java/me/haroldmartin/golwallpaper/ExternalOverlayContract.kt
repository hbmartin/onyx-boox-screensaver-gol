package me.haroldmartin.golwallpaper

/**
 * Public IPC contract for external apps and tools providing bitmap overlays to GoL Screensaver.
 *
 * External callers push compressed PNG or WebP images into GoL's exported [ExternalOverlayProvider]
 * either synchronously via `ContentResolver.call(...)` or by streaming to
 * `content://me.haroldmartin.golwallpaper.overlays/slot/<slotId>` with `openOutputStream` /
 * `adb shell content write`. Newly seen overlays start disabled until explicitly opted in by the
 * user inside GoL Screensaver.
 */
object ExternalOverlayContract {
    const val AUTHORITY = "me.haroldmartin.golwallpaper.overlays"
    const val CONTENT_URI = "content://$AUTHORITY"
    const val PATH_SLOT = "slot"
    const val PATH_SLOTS = "slots"
    const val PATH_CONTEXT = "context"

    const val PROTOCOL_VERSION = 1

    const val METHOD_PUT_OVERLAY = "put_overlay"
    const val METHOD_CLEAR_OVERLAY = "clear_overlay"
    const val METHOD_REMOVE_OVERLAY = "remove_overlay"
    const val METHOD_GET_CONTEXT = "get_context"

    const val ACTION_REQUEST_OVERLAY_UPDATE =
        "me.haroldmartin.golwallpaper.action.REQUEST_OVERLAY_UPDATE"

    const val EXTRA_SLOT_ID = "slot_id"
    const val EXTRA_IMAGE_FD = "image_fd"
    const val EXTRA_IMAGE_URI = "image_uri"
    const val EXTRA_IMAGE_BYTES = "image_bytes"
    const val EXTRA_LABEL = "label"
    const val EXTRA_RENDER_MODE = "render_mode"
    const val EXTRA_SHOW_FRAME = "show_frame"
    const val EXTRA_CORNER = "corner"
    const val EXTRA_SIZE = "size"
    const val EXTRA_TTL_MILLIS = "ttl_millis"
    const val EXTRA_TRIGGER_REDRAW = "trigger_redraw"

    const val EXTRA_OK = "ok"
    const val EXTRA_STATUS = "status"
    const val EXTRA_ERROR = "error"

    const val EXTRA_PROTOCOL_VERSION = "protocol_version"
    const val EXTRA_WIDTH = "width"
    const val EXTRA_HEIGHT = "height"
    const val EXTRA_BG_COLOR = "bg_color"
    const val EXTRA_FG_COLOR = "fg_color"
    const val EXTRA_IS_RANDOM_BG = "is_random_bg"
    const val EXTRA_IS_ENABLED = "is_enabled"
    const val EXTRA_CARD_MAX_WIDTH = "card_max_width"
    const val EXTRA_CARD_MAX_HEIGHT = "card_max_height"

    const val STATUS_STORED_ENABLED = "stored_enabled"
    const val STATUS_STORED_PENDING_APPROVAL = "stored_pending_approval"
    const val STATUS_CLEARED = "cleared"
    const val STATUS_REMOVED = "removed"
    const val STATUS_ERROR = "error"

    const val RENDER_MODE_RGBA = "rgba"
    const val RENDER_MODE_ALPHA_MASK = "alpha_mask"

    const val CORNER_TOP_LEFT = "top_left"
    const val CORNER_TOP_RIGHT = "top_right"
    const val CORNER_BOTTOM_LEFT = "bottom_left"
    const val CORNER_BOTTOM_RIGHT = "bottom_right"

    const val SIZE_SMALL = "small"
    const val SIZE_MEDIUM = "medium"
    const val SIZE_LARGE = "large"

    const val QUERY_LABEL = EXTRA_LABEL
    const val QUERY_MODE = "mode"
    const val QUERY_FRAME = "frame"
    const val QUERY_CORNER = EXTRA_CORNER
    const val QUERY_SIZE = EXTRA_SIZE
    const val QUERY_TTL_MS = "ttl_ms"
    const val QUERY_REDRAW = "redraw"

    const val COLUMN_SLOT_ID = EXTRA_SLOT_ID
    const val COLUMN_LABEL = EXTRA_LABEL
    const val COLUMN_IS_ENABLED = EXTRA_IS_ENABLED
    const val COLUMN_CORNER = EXTRA_CORNER
    const val COLUMN_SIZE = EXTRA_SIZE
    const val COLUMN_RENDER_MODE = EXTRA_RENDER_MODE
    const val COLUMN_HAS_FRAME = "has_frame"
    const val COLUMN_HAS_IMAGE = "has_image"
    const val COLUMN_UPDATED_AT_MILLIS = "updated_at_millis"
    const val COLUMN_EXPIRES_AT_MILLIS = "expires_at_millis"

    const val MAX_IMAGE_BYTES = 2 * 1024 * 1024
    const val MAX_INLINE_BYTES = 512 * 1024
    const val MAX_IMAGE_DIMENSION = 4096
    const val MAX_IMAGE_PIXELS = 4096L * 4096L
    const val MAX_TTL_MILLIS = 30L * 24L * 60L * 60L * 1000L
    const val MAX_SLOTS_PER_PACKAGE = 8
    const val MAX_TOTAL_SLOTS = 32
    const val REDRAW_COOLDOWN_MILLIS = 30_000L
}
