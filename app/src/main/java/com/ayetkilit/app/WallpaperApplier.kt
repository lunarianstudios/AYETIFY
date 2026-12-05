package com.ayetkilit.app

import android.app.WallpaperManager
import android.content.Context

object WallpaperApplier {
    /** Seçili ayeti ve temayı kilit/ana ekran duvar kağıdı olarak uygular. Arka plan thread'inde çağırın. */
    fun apply(ctx: Context) {
        val prefs = Prefs(ctx)
        val ayah = AyahRepository.current(ctx)
        val theme = Themes.all[prefs.themeIndex.coerceIn(Themes.all.indices)]
        val (w, h) = WallpaperRenderer.screenSize(ctx)
        val bmp = WallpaperRenderer.render(ctx, ayah, theme, w, h)
        val flags = when (prefs.target) {
            0 -> WallpaperManager.FLAG_LOCK
            1 -> WallpaperManager.FLAG_SYSTEM
            else -> WallpaperManager.FLAG_LOCK or WallpaperManager.FLAG_SYSTEM
        }
        WallpaperManager.getInstance(ctx).setBitmap(bmp, null, true, flags)
        bmp.recycle()
        AyahWidgetProvider.updateAll(ctx)
    }
}
