package com.mdhaarishussain.findyourshot

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES30.*
import android.util.Log
import android.view.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mdhaarishussain.findyourshot.core.Box
import com.mdhaarishussain.findyourshot.core.edit.Bloom
import com.mdhaarishussain.findyourshot.core.edit.Cube
import com.mdhaarishussain.findyourshot.core.edit.Exif
import com.mdhaarishussain.findyourshot.core.edit.Grain
import com.mdhaarishussain.findyourshot.core.edit.JpegWriter
import com.mdhaarishussain.findyourshot.core.edit.Maps
import com.mdhaarishussain.findyourshot.core.edit.Plan
import com.mdhaarishussain.findyourshot.core.edit.Print
import com.mdhaarishussain.findyourshot.core.edit.Spot
import com.mdhaarishussain.findyourshot.core.edit.Warp
import java.io.IOException
import java.io.OutputStream
import java.nio.Buffer
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Draws the edited photo on the phone's graphics chip. The screen and the saved photo go through the same steps (assets/shaders), in 16-bit numbers and real light.
 * All of it happens on one thread of its own, because a graphics context belongs to a thread.
 */
class Chip(private val context: Context) {
    /** What the screen should show: which part of the finished photo, and where on the screen, in pixels. [show] paints the reach of one spot over the photo. */
    class Wish(val plan: Plan, val warp: Warp, val seen: Box, val target: Rect, val show: Int = -1, val mended: Boolean = true)

    private val hand = Executors.newSingleThreadExecutor { Thread(it, "chip") }
    private var display: EGLDisplay? = null; private var gl: EGLContext? = null; private var config: EGLConfig? = null; private var nowhere: EGLSurface? = null; private var window: EGLSurface? = null; private var windowH = 0
    private val programs = HashMap<String, Program>()
    /** The longest side that a picture on the chip may have. */
    @Volatile var most = 4096; private set
    /** Why the chip can't be used, or null. */
    var trouble by mutableStateOf<String?>(null); private set
    /** Its name, for the phone check. */
    @Volatile var about = ""; private set
    /** How long the last picture took, in milliseconds. */
    @Volatile var took = 0f; private set

    private val photo = Texture(); private val mended = Texture(); private val near = Texture(); private val wide = Texture(); private val close = Texture(); private val tones = Texture(); private val hues = Texture(); private val speck = Texture(); private val look = Texture(); private val masks = Texture(GL_TEXTURE_2D_ARRAY); private val bloom = Texture()
    private var heldNear: Box? = null; private var lookNow: Cube? = null; private var bloomNow: Bloom? = null; private var maskSize = intArrayOf(0, 0)
    private val lens = Target(true); private val calm = Target(true); private val done = Target(false)

    private val wish = AtomicReference<Wish?>(null); private val asked = AtomicBoolean(false)

    // ---- from outside ----

    /** @param after done once the chip has let go of the window before. While a copy is being saved that can take a while. */
    fun window(surface: Surface?, height: Int, after: () -> Unit = {}) { if (!run { try { change(surface, height) } finally { after() } }) after() }
    private fun change(surface: Surface?, height: Int) {
        window?.let { EGL14.eglMakeCurrent(display, nowhere, nowhere, gl); EGL14.eglDestroySurface(display, it) }; window = null; windowH = height
        if (surface != null && ready()) window = EGL14.eglCreateWindowSurface(display, config, surface, intArrayOf(EGL14.EGL_NONE), 0)?.takeIf { it != EGL14.EGL_NO_SURFACE }
        if (window != null) wish.get()?.let(::paint)
    }

    fun photo(b: Bitmap, maps: Maps) = run {
        if (!ready()) return@run
        mapsNow = maps
        photo.picture(b, true); mended.drop(); near.drop(); heldNear = null
        lay(maps)
    }
    /** The maps of the open photo. */
    private var mapsNow: Maps? = null
    private fun lay(m: Maps) { wide.floats(m.w, m.h, m.wide, false); close.floats(m.w, m.h, m.close, false) }

    /** The same photo with its blemishes covered, or null when there are none. */
    fun mended(b: Bitmap?) = run { if (ready()) { if (b == null) mended.drop() else mended.picture(b, true); again() } }

    /** A sharper piece of the photo for looking closely. */
    fun near(b: Bitmap?, held: Box?) = run { if (ready()) { if (b == null) { near.drop(); heldNear = null } else { near.picture(b, true); heldNear = held }; again() } }

