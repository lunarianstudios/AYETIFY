package com.ayetkilit.app

import android.content.Context
import android.content.res.AssetManager
import android.graphics.Typeface

/**
 * Duvar Kağıdı Stüdyosu'nda tek bir metin bloğunun (Arapça veya Türkçe+kaynak) görünümü.
 * dx / dy: hazır konumdaki yerinden sapma. dx ekran genişliğinin, dy ekran yüksekliğinin oranıdır;
 * böylece farklı ekran boyutlarında aynı yerde durur.
 */
data class BlockStyle(
    val font: Int,
    val size: Float = 1f,
    /** 0 = temaya göre otomatik, aksi halde ARGB */
    val color: Int = 0,
    /** 0 sol, 1 orta, 2 sağ */
    val align: Int = 1,
    val dx: Float = 0f,
    val dy: Float = 0f,
)

data class StudioStyle(
    /** Arka plan parlaklığı, yüzde (100 = değişiklik yok) */
    val brightness: Int = 100,
    /** Arka plan bulanıklığı, 0..100 */
    val blur: Int = 0,
    val arabic: BlockStyle = BlockStyle(font = 0),
    val turkish: BlockStyle = BlockStyle(font = 0),
) {
    /** Kullanıcı yazı boyutunu elle değiştirdiyse otomatik sığdırma ekranı serbest bırakır. */
    val customSized: Boolean get() = arabic.size != 1f || turkish.size != 1f

    companion object {
        const val MIN_BRIGHTNESS = 20
        const val MAX_BRIGHTNESS = 180
    }
}

object StudioFonts {
    val arabicNames = listOf(
        "Sistem (Nesih)", "Sistem kalın", "Klasik serif", "Klasik serif kalın", "Modern sans", "Modern sans kalın",
    )
    val turkishNames = listOf(
        "İnce", "Normal", "Orta", "Kalın", "Serif", "Serif kalın", "El yazısı", "Günlük",
    )

    @Volatile private var assets: AssetManager? = null
    private val cache = HashMap<String, Typeface>()

    fun attach(ctx: Context) {
        if (assets == null) assets = ctx.applicationContext.assets
    }

    /** assets/fonts altındaki, Arapça harfleri ve harekeleri içeren yazı tipleri. */
    private fun asset(path: String, fallback: Typeface): Typeface {
        synchronized(cache) {
            cache[path]?.let { return it }
            val am = assets ?: return fallback
            val tf = try {
                Typeface.createFromAsset(am, path)
            } catch (e: Exception) {
                fallback
            }
            cache[path] = tf
            return tf
        }
    }

    fun arabic(index: Int): Typeface = when (index) {
        1 -> Typeface.create("serif", Typeface.BOLD)
        2 -> asset("fonts/arabic_serif.ttf", Typeface.SERIF)
        3 -> asset("fonts/arabic_serif_bold.ttf", Typeface.create("serif", Typeface.BOLD))
        4 -> asset("fonts/arabic_sans.ttf", Typeface.SANS_SERIF)
        5 -> asset("fonts/arabic_sans_bold.ttf", Typeface.create("sans-serif", Typeface.BOLD))
        else -> Typeface.create("serif", Typeface.NORMAL)
    }

    fun turkish(index: Int): Typeface = when (index) {
        1 -> Typeface.create("sans-serif", Typeface.NORMAL)
        2 -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
        3 -> Typeface.create("sans-serif", Typeface.BOLD)
        4 -> Typeface.create("serif", Typeface.NORMAL)
        5 -> Typeface.create("serif", Typeface.BOLD)
        6 -> Typeface.create("cursive", Typeface.NORMAL)
        7 -> Typeface.create("casual", Typeface.NORMAL)
        else -> Typeface.create("sans-serif-light", Typeface.NORMAL)
    }

    /** Stüdyodaki renk paleti (ARGB). */
    val palette: List<Int> = listOf(
        0xFFFFFFFF.toInt(), 0xFFF4F1E8.toInt(), 0xFFE0B65A.toInt(), 0xFFFFD27A.toInt(),
        0xFF9AD1FF.toInt(), 0xFF8FE3B0.toInt(), 0xFFFF9BB0.toInt(), 0xFFB69CFF.toInt(),
        0xFF2B2418.toInt(), 0xFF000000.toInt(),
    )
}
