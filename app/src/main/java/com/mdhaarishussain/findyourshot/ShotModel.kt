package com.mdhaarishussain.findyourshot

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Rect
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mdhaarishussain.findyourshot.core.Box
import com.mdhaarishussain.findyourshot.core.Finder
import com.mdhaarishussain.findyourshot.core.Guide
import com.mdhaarishussain.findyourshot.core.Idea
import com.mdhaarishussain.findyourshot.core.SceneAi
import com.mdhaarishussain.findyourshot.core.Tracker
import com.mdhaarishussain.findyourshot.core.Upright
import com.mdhaarishussain.findyourshot.core.edit.Guides
import com.mdhaarishussain.findyourshot.core.edit.Shape
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.concurrent.Executor
import kotlin.math.abs
import kotlin.math.atan
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.max
import kotlin.math.tan

/** What the finder came back with. */
class Found(val ideas: List<Idea>, val worth: Boolean, val by: String, val note: String?, val w: Int, val h: Int)

sealed interface Stage {
    data object Ready : Stage
    /** The scene is being looked at. */
    data class Looking(val by: String) : Stage
    /** A frame is pinned in the scene. */
    data class Guiding(val found: Found, val index: Int) : Stage { val idea get() = found.ideas[index] }
    /** @param film the name of the look that a second copy was saved in, or null */
    data class Taken(val picture: Bitmap, val uri: Uri, val finish: ToFinish, val film: String? = null) : Stage
}

/** A photo opened from the gallery or the samples. */
class Opened(val picture: Bitmap, val credit: String?, val from: Uri?)

class ShotModel(private val app: Application) : AndroidViewModel(app) {
    val settings = Settings(app)

    var stage by mutableStateOf<Stage>(Stage.Ready); private set
    /** Changes with every camera picture while a frame is pinned. */
    var look by mutableStateOf<Guide.Look?>(null); private set
    var missing by mutableStateOf(false); private set
    var lost by mutableStateOf(false); private set
    var message by mutableStateOf<String?>(null)
    var opened by mutableStateOf<Opened?>(null); private set
    var busy by mutableStateOf(false); private set
    var lastShot by mutableStateOf<Uri?>(null); private set
    var service by mutableStateOf(settings.service); private set
    var connected by mutableStateOf(settings.hasKey(settings.service)); private set
    var modelsFailed by mutableStateOf<String?>(null); private set
    var crash by mutableStateOf(runCatching { File(app.filesDir, App.CRASH).takeIf { it.exists() }?.readText() }.getOrNull())

    // ---- the models on the phone ----

    private val loading: Deferred<PhoneModels?> = viewModelScope.async(Dispatchers.Default) {
        runCatching { PhoneModels.load(app) }.onFailure { Log.e(TAG, "models", it); modelsFailed = it.message ?: it.javaClass.simpleName }.getOrNull()
    }
    private val one = Mutex()

    suspend fun onPhone(b: Bitmap): Finder.Result? = withContext(Dispatchers.Default) {
        val m = loading.await() ?: return@withContext null
        one.withLock { runCatching { Finder.find(Pictures.rgb(b), m) }.onFailure { Log.e(TAG, "find", it) }.getOrNull() }
    }

