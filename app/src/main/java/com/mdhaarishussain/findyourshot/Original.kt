package com.mdhaarishussain.findyourshot

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.ColorSpace
import android.graphics.Matrix
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import com.mdhaarishussain.findyourshot.core.edit.Exif
import java.io.BufferedInputStream
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.InputStream

/** A photo as it was taken, read in parts, so that a very large one never has to be in memory as a whole. Everything that comes out is upright. */
class Original private constructor(private val context: Context, val uri: Uri, private val rawW: Int, private val rawH: Int, private val turn: Int, private val mirrored: Boolean, val exif: ByteArray?, private var decoder: BitmapRegionDecoder?, private var whole: Bitmap?, /** Read smaller than it is, because it is huge and can't be read in parts. */ val reduced: Boolean = false) : Closeable {
    val w = if (turn % 180 == 90) rawH else rawW
    val h = if (turn % 180 == 90) rawW else rawH

    /** The whole photo with its longer side at most this long. */
    fun small(most: Int): Bitmap {
        whole?.let { return upright(Pictures.scaled(it, most)) }
        var s = 1; while (maxOf(rawW, rawH) / (s * 2) >= most) s *= 2
        val b = open(context, uri).use { BitmapFactory.decodeStream(it, null, plain().apply { inSampleSize = s }) } ?: throw IOException("The photo could not be read")
        return upright(Pictures.scaled(b, most))
    }

    /** One part at full size, in upright pixels. Kept inside the photo. */
    fun part(want: Rect): Bitmap {
        val a = Rect(want); if (!a.intersect(0, 0, w, h)) throw IOException("Nothing there")
        val l = if (mirrored) w - a.right else a.left; val r = if (mirrored) w - a.left else a.right
        val raw = when (turn) { 90 -> Rect(a.top, rawH - r, a.bottom, rawH - l); 180 -> Rect(rawW - r, rawH - a.bottom, rawW - l, rawH - a.top); 270 -> Rect(rawW - a.bottom, l, rawW - a.top, r); else -> Rect(l, a.top, r, a.bottom) }
        whole?.let { return upright(Bitmap.createBitmap(it, raw.left, raw.top, raw.width(), raw.height())) }
        return upright((decoder ?: throw IOException("The photo was closed")).decodeRegion(raw, plain()) ?: throw IOException("A part of the photo could not be read"))
    }

    /** Reads the photo once and keeps it when the phone has plenty of room, which makes saving faster. */
    fun hold() {
        if (whole != null || rawW.toLong() * rawH > 26_000_000) return
        val m = ActivityManager.MemoryInfo().also { context.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }
        if (m.lowMemory || m.availMem < rawW.toLong() * rawH * 4 * 5) return
        whole = runCatching { open(context, uri).use { BitmapFactory.decodeStream(it, null, plain()) } }.getOrNull()?.takeIf { it.width == rawW && it.height == rawH }
    }
    fun letGo() { if (decoder != null) { whole?.recycle(); whole = null } }

