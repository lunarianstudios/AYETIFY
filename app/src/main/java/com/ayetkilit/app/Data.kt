package com.ayetkilit.app

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import java.time.LocalDate
import kotlin.random.Random

data class Ayah(
    val surah: String,
    val surahNo: Int,
    val ayah: String,
    val arabic: String,
    val turkish: String,
) {
    val reference: String get() = "$surah Suresi · $surahNo/$ayah"
    val key: String get() = "$surahNo:$ayah:${arabic.hashCode()}"
    val shareText: String get() = "$arabic\n\n$turkish\n\n— $reference\n\nAyetify · Lunarian Studios"
}

object AyahRepository {
    @Volatile private var cache: List<Ayah>? = null

    fun all(ctx: Context): List<Ayah> = cache ?: synchronized(this) {
        cache ?: load(ctx).also { cache = it }
    }

    private fun load(ctx: Context): List<Ayah> {
        val json = ctx.assets.open("ayahs.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val arr = JSONArray(json)
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            Ayah(o.getString("surah"), o.getInt("no"), o.getString("ayah"),
                o.getString("arabic"), o.getString("turkish"))
        }
    }
}

/** Hangi ayetin gösterileceğini seçer. Seçili ayet Prefs'te saklanır; widget, önizleme ve duvar kağıdı aynısını görür. */
object Selector {
    private fun candidates(ctx: Context, p: Prefs): List<Ayah> {
        val all = AyahRepository.all(ctx)
        if (p.onlyFav) {
            val fav = p.favorites
            val l = all.filter { it.key in fav }
            if (l.isNotEmpty()) return l
        }
        return all
    }

    fun current(ctx: Context): Ayah {
        val p = Prefs(ctx)
        return AyahRepository.all(ctx).firstOrNull { it.key == p.currentKey } ?: advance(ctx)
    }

    /** manual=true: kullanıcı "sonraki" dedi; "günün ayeti" modunda bile yeni ayet getirir. */
    fun advance(ctx: Context, manual: Boolean = false): Ayah {
        val p = Prefs(ctx)
        val list = candidates(ctx, p)
        val cur = p.currentKey
        val mode = if (manual && p.order == 2) 0 else p.order
        val next = when (mode) {
            1 -> {
                val i = list.indexOfFirst { it.key == cur }
                list[(i + 1).mod(list.size)]
            }
            2 -> list[Math.floorMod(LocalDate.now().toEpochDay().toInt(), list.size)]
            else -> {
                if (list.size == 1) list[0] else {
                    var c: Ayah
                    do { c = list[Random.nextInt(list.size)] } while (c.key == cur)
                    c
                }
            }
        }
        p.currentKey = next.key
        return next
    }
}

