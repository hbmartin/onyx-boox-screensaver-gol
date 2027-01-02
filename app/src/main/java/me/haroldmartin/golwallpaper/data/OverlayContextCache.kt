package me.haroldmartin.golwallpaper.data

import android.content.Context
import me.haroldmartin.golwallpaper.domain.DEFAULT_BG
import me.haroldmartin.golwallpaper.domain.OutputOrientation
import me.haroldmartin.golwallpaper.domain.OverlayRenderContext
import me.haroldmartin.golwallpaper.ui.theme.RANDOM_COLOR
import me.haroldmartin.golwallpaper.utils.getScreenResolution
import me.haroldmartin.golwallpaper.utils.height
import me.haroldmartin.golwallpaper.utils.inverseRgb
import me.haroldmartin.golwallpaper.utils.oriented
import me.haroldmartin.golwallpaper.utils.width
import java.util.concurrent.atomic.AtomicReference

class OverlayContextCache {
    private val latest = AtomicReference<OverlayRenderContext?>(null)

    fun update(context: OverlayRenderContext) {
        latest.set(context)
    }

    fun updateFromSettings(
        context: Context,
        outputOrientation: OutputOrientation,
        storedBgColor: Int,
        resolvedBgColor: Int,
    ): OverlayRenderContext {
        val resolution = getScreenResolution(context).oriented(outputOrientation)
        val renderContext = OverlayRenderContext(
            width = resolution.width,
            height = resolution.height,
            backgroundColor = resolvedBgColor,
            foregroundColor = resolvedBgColor.inverseRgb(),
            isRandomBackground = storedBgColor == RANDOM_COLOR,
        )
        latest.set(renderContext)
        return renderContext
    }

    fun getOrFallback(context: Context): OverlayRenderContext {
        val cached = latest.get()
        if (cached != null) return cached
        val resolution = getScreenResolution(context)
        return OverlayRenderContext(
            width = resolution.width,
            height = resolution.height,
            backgroundColor = DEFAULT_BG,
            foregroundColor = DEFAULT_BG.inverseRgb(),
            isRandomBackground = false,
        )
    }
}
