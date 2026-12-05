package com.ayetkilit.app

import android.app.WallpaperManager
import android.content.Context

object WallpaperApplier {
    /** Sabit (statik) duvar kağıdı uygular. Arka plan thread'inde çağırın. */
    fun apply(ctx: Context) {
        val prefs = Prefs(ctx)
        val (w, h) = WallpaperRenderer.screenSize(ctx)
        val bmp = WallpaperRenderer.bitmap(ctx, w, h)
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
