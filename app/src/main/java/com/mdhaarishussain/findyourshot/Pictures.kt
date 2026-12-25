package com.mdhaarishussain.findyourshot

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Rect
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import com.mdhaarishussain.findyourshot.core.Box
import com.mdhaarishussain.findyourshot.core.Rgb
import com.mdhaarishussain.findyourshot.core.Upright
import com.mdhaarishussain.findyourshot.core.edit.Shape
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Reading, cutting and saving pictures. */
object Pictures {
    const val FOLDER = "Find Your Shot"

    /** Cuts the framed part straight out of the camera's full-size photo and turns it upright. */
    fun cut(jpeg: ByteArray, part: Box, turn: Int, quarter: Int, crop: Rect): Bitmap {
        @Suppress("DEPRECATION")
        val d = BitmapRegionDecoder.newInstance(jpeg, 0, jpeg.size, false) ?: throw IOException("The camera's photo could not be read")
        try {
            val area = if (crop.width() > 0 && crop.right <= d.width && crop.bottom <= d.height) crop else Rect(0, 0, d.width, d.height)
            val r = Upright.onChip(part, turn, area.left, area.top, area.width(), area.height())
            val raw = d.decodeRegion(Rect(r[0], r[1], r[2], r[3]), BitmapFactory.Options())
            return turned(raw, (turn - quarter * 90).mod(360))
        } finally {
            d.recycle()
        }
    }

    /** Puts the whole photo aside with the cut as numbers, so that the frame can still be moved while finishing. */
    fun toFinish(context: Context, jpeg: ByteArray, part: Box, turn: Int, quarter: Int, crop: Rect): ToFinish {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, o); val area = if (crop.width() > 0 && crop.right <= o.outWidth && crop.bottom <= o.outHeight) crop else Rect(0, 0, o.outWidth, o.outHeight)
        val f = java.io.File(context.cacheDir, "shot.jpg"); f.writeBytes(jpeg)
        return ToFinish(Uri.fromFile(f), turn, Shape.of(Upright.onUpright(Upright.onChip(part, turn, area.left, area.top, area.width(), area.height()), turn, o.outWidth, o.outHeight), -quarter), own = f)
    }

    /** The same from a live picture that is upright already. */
    fun cut(live: Bitmap, part: Box, quarter: Int): Bitmap {
        val x = (part.x0 * live.width).toInt().coerceIn(0, live.width - 2); val y = (part.y0 * live.height).toInt().coerceIn(0, live.height - 2)
        val b = Bitmap.createBitmap(live, x, y, (part.w() * live.width).toInt().coerceIn(1, live.width - x), (part.h() * live.height).toInt().coerceIn(1, live.height - y))
        return turned(b, (-quarter * 90).mod(360))
    }

    fun turned(b: Bitmap, degrees: Int): Bitmap = if (degrees == 0) b else Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postRotate(degrees.toFloat()) }, true)

    fun save(context: Context, b: Bitmap): Uri = write(context) { b.compress(Bitmap.CompressFormat.JPEG, 95, it) }
    fun saveWhole(context: Context, jpeg: ByteArray): Uri = write(context, " whole") { it.write(jpeg) }

    /** Writes a finished copy. @param over a copy that this app saved before and that may be replaced */
    fun finished(context: Context, over: Uri?, fill: (java.io.OutputStream) -> Unit): Uri {
        val new = write(context, " finished", false) { o -> java.io.BufferedOutputStream(o, 1 shl 17).let { fill(it); it.flush() } }
        // The old copy goes only once the new one is safely there.
        if (over != null) runCatching { context.contentResolver.delete(over, null, null) }
        return new
    }

    private fun write(context: Context, extra: String = "", taken: Boolean = true, fill: (java.io.OutputStream) -> Unit): Uri {
        val now = System.currentTimeMillis(); val cr = context.contentResolver
        val v = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "Shot " + SimpleDateFormat("yyyy-MM-dd HH.mm.ss.SSS", Locale.ROOT).format(Date(now)) + extra + ".jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (taken) put(MediaStore.Images.Media.DATE_TAKEN, now)
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/" + FOLDER)
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v) ?: throw IOException("No room for the photo")
        try {
            (cr.openOutputStream(uri) ?: throw IOException("The photo could not be written")).use(fill)
            cr.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
            return uri
        } catch (e: Throwable) {          // too little memory as well, or an empty photo stays behind in the gallery
            runCatching { cr.delete(uri, null, null) }
            throw e
        }
    }

    /** Opens a picked photo upright and no larger than needed. */
    fun open(context: Context, uri: Uri, most: Int = 3000): Bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, info, _ ->
        d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val s = most.toFloat() / maxOf(info.size.width, info.size.height)
        if (s < 1) d.setTargetSize((info.size.width * s).toInt().coerceAtLeast(1), (info.size.height * s).toInt().coerceAtLeast(1))
    }

    fun sample(context: Context, name: String): Bitmap = context.assets.open("samples/$name.jpg").use { BitmapFactory.decodeStream(it) }

    /** An example as a file of its own, for the parts of the app that read photos piece by piece. */
    fun sampleFile(context: Context, name: String): java.io.File = java.io.File(context.cacheDir, "example-$name.jpg").also { f -> context.assets.open("samples/$name.jpg").use { i -> f.outputStream().use { i.copyTo(it) } } }

    fun rgb(b: Bitmap): Rgb {
        val s = scaled(b, 1280); val px = IntArray(s.width * s.height); s.getPixels(px, 0, s.width, 0, 0, s.width, s.height)
        return Rgb.fromArgb(px, s.width, s.height)
    }

    fun jpeg(b: Bitmap): ByteArray = ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()

    /** Halves first, so that a big step down stays clean. */
    fun scaled(b: Bitmap, most: Int): Bitmap {
        var c = b
        while (maxOf(c.width, c.height) > most * 2) c = Bitmap.createScaledBitmap(c, c.width / 2, c.height / 2, true)
        val s = most.toFloat() / maxOf(c.width, c.height)
        return if (s >= 1) c else Bitmap.createScaledBitmap(c, Math.round(c.width * s).coerceAtLeast(1), Math.round(c.height * s).coerceAtLeast(1), true)
    }
}