    /** The drawn masks of the spots, one layer each, all of the same size. */
    fun mask(i: Int, w: Int, h: Int, m: ByteArray) = run {
        if (!ready()) return@run
        glBindTexture(GL_TEXTURE_2D_ARRAY, masks.id())
        if (maskSize[0] != w || maskSize[1] != h) { maskSize = intArrayOf(w, h); glTexImage3D(GL_TEXTURE_2D_ARRAY, 0, GL_R8, w, h, Spot.MOST, 0, GL_RED, GL_UNSIGNED_BYTE, null); masks.smooth(false) }
        glPixelStorei(GL_UNPACK_ALIGNMENT, 1); glTexSubImage3D(GL_TEXTURE_2D_ARRAY, 0, 0, 0, i, w, h, 1, GL_RED, GL_UNSIGNED_BYTE, bytes(m)); glPixelStorei(GL_UNPACK_ALIGNMENT, 4); again()
    }

    /** Asks for a picture on the screen. When several come in while one is being drawn, only the newest is drawn. */
    fun draw(w: Wish?) { wish.set(w); again() }
    private fun again() { if (asked.compareAndSet(false, true)) run { asked.set(false); if (window != null) wish.get()?.let(::paint) } }

    fun close() { run { stop() }; hand.shutdown() }

    /** Draws the whole finished photo at full size, in pieces, and writes it as a JPEG. @param stamp the date to write into its corner, or null */
    fun save(from: Original, plan: Plan, warp: Warp, mender: Mender, print: Print, stamp: Print.Stamp?, out: OutputStream, progress: (Float) -> Unit) = call {
        if (!ready()) throw IOException(trouble ?: "The graphics chip didn't start")
        val w = warp.outW(); val h = warp.outH(); val paper = print.margins(w, h); val sheetW = w + paper[0] + paper[2]; val sheetH = h + paper[1] + paper[3]; val exif = Exif.finished(from.exif, sheetW, sheetH)
        val pad = if (plan.noise > 0 || plan.colourNoise > 0) 10 else 2; val rows = 512; val columns = min(1536, most - 2 * pad); val strip = ByteArray(w * rows * 4); val piece = ByteBuffer.allocateDirect(columns * rows * 4)
        val source = Texture()
        try {
            JpegWriter(out, sheetW, sheetH, 95, exif, Runtime.getRuntime().availableProcessors().coerceIn(1, 4)).use { j ->
                val sheet = Print.Sheet(j, print, w, h, rows); var y = 0
                while (y < h) {
                    val n = min(rows, h - y); var held: Box? = null
                    // One read for the whole strip when it is a band of the photo, else one for each piece.
                    val band = needs(from, warp, 0, y, w, n, pad); if (band.width().toLong() * band.height() < 14_000_000 && max(band.width(), band.height()) <= most) held = load(source, from, band, mender)
                    var x = 0
                    while (x < w) {
                        val m = min(columns, w - x); if (held == null || band.isEmpty) held = load(source, from, needs(from, warp, x, y, m, n, pad), mender)
                        render(plan, warp, Box((x - pad.toDouble()) / w, (y - pad.toDouble()) / h, (x + m + pad.toDouble()) / w, (y + n + pad.toDouble()) / h), m + 2 * pad, n + 2 * pad, source, held!!, 1f, true, -1, (x - pad).toFloat(), (y - pad).toFloat(), w.toFloat(), h.toFloat())
                        glBindFramebuffer(GL_FRAMEBUFFER, done.frame); piece.clear(); glPixelStorei(GL_PACK_ALIGNMENT, 1); glReadPixels(pad, pad, m, n, GL_RGBA, GL_UNSIGNED_BYTE, piece)
                        for (r in 0 until n) { piece.position(r * m * 4); piece.get(strip, (r * w + x) * 4, m * 4) }
                        if (band.width().toLong() * band.height() >= 14_000_000 || max(band.width(), band.height()) > most) held = null
                        x += m
                    }
                    check("save"); stamp?.onto(strip, w, y, n); sheet.strip(strip, n); y += n; progress(y.toFloat() / h)
                }
                sheet.finish()
            }
        } finally { source.drop() }
    }

