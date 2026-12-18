package com.sintelis.timemark.data

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.LruCache
import androidx.exifinterface.media.ExifInterface
import com.sintelis.timemark.R
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

/**
 * Penyimpanan logo watermark (bawaan KAI + logo lokal yang diimpor).
 *
 * Bitmap dari [load] dibagikan lewat cache ke preview dan renderer. Pemanggil tidak boleh
 * me-recycle atau mengubah bitmap tersebut; store juga tidak pernah me-recycle bitmap cache.
 */
object WatermarkLogoStore {
    private const val DIR_NAME = "watermark_logos"
    private const val BUILTIN_KEY = "__builtin__"
    private const val MAX_DIMENSION = 1024
    private const val MAX_SOURCE_SIDE = 16_384
    private const val MAX_SOURCE_PIXELS = 64_000_000L
    private const val MAX_CACHE_KB = 8 * 1024
    private val NAME_REGEX = Regex("^logo_\\d{10,}_[0-9a-f]{12}\\.png$")

    // LruCache aman diakses lintas thread; eviksi hanya dibuang ke GC, tidak di-recycle.
    private val cache = object : LruCache<String, Bitmap>(MAX_CACHE_KB) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.byteCount / 1024).coerceAtLeast(1)
    }

    /**
     * Muat logo internal [fileName]. Jika nama kosong/tidak valid/berkas hilang atau rusak,
     * kembalikan logo KAI bawaan dari `res/drawable-nodpi/kai_logo.png`.
     */
    fun load(context: Context, fileName: String?): Bitmap? {
        val appContext = context.applicationContext ?: context
        val name = fileName?.takeIf(::isValidName)
        if (name != null) {
            val file = File(logoDir(appContext), name)
            if (file.isFile) {
                cache.get(name)?.let { return it }
                val decoded = runCatching {
                    decodeBounded({ file.inputStream() }, MAX_DIMENSION)
                }.getOrNull()
                if (decoded != null) {
                    cache.put(name, decoded)
                    return decoded
                }
                cache.remove(name)
            }
        }
        return loadBuiltin(appContext)
    }

    /**
     * Impor logo dari [uri] (panggil di thread IO). Decode disampel maksimal 1024 px sisi
     * terpanjang, orientasi EXIF diterapkan bila aman, lalu disimpan atomik sebagai PNG unik
     * di folder internal aplikasi. Mengembalikan nama file internal, bukan URI/path.
     */
    fun import(context: Context, uri: Uri): String {
        val appContext = context.applicationContext ?: context
        val resolver = appContext.contentResolver
        val decoded = decodeBounded({ resolver.openInputStream(uri) }, MAX_DIMENSION)
            ?: throw IllegalArgumentException("Logo tidak dapat dibaca.")
        val oriented = runCatching { applyOrientation(resolver, uri, decoded) }
            .getOrElse { decoded }
        try {
            val dir = logoDir(appContext)
            if (!dir.exists() && !dir.mkdirs()) {
                throw IllegalStateException("Folder logo tidak dapat dibuat.")
            }
            val name = newName(dir)
            val dest = File(dir, name)
            val temp = File(dir, ".tmp_${UUID.randomUUID()}.png")
            try {
                FileOutputStream(temp).use { out ->
                    if (!oriented.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                        throw IllegalStateException("Logo gagal disimpan.")
                    }
                    out.flush()
                    out.fd.sync()
                }
                try {
                    Files.move(
                        temp.toPath(),
                        dest.toPath(),
                        StandardCopyOption.ATOMIC_MOVE
                    )
                } catch (_: AtomicMoveNotSupportedException) {
                    Files.move(
                        temp.toPath(),
                        dest.toPath(),
                        StandardCopyOption.REPLACE_EXISTING
                    )
                }
            } catch (t: Throwable) {
                temp.delete()
                dest.delete()
                throw t
            }
            cache.remove(name)
            return name
        } finally {
            oriented.recycle()
        }
    }

    /**
     * Hapus logo hasil impor sementara milik pemanggil. Hanya menerima nama file yang
     * dihasilkan [import]; nama lain (termasuk logo bawaan) diabaikan.
     */
    fun discard(context: Context, fileName: String?) {
        val name = fileName?.takeIf(::isValidName) ?: return
        val appContext = context.applicationContext ?: context
        cache.remove(name)
        runCatching { File(logoDir(appContext), name).delete() }
    }

    private fun loadBuiltin(context: Context): Bitmap? {
        cache.get(BUILTIN_KEY)?.let { return it }
        val bitmap = runCatching {
            val opts = BitmapFactory.Options().apply {
                inScaled = false
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeResource(context.resources, R.drawable.kai_logo, opts)
        }.getOrNull() ?: return null
        cache.put(BUILTIN_KEY, bitmap)
        return bitmap
    }

    private fun applyOrientation(
        resolver: ContentResolver,
        uri: Uri,
        bitmap: Bitmap
    ): Bitmap {
        val orientation = runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val matrix = orientationMatrix(orientation) ?: return bitmap
        val transformed = Bitmap.createBitmap(
            bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true
        )
        if (transformed !== bitmap) bitmap.recycle()
        return transformed
    }

    private fun orientationMatrix(orientation: Int): Matrix? {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return null
        }
        return matrix
    }

    private fun decodeBounded(open: () -> InputStream?, maxSide: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open()?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val width = bounds.outWidth
        val height = bounds.outHeight
        if (width <= 0 || height <= 0) return null
        if (width > MAX_SOURCE_SIDE || height > MAX_SOURCE_SIDE) return null
        if (width.toLong() * height.toLong() > MAX_SOURCE_PIXELS) return null

        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(width, height, maxSide)
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inScaled = false
        }
        var bitmap = open()?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?: return null
        if (bitmap.width <= 0 || bitmap.height <= 0) {
            bitmap.recycle()
            return null
        }
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest > maxSide) {
            val scale = maxSide.toFloat() / longest
            val newWidth = (bitmap.width * scale).toInt().coerceIn(1, maxSide)
            val newHeight = (bitmap.height * scale).toInt().coerceIn(1, maxSide)
            val scaled = Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
            if (scaled !== bitmap) bitmap.recycle()
            bitmap = scaled
        }
        if (maxOf(bitmap.width, bitmap.height) > maxSide) {
            bitmap.recycle()
            return null
        }
        return bitmap
    }

    private fun sampleSize(width: Int, height: Int, maxSide: Int): Int {
        val longest = maxOf(width, height)
        if (longest <= maxSide) return 1
        var sample = 1
        while ((longest + sample - 1) / sample > maxSide) sample *= 2
        return sample
    }

    private fun newName(dir: File): String {
        while (true) {
            val random = UUID.randomUUID().toString().replace("-", "").take(12)
            val name = "logo_${System.currentTimeMillis()}_$random.png"
            if (!File(dir, name).exists()) return name
        }
    }

    private fun isValidName(name: String): Boolean = NAME_REGEX.matches(name)

    private fun logoDir(context: Context): File = File(context.filesDir, DIR_NAME)
}
