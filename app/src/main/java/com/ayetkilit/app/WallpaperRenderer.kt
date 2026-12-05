package com.ayetkilit.app

import android.content.Context
import android.graphics.*
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.view.WindowManager

data class AyahTheme(val name: String, val top: Int, val bottom: Int, val text: Int, val accent: Int)

object Themes {
    val all = listOf(
        AyahTheme("Gece", 0xFF0B1B34.toInt(), 0xFF142F57.toInt(), 0xFFFFFFFF.toInt(), 0xFFE0B65A.toInt()),
        AyahTheme("Zümrüt", 0xFF062B26.toInt(), 0xFF0F4D43.toInt(), 0xFFF4F1E8.toInt(), 0xFFE6C979.toInt()),
        AyahTheme("Kum", 0xFFF3E9D7.toInt(), 0xFFE2D0AE.toInt(), 0xFF2B2418.toInt(), 0xFF8A6A2B.toInt()),
        AyahTheme("AMOLED", 0xFF000000.toInt(), 0xFF0A0A0A.toInt(), 0xFFEDEDED.toInt(), 0xFFC9A24B.toInt()),
    )
}

object WallpaperRenderer {

    fun screenSize(ctx: Context): Pair<Int, Int> {
        val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        return if (Build.VERSION.SDK_INT >= 30) {
            val b = wm.maximumWindowMetrics.bounds
            minOf(b.width(), b.height()) to maxOf(b.width(), b.height())
        } else {
            val m = ctx.resources.displayMetrics
            minOf(m.widthPixels, m.heightPixels) to maxOf(m.widthPixels, m.heightPixels)
        }
    }

    fun render(ctx: Context, ayah: Ayah, theme: AyahTheme, w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val wf = w.toFloat(); val hf = h.toFloat()
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Arka plan: dikey degrade + yumuşak ışık halesi
        p.shader = LinearGradient(0f, 0f, 0f, hf, theme.top, theme.bottom, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, wf, hf, p)
        p.shader = RadialGradient(
            wf * 0.5f, hf * 0.66f, wf * 0.95f,
            intArrayOf(withAlpha(theme.accent, 46), Color.TRANSPARENT), null, Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, wf, hf, p)
        p.shader = null

        // Saat kilit ekranının üstünde olduğundan metin alanı alt %60'ta
        val margin = wf * 0.09f
        val textW = (wf - 2 * margin).toInt()
        val areaTop = hf * 0.38f
        val areaH = hf * 0.50f

        var arSize = wf * 0.078f
        val minAr = wf * 0.036f
        lateinit var arL: StaticLayout
        lateinit var trL: StaticLayout
        lateinit var refL: StaticLayout
        val gap = wf * 0.045f
        val line = wf * 0.002f
        while (true) {
            val arP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.text; textSize = arSize; typeface = Typeface.create("serif", Typeface.NORMAL)
            }
            val trP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(theme.text, 225); textSize = arSize * 0.50f
                typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            }
            val refP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.accent; textSize = arSize * 0.40f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); letterSpacing = 0.06f
            }
            arL = layout(ayah.arabic, arP, textW, 1.35f, rtl = true)
            trL = layout(ayah.turkish, trP, textW, 1.25f)
            refL = layout(ayah.reference, refP, textW, 1.0f)
            val total = arL.height + gap + line + gap + trL.height + gap * 1.2f + refL.height
            if (total <= areaH || arSize <= minAr) break
            arSize *= 0.93f
        }
        val total = arL.height + gap + line + gap + trL.height + gap * 1.2f + refL.height
        var y = areaTop + (areaH - total) / 2f

        c.save(); c.translate(margin, y); arL.draw(c); c.restore()
        y += arL.height + gap

        // Süsleme çizgisi
        p.color = withAlpha(theme.accent, 160)
        c.drawRect(wf / 2 - wf * 0.07f, y, wf / 2 + wf * 0.07f, y + line.coerceAtLeast(2f), p)
        y += line.coerceAtLeast(2f) + gap

        c.save(); c.translate(margin, y); trL.draw(c); c.restore()
        y += trL.height + gap * 1.2f

        c.save(); c.translate(margin, y); refL.draw(c); c.restore()
        return bmp
    }

    private fun layout(text: String, paint: TextPaint, width: Int, spacing: Float, rtl: Boolean = false): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, spacing)
            .setIncludePad(false)
            .setTextDirection(if (rtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR)
            .build()

    private fun withAlpha(color: Int, alpha: Int) = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
}