    /** Draws a small picture and hands its pixels back, four bytes each. For the phone check. */
    fun tryOut(b: Bitmap, maps: Maps, plan: Plan, warp: Warp): ByteArray = call {
        if (!ready()) throw IOException(trouble ?: "The graphics chip didn't start")
        val source = Texture(); val w = warp.outW(); val h = warp.outH()
        try {
            source.picture(b, false); lay(maps)
            render(plan, warp, Box(0.0, 0.0, 1.0, 1.0), w, h, source, Box(0.0, 0.0, 1.0, 1.0), 1f, false, -1, 0f, 0f, w.toFloat(), h.toFloat())
            val o = ByteBuffer.allocateDirect(w * h * 4); glBindFramebuffer(GL_FRAMEBUFFER, done.frame); glPixelStorei(GL_PACK_ALIGNMENT, 1); glReadPixels(0, 0, w, h, GL_RGBA, GL_UNSIGNED_BYTE, o); check("try"); ByteArray(w * h * 4).also { o.get(it) }
        } finally { source.drop(); mapsNow?.let(::lay) }
    }

    // ---- on the chip's own thread ----

    private fun run(work: () -> Unit): Boolean = runCatching { hand.execute { try { work() } catch (e: Throwable) { Log.e(ShotModel.TAG, "chip", e) } } }.isSuccess
    private fun <T> call(work: () -> T): T = try { hand.submit(java.util.concurrent.Callable { work() }).get() } catch (e: java.util.concurrent.ExecutionException) { throw e.cause ?: e }

    private fun ready(): Boolean {
        if (gl != null) return true
        if (trouble != null) return false
        try {
            val d = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY); val v = IntArray(2); if (!EGL14.eglInitialize(d, v, 0, v, 1)) throw IOException("no display")
            val c = arrayOfNulls<EGLConfig>(1); val n = IntArray(1)
            EGL14.eglChooseConfig(d, intArrayOf(EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT, EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_NONE), 0, c, 0, 1, n, 0)
            if (n[0] == 0) throw IOException("no OpenGL ES 3")
            val x = EGL14.eglCreateContext(d, c[0], EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0); if (x == EGL14.EGL_NO_CONTEXT) throw IOException("no context")
            val p = EGL14.eglCreatePbufferSurface(d, c[0], intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
            EGL14.eglMakeCurrent(d, p, p, x); display = d; config = c[0]; nowhere = p; gl = x
            val can = glGetString(GL_EXTENSIONS) ?: ""; val i = IntArray(1); glGetIntegerv(GL_MAX_TEXTURE_SIZE, i, 0); most = min(i[0], 8192); about = "${glGetString(GL_RENDERER)}, ${glGetString(GL_VERSION)}, pictures up to ${i[0]}"
            if ("color_buffer_half_float" !in can && "color_buffer_float" !in can) throw IOException("no 16-bit drawing")
            for (f in listOf("lens", "calm", "develop", "show")) programs[f] = Program(f)
            speck.bytes(Grain.SIDE, Grain.SIDE, Grain.tile()); look.floats(1, 1, FloatArray(4), false); bloom.floats(1, 1, FloatArray(4), false); glBindTexture(GL_TEXTURE_2D_ARRAY, masks.id()); glTexImage3D(GL_TEXTURE_2D_ARRAY, 0, GL_R8, 1, 1, Spot.MOST, 0, GL_RED, GL_UNSIGNED_BYTE, null); masks.smooth(false); maskSize = intArrayOf(1, 1)
            check("start"); return true
        } catch (e: Exception) { Log.e(ShotModel.TAG, "chip", e); trouble = "This phone's graphics chip can't do the editing (${e.message})"; stop(); return false }
    }

    private fun stop() {
        val d = display ?: return; EGL14.eglMakeCurrent(d, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT); window?.let { EGL14.eglDestroySurface(d, it) }; nowhere?.let { EGL14.eglDestroySurface(d, it) }; gl?.let { EGL14.eglDestroyContext(d, it) }
        window = null; nowhere = null; gl = null; display = null
    }

    private fun check(what: String) { val e = glGetError(); if (e != GL_NO_ERROR) throw IOException("Graphics error 0x${Integer.toHexString(e)} at $what") }

