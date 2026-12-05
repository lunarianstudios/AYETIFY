package com.ayetkilit.app

import android.app.WallpaperManager
import android.graphics.Canvas
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder

/**
 * Canlı duvar kağıdı. Ekran her açıldığında (ve istenirse her N dakikada bir) yeni ayet + arka plan çizer.
 * Foreground servis, bildirim veya özel izin gerektirmez; sistem zaten ekran görünürken bu servisi çalıştırır.
 */
class AyahWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = AyahEngine()

    private inner class AyahEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private var visible = false
        private var w = 0
        private var h = 0
        private var lastChange = 0L
        private lateinit var ayah: Ayah
        private lateinit var bg: BgChoice

        private val tick = object : Runnable {
            override fun run() {
                if (!visible) return
                advance()
                draw()
                schedule()
            }
        }

        private fun schedule() {
            handler.removeCallbacks(tick)
            val s = Prefs(applicationContext).intervalSec
            if (s > 0 && visible) handler.postDelayed(tick, s * 1000L)
        }

        private fun load() {
            ayah = Selector.current(applicationContext)
            bg = Backgrounds.current(applicationContext)
        }

        private fun advance() {
            ayah = Selector.advance(applicationContext)
            bg = Backgrounds.advance(applicationContext)
            lastChange = SystemClock.elapsedRealtime()
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            load()
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            w = width
            h = height
            draw()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            if (visible) {
                val p = Prefs(applicationContext)
                if (p.refreshOnWake && SystemClock.elapsedRealtime() - lastChange > 2000) advance() else load()
                draw()
                schedule()
            } else {
                handler.removeCallbacks(tick)
            }
        }

        override fun onCommand(
            action: String?, x: Int, y: Int, z: Int, extras: Bundle?, resultRequested: Boolean
        ): Bundle? {
            if (action == WallpaperManager.COMMAND_TAP && Prefs(applicationContext).tapToChange) {
                advance()
                draw()
            }
            return super.onCommand(action, x, y, z, extras, resultRequested)
        }

        override fun onDestroy() {
            handler.removeCallbacks(tick)
            super.onDestroy()
        }

        private fun draw() {
            if (w == 0 || h == 0) return
            val holder = surfaceHolder
            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas()
                if (canvas != null) {
                    WallpaperRenderer.draw(canvas, w, h, ayah, bg, Prefs(applicationContext).style())
                }
            } catch (e: Exception) {
                // yüzey kapanmış olabilir; bir sonraki görünürlükte yeniden çizilir
            } finally {
                if (canvas != null) {
                    try { holder.unlockCanvasAndPost(canvas) } catch (e: Exception) { }
                }
            }
        }
    }
}