    private suspend fun search(b: Bitmap): Found? {
        val s = settings.service; val key = settings.key(s)
        if (key == null) return onPhone(b)?.let { local(it, b, null) }
        val spare = viewModelScope.async { onPhone(b) }
        val small = withContext(Dispatchers.Default) { Pictures.scaled(b, 900) }; val ai = SceneAi(s, key, settings.model(s)); var note: String? = null
        // Asked outside the time limit, because a waiting connection can't be interrupted, only closed.
        val asked = viewModelScope.async(Dispatchers.IO) { ai.look(Pictures.jpeg(small), small.width, small.height) }
        val a = try {
            withTimeoutOrNull(25_000) { asked.await() }.also { if (it == null) note = "${s.label} took too long, so I picked this on the phone." }
        } catch (e: SceneAi.Trouble) {
            note = "${e.message} I picked this on the phone instead."; null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "ai", e); note = "${s.label} couldn't be reached. I picked this on the phone instead."; null
        } finally {
            if (!asked.isCompleted) { asked.cancel(); withContext(NonCancellable + Dispatchers.IO) { ai.cancel() } }
        }
        if (a == null) return spare.await()?.let { local(it, b, note) }
        spare.cancel()
        val up = b.width.toDouble() / small.width
        return Found(a.ideas.map { Idea(it.frame.scaled(up, up), it.tip, it.why) }, a.worth, s.label, null, b.width, b.height)
    }

    private fun local(r: Finder.Result, b: Bitmap, note: String?): Found {
        val up = max(1.0, max(b.width, b.height) / 1280.0)
        return Found(r.ideas.map { Idea(it.frame.scaled(up, up), it.tip, it.why) }, r.worth, "this phone", note, b.width, b.height)
    }

    // ---- the camera ----

    /** Set by the camera screen while it is showing. */
    @Volatile var rig: Rig? = null
    private var job: Job? = null
    @Volatile private var scanNext = false
    @Volatile private var tracker: Tracker? = null
    @Volatile private var guide: Guide? = null
    @Volatile private var scanZoom = 1f
    @Volatile private var jumped = false
    /** When the scene was last recognised. */
    private var heldAt = 0L
    /** When the zoom was last asked to move for the pinned frame. */
    @Volatile private var askedAt = 0L
    private var zoomBefore = 1f
    private var buzzed = false
    var trackMs by mutableStateOf(0f); private set
    var framesPerSecond by mutableStateOf(0f); private set
    @Volatile private var lastFrameAt = 0L
    /** Called on each match, for the small buzz. */
    var onFit: () -> Unit = {}

    fun find() {
        val r = rig ?: return
        if (stage is Stage.Looking) return
        zoomBefore = r.zoom; clearFrame(); stage = Stage.Looking(if (connected) service.label else "phone")
        job = viewModelScope.launch {
            if (r.zoom > 1.02f) r.zoomTo(1f)
            val settle = 450 - (SystemClock.elapsedRealtime() - r.zoomedAt); if (settle > 0) delay(settle)
            scanZoom = r.zoom; scanNext = true
            // A slow phone can need several seconds to wake its camera.
            delay(4000); if (lastFrameAt < r.startedAt) delay(10_000)
            // A scan that began has cancelled this wait, so getting here means that none did.
            startOver(); restartCamera(); message = "The camera wasn't sending pictures. I've restarted it, so try again."
        }
    }

    /** Every camera picture comes through here, on the camera's own thread. */
    fun frame(image: ImageProxy) {
        val now = SystemClock.elapsedRealtime(); val gap = now - lastFrameAt; lastFrameAt = now
        if (gap in 1..999) framesPerSecond = framesPerSecond * .9f + 1000f / gap * .1f
        if (spareNext) { spareNext = false; spare = runCatching { upright(image) }.getOrNull() }
        if (!scanNext && tracker == null) return
        val p = image.planes[0]; val c = image.cropRect; val b = p.buffer; b.rewind(); val bytes = ByteArray(b.remaining()); b.get(bytes)
        val turn = image.imageInfo.rotationDegrees
        val grey = Upright.small(bytes, p.rowStride, p.pixelStride, c.left, c.top, c.width(), c.height(), turn, W, H)
        if (scanNext) {
            scanNext = false; heldAt = now; val r = rig ?: return
            val scan = upright(image)
            tracker = Tracker(grey, W, H, Math.toDegrees(2 * atan(tan(Math.toRadians(r.view) / 2) / max(.3f, scanZoom))))
            viewModelScope.launch { if (stage !is Stage.Looking) { tracker = null; return@launch }; job?.cancel(); job = launch { scanned(scan) } }
            return
        }
        val t = tracker ?: return
        // After a jump back to the scan's zoom, or when lost for a moment, start from the zoom the camera was told to use.
        if (jumped || t.misses() % 8 == 7) rig?.let { t.zoomIs(it.zoom / scanZoom.toDouble()) }
        jumped = false; val start = System.nanoTime(); val ok = t.next(grey); trackMs = trackMs * .9f + (System.nanoTime() - start) / 1e6f * .1f
        missing = !ok; if (ok) { heldAt = now; lost = false } else if (t.misses() > 5 && now - heldAt > 2500) lost = true
        val g = guide ?: return
        if (!ok) return
        val r = rig ?: return
        // Some cameras accept a zoom and never show it. When nothing more is asked of the zoom and the picture has stopped changing, the frame counts as it is: the photo is cut out of the picture anyway.
        val l = g.look(t, r.zoom >= r.most * .98f || now - max(r.zoomedAt, askedAt) > 1500); look = l
        if (l.fits && !buzzed) { buzzed = true; onFit() }
        if (!l.fits && abs(l.right) + abs(l.down) > .4) buzzed = false
        if (l.inView && !l.fits && !busy && guide === g) {
            // Aim from the zoom that this picture really had, since the camera is always a few pictures behind the last request.
            val aim = (scanZoom * t.zoom() * l.zoomBy).toFloat().coerceIn(minOf(scanZoom, r.most), r.most)
            if (abs(aim / r.zoom - 1) > .02f) { askedAt = now; r.zoomTo(r.zoom * (aim / r.zoom).coerceIn(.96f, 1.035f)) }
        } else if (!l.fits) askedAt = now
    }

    private suspend fun scanned(scan: Bitmap) {
        val f = search(scan)
        if (stage !is Stage.Looking) return
        if (f == null) { startOver(); message = modelsFailed?.let { "The finder on this phone didn't start: $it" } ?: "I couldn't read that scene. Try again."; return }
        show(f, 0)
    }

    private fun show(f: Found, index: Int) {
        buzzed = false; look = null; askedAt = SystemClock.elapsedRealtime(); stage = Stage.Guiding(f, index)
        val s = W.toDouble() / f.w; guide = Guide(f.ideas[index].frame.scaled(s, H.toDouble() / f.h), W, H)
    }

    fun nextIdea() {
        val g = stage as? Stage.Guiding ?: return
        if (opened != null) { stage = g.copy(index = (g.index + 1) % g.found.ideas.size); return }
        rig?.zoomTo(scanZoom); jumped = true; show(g.found, (g.index + 1) % g.found.ideas.size)
    }

    private fun clearFrame() { jumped = false; guide = null; tracker = null; look = null; missing = false; lost = false; buzzed = false }

    fun startOver() {
        job?.cancel(); scanNext = false; val had = stage !is Stage.Ready; clearFrame(); stage = Stage.Ready
        if (had && opened == null) rig?.zoomTo(zoomBefore)
    }

    /** Goes up when the camera has to be started again. */
    var restarts by mutableStateOf(0); private set
    /** Why the camera didn't start, in its own words, for the phone check. */
    var cameraTrouble by mutableStateOf<String?>(null)
    /** What the camera said about itself when it last started. */
    var cameraSeen: String? = null
    fun restartCamera() { restarts++ }
    private val shots = AtomicInteger()
    /** Set while the next live picture is wanted as a spare for the photo being taken. */
    @Volatile private var spareNext = false
    @Volatile private var spare: Bitmap? = null

    private fun upright(image: ImageProxy): Bitmap {
        val c = image.cropRect; val whole = image.toBitmap()
        return Pictures.turned(if (c.width() < whole.width || c.height() < whole.height) Bitmap.createBitmap(whole, c.left, c.top, c.width(), c.height()) else whole, image.imageInfo.rotationDegrees)
    }

    fun take(executor: Executor) {
        val r = rig ?: return
        if (busy) return
        val l = look; val framed = stage is Stage.Guiding && l != null && !lost && l.inView
        if (stage is Stage.Ready) zoomBefore = r.zoom
        // While the zoom is still moving, the photo is taken at the zoom last asked for, a little ahead of the picture that the frame was drawn on.
        val t = tracker; val k = if (framed && t != null && SystemClock.elapsedRealtime() - r.zoomedAt < 700) r.zoom / (scanZoom * t.zoom()) else 1.0; val seen = if (framed) l!!.part else Box(0.0, 0.0, 1.0, 1.0)
        val part = if (framed) l!!.part.let { Box(.5 + (it.x0 - .5) * k, .5 + (it.y0 - .5) * k, .5 + (it.x1 - .5) * k, .5 + (it.y1 - .5) * k) } else Box(0.0, 0.0, 1.0, 1.0); val quarter = if (framed) l!!.quarter else 0
        val mine = shots.incrementAndGet(); busy = true; spare = null; spareNext = true
        // A camera can lose a photo without a word. Then the live picture from the same moment is kept, and the camera is started again.
        viewModelScope.launch {
            delay(7000); if (!shots.compareAndSet(mine, mine + 1)) return@launch
            Log.w(TAG, "no photo came"); val live = spare; spare = null; spareNext = false; restarts++
            if (live == null) { busy = false; message = "The camera didn't give a photo. I've restarted it, so try again."; return@launch }
            keep({ null }) { val cut = Pictures.cut(live, seen, quarter); if (framed && settings.keepWhole) Pictures.saveWhole(app, Pictures.jpeg(live)); cut }
            message = "The camera didn't give its full photo, so I kept the smaller live picture."
        }
        r.capture.takePicture(executor, object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                if (!shots.compareAndSet(mine, mine + 1)) { image.close(); return }
                spare = null; spareNext = false
                val turn = image.imageInfo.rotationDegrees; val crop = Rect(image.cropRect)
                val jpeg = image.use { i -> val b = i.planes[0].buffer; b.rewind(); ByteArray(b.remaining()).also { b.get(it) } }
                keep({ Pictures.toFinish(app, jpeg, part, turn, quarter, crop) }) { val cut = Pictures.cut(jpeg, part, turn, quarter, crop); if (framed && settings.keepWhole) Pictures.saveWhole(app, jpeg); cut }
            }

            override fun onError(e: ImageCaptureException) { Log.e(TAG, "take", e); if (!shots.compareAndSet(mine, mine + 1)) return; spare = null; spareNext = false; viewModelScope.launch { busy = false; message = "The camera didn't take that one. Try again." } }
        })
    }

    /** @param more the whole photo with the cut in it, for finishing, or null to finish the saved one @param live whether it comes from the camera, which may be set to a look */
    private fun keep(more: () -> ToFinish?, live: Boolean = true, make: () -> Bitmap) {
        viewModelScope.launch {
            busy = true; var safe = false
            try {
                val (b, uri) = withContext(Dispatchers.IO) { val b = make(); b to Pictures.save(app, b) }; safe = true; val f = withContext(Dispatchers.IO) { runCatching(more).getOrNull() } ?: ToFinish(uri); val small = withContext(Dispatchers.Default) { Pictures.scaled(b, 1600) }
                // Seen through a look, the photo is saved twice: as it was, and the way it looked.
                val id = if (live) film else null; val table = if (id == null) null else withContext(Dispatchers.Default) { looks.cube(id) }; val name = id?.let(::filmName)
                val second = if (table == null || name == null) null else withContext(Dispatchers.IO) { runCatching { Pictures.saveThrough(app, b, table, name) }.onFailure { Log.e(TAG, "look", it) }.getOrNull() }
                val seen = if (second == null) small else withContext(Dispatchers.Default) { Pictures.through(small, table!!) }
                if (table != null && second == null) message = "The photo is saved, but there was no room for the copy in $name."
                clearFrame(); lastShot = second ?: uri; stage = Stage.Taken(seen, second ?: uri, if (table == null) f else ToFinish(f.photo, f.turn, f.shape, own = f.own, look = id), if (second == null) null else name)
            } catch (e: Exception) {
                Log.e(TAG, "keep", e); message = if (safe) "The photo is saved, but it can't be shown here." else "The photo wasn't saved: ${e.message ?: "no reason given"}"
            } catch (e: OutOfMemoryError) {
                message = if (safe) "The photo is saved, but it's too big for this phone's memory to be shown here." else "The photo was too big for this phone's memory."
            } finally {
                busy = false
            }
        }
    }

    // ---- a photo from the gallery ----

    fun openPhoto(uri: Uri) = open { Opened(Pictures.open(app, uri), null, uri) }
    fun openSample(s: Sample) = open { Opened(Pictures.sample(app, s.file), s.credit, Uri.fromFile(Pictures.sampleFile(app, s.file))) }

    private fun open(read: () -> Opened) {
        job?.cancel(); clearFrame()
        job = viewModelScope.launch {
            val o = withContext(Dispatchers.IO) { runCatching(read) }.getOrElse { message = "That photo couldn't be opened."; return@launch }
            opened = o; stage = Stage.Looking(if (connected) service.label else "phone")
            val f = search(o.picture)
            if (f == null) { stage = Stage.Ready; message = modelsFailed?.let { "The finder on this phone didn't start: $it" } ?: "I couldn't read that photo." } else stage = Stage.Guiding(f, 0)
        }
    }

    fun saveCut() {
        val o = opened ?: return; val i = (stage as? Stage.Guiding)?.idea ?: return
        if (busy) return
        keep({ o.from?.let { u -> ToFinish(u, shape = Shape.of(i.frame.scaled(1.0 / o.picture.width, 1.0 / o.picture.height), 0), own = u.path?.takeIf { u.scheme == "file" }?.let(::File)) } }, live = false) {
            val f = i.frame; val x = f.x0.toInt().coerceIn(0, o.picture.width - 2); val y = f.y0.toInt().coerceIn(0, o.picture.height - 2)
            Bitmap.createBitmap(o.picture, x, y, f.w().toInt().coerceIn(1, o.picture.width - x), f.h().toInt().coerceIn(1, o.picture.height - y))
        }
    }

    fun closePhoto() { job?.cancel(); opened = null; stage = Stage.Ready; clearFrame() }

    fun afterTaken() { if (opened != null) closePhoto() else { stage = Stage.Ready; rig?.zoomTo(zoomBefore) } }

    // ---- lines over the camera ----

    var lines by mutableStateOf(settings.guide); private set
    var linesTurn by mutableStateOf(0); private set
    /** The next kind of lines. The spiral comes by four times, once for each corner. */
    fun nextLines() {
        if (lines == Guides.Kind.SPIRAL && linesTurn < 3) { linesTurn++; return }
        linesTurn = 0; lines = Guides.Kind.entries[(lines.ordinal + 1) % Guides.Kind.entries.size]; settings.guide = lines
    }

    // ---- the look that the camera is set to ----

    /** Where loaded looks are kept, set by the start screen. */
    lateinit var looks: EditStore
    var film by mutableStateOf(settings.film); private set
    fun useFilm(id: String?) { film = id; settings.film = id; if (id != null && !LiveLook.works) message = "This phone shows the look once the photo is taken." }

    // ---- settings ----

    fun useService(s: SceneAi.Service) { settings.service = s; service = s; connected = settings.hasKey(s) }

    /** Tries the key first, so that a wrong one is caught here and not at the first scan. @return null when it works, or what's wrong. */
    suspend fun connect(key: String, model: String): String? {
        val s = service
        val trouble = withContext(Dispatchers.IO) { try { SceneAi(s, key, model).check(); null } catch (e: SceneAi.Trouble) { e.message } catch (e: CancellationException) { throw e } catch (e: Exception) { "${s.label} couldn't be reached." } }
        if (trouble != null) return trouble
        settings.setModel(s, model)
        if (!settings.setKey(s, key)) return "This phone wouldn't store the key safely, so I didn't keep it."
        connected = true
        return null
    }

    fun disconnect() { settings.setKey(service, null); connected = false }

    fun forgetCrash() { crash = null; runCatching { File(app.filesDir, App.CRASH).delete() } }

    /** Runs the finder on a sample and lists what this phone can do, so that the numbers can be pasted into a message. */
    suspend fun phoneCheck(): String {
        val t = SystemClock.elapsedRealtime(); val r = onPhone(Pictures.sample(app, "meadow")); val all = SystemClock.elapsedRealtime() - t; val m = loading.await()
        val mem = android.app.ActivityManager.MemoryInfo().also { app.getSystemService(android.app.ActivityManager::class.java).getMemoryInfo(it) }
        return buildString {
            appendLine("Find Your Shot ${BuildConfig.VERSION_NAME}")
            appendLine("${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}, Android ${android.os.Build.VERSION.RELEASE}, ${mem.totalMem / 1_000_000} MB memory, ${android.os.Build.SUPPORTED_ABIS.firstOrNull()}")
            appendLine(if (r != null) "Finder: ${all} ms in all, " + m!!.took.entries.joinToString { "${it.key} ${it.value} ms" } else "Finder: failed, ${modelsFailed ?: "no reason given"}")
            if (r != null) appendLine("Test scene: ${r.ideas.first().tip}, rating ${"%.2f".format(java.util.Locale.ROOT, r.rating)}")
            appendLine(rig?.describe() ?: cameraSeen ?: ("Camera: not running" + (cameraTrouble?.let { ". $it" } ?: "")))
            append("Camera pictures: ${framesPerSecond.toInt()} a second, ${"%.1f".format(java.util.Locale.ROOT, trackMs)} ms to follow each")
        }
    }

    companion object { const val TAG = "FindYourShot"; const val W = 120; const val H = 160 }
}

enum class Sample(val file: String, val title: String, val credit: String) {
    Canal("canal", "Canal", "View from \u201cSan Giuseppe Bridge\u201d, Poly Haven, CC0"),
    Meadow("meadow", "Meadow", "View from \u201cSpruit Sunrise\u201d, Poly Haven, CC0"),
    Coffee("coffee", "Coffee", "Rachel Michetti, Pikolo Espresso Bar, CC0"),
}

/** The name of a look, one of ours or a loaded one. */
fun filmName(id: String) = com.mdhaarishussain.findyourshot.core.edit.Looks.find(id)?.name ?: id.removePrefix("file:").removeSuffix(".cube")