    private fun needs(from: Original, warp: Warp, x: Int, y: Int, w: Int, h: Int, pad: Int): Rect {
        val ow = warp.outW().toDouble(); val oh = warp.outH().toDouble(); val b = warp.needs((x - pad) / ow, (y - pad) / oh, (x + w + pad) / ow, (y + h + pad) / oh)
        val r = Rect(floor(b.x0 * from.w).toInt() - 3, floor(b.y0 * from.h).toInt() - 3, ceil(b.x1 * from.w).toInt() + 3, ceil(b.y1 * from.h).toInt() + 3); if (!r.intersect(0, 0, from.w, from.h)) r.set(0, 0, 8, 8); return r
    }

    private fun load(t: Texture, from: Original, r: Rect, mender: Mender): Box { val b = mender.mend(from.part(r), r); t.picture(b, false); return Box(r.left / from.w.toDouble(), r.top / from.h.toDouble(), r.right / from.w.toDouble(), r.bottom / from.h.toDouble()) }

    private fun paint(w: Wish) {
        val out = window ?: return; val t = System.nanoTime(); if (w.target.isEmpty) return
        val f = w.warp; val s = w.seen; val h = heldNear; val v = f.needs(s.x0, s.y0, s.x1, s.y1)
        val sharp = h != null && near.made && v.x0 >= h.x0 - .002 && v.y0 >= h.y0 - .002 && v.x1 <= h.x1 + .002 && v.y1 <= h.y1 + .002
        val tw = w.target.width(); val th = w.target.height(); val fullW = tw / s.w(); val fullH = th / s.h()
        render(w.plan, f, s, tw, th, if (sharp && (w.mended || !mended.made)) near else if (w.mended && mended.made) mended else photo, if (sharp && (w.mended || !mended.made)) h!! else Box(0.0, 0.0, 1.0, 1.0), (f.outW() / fullW).toFloat(), false, w.show, (s.x0 * fullW).toFloat(), (s.y0 * fullH).toFloat(), fullW.toFloat(), fullH.toFloat())
        EGL14.eglMakeCurrent(display, out, out, gl); glBindFramebuffer(GL_FRAMEBUFFER, 0); glDisable(GL_SCISSOR_TEST); glClearColor(.043f, .047f, .039f, 1f); glClear(GL_COLOR_BUFFER_BIT)
        glViewport(w.target.left, windowH - w.target.bottom, tw, th); val p = programs.getValue("show"); glUseProgram(p.id); done.texture.use(p, "picture", 0); glDrawArrays(GL_TRIANGLES, 0, 3)
        EGL14.eglSwapBuffers(display, out); EGL14.eglMakeCurrent(display, nowhere, nowhere, gl); took = (System.nanoTime() - t) / 1e6f; check("screen")
    }

