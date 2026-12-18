package me.haroldmartin.golwallpaper.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import me.haroldmartin.riso.RisoTheme

@Composable
@NonRestartableComposable
fun GoLWallpaperTheme(content: @Composable () -> Unit) {
    RisoTheme(content = content)
}