class Prefs(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("ayet", Context.MODE_PRIVATE)

    init { StudioFonts.attach(ctx) }

    var currentKey: String
        get() = sp.getString("curKey", "") ?: ""
        set(v) = sp.edit().putString("curKey", v).apply()
    var currentBg: String
        get() = sp.getString("curBg", "") ?: ""
        set(v) = sp.edit().putString("curBg", v).apply()

    var themeIndex: Int
        get() = sp.getInt("theme", 0)
        set(v) = sp.edit().putInt("theme", v).apply()
    /** Statik duvar kağıdı hedefi: 0 = kilit, 1 = ana ekran, 2 = ikisi */
    var target: Int
        get() = sp.getInt("target", 0)
        set(v) = sp.edit().putInt("target", v).apply()
    var autoDaily: Boolean
        get() = sp.getBoolean("auto", false)
        set(v) = sp.edit().putBoolean("auto", v).apply()

    /** Ayet sırası: 0 rastgele, 1 sırayla, 2 günün ayeti */
    var order: Int
        get() = sp.getInt("order", 0)
        set(v) = sp.edit().putInt("order", v).apply()
    var onlyFav: Boolean
        get() = sp.getBoolean("onlyFav", false)
        set(v) = sp.edit().putBoolean("onlyFav", v).apply()
    var favorites: Set<String>
        get() = HashSet(sp.getStringSet("fav", emptySet()) ?: emptySet())
        set(v) = sp.edit().putStringSet("fav", HashSet(v)).apply()

    fun toggleFav(key: String): Boolean {
        val s = favorites.toMutableSet()
        val added = if (s.contains(key)) { s.remove(key); false } else { s.add(key); true }
        favorites = s
        return added
    }

    /** Arka plan kaynağı: 0 hazır sahneler, 1 fotoğraflarım, 2 karışık */
    var bgSource: Int
        get() = sp.getInt("bgSource", 0)
        set(v) = sp.edit().putInt("bgSource", v).apply()
    /** -1 = sahneler dönüşümlü */
    var scene: Int
        get() = sp.getInt("scene", 0)
        set(v) = sp.edit().putInt("scene", v).apply()
    /** 0 rastgele, 1 sırayla */
    var photoOrder: Int
        get() = sp.getInt("photoOrder", 0)
        set(v) = sp.edit().putInt("photoOrder", v).apply()
    var photoCursor: Int
        get() = sp.getInt("photoCursor", -1)
        set(v) = sp.edit().putInt("photoCursor", v).apply()
    var overlay: Int
        get() = sp.getInt("overlay", 45)
        set(v) = sp.edit().putInt("overlay", v).apply()

    var textScale: Float
        get() = sp.getFloat("textScale", 1f)
        set(v) = sp.edit().putFloat("textScale", v).apply()
    /** 0 üst, 1 orta, 2 alt */
    var position: Int
        get() = sp.getInt("position", 1)
        set(v) = sp.edit().putInt("position", v).apply()
    var showTurkish: Boolean
        get() = sp.getBoolean("showTr", true)
        set(v) = sp.edit().putBoolean("showTr", v).apply()

    // Canlı duvar kağıdı yenileme ayarları
    var refreshOnWake: Boolean
        get() = sp.getBoolean("onWake", true)
        set(v) = sp.edit().putBoolean("onWake", v).apply()
    /** 0 = kapalı, aksi halde saniye */
    var intervalSec: Int
        get() = sp.getInt("interval", 0)
        set(v) = sp.edit().putInt("interval", v).apply()
    var tapToChange: Boolean
        get() = sp.getBoolean("tap", true)
        set(v) = sp.edit().putBoolean("tap", v).apply()

    // ---- Duvar Kağıdı Stüdyosu (Arapça / Türkçe metin blokları, parlaklık, bulanıklık)

    private fun readBlock(k: String, d: BlockStyle) = BlockStyle(
        font = sp.getInt("st_${k}_font", d.font),
        size = sp.getFloat("st_${k}_size", d.size),
        color = sp.getInt("st_${k}_color", d.color),
        align = sp.getInt("st_${k}_align", d.align),
        dx = sp.getFloat("st_${k}_dx", d.dx),
        dy = sp.getFloat("st_${k}_dy", d.dy),
    )

    private fun SharedPreferences.Editor.putBlock(k: String, b: BlockStyle): SharedPreferences.Editor =
        putInt("st_${k}_font", b.font)
            .putFloat("st_${k}_size", b.size)
            .putInt("st_${k}_color", b.color)
            .putInt("st_${k}_align", b.align)
            .putFloat("st_${k}_dx", b.dx)
            .putFloat("st_${k}_dy", b.dy)

    fun studio(): StudioStyle {
        val d = StudioStyle()
        return StudioStyle(
            brightness = sp.getInt("st_bright", d.brightness).coerceIn(StudioStyle.MIN_BRIGHTNESS, StudioStyle.MAX_BRIGHTNESS),
            blur = sp.getInt("st_blur", d.blur).coerceIn(0, 100),
            arabic = readBlock("ar", d.arabic),
            turkish = readBlock("tr", d.turkish),
        )
    }

    fun saveStudio(s: StudioStyle) {
        sp.edit()
            .putInt("st_bright", s.brightness)
            .putInt("st_blur", s.blur)
            .putBlock("ar", s.arabic)
            .putBlock("tr", s.turkish)
            .apply()
    }

    fun style(): Style = Style(
        Themes.all[themeIndex.coerceIn(Themes.all.indices)], textScale, position, showTurkish, overlay, studio()
    )
}