    /** The three steps for one piece of the finished photo. The result is left in [done]. */
    private fun render(p: Plan, warp: Warp, tile: Box, w: Int, h: Int, source: Texture, held: Box, px: Float, crisp: Boolean, show: Int, cornerX: Float, cornerY: Float, fullW: Float, fullH: Float) {
        lens.size(w, h); done.size(w, h); val calmly = p.noise > 0 || p.colourNoise > 0; if (calmly) calm.size(w, h)
        glDisable(GL_BLEND); glDisable(GL_DEPTH_TEST); glViewport(0, 0, w, h); val m = Warp.glsl(warp.toSource)
        var s = programs.getValue("lens"); glUseProgram(s.id); glBindFramebuffer(GL_FRAMEBUFFER, lens.frame); source.use(s, "photo", 0); s.matrix("toSource", m); s.box("tile", tile); s.box("held", held); s.f("crisp", if (crisp) 1f else 0f); glDrawArrays(GL_TRIANGLES, 0, 3)
        if (calmly) { s = programs.getValue("calm"); glUseProgram(s.id); glBindFramebuffer(GL_FRAMEBUFFER, calm.frame); lens.texture.use(s, "lens", 0); s.f("noise", p.noise); s.f("colourNoise", p.colourNoise); s.f("px", px); glDrawArrays(GL_TRIANGLES, 0, 3) }
        tones.floats(Plan.TONES, 1, p.tones, false); hues.floats(Plan.HUES, 1, p.hues, true); if (p.look != null && lookNow !== p.look) { look.cube(p.look); lookNow = p.look }; p.bloom?.let { if (bloomNow !== it) { bloom.floats(it.w, it.h, it.light, false); bloomNow = it } }
        s = programs.getValue("develop"); glUseProgram(s.id); glBindFramebuffer(GL_FRAMEBUFFER, done.frame)
        (if (calmly) calm else lens).texture.use(s, "lens", 0); wide.use(s, "wideMap", 1); close.use(s, "closeMap", 2); tones.use(s, "tones", 3); hues.use(s, "hues", 4); speck.use(s, "speck", 5); look.use(s, "look", 6); masks.use(s, "masks", 7); bloom.use(s, "bloom", 8)
        s.matrix("toSource", m); s.box("tile", tile); s.f("px", px); glUniform2f(s["corner"], cornerX, cornerY); glUniform2f(s["full"], fullW, fullH); glUniform1i(s["show"], show)
        s.f("exposure", p.exposure); s.f("highlights", p.highlights); s.f("shadows", p.shadows); s.f("texture_", p.texture); s.f("clarity", p.clarity); s.f("haze", p.haze); s.f("sharpen", p.sharpen); s.f("vibrance", p.vibrance); s.f("saturation", p.saturation)
        s.f("grain", p.grain); s.f("grainCells", p.grainCells); s.f("vignette", p.vignette); s.f("peak", p.peak); s.f("lookStrength", if (p.look == null) 0f else p.lookStrength); s.f("aspect", warp.w.toFloat() / warp.h); lookNow?.let { glUniform2i(s["lookGrid"], it.side, it.along()) }
        s.f("glow", p.glow); s.f("glows", if (p.bloom == null) 0f else 1f); for ((name, q) in listOf("white" to p.white, "spill" to p.spill)) s.matrix(name, floatArrayOf(q[0], q[3], q[6], q[1], q[4], q[7], q[2], q[5], q[8])); glUniform3fv(s["air"], 1, p.air, 0); glUniform4fv(s["grade"], 3, p.grade, 0); glUniform2f(s["gradeEnds"], p.gradeLow, p.gradeHigh)
        glUniform1i(s["spots"], p.spots); for ((name, v) in listOf("place" to p.place, "bend" to p.bend, "pick" to p.pick, "more" to p.more, "by1" to p.by1, "by2" to p.by2)) glUniform4fv(s[name], Spot.MOST, v, 0)
        glDrawArrays(GL_TRIANGLES, 0, 3)
    }

    // ---- small helpers ----

    private inner class Program(name: String) {
        val id = glCreateProgram(); private val places = HashMap<String, Int>()
        init {
            val a = piece(GL_VERTEX_SHADER, "quad.vert"); val b = piece(GL_FRAGMENT_SHADER, "$name.frag"); glAttachShader(id, a); glAttachShader(id, b); glLinkProgram(id); val ok = IntArray(1); glGetProgramiv(id, GL_LINK_STATUS, ok, 0)
            if (ok[0] == 0) throw IOException("$name: ${glGetProgramInfoLog(id)}"); glDeleteShader(a); glDeleteShader(b)
        }
        private fun piece(kind: Int, file: String): Int {
            val s = glCreateShader(kind); glShaderSource(s, context.assets.open("shaders/$file").use { it.readBytes().decodeToString() }); glCompileShader(s); val ok = IntArray(1); glGetShaderiv(s, GL_COMPILE_STATUS, ok, 0)
            if (ok[0] == 0) throw IOException("$file: ${glGetShaderInfoLog(s)}"); return s
        }
        operator fun get(n: String) = places.getOrPut(n) { glGetUniformLocation(id, n) }
        fun f(n: String, v: Float) = glUniform1f(this[n], v)
        fun matrix(n: String, v: FloatArray) = glUniformMatrix3fv(this[n], 1, false, v, 0)
        fun box(n: String, b: Box) = glUniform4f(this[n], b.x0.toFloat(), b.y0.toFloat(), b.w().toFloat(), b.h().toFloat())
    }

