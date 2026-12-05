package com.ayetkilit.app

import android.content.Context
import android.graphics.*
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.view.WindowManager
import androidx.core.graphics.ColorUtils
import kotlin.random.Random

data class AyahTheme(val name: String, val top: Int, val bottom: Int, val text: Int, val accent: Int)

object Themes {
    val all = listOf(
        AyahTheme("Gece", 0xFF0B1B34.toInt(), 0xFF142F57.toInt(), 0xFFFFFFFF.toInt(), 0xFFE0B65A.toInt()),
        AyahTheme("Zümrüt", 0xFF062B26.toInt(), 0xFF0F4D43.toInt(), 0xFFF4F1E8.toInt(), 0xFFE6C979.toInt()),
        AyahTheme("Kum", 0xFFF3E9D7.toInt(), 0xFFE2D0AE.toInt(), 0xFF2B2418.toInt(), 0xFF8A6A2B.toInt()),
        AyahTheme("AMOLED", 0xFF000000.toInt(), 0xFF0A0A0A.toInt(), 0xFFEDEDED.toInt(), 0xFFC9A24B.toInt()),
    )
}

data class Style(
    val theme: AyahTheme,
    val textScale: Float,
    val position: Int,
    val showTurkish: Boolean,
    val overlay: Int,
)

object WallpaperRenderer {

    private class Palette(val top: Int, val bottom: Int, val text: Int, val accent: Int)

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

