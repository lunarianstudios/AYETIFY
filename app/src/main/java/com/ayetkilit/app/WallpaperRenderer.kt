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
    val studio: StudioStyle = StudioStyle(),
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
        drawBackgroundLayer(c, w.toFloat(), h.toFloat(), bg, style)
        drawTextLayer(c, w, h, ayah, bg, style)
    }

    /**
     * Arka plan + Stüdyo'daki parlaklık ve bulanıklık. Bulanıklık küçültülmüş bir kopyada yapılır,
     * böylece canlı duvar kağıdında ve önizlemede ucuz kalır.
     */
    fun drawBackgroundLayer(c: Canvas, w: Float, h: Float, bg: BgChoice, style: Style) {
        val pal = palette(bg, style.theme)
        val blur = style.studio.blur.coerceIn(0, 100)
        val filter = brightnessFilter(style.studio.brightness)
        if (blur <= 0 && filter == null) {
            drawBackground(c, w, h, bg, pal, style)
            return
        }
        if (blur <= 0) {
            val layer = c.saveLayer(0f, 0f, w, h, Paint().apply { colorFilter = filter })
            drawBackground(c, w, h, bg, pal, style)
            c.restoreToCount(layer)
            return
        }
        val radius = blur / 100f * w * 0.05f
        val s = (radius / 3f).toInt().coerceIn(1, 4)
        val sw = maxOf(8, (w / s).toInt())
        val sh = maxOf(8, (h / s).toInt())
        val small = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888)
        val sc = Canvas(small)
        sc.scale(sw / w, sh / h)
        drawBackground(sc, w, h, bg, pal, style)
        boxBlur(small, maxOf(1, Math.round(radius / s)).coerceAtMost(minOf(sw, sh) / 2 - 1))
        val p = Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = filter }
        c.drawBitmap(small, null, RectF(0f, 0f, w, h), p)
        small.recycle()
    }

    /** Arapça ve Türkçe metin bloklarını çizer; blokların ekrandaki sınırlarını döndürür. */
    fun drawTextLayer(c: Canvas, w: Int, h: Int, ayah: Ayah, bg: BgChoice, style: Style): TextBlocks {
        val a = arrange(w.toFloat(), h.toFloat(), ayah, palette(bg, style.theme), style)
        drawArranged(c, a)
        return a.blocks()
    }

    /** Çizim yapmadan blokların sınırlarını hesaplar (sürükleme isabeti için). */
    fun textBlocks(w: Int, h: Int, ayah: Ayah, style: Style): TextBlocks =
        arrange(w.toFloat(), h.toFloat(), ayah, palette(BgChoice.Scene(4), style.theme), style).blocks()

    private fun brightnessFilter(percent: Int): ColorFilter? {
        if (percent == 100) return null
        val f = percent.coerceIn(StudioStyle.MIN_BRIGHTNESS, StudioStyle.MAX_BRIGHTNESS) / 100f
        val m = if (f < 1f) {
            floatArrayOf(
                f, 0f, 0f, 0f, 0f,
                0f, f, 0f, 0f, 0f,
                0f, 0f, f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            )
        } else {
            val k = 1f + (f - 1f) * 0.6f
            val t = (f - 1f) * 70f
            floatArrayOf(
                k, 0f, 0f, 0f, t,
                0f, k, 0f, 0f, t,
                0f, 0f, k, 0f, t,
                0f, 0f, 0f, 1f, 0f,
            )
        }
        return ColorMatrixColorFilter(ColorMatrix(m))
    }

    /** Kenarları sabitleyen, 3 geçişli kutu bulanıklığı (Gauss'a yakın). Android sürümünden bağımsız çalışır. */
    private fun boxBlur(bmp: Bitmap, radius: Int) {
        val w = bmp.width
        val h = bmp.height
        var a = IntArray(w * h)
        var b = IntArray(w * h)
        bmp.getPixels(a, 0, w, 0, 0, w, h)
        repeat(3) {
            blurPass(a, b, w, h, radius, true)
            blurPass(b, a, w, h, radius, false)
        }
        bmp.setPixels(a, 0, w, 0, 0, w, h)
    }

    private fun blurPass(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
        val n = if (horizontal) w else h
        val lines = if (horizontal) h else w
        val step = if (horizontal) 1 else w
        val lineStep = if (horizontal) w else 1
        val div = 2 * r + 1
        for (l in 0 until lines) {
            val base = l * lineStep
            var sr = 0
            var sg = 0
            var sb = 0
            for (i in -r..r) {
                val px = src[base + i.coerceIn(0, n - 1) * step]
                sr += (px shr 16) and 0xFF
                sg += (px shr 8) and 0xFF
                sb += px and 0xFF
            }
            for (x in 0 until n) {
                dst[base + x * step] = (0xFF shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
                val add = src[base + minOf(x + r + 1, n - 1) * step]
                val sub = src[base + maxOf(x - r, 0) * step]
                sr += ((add shr 16) and 0xFF) - ((sub shr 16) and 0xFF)
                sg += ((add shr 8) and 0xFF) - ((sub shr 8) and 0xFF)
                sb += (add and 0xFF) - (sub and 0xFF)
            }
        }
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

    private class Arranged(
        val built: Built,
        val w: Float, val h: Float,
        val arX: Float, val arY: Float,
        val trX: Float, val trY: Float, val refDy: Float,
        val divLeft: Float, val divRight: Float, val divY: Float, val divThick: Float, val divColor: Int,
        val arRect: RectF, val trRect: RectF,
        val arDx: Float, val arDy: Float, val trDx: Float, val trDy: Float,
    ) {
        fun blocks() = TextBlocks(RectF(arRect), RectF(trRect), arDx, arDy, trDx, trDy)
    }

    /**
     * Arapça bloğun ve Türkçe bloğun (Türkçe meal + sure kaynağı) ekrandaki sınırları.
     * *Dx / *Dy: ekrana sığdırıldıktan sonraki gerçek sapma (ekran genişliği / yüksekliği oranı).
     */
    class TextBlocks(
        val arabic: RectF, val turkish: RectF,
        val arabicDx: Float, val arabicDy: Float,
        val turkishDx: Float, val turkishDy: Float,
    )

    /**
     * İki bloğu hazır konumdaki (üst/orta/alt) yerine koyar, Stüdyo'daki sapmaları uygular ve
     * her bloğu ekranın içinde tutar. Sapma yokken yerleşim eski tek parça düzenle aynıdır.
     */
    private fun arrange(w: Float, h: Float, ayah: Ayah, pal: Palette, style: Style): Arranged {
        val st = style.studio
        val margin = w * 0.09f
        val textW = (w - 2 * margin).toInt()
        val boxW = textW.toFloat()
        val (t, b) = when (style.position) {
            0 -> 0.22f to 0.58f
            2 -> 0.45f to 0.80f
            else -> 0.32f to 0.72f
        }
        val areaTop = h * t
        val areaH = h * (b - t)
        val gap = w * 0.045f
        val lineH = (w * 0.0025f).coerceAtLeast(2f)

        val autoLight = Color.luminance(pal.text) > 0.5f
        val arCol = if (st.arabic.color != 0) st.arabic.color else pal.text
        val trCol = if (st.turkish.color != 0) st.turkish.color else pal.text
        val refCol = if (st.turkish.color != 0) st.turkish.color else pal.accent
        val divCol = if (st.arabic.color != 0) st.arabic.color else pal.accent
        val arLight = if (st.arabic.color != 0) Color.luminance(st.arabic.color) > 0.5f else autoLight
        val trLight = if (st.turkish.color != 0) Color.luminance(st.turkish.color) > 0.5f else autoLight

        fun build(k: Float): Built {
            fun tp(color: Int, size: Float, tf: Typeface, light: Boolean) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color; textSize = size; typeface = tf
                if (light) setShadowLayer(w * 0.007f, 0f, w * 0.002f, 0xAA000000.toInt())
            }
            val base = w * 0.078f * style.textScale * k
            val arP = tp(arCol, base * st.arabic.size, StudioFonts.arabic(st.arabic.font), arLight)
            val trP = tp(withAlpha(trCol, 228), base * 0.50f * st.turkish.size, StudioFonts.turkish(st.turkish.font), trLight)
            val refP = tp(refCol, base * 0.40f * st.turkish.size, Typeface.create("sans-serif-medium", Typeface.NORMAL), trLight)
                .apply { letterSpacing = 0.06f }
            val ar = layout(ayah.arabic, arP, textW, 1.35f, true, st.arabic.align)
            val tr = if (style.showTurkish) layout(ayah.turkish, trP, textW, 1.25f, false, st.turkish.align) else null
            val ref = layout(ayah.reference, refP, textW, 1.0f, false, st.turkish.align)
            val total = ar.height + gap + lineH + gap + (tr?.let { it.height + gap * 1.2f } ?: 0f) + ref.height
            return Built(ar, tr, ref, total)
        }

        // Elle büyütme yoksa metin hazır konumun alanına sığana kadar küçülür (eski davranış);
        // elle büyütülmüşse ekranın neredeyse tamamı sınırdır.
        val limitH = if (st.customSized) h * 0.9f else areaH
        val minAr = w * 0.034f
        var k = 1f
        var built = build(k)
        while (built.total > limitH && w * 0.078f * style.textScale * k * st.arabic.size > minAr) {
            k *= 0.93f
            built = build(k)
        }

        // Satırların gerçek genişliğinden görünür metin sınırı (hizalamaya göre kutu içindeki yeri)
        fun visible(l: StaticLayout, align: Int): Pair<Float, Float> {
            var m = 0f
            for (i in 0 until l.lineCount) m = maxOf(m, l.getLineWidth(i))
            m = minOf(m, boxW)
            val off = when (align) {
                0 -> 0f
                2 -> boxW - m
                else -> (boxW - m) / 2f
            }
            return off to m
        }

        val y0 = areaTop + (areaH - built.total) / 2f

        // Arapça blok: metin + ayıran çizgi
        val (aOff, aW) = visible(built.ar, st.arabic.align)
        var arX = margin + st.arabic.dx * w
        var arY = y0 + st.arabic.dy * h
        val arRect = RectF(arX + aOff, arY, arX + aOff + aW, arY + built.ar.height + gap + lineH)
        val (asx, asy) = shiftInto(arRect, w, h)
        arX += asx
        arY += asy

        // Türkçe blok: meal + sure kaynağı
        val tr = built.tr
        val refDy = if (tr != null) tr.height + gap * 1.2f else 0f
        val (rOff, rW) = visible(built.ref, st.turkish.align)
        var left = rOff
        var right = rOff + rW
        if (tr != null) {
            val (tOff, tW) = visible(tr, st.turkish.align)
            left = minOf(left, tOff)
            right = maxOf(right, tOff + tW)
        }
        val trBaseY = y0 + built.ar.height + gap + lineH + gap
        var trX = margin + st.turkish.dx * w
        var trY = trBaseY + st.turkish.dy * h
        val trRect = RectF(trX + left, trY, trX + right, trY + refDy + built.ref.height)
        val (tsx, tsy) = shiftInto(trRect, w, h)
        trX += tsx
        trY += tsy

        val divW = w * 0.14f
        val divLeft = when (st.arabic.align) {
            0 -> arRect.left
            2 -> arRect.right - divW
            else -> (arRect.left + arRect.right) / 2f - divW / 2f
        }

        return Arranged(
            built, w, h, arX, arY, trX, trY, refDy,
            divLeft, divLeft + divW, arY + built.ar.height + gap, lineH, divCol,
            arRect, trRect,
            st.arabic.dx + asx / w, st.arabic.dy + asy / h,
            st.turkish.dx + tsx / w, st.turkish.dy + tsy / h,
        )
    }

    /** Dikdörtgeni ekran sınırları içine taşıyan kaydırmayı uygular ve döndürür. */
    private fun shiftInto(r: RectF, w: Float, h: Float): Pair<Float, Float> {
        val sx = when {
            r.left < 0f -> -r.left
            r.right > w -> w - r.right
            else -> 0f
        }
        val sy = when {
            r.top < 0f -> -r.top
            r.bottom > h -> h - r.bottom
            else -> 0f
        }
        r.offset(sx, sy)
        return sx to sy
    }

    private fun drawArranged(c: Canvas, a: Arranged) {
        val bt = a.built
        c.save(); c.translate(a.arX, a.arY); bt.ar.draw(c); c.restore()

        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(a.divColor, 170) }
        c.drawRect(a.divLeft, a.divY, a.divRight, a.divY + a.divThick, p)

        bt.tr?.let { c.save(); c.translate(a.trX, a.trY); it.draw(c); c.restore() }
        c.save(); c.translate(a.trX, a.trY + a.refDy); bt.ref.draw(c); c.restore()
    }

    /** align: 0 sol, 1 orta, 2 sağ (ekrandaki fiziksel yön; Arapça sağdan sola olduğu için çevrilir). */
    private fun layout(text: String, paint: TextPaint, width: Int, spacing: Float, rtl: Boolean, align: Int): StaticLayout {
        val alignment = when (align) {
            0 -> if (rtl) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL
            2 -> if (rtl) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_OPPOSITE
            else -> Layout.Alignment.ALIGN_CENTER
        }
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(alignment)
            .setLineSpacing(0f, spacing)
            .setIncludePad(false)
            .setTextDirection(if (rtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR)
            .build()
    }

    private fun withAlpha(color: Int, alpha: Int) =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
}
