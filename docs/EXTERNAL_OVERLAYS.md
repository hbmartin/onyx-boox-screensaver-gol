# External Bitmap Overlays Protocol

GoL Screensaver exposes a push-based `ContentProvider` so external Android apps and automation tools (Tasker, Termux, KOReader, ADB scripts) can supply PNG or WebP overlays that composite onto the screensaver alongside Conway's Game of Life, the Calendar overlay, and the stats counter.

Because rendering reads from GoL Screensaver's local no-backup cache, background updates never wake third-party apps—keeping battery usage low and avoiding Onyx Boox auto-freeze issues.

## Key Properties

- **Authority:** `me.haroldmartin.golwallpaper.overlays`
- **Protocol version:** `1`
- **Opt-in by default:** The first push from any package creates a **disabled** overlay (`status = "stored_pending_approval"`). Nothing is drawn on the lock screen until the user enables the overlay under **External overlays** in GoL Screensaver.
- **Per-package isolation:** Caller identity is verified from Binder UID (`callingPackage`). An app can only create, update, query, or delete its own slots, and reading overlay bitmaps back through the provider is disallowed.
- **No cloud backup:** Cached overlay images and metadata live in `noBackupFilesDir`.
- **Two e-ink rendering modes:**
  - `rgba` (default): Draws the bitmap as provided (full color / alpha).
  - `alpha_mask`: Treats the bitmap's alpha channel as a monochrome mask and tints it to `backgroundColor.inverseRgb()` (`PorterDuff.Mode.SRC_IN`), so overlays automatically adapt to every risograph palette—including **Random** backgrounds.

---

## Option 1: Synchronous Android API (`ContentResolver.call`)

Preferred for Android apps. Provides immediate validation and status feedback.

### `put_overlay`

```kotlin
val uri = Uri.parse("content://me.haroldmartin.golwallpaper.overlays")
val pfd = ParcelFileDescriptor.open(pngFile, ParcelFileDescriptor.MODE_READ_ONLY)
val extras = Bundle().apply {
    putParcelable("image_fd", pfd) // or "image_uri" (content://), or "image_bytes" (<= 512 KB)
    putString("label", "Weather")
    putString("render_mode", "alpha_mask") // "rgba" (default) or "alpha_mask"
    putBoolean("show_frame", true)         // initial default; user controls afterwards
    putString("corner", "top_left")        // "top_left" | "top_right" | "bottom_left" | "bottom_right"
    putString("size", "medium")            // "small" | "medium" | "large"
    putLong("ttl_millis", 3_600_000L)      // optional expiration in ms (0 or omitted = no expiry)
    putBoolean("trigger_redraw", true)     // optional cooldown-throttled redraw without stepping GoL
}
val result = contentResolver.call(uri, "put_overlay", "forecast", extras)
// result?.getBoolean("ok") == true
// result?.getString("status") == "stored_pending_approval" | "stored_enabled" | "error"
```

> **Note:** On the first push for a `(packageName, slotId)` pair, `corner`, `size`, `render_mode`, and `show_frame` seed the initial configuration. On subsequent pushes, GoL preserves the user's choices in the UI while updating the bitmap, dimensions, label, and TTL.

#### Image Payload Options (checked in order)

| Extra | Type | Limit | Notes |
| :--- | :--- | :--- | :--- |
| `image_fd` | `ParcelFileDescriptor` | 2 MB | Recommended; zero-copy, bypasses Binder size limit. Closed by GoL. |
| `image_uri` | `Uri` or `String` | 2 MB | Must be a `content://` URI readable by both the caller and GoL (`FLAG_GRANT_READ_URI_PERMISSION`). |
| `image_bytes` | `ByteArray` | 512 KB | Convenient for small PNG/WebP icons or text cards. |

### `clear_overlay` and `remove_overlay`

```kotlin
// Clears the cached image while keeping the user's slot settings:
contentResolver.call(uri, "clear_overlay", "forecast", null)

// Deletes both the cached image and the slot entry:
contentResolver.call(uri, "remove_overlay", "forecast", null)
```

### `get_context`

Query GoL Screensaver's current target resolution, palette, and (if `slotId` is passed) your slot's enabled state and maximum content box dimensions:

```kotlin
val ctx = contentResolver.call(uri, "get_context", "forecast", null)
val width = ctx?.getInt("width")                   // target screensaver width in px
val height = ctx?.getInt("height")                 // target screensaver height in px
val maxCardW = ctx?.getInt("card_max_width")       // max drawable content width for this slot
val maxCardH = ctx?.getInt("card_max_height")      // max drawable content height for this slot
val bgColor = ctx?.getInt("bg_color")              // ARGB background color
val fgColor = ctx?.getInt("fg_color")              // ARGB inverse foreground color
val isRandomBg = ctx?.getBoolean("is_random_bg")   // true when Random background is selected
val isEnabled = ctx?.getBoolean("is_enabled")      // present if this slot exists
```

---

## Option 2: Streaming Write (`openOutputStream` / `content write`)

Ideal for Termux, KOReader scripts, Tasker, or quick testing via `adb`:

```bash
adb shell content write \
  --uri "content://me.haroldmartin.golwallpaper.overlays/slot/reading?label=KOReader&mode=alpha_mask&frame=true&corner=bottom_left&size=small&ttl_ms=86400000&redraw=true" \
  < progress.png
```

Delete a slot from the shell:

```bash
adb shell content delete \
  --uri "content://me.haroldmartin.golwallpaper.overlays/slot/reading"
```

Inspect current screensaver dimensions and colors:

```bash
adb shell content query \
  --uri "content://me.haroldmartin.golwallpaper.overlays/context"
```

---

## Optional: Discovery & Theme-Change Refresh Broadcast

Apps that want GoL Screensaver to discover them in the **External overlays** UI and notify them when the user changes background color, orientation, corner, or size can declare an exported `BroadcastReceiver`:

```xml
<receiver
    android:name=".GolOverlayRefreshReceiver"
    android:exported="true">
    <intent-filter>
        <action android:name="me.haroldmartin.golwallpaper.action.REQUEST_OVERLAY_UPDATE" />
    </intent-filter>
</receiver>
```

GoL sends explicit package-targeted broadcasts with `protocol_version`, `slot_id` (when targeting a specific slot), `width`, `height`, `card_max_width`, `card_max_height`, `bg_color`, `fg_color`, `is_random_bg`, `corner`, and `size`. Receivers can render an updated bitmap and push it back via `put_overlay`. If an app is frozen or does not declare a receiver, GoL continues compositing the last non-expired cached bitmap without blocking.

---

## Limits & Validation

- **Supported formats:** PNG and WebP (`VP8`, `VP8L`, `VP8X`)
- **Max payload size:** 2 MB (`image_fd` / `image_uri` / `openFile`), 512 KB (`image_bytes`)
- **Max image dimensions:** `4096 × 4096` pixels
- **Slot ID format:** `1–64` characters matching `^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$`
- **Slot caps:** Up to 8 slots per package, 32 slots total
- **Max TTL:** 30 days (longer values are clamped)
- **Redraw throttling:** `trigger_redraw = true` schedules a battery-aware redraw (`step = false`) with a 30-second cooldown