    fun bitmap(
        ctx: Context, w: Int, h: Int,
        ayah: Ayah = Selector.current(ctx),
        bg: BgChoice = Backgrounds.current(ctx),
        style: Style = Prefs(ctx).style(),
    ): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        draw(Canvas(bmp), w, h, ayah, bg, style)
        return bmp
    }

    fun draw(c: Canvas, w: Int, h: Int, ayah: Ayah, bg: BgChoice, style: Style) {
        val wf = w.toFloat()
        val hf = h.toFloat()
        val pal = palette(bg, style.theme)
        drawBackground(c, wf, hf, bg, pal, style)
        drawText(c, wf, hf, ayah, pal, style)
    }

    private fun palette(bg: BgChoice, t: AyahTheme): Palette = when {
        bg is BgChoice.Photo -> Palette(0, 0, 0xFFFFFFFF.toInt(), 0xFFE6C979.toInt())
        bg is BgChoice.Scene && bg.id == 1 ->
            Palette(0xFF1B1646.toInt(), 0xFFF28C4E.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFE3A0.toInt())
        else -> Palette(t.top, t.bottom, t.text, t.accent)
    }

    // ---------------------------------------------------------------- arka plan

    private fun drawBackground(c: Canvas, w: Float, h: Float, bg: BgChoice, pal: Palette, style: Style) {
        when (bg) {
            is BgChoice.Photo -> {
                val bmp = Backgrounds.load(bg.file)
                if (bmp != null) {
                    val s = maxOf(w / bmp.width, h / bmp.height)
                    val dw = bmp.width * s
                    val dh = bmp.height * s
                    c.drawBitmap(bmp, null, RectF((w - dw) / 2, (h - dh) / 2, (w + dw) / 2, (h + dh) / 2),
                        Paint(Paint.FILTER_BITMAP_FLAG))
                    c.drawColor(Color.argb((style.overlay * 2.55f).toInt().coerceIn(0, 255), 0, 0, 0))
                } else {
                    gradient(c, w, h, 0xFF0B1B34.toInt(), 0xFF142F57.toInt())
                }
            }
            is BgChoice.Scene -> when (bg.id) {
                0 -> { // cami silüeti
                    gradient(c, w, h, pal.top, pal.bottom)
                    halo(c, w * 0.78f, h * 0.14f, w * 0.5f, pal.accent, 60)
                    stars(c, w, h * 0.55f, 55, pal)
                    crescent(c, w * 0.78f, h * 0.14f, w * 0.07f, pal.accent)
                    mosque(c, w, h * 0.985f, ColorUtils.blendARGB(pal.bottom, Color.BLACK, 0.62f))
                }
                1 -> { // gün batımı
                    val p = Paint()
                    p.shader = LinearGradient(
                        0f, 0f, 0f, h,
                        intArrayOf(0xFF1B1646.toInt(), 0xFF8E3B6E.toInt(), 0xFFF28C4E.toInt()),
                        floatArrayOf(0f, 0.62f, 1f), Shader.TileMode.CLAMP
                    )
                    c.drawRect(0f, 0f, w, h, p)
                    val base = h * 0.985f
                    halo(c, w / 2, base - w * 0.12f, w * 0.75f, 0xFFFFD27A.toInt(), 150)
                    val sun = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFE0A0.toInt() }
                    c.drawCircle(w / 2, base - w * 0.14f, w * 0.12f, sun)
                    mosque(c, w, base, 0xFF1A1030.toInt())
                }
                2 -> { // yıldızlı gece
                    gradient(c, w, h, pal.top, pal.bottom)
                    halo(c, w * 0.7f, h * 0.2f, w * 0.7f, pal.accent, 50)
                    stars(c, w, h, 140, pal)
                    crescent(c, w * 0.7f, h * 0.2f, w * 0.11f, pal.accent)
                }
                3 -> { // islami desen
                    gradient(c, w, h, pal.top, pal.bottom)
                    pattern(c, w, h, pal.accent)
                }
                else -> {
                    gradient(c, w, h, pal.top, pal.bottom)
                    halo(c, w * 0.5f, h * 0.62f, w * 0.95f, pal.accent, 46)
                }
            }
        }
    }

    private fun gradient(c: Canvas, w: Float, h: Float, top: Int, bottom: Int) {
        val p = Paint()
        p.shader = LinearGradient(0f, 0f, 0f, h, top, bottom, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p)
    }

    private fun halo(c: Canvas, cx: Float, cy: Float, r: Float, color: Int, alpha: Int) {
        val p = Paint()
        p.shader = RadialGradient(cx, cy, r, intArrayOf(withAlpha(color, alpha), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r, p)
    }

    private fun stars(c: Canvas, w: Float, areaH: Float, count: Int, pal: Palette) {
        val rnd = Random(42)
        val light = Color.luminance(pal.top) > 0.5f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        repeat(count) {
            val x = rnd.nextFloat() * w
            val y = rnd.nextFloat() * areaH
            val r = (0.6f + rnd.nextFloat() * 1.8f) * (w / 1080f)
            p.color = withAlpha(if (light) pal.accent else Color.WHITE, 70 + rnd.nextInt(150))
            c.drawCircle(x, y, r, p)
        }
    }

    private fun crescent(c: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val a = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
        val b = Path().apply { addCircle(cx + r * 0.42f, cy - r * 0.18f, r * 0.86f, Path.Direction.CW) }
        a.op(b, Path.Op.DIFFERENCE)
        c.drawPath(a, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    }

    /** Kubbe ve minarelerden oluşan cami silüeti (tek renk). */
    private fun mosque(c: Canvas, w: Float, baseY: Float, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        val cx = w / 2
        val bodyH = w * 0.07f
        val domeY = baseY - bodyH
        // gövde (ekranın altına taşar)
        c.drawRect(cx - w * 0.30f, domeY, cx + w * 0.30f, baseY + w * 0.3f, p)
        c.drawRect(0f, baseY - w * 0.02f, w, baseY + w * 0.3f, p)
        // ana kubbe
        val r = w * 0.15f
        c.drawArc(RectF(cx - r, domeY - r, cx + r, domeY + r), 180f, 180f, true, p)
        c.drawRect(cx - w * 0.004f, domeY - r - w * 0.04f, cx + w * 0.004f, domeY - r + w * 0.01f, p)
        c.drawCircle(cx, domeY - r - w * 0.04f, w * 0.008f, p)
        // yan kubbeler
        val r2 = w * 0.075f
        for (s in listOf(-1, 1)) {
            val x = cx + s * w * 0.21f
            c.drawArc(RectF(x - r2, domeY - r2, x + r2, domeY + r2), 180f, 180f, true, p)
        }
        // minareler
        minaret(c, p, cx - w * 0.37f, baseY, w * 0.33f, w)
        minaret(c, p, cx + w * 0.37f, baseY, w * 0.33f, w)
        minaret(c, p, cx - w * 0.455f, baseY, w * 0.25f, w)
        minaret(c, p, cx + w * 0.455f, baseY, w * 0.25f, w)
    }

    private fun minaret(c: Canvas, p: Paint, x: Float, baseY: Float, height: Float, w: Float) {
        val shaft = w * 0.012f
        val top = baseY - height
        c.drawRect(x - shaft, top, x + shaft, baseY, p)
        // şerefe
        c.drawRect(x - w * 0.024f, top + height * 0.2f, x + w * 0.024f, top + height * 0.2f + w * 0.012f, p)
        // külah
        val tip = Path().apply {
            moveTo(x, top - w * 0.07f)
            lineTo(x + w * 0.017f, top)
            lineTo(x - w * 0.017f, top)
            close()
        }
        c.drawPath(tip, p)
    }

    private fun pattern(c: Canvas, w: Float, h: Float, color: Int) {
        val cell = w / 4f
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (w * 0.0028f).coerceAtLeast(1.5f)
            this.color = withAlpha(color, 55)
        }
        val rows = (h / cell).toInt() + 1
        for (row in 0..rows) for (col in 0..3) {
            val cx = col * cell + cell / 2
            val cy = row * cell + cell / 2
            star8(c, cx, cy, cell * 0.42f, p)
            c.drawCircle(cx, cy, cell * 0.20f, p)
        }
    }

    private fun star8(c: Canvas, cx: Float, cy: Float, r: Float, p: Paint) {
        for (offset in listOf(0.0, 45.0)) {
            val path = Path()
            for (i in 0 until 4) {
                val a = Math.toRadians(offset + i * 90.0 - 45.0)
                val x = cx + (r * Math.cos(a)).toFloat()
                val y = cy + (r * Math.sin(a)).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            c.drawPath(path, p)
        }
    }

    // ---------------------------------------------------------------- metin

    private class Built(val ar: StaticLayout, val tr: StaticLayout?, val ref: StaticLayout, val total: Float)

    private fun drawText(c: Canvas, w: Float, h: Float, ayah: Ayah, pal: Palette, style: Style) {
        val margin = w * 0.09f
        val textW = (w - 2 * margin).toInt()
        val (t, b) = when (style.position) {
            0 -> 0.22f to 0.58f
            2 -> 0.45f to 0.80f
            else -> 0.32f to 0.72f
        }
        val areaTop = h * t
        val areaH = h * (b - t)
        val gap = w * 0.045f
        val lineH = (w * 0.0025f).coerceAtLeast(2f)
        val lightText = Color.luminance(pal.text) > 0.5f

        fun build(arSize: Float): Built {
            fun tp(color: Int, size: Float, tf: Typeface) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color; textSize = size; typeface = tf
                if (lightText) setShadowLayer(w * 0.007f, 0f, w * 0.002f, 0xAA000000.toInt())
            }
            val arP = tp(pal.text, arSize, Typeface.create("serif", Typeface.NORMAL))
            val trP = tp(withAlpha(pal.text, 228), arSize * 0.50f, Typeface.create("sans-serif-light", Typeface.NORMAL))
            val refP = tp(pal.accent, arSize * 0.40f, Typeface.create("sans-serif-medium", Typeface.NORMAL))
                .apply { letterSpacing = 0.06f }
            val ar = layout(ayah.arabic, arP, textW, 1.35f, true)
            val tr = if (style.showTurkish) layout(ayah.turkish, trP, textW, 1.25f, false) else null
            val ref = layout(ayah.reference, refP, textW, 1.0f, false)
            val total = ar.height + gap + lineH + gap + (tr?.let { it.height + gap * 1.2f } ?: 0f) + ref.height
            return Built(ar, tr, ref, total)
        }

        var arSize = w * 0.078f * style.textScale
        val minAr = w * 0.034f
        var built = build(arSize)
        while (built.total > areaH && arSize > minAr) {
            arSize *= 0.93f
            built = build(arSize)
        }

        var y = areaTop + (areaH - built.total) / 2f
        c.save(); c.translate(margin, y); built.ar.draw(c); c.restore()
        y += built.ar.height + gap

        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(pal.accent, 170) }
        c.drawRect(w / 2 - w * 0.07f, y, w / 2 + w * 0.07f, y + lineH, p)
        y += lineH + gap

        built.tr?.let {
            c.save(); c.translate(margin, y); it.draw(c); c.restore()
            y += it.height + gap * 1.2f
        }
        c.save(); c.translate(margin, y); built.ref.draw(c); c.restore()
    }

    private fun layout(text: String, paint: TextPaint, width: Int, spacing: Float, rtl: Boolean): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, spacing)
            .setIncludePad(false)
            .setTextDirection(if (rtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR)
            .build()

    private fun withAlpha(color: Int, alpha: Int) =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
}