    private class Texture(private val kind: Int = GL_TEXTURE_2D) {
        private var id = 0; private var w = 0; private var h = 0
        val made get() = id != 0
        fun id(): Int { if (id == 0) { val i = IntArray(1); glGenTextures(1, i, 0); id = i[0] }; return id }
        fun drop() { if (id != 0) glDeleteTextures(1, intArrayOf(id), 0); id = 0; w = 0; h = 0 }
        fun use(p: Program, name: String, unit: Int) { glActiveTexture(GL_TEXTURE0 + unit); glBindTexture(kind, id()); glUniform1i(p[name], unit); glActiveTexture(GL_TEXTURE0) }
        fun smooth(steps: Boolean, around: Boolean = false) {
            glTexParameteri(kind, GL_TEXTURE_MIN_FILTER, if (steps) GL_LINEAR_MIPMAP_LINEAR else GL_LINEAR); glTexParameteri(kind, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
            for (a in intArrayOf(GL_TEXTURE_WRAP_S, GL_TEXTURE_WRAP_T, GL_TEXTURE_WRAP_R)) glTexParameteri(kind, a, if (around) GL_REPEAT else GL_CLAMP_TO_EDGE)
        }
        /** Stored so that the chip hands out real light. */
        fun picture(b: Bitmap, steps: Boolean) {
            val c = if (b.config == Bitmap.Config.ARGB_8888) b else b.copy(Bitmap.Config.ARGB_8888, false); val o = ByteBuffer.allocateDirect(c.rowBytes * c.height).order(ByteOrder.nativeOrder()); c.copyPixelsToBuffer(o); o.position(0)
            glBindTexture(kind, id()); glPixelStorei(GL_UNPACK_ROW_LENGTH, c.rowBytes / 4); glTexImage2D(kind, 0, GL_SRGB8_ALPHA8, c.width, c.height, 0, GL_RGBA, GL_UNSIGNED_BYTE, o); glPixelStorei(GL_UNPACK_ROW_LENGTH, 0); smooth(steps); if (steps) glGenerateMipmap(kind); w = c.width; h = c.height
        }
        fun floats(nw: Int, nh: Int, v: FloatArray, around: Boolean) {
            glBindTexture(kind, id()); val b: Buffer = FloatBuffer.wrap(v)
            if (nw != w || nh != h) { glTexImage2D(kind, 0, GL_RGBA16F, nw, nh, 0, GL_RGBA, GL_FLOAT, b); smooth(false, around); w = nw; h = nh } else glTexSubImage2D(kind, 0, 0, 0, nw, nh, GL_RGBA, GL_FLOAT, b)
        }
        fun bytes(nw: Int, nh: Int, v: ByteArray) { glBindTexture(kind, id()); glPixelStorei(GL_UNPACK_ALIGNMENT, 1); glTexImage2D(kind, 0, GL_R8, nw, nh, 0, GL_RED, GL_UNSIGNED_BYTE, ByteBuffer.wrap(v)); glPixelStorei(GL_UNPACK_ALIGNMENT, 4); smooth(true, true); glGenerateMipmap(kind) }
        /** The table of a look, its layers of blue laid out side by side. A flat picture, because not every chip's driver takes a deep one with fine numbers. */
        fun cube(c: Cube) {
            val n = c.side; val along = c.along(); val down = (n + along - 1) / along; val v = FloatArray(n * along * n * down * 4)
            for (b in 0 until n) for (g in 0 until n) for (r in 0 until n) { val i = ((b / along * n + g) * n * along + b % along * n + r) * 4; val j = ((b * n + g) * n + r) * 3; v[i] = c.v[j]; v[i + 1] = c.v[j + 1]; v[i + 2] = c.v[j + 2]; v[i + 3] = 1f }
            floats(n * along, n * down, v, false)
        }
        fun room(nw: Int, nh: Int, deep: Boolean) { glBindTexture(kind, id()); glTexImage2D(kind, 0, if (deep) GL_RGBA16F else GL_RGBA8, nw, nh, 0, GL_RGBA, if (deep) GL_HALF_FLOAT else GL_UNSIGNED_BYTE, null); smooth(false) }
    }

    /** A picture that can be drawn into. */
    private class Target(private val deep: Boolean) {
        val texture = Texture(); var frame = 0; private set; private var w = 0; private var h = 0
        fun size(nw: Int, nh: Int) {
            if (nw == w && nh == h) return
            if (frame == 0) { val i = IntArray(1); glGenFramebuffers(1, i, 0); frame = i[0] }
            texture.room(nw, nh, deep); glBindFramebuffer(GL_FRAMEBUFFER, frame); glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, texture.id(), 0); w = nw; h = nh
            if (glCheckFramebufferStatus(GL_FRAMEBUFFER) != GL_FRAMEBUFFER_COMPLETE) throw IOException("The graphics chip refused a picture of $nw x $nh")
        }
    }

    private fun bytes(v: ByteArray): ByteBuffer = ByteBuffer.allocateDirect(v.size).also { it.put(v); it.position(0) }
}
