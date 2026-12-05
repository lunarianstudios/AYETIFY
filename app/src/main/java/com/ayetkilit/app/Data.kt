package com.ayetkilit.app

import android.content.Context
import org.json.JSONArray
import java.time.LocalDate

data class Ayah(
    val surah: String,
    val surahNo: Int,
    val ayah: String,
    val arabic: String,
    val turkish: String,
) {
    val reference: String get() = "$surah Suresi · $surahNo/$ayah"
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

    /** Günün ayeti: gün sırasına göre döner, kullanıcı "başka ayet" ile kaydırabilir. */
    fun at(ctx: Context, offset: Int): Ayah {
        val list = all(ctx)
        val day = LocalDate.now().toEpochDay().toInt()
        return list[Math.floorMod(day + offset, list.size)]
    }

    fun current(ctx: Context): Ayah = at(ctx, Prefs(ctx).offset)
}

class Prefs(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("ayet", Context.MODE_PRIVATE)
    var offset: Int
        get() = sp.getInt("offset", 0)
        set(v) = sp.edit().putInt("offset", v).apply()
    var themeIndex: Int
        get() = sp.getInt("theme", 0)
        set(v) = sp.edit().putInt("theme", v).apply()
    /** 0 = kilit ekranı, 1 = ana ekran, 2 = ikisi */
    var target: Int
        get() = sp.getInt("target", 0)
        set(v) = sp.edit().putInt("target", v).apply()
    var autoDaily: Boolean
        get() = sp.getBoolean("auto", false)
        set(v) = sp.edit().putBoolean("auto", v).apply()
}