    private fun upright(b: Bitmap): Bitmap = if (turn == 0 && !mirrored) b else Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postRotate(turn.toFloat()); if (mirrored) postScale(-1f, 1f) }, false)

    override fun close() { decoder?.recycle(); decoder = null; whole = null }

    companion object {
        private fun plain() = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888; inPreferredColorSpace = ColorSpace.get(ColorSpace.Named.SRGB); inScaled = false }
        private fun open(context: Context, uri: Uri): InputStream = BufferedInputStream(context.contentResolver.openInputStream(uri) ?: throw IOException("The photo is gone"), 1 shl 16)

        private val STORY = listOf(ExifInterface.TAG_DATETIME, ExifInterface.TAG_DATETIME_ORIGINAL, ExifInterface.TAG_DATETIME_DIGITIZED, ExifInterface.TAG_OFFSET_TIME, ExifInterface.TAG_OFFSET_TIME_ORIGINAL, ExifInterface.TAG_SUBSEC_TIME_ORIGINAL, ExifInterface.TAG_MAKE, ExifInterface.TAG_MODEL, ExifInterface.TAG_F_NUMBER, ExifInterface.TAG_EXPOSURE_TIME, ExifInterface.TAG_ISO_SPEED_RATINGS, ExifInterface.TAG_FOCAL_LENGTH,
            ExifInterface.TAG_GPS_LATITUDE, ExifInterface.TAG_GPS_LATITUDE_REF, ExifInterface.TAG_GPS_LONGITUDE, ExifInterface.TAG_GPS_LONGITUDE_REF, ExifInterface.TAG_GPS_ALTITUDE, ExifInterface.TAG_GPS_ALTITUDE_REF)

        /** Android writes the exposure in ten thousandths of a second. A very short one would come out wrong, so it is left out. */
        private fun written(v: String): Boolean { val x = (v.toDoubleOrNull() ?: return false) * 10_000; return x >= 1 && (x - kotlin.math.floor(x)) / x < .02 }

        /** Which way up a photo that isn't a JPEG is stored (some phones save HEIC files), and what it says about itself, put into the form that a JPEG carries. */
        private fun story(context: Context, uri: Uri): Pair<Int, ByteArray?> = (context.contentResolver.openFileDescriptor(uri, "r") ?: throw IOException("The photo is gone")).use { d ->
            val from = ExifInterface(d.fileDescriptor); val said = STORY.mapNotNull { t -> from.getAttribute(t)?.let { t to it } }.filter { (t, v) -> t != ExifInterface.TAG_EXPOSURE_TIME || written(v) }; val f = File.createTempFile("story", ".jpg", context.cacheDir)
            try {
                from.getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) to if (said.isEmpty()) null else runCatching {
                    f.outputStream().use { Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 90, it) }
                    ExifInterface(f.path).run { said.forEach { (t, v) -> setAttribute(t, v) }; saveAttributes() }; f.inputStream().use { Exif.from(it) }
                }.getOrNull()
            } finally { f.delete() }
        }

        /** @param turn degrees clockwise that make the photo upright, when that is known better than from the file */
        fun open(context: Context, uri: Uri, turn: Int?): Original {
            val size = plain().apply { inJustDecodeBounds = true }; open(context, uri).use { BitmapFactory.decodeStream(it, null, size) }
            if (size.outWidth <= 0 || size.outHeight <= 0) throw IOException("This isn't a photo I can read")
            val jpeg = size.outMimeType == "image/jpeg"; val other = if (jpeg) null else runCatching { story(context, uri) }.getOrNull()
            val exif = if (jpeg) open(context, uri).use { runCatching { Exif.from(it) }.getOrNull() } else other?.second
            val (t, m) = if (turn != null) turn to false else when (if (jpeg) Exif.orientation(exif) else other?.first ?: 1) { 2 -> 0 to true; 3 -> 180 to false; 4 -> 180 to true; 5 -> 90 to true; 6 -> 90 to false; 7 -> 270 to true; 8 -> 270 to false; else -> 0 to false }
            @Suppress("DEPRECATION")
            val d = runCatching { open(context, uri).use { BitmapRegionDecoder.newInstance(it, false) } }.getOrNull()?.takeIf { it.width == size.outWidth && it.height == size.outHeight }
            if (d != null) return Original(context, uri, d.width, d.height, t, m, exif, d, null)
            // A few kinds of file can't be read in parts. They are read whole, and smaller when they are huge.
            var s = 1; while (size.outWidth.toLong() * size.outHeight / (s * s) > 24_000_000) s *= 2
            val b = open(context, uri).use { BitmapFactory.decodeStream(it, null, plain().apply { inSampleSize = s }) } ?: throw IOException("This isn't a photo I can read")
            return Original(context, uri, b.width, b.height, t, m, exif, null, b, s > 1)
        }
    }
}
