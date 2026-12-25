package com.mdhaarishussain.findyourshot

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import com.mdhaarishussain.findyourshot.core.edit.Heal
import com.mdhaarishussain.findyourshot.core.edit.Repair
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

/** Small pieces of picture that cover blemishes, ready to be laid on a photo of one size. The screen and the saved copy each get their own, made from their own pixels. */
class Mender private constructor(private val pieces: List<Piece>) {
    private class Piece(val at: Rect, val picture: Bitmap)
    val nothing get() = pieces.isEmpty()

    /** Lays the pieces on a part of the photo. @param part where that part lies in the whole photo, in pixels @return the same bitmap, or a copy when it can't be written to */
    fun mend(b: Bitmap, part: Rect): Bitmap {
        if (pieces.none { Rect.intersects(it.at, part) }) return b
        val o = if (b.isMutable) b else b.copy(Bitmap.Config.ARGB_8888, true); val c = Canvas(o); val p = Paint(Paint.FILTER_BITMAP_FLAG)
        for (k in pieces) if (Rect.intersects(k.at, part)) c.drawBitmap(k.picture, (k.at.left - part.left).toFloat(), (k.at.top - part.top).toFloat(), p)
        return o
    }

    companion object {
        /** @param all stop when a piece can't be made, instead of leaving it out @param w size of the photo that the pieces are for @param read hands over a part of that photo, which must lie inside it */
        fun of(repairs: List<Repair>, w: Int, h: Int, all: Boolean = false, read: (Rect) -> Bitmap): Mender = Mender(repairs.mapNotNull { q ->
            val r = max(1.6f, q.r * max(w, h)); val side = ceil(r * Heal.WIDE * 2).toInt() + 7 or 1; val at = around(q.x * w, q.y * h, side); val from = around(q.fromX * w, q.fromY * h, side)
            runCatching { Piece(at, Bitmap.createBitmap(Heal.patch(pixels(at, w, h, read), pixels(from, w, h, read), side, r), side, side, Bitmap.Config.ARGB_8888)) }.let { if (all) it.getOrThrow() else it.getOrNull() }
        })

        private fun around(x: Float, y: Float, side: Int): Rect { val l = floor(x).toInt() - side / 2; val t = floor(y).toInt() - side / 2; return Rect(l, t, l + side, t + side) }

        /** The pixels of a square that may hang over the photo's rim, where the last row or column is repeated. */
        private fun pixels(s: Rect, w: Int, h: Int, read: (Rect) -> Bitmap): IntArray {
            val r = Rect(s); if (!r.intersect(0, 0, w, h)) throw IllegalArgumentException("outside"); val b = read(r); val n = s.width(); val o = IntArray(n * n); val p = IntArray(r.width() * r.height()); b.getPixels(p, 0, r.width(), 0, 0, r.width(), r.height())
            if (r == s) return p
            for (y in 0 until n) { val v = (s.top + y).coerceIn(r.top, r.bottom - 1) - r.top; for (x in 0 until n) o[y * n + x] = p[v * r.width() + (s.left + x).coerceIn(r.left, r.right - 1) - r.left] }
            return o
        }
    }
}
