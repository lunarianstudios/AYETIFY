package com.ayetkilit.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.LruCache
import java.io.File
import java.io.FileOutputStream
import kotlin.random.Random

sealed class BgChoice {
    data class Scene(val id: Int) : BgChoice()
    data class Photo(val file: File) : BgChoice()
}

object Backgrounds {
    val sceneNames = listOf("Cami silüeti", "Gün batımı camisi", "Yıldızlı gece", "İslami desen", "Sade degrade")

    private fun dir(ctx: Context) = File(ctx.filesDir, "bg").apply { mkdirs() }

    fun photos(ctx: Context): List<File> =
        dir(ctx).listFiles { f -> f.extension == "jpg" }?.sortedBy { it.name } ?: emptyList()

    private val cache = LruCache<String, Bitmap>(2)

    fun load(file: File): Bitmap? =
        cache.get(file.path) ?: BitmapFactory.decodeFile(file.path)?.also { cache.put(file.path, it) }

    fun delete(file: File) {
        cache.remove(file.path)
        file.delete()
    }

    /** Galeriden seçilen fotoğrafı küçültüp uygulamanın kendi klasörüne kopyalar. */
    fun addPhoto(ctx: Context, uri: Uri): Boolean {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
            while (maxSide / sample > 1920) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return false
            val orient = ctx.contentResolver.openInputStream(uri)?.use {
                android.media.ExifInterface(it).getAttributeInt(
                    android.media.ExifInterface.TAG_ORIENTATION, android.media.ExifInterface.ORIENTATION_NORMAL
                )
            } ?: android.media.ExifInterface.ORIENTATION_NORMAL
            val deg = when (orient) {
                android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            val out = if (deg != 0f)
                Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(deg) }, true)
            else bmp
            val f = File(dir(ctx), "${System.currentTimeMillis()}_${Random.nextInt(1000)}.jpg")
            FileOutputStream(f).use { out.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            true
        } catch (e: Exception) {
            false
        }
    }

    fun current(ctx: Context): BgChoice {
        val s = Prefs(ctx).currentBg
        if (s.startsWith("S:")) {
            val id = s.substring(2).toIntOrNull()
            if (id != null) return BgChoice.Scene(id.coerceIn(0, sceneNames.lastIndex))
        }
        if (s.startsWith("P:")) {
            val f = File(dir(ctx), s.substring(2))
            if (f.exists()) return BgChoice.Photo(f)
        }
        return advance(ctx)
    }

    fun advance(ctx: Context): BgChoice {
        val p = Prefs(ctx)
        val photos = photos(ctx)
        val usePhoto = when (p.bgSource) {
            1 -> photos.isNotEmpty()
            2 -> photos.isNotEmpty() && Random.nextBoolean()
            else -> false
        }
        val choice: BgChoice = if (usePhoto) {
            val i = if (p.photoOrder == 0) Random.nextInt(photos.size) else (p.photoCursor + 1).mod(photos.size)
            p.photoCursor = i
            BgChoice.Photo(photos[i])
        } else {
            BgChoice.Scene(
                if (p.scene >= 0) p.scene.coerceIn(0, sceneNames.lastIndex) else Random.nextInt(sceneNames.size)
            )
        }
        p.currentBg = when (choice) {
            is BgChoice.Photo -> "P:${choice.file.name}"
            is BgChoice.Scene -> "S:${choice.id}"
        }
        return choice
    }
}
