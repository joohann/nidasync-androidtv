package nl.majikan.nidaconnect.tv.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File

/**
 * Photos sent from a phone, kept next to the library's pictures (same names: <id>.jpg and <id>.thumb.jpg).
 * Each photo is decoded, turned upright, cut to the screen's shape and saved anew as a JPEG: that checks it is a
 * real picture and drops everything else in the file, such as the place it was taken.
 */
class OwnPhotos(private val folder: File, private val width: Int = 1920, private val height: Int = 1080) {

    /** The photos in the order the user set; photos not in that order yet (new ones) come first, newest first. */
    fun ids(): List<String> {
        val present = folder.listFiles().orEmpty()
            .filter { it.name.startsWith(PREFIX) && it.name.endsWith(".jpg") && !it.name.endsWith(".thumb.jpg") }
            .map { it.name.removeSuffix(".jpg") }
        val order = savedOrder()
        val placed = order.filter { it in present }
        return present.filter { it !in order }.sortedDescending() + placed
    }

    /** Saves the order the user arranged. */
    fun reorder(ids: List<String>) {
        folder.mkdirs()
        File(folder, ORDER_FILE).writeText(ids.filter(::isOwn).joinToString("\n"))
    }

    /** Removes a photo from the TV, its thumbnail and its place in the order. */
    fun delete(id: String) {
        if (!isOwn(id)) return
        File(folder, "$id.jpg").delete()
        File(folder, "$id.thumb.jpg").delete()
        reorder(savedOrder() - id)
    }

    private fun savedOrder(): List<String> =
        runCatching { File(folder, ORDER_FILE).readLines() }.getOrDefault(emptyList()).map(String::trim).filter(::isOwn)

    private fun isOwn(id: String) = id.startsWith(PREFIX) && id.drop(PREFIX.length).all(Char::isDigit)

    /** Saves a photo; returns its id, or null when the bytes are not a usable picture. Old photos not in [keep] go. */
    suspend fun save(bytes: ByteArray, keep: Set<String>): String? = withContext(Dispatchers.IO) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || bounds.outWidth > MAX_SIDE || bounds.outHeight > MAX_SIDE) return@withContext null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= width && bounds.outHeight / (sample * 2) >= height) sample *= 2
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return@withContext null
        val upright = rotate(decoded, runCatching { ExifInterface(ByteArrayInputStream(bytes)).rotationDegrees }.getOrDefault(0))
        val id = PREFIX + System.currentTimeMillis()
        folder.mkdirs()
        write(cover(upright, width, height), File(folder, "$id.jpg"), 88)
        write(cover(upright, 480, 270), File(folder, "$id.thumb.jpg"), 80)
        upright.recycle()
        ids().drop(KEEP).filter { it !in keep }.forEach(::delete)
        id
    }

    private fun rotate(bitmap: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return bitmap
        val turned = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(degrees.toFloat()) }, true)
        if (turned !== bitmap) bitmap.recycle()
        return turned
    }

    /** Scales to fill [w] x [h] and cuts off what sticks out, around the middle. */
    private fun cover(source: Bitmap, w: Int, h: Int): Bitmap {
        val scale = maxOf(w / source.width.toFloat(), h / source.height.toFloat())
        val cw = (w / scale).toInt().coerceAtMost(source.width)
        val ch = (h / scale).toInt().coerceAtMost(source.height)
        val left = (source.width - cw) / 2
        val top = (source.height - ch) / 2
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
            Canvas(it).drawBitmap(source, Rect(left, top, left + cw, top + ch), Rect(0, 0, w, h), Paint(Paint.FILTER_BITMAP_FLAG))
        }
    }

    private fun write(bitmap: Bitmap, file: File, quality: Int) {
        val part = File(file.parentFile, file.name + ".part")
        part.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, quality, it) }
        bitmap.recycle()
        part.renameTo(file)
    }

    private val ExifInterface.rotationDegrees: Int
        get() = when (getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }

    companion object {
        const val PREFIX = "own_"
        private const val ORDER_FILE = "own_order.txt"
        private const val KEEP = 6
        private const val MAX_SIDE = 12_000
    }
}
