package com.mdhaarishussain.findyourshot

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mdhaarishussain.findyourshot.core.Box
import com.mdhaarishussain.findyourshot.core.Finder
import com.mdhaarishussain.findyourshot.core.Rgb
import com.mdhaarishussain.findyourshot.core.Thing
import com.mdhaarishussain.findyourshot.core.edit.Bloom
import com.mdhaarishussain.findyourshot.core.edit.Colour
import com.mdhaarishussain.findyourshot.core.edit.Cutout
import com.mdhaarishussain.findyourshot.core.edit.Develop
import com.mdhaarishussain.findyourshot.core.edit.Dial
import com.mdhaarishussain.findyourshot.core.edit.Edit
import com.mdhaarishussain.findyourshot.core.edit.Exif
import com.mdhaarishussain.findyourshot.core.edit.Finish
import com.mdhaarishussain.findyourshot.core.edit.Finishes
import com.mdhaarishussain.findyourshot.core.edit.Heal
import com.mdhaarishussain.findyourshot.core.edit.Looks
import com.mdhaarishussain.findyourshot.core.edit.Maps
import com.mdhaarishussain.findyourshot.core.edit.Masks
import com.mdhaarishussain.findyourshot.core.edit.Plan
import com.mdhaarishussain.findyourshot.core.edit.Print
import com.mdhaarishussain.findyourshot.core.edit.Repair
import com.mdhaarishussain.findyourshot.core.edit.Shape
import com.mdhaarishussain.findyourshot.core.edit.Spot
import com.mdhaarishussain.findyourshot.core.edit.Warp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

/** A photo to finish: where it is, how it lies, and what has been decided about it already, like the look that the camera was set to. */
class ToFinish(val photo: Uri, val turn: Int? = null, val shape: Shape? = null, val kept: Kept? = null, val own: File? = null, val draft: EditStore.Draft? = null, val look: String? = null)

/** The open photo and everything done to it. */
class EditModel(private val app: Application) : AndroidViewModel(app) {
    val store = EditStore(app)
    val chip = Chip(app)

    /** The photo on the table, or null when the editor is closed. */
    var original by mutableStateOf<Original?>(null); private set
    var opening by mutableStateOf(false); private set
    var edit by mutableStateOf(Edit()); private set
    var ideas by mutableStateOf<List<Finish>>(emptyList()); private set
    /** Which suggestion is on, or -1 for none. */
    var idea by mutableIntStateOf(-1); private set
    var strength by mutableStateOf(100f); private set
    var thinking by mutableStateOf(false); private set
    /** 0 to 1 while a copy is being saved, else null. */
    var saving by mutableStateOf<Float?>(null); private set
    var saved by mutableStateOf<Uri?>(null)
    var message by mutableStateOf<String?>(null)
    var looks by mutableStateOf<Map<String, Bitmap>>(emptyMap()); private set
    var loaded by mutableStateOf<List<String>>(emptyList()); private set
    var recent by mutableStateOf<List<Kept>>(emptyList()); private set

    /** One step for undo: the edit, and which suggestion it came from. */
    private class Step(val edit: Edit, val idea: Int, val strength: Float)
    private val past = ArrayList<Step>(); private var at by mutableIntStateOf(0); private var steps by mutableIntStateOf(0)
    val canUndo get() = at > 0
    val canRedo get() = at < steps - 1

    private var maps: Maps? = null; @Volatile private var small: Rgb? = null; private var table: Bitmap? = null; private var kept: Kept? = null; private var id = ""; private var job: Job? = null; private var turn: Int? = null
    /** Who and what the finder saw in the photo, with places as shares of it. */
    var things by mutableStateOf<List<Thing>>(emptyList()); private set
    /** Finds people and things in a picture, set by the app's start screen, which holds the models. */
    var finder: suspend (Bitmap) -> Finder.Result? = { null }

    private val began = System.currentTimeMillis()
    init { recall() }
    fun recall() { viewModelScope.launch { recent = withContext(Dispatchers.IO) { store.all() }; loaded = withContext(Dispatchers.IO) { store.loaded() } } }

    // ---- opening and closing ----

    /** How the finish was when it was opened or last saved. */
    private var clean by mutableStateOf<Edit?>(null)
    /** Whether closing now would lose something. */
    val unsaved get() = original != null && edit != clean

    fun open(j: ToFinish) {
        if (saving != null) return
        job?.cancel(); opening = true; saved = null; reopening = j.draft
        job = viewModelScope.launch {
            val new = j.draft?.id ?: j.kept?.id ?: store.newId(); val again = j.kept != null || j.draft != null; var o: Original? = null
            try {
                val e = withContext(Dispatchers.IO) {
                    var uri = j.photo
                    // A shot of ours moves into the finish's own folder, so that its frame can still be moved next month. Of a photo from the gallery only the permission to read it again is kept.
                    if (j.own != null) { val f = store.photoFile(new); j.own.copyTo(f, true); f.setLastModified(j.own.lastModified()); uri = Uri.fromFile(f) }
                    else if (!again && uri.scheme == "content" && !ours(uri)) {
                        // A photo that another app shares can only be read once, so it is copied.
                        val lasts = runCatching { app.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }.isSuccess
                        if (!lasts) { val f = store.photoFile(new); val since = came(uri); (app.contentResolver.openInputStream(uri) ?: throw java.io.IOException("gone")).use { i -> f.outputStream().use { i.copyTo(it) } }; f.setLastModified(since ?: 0L); uri = Uri.fromFile(f) }
                    }
                    o = Original.open(app, uri, j.turn); val e = j.draft?.edit ?: j.kept?.let { store.edit(it.id) } ?: Edit().also { if (j.shape != null) it.shape = j.shape.copy(); it.look = j.look }; store.cube(e.look); e
                }
                val p = o!!; val b = withContext(Dispatchers.IO) { p.small(SHOWN) }; val day = withContext(Dispatchers.IO) { day(p) }; val r = withContext(Dispatchers.Default) { Pictures.rgb(b) }; val m = withContext(Dispatchers.Default) { Maps(r) }
                leaveBehind(); chip.photo(b, m); id = new; maps = m; small = r; table = b; kept = j.kept; asked = false; chosen = -1; repair = -1; turn = j.turn; things = emptyList(); ideas = emptyList(); idea = -1; lastIdea = -1; strength = 100f; looks = emptyMap(); bloom = null; wanted = null; strengths = null; film = j.look ?: j.draft?.edit?.look
                past.clear(); past.add(Step(e, -1, 100f)); at = 0; steps = 1; edit = e; clean = if (j.draft != null) null else e; original = p; taken = day; o = null; opening = false; reopening = null; redrawMasks(null, e); remend(null, e); reglow(e)
                if (j.kept == null) think(b, apply = j.draft == null)
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { Log.e(ShotModel.TAG, "open", e); opening = false; reopening = null; message = if (again) "The photo for this finish is gone, so it can't be opened." else "That photo couldn't be opened." } catch (e: OutOfMemoryError) { opening = false; reopening = null; message = "That photo is too big for this phone's memory." } finally { o?.close() }
        }
    }

    /** Lets go of the photo that is open. What was only kept for it goes too, unless a copy was saved. */
    private fun leaveBehind() {
        val old = original; val was = id; val keep = kept != null; synchronized(waiting) { waiting.clear() }; under = null; cutouts.clear(); toMend = null; closer?.cancel(); frames = emptyList(); framesFor = null; frame = -1
        original = null; table = null; small = null
        if (old != null) viewModelScope.launch(Dispatchers.IO) { old.close(); store.dropDraft(was); if (!keep) store.forget(was) }
    }

    /** Puts the open finish down when the app goes into the background, since the phone may stop it there. */
    fun putDown() { val o = original ?: run { reopening?.let { runCatching { store.putDown(it) } }; return }; if (unsaved) runCatching { store.putDown(EditStore.Draft(id, o.uri, turn, kept, edit.copy())) } else store.dropDraft(id) }
    /** A finish that was put down and is being opened again. Until it is open, going away puts it down once more. */
    private var reopening: EditStore.Draft? = null
    /** False until it is known whether a finish was put down. A photo from another app waits for that. */
    var awake by mutableStateOf(false); private set
    /** Goes on where [putDown] left off, when there is something. */
    fun takeUp() { if (awake) return; viewModelScope.launch { val d = withContext(Dispatchers.IO) { runCatching { store.tidy(began, store.waiting()) }; store.takeUp() }; awake = true; if (d == null) return@launch; if (original == null && !opening) { open(ToFinish(d.photo, d.turn, kept = d.kept, draft = d)); message = "Here's the photo you were working on." } else withContext(Dispatchers.IO) { runCatching { store.putBack(d) } } } }

    /** From the photo itself, or else from the gallery, which knows when a photo without a date came to the phone. */
    private fun day(o: Original): String? {
        Exif.date(o.exif)?.takeIf(Print::dated)?.let { return it }
        val at = came(o.uri) ?: return null
        return java.text.SimpleDateFormat("yyyy:MM:dd HH:mm:ss", java.util.Locale.ROOT).format(java.util.Date(at)).takeIf(Print::dated)
    }

    /** When a file or a photo of another app came to the phone, or null when nobody knows. */
    private fun came(uri: Uri): Long? = runCatching { if (uri.scheme == "file") uri.path?.let { File(it).lastModified() }?.takeIf { it > 0 } else app.contentResolver.query(uri, null, null, null, null)?.use { c -> if (!c.moveToFirst()) null else listOf("datetaken" to 1L, "last_modified" to 1L, "date_modified" to 1000L).firstNotNullOfOrNull { (n, k) -> c.getColumnIndex(n).takeIf { it >= 0 && !c.isNull(it) }?.let { c.getLong(it) * k }?.takeIf { it > 0 } } } }.getOrNull()

    /** A photo that this app saved itself can always be read again. */
    private fun ours(uri: Uri) = uri.authority == android.provider.MediaStore.AUTHORITY && runCatching { app.contentResolver.query(uri, arrayOf(android.provider.MediaStore.MediaColumns.OWNER_PACKAGE_NAME), null, null, null)?.use { it.moveToFirst() && it.getString(0) == app.packageName } }.getOrNull() == true

    fun close() { job?.cancel(); leaveBehind(); opening = false; saved = null; ideas = emptyList(); idea = -1; looks = emptyMap(); chip.draw(null); recall() }

    override fun onCleared() { original?.close(); chip.close() }

    // ---- suggestions ----

    private suspend fun think(b: Bitmap, apply: Boolean) {
        thinking = true
        try {
            // The finder works on a picture of 640 pixels. Places are kept as shares of the photo.
            find(b)
            val cut = edit.shape.copy(); val l = withContext(Dispatchers.Default) { Finishes.suggest(seen(cut), seenThings(cut)) }
            // Spots are placed on the photo as it was cut when it was judged, but they belong to the photo as it was taken.
            if (!cut.untouched()) original?.let { o -> val w = Warp(cut, o.w, o.h); l.forEach { f -> val s = f.edit.spots.map { it.onto(w) }; f.edit.spots.clear(); f.edit.spots.addAll(s) } }
            ideas = l; if (apply && l.isNotEmpty() && (edit.plain() || film != null && edit.copy().also { it.look = null }.plain())) use(0)
        } finally { thinking = false }
    }

    private suspend fun find(b: Bitmap) { asked = true; val r = small ?: return; val k = minOf(1.0, Finder.SCAN_SIDE / max(r.w, r.h).toDouble()); val l = finder(b)?.things?.map { Thing(it.name, it.sure, it.box.scaled(1 / (r.w * k), 1 / (r.h * k))) } ?: emptyList(); if (small === r) things = l }
    private var asked = false
    /** Looks for people and things in a photo that was opened again, where no suggestion was needed. */
    fun lookForThings() { val b = table ?: return; if (!asked) viewModelScope.launch { find(b) } }

    /** The small picture as it is cut now, which is what a suggestion should judge. */
    private fun seen(at: Shape): Rgb { val s = small!!; return if (at.untouched()) s else cut(s, Warp(at, s.w, s.h)) }

    private fun seenThings(at: Shape): List<Thing> { val o = original ?: return things; if (at.untouched()) return things; val w = Warp(at, o.w, o.h); return things.map { t -> val c = listOf(w.output(t.box.x0, t.box.y0), w.output(t.box.x1, t.box.y0), w.output(t.box.x1, t.box.y1), w.output(t.box.x0, t.box.y1)); Thing(t.name, t.sure, Box(c.minOf { it[0] }, c.minOf { it[1] }, c.maxOf { it[0] }, c.maxOf { it[1] })) } }

    private var lastIdea = -1
    /** The look that the camera was set to. Then the look stays as it is, or as the person changed it, whatever the idea is. */
    private var film: String? = null
    private fun blend(f: Finish, share: Float) = edit.copy().also { it.takeIdea(f.edit, share); if (film != null) { it.look = edit.look; it.lookStrength = edit.lookStrength } }
    /** Keeps the chosen spot chosen when the spots have moved up or down in the list. */
    private fun follow(was: Edit) { val s = was.spots.getOrNull(chosen); val now = edit.spots; chosen = if (s == null) -1 else if (now.getOrNull(chosen) == s) chosen else now.indexOf(s).takeIf { it >= 0 } ?: if (now.size == was.spots.size && now[chosen].kind == s.kind) chosen else -1 }
    fun use(i: Int) { val f = ideas.getOrNull(i) ?: return; if (saving != null) return; idea = i; lastIdea = i; strength = 100f; val was = edit; put(blend(f, 1f)); follow(was); settle() }
    fun nextIdea() { if (ideas.isNotEmpty()) use((lastIdea + 1) % ideas.size) }
    fun howMuch(v: Float) { val f = ideas.getOrNull(idea) ?: return; if (saving != null) return; strength = v; val was = edit; put(blend(f, v / 100)); follow(was) }

    // ---- changing ----

    /** Changes the edit at once. One step for undo is made by [settle], when the finger lifts. */
    fun change(what: (Edit) -> Unit) {
        if (saving != null) return
        val e = edit.copy(); what(e); if (idea >= 0 && (!e.sameFinish(edit) || e.made() != edit.made())) idea = -1                 // from here on it is the person's own finish
        put(e)
    }
    private fun put(e: Edit) { saved = null; redrawMasks(edit, e); remend(edit, e); reglow(e); edit = e }
    /** Takes back what a finger did that turned out to be the first of two. */
    fun drop() { past.getOrNull(at)?.let { put(it.edit); idea = it.idea; strength = it.strength } }

    fun settle() {
        if (edit == past.getOrNull(at)?.edit) { past[at] = Step(edit, idea, strength); return }
        while (past.size > at + 1) past.removeAt(past.size - 1)
        past.add(Step(edit, idea, strength)); if (past.size > 80) past.removeAt(0); at = past.size - 1; steps = past.size
    }
    fun undo() { if (canUndo) go(at - 1) }
    fun redo() { if (canRedo) go(at + 1) }
    private fun go(i: Int) { if (saving != null) return; val p = past[i]; val e = p.edit; val was = edit; put(e); follow(was); at = i; idea = p.idea; strength = p.strength; if (repair >= e.repairs.size) repair = -1 }

    fun startOver() { lastIdea = -1; change { val c = Edit(); it.takeFinish(c, 1f); it.shape = Shape(); it.spots.clear(); it.repairs.clear(); it.print = Print() }; settle() }

    /** Light, colour and detail taken along to another photo. */
    var copied by mutableStateOf<Edit?>(null); private set
    fun copyFinish() { copied = Edit().also { it.takeFinish(edit, 1f); it.print = edit.print.copy() }; message = "Copied. Open another photo and choose Use the copied finish." }
    fun useCopied() { val c = copied ?: return; change { it.takeFinish(c, 1f); it.spots.removeIf { s -> s.made }; it.print = c.print.copy() }; chosen = -1; settle() }

    /** How strong each colour was before all but one were taken out. */
    private var strengths: FloatArray? = null
    /** Leaves only this colour in the photo, or brings the others back the way they were. */
    fun only(band: Int) {
        val on = edit.only(); if (on < 0) strengths = FloatArray(edit.bands.size) { edit.bands[it][1] }
        change { e -> e.only(band); if (on == band) strengths?.forEachIndexed { i, v -> e.bands[i][1] = v } }; settle()
    }

    // ---- numbers for drawing ----

    fun plan(e: Edit): Plan? { val o = original ?: return null; val m = maps ?: return null; return Plan(e, store.cube(e.look), m.air, o.w.toDouble() / o.h, if (Bloom.wanted(e)) bloom else null) }

    /** The light that spills over from bright places. It is made beside the drawing because it takes a moment, and until the newest is ready the one before is shown. */
    var bloom by mutableStateOf<Bloom?>(null); private set
    private var wanted: Bloom.Kind? = null; private var glowing: Job? = null
    private fun glow(e: Edit): Bloom.Kind? { val o = original ?: return null; return if (Bloom.wanted(e)) Bloom.Kind(e, Warp(e.shape, o.w, o.h)) else null }
    private fun reglow(e: Edit) {
        val k = glow(e) ?: return; wanted = k; if (bloom?.kind == k || glowing?.isActive == true) return
        glowing = viewModelScope.launch { while (true) { val q = wanted ?: break; val s = small ?: break; if (bloom?.kind == q) break; val b = withContext(Dispatchers.Default) { Bloom(s, q) }; if (small === s) bloom = b } }
    }

    /** When the photo was taken, the way a photo writes it down, or null when nothing says so. */
    var taken by mutableStateOf<String?>(null); private set

    private fun redrawMasks(was: Edit?, now: Edit) {
        val o = original ?: return; val photo = small ?: return; val s = Masks.size(o.w, o.h)
        now.spots.forEachIndexed { i, p -> if (p.drawn() && (was == null || !p.sameMask(was.spots.getOrNull(i)) || p.soft != was.spots.getOrNull(i)?.soft)) synchronized(waiting) { waiting[i] = Wanted(photo, p, s[0], s[1]) } }
        synchronized(waiting) { if (waiting.isEmpty() || busy) return; busy = true }
        drawing = viewModelScope.launch(Dispatchers.Default) {
            while (true) {
                val (i, q) = synchronized(waiting) { val n = waiting.entries.firstOrNull()?.toPair(); if (n == null) busy = false else waiting.remove(n.first); n } ?: break
                // Another photo may have been opened in the meantime.
                if (small === q.photo) try { val m = maskFor(q); if (small === q.photo) chip.mask(i, q.w, q.h, m) } catch (e: Exception) { Log.e(ShotModel.TAG, "mask", e) }
            }
        }
    }
    /** Masks that still have to be drawn, only the newest of each. */
    private class Wanted(val photo: Rgb, val spot: Spot, val w: Int, val h: Int)
    private val waiting = LinkedHashMap<Int, Wanted>(); private var drawing: Job? = null; private var busy = false
    /** Outlines are looked for once, since that takes a moment. */
    private val cutouts = java.util.concurrent.ConcurrentHashMap<Pair<Rgb, String>, ByteArray>()
    /** Everything under the newest stroke, so that a long painting doesn't get slower and slower. */
    private class Under(val of: Wanted, val head: List<Spot.Stroke>, val mask: ByteArray)
    @Volatile private var under: Under? = null
    private fun maskFor(q: Wanted): ByteArray {
        val p = q.spot; val b = p.box; val n = p.strokes.size
        val start = if (p.kind == Spot.Kind.SUBJECT && b != null) cutouts.getOrPut(q.photo to b.joinToString()) { Cutout.mask(q.photo, Box(b[0].toDouble(), b[1].toDouble(), b[2].toDouble(), b[3].toDouble()), q.w, q.h) } else null
        if (n < 2) return Masks.strokes(p.strokes, q.w, q.h, p.soft, start)
        val head = p.strokes.subList(0, n - 1); val u = under
        val base = if (u != null && u.of.photo === q.photo && u.of.spot.soft == p.soft && u.of.spot.kind == p.kind && java.util.Arrays.equals(u.of.spot.box, b) && u.head == head) u.mask else Masks.strokes(head, q.w, q.h, p.soft, start).also { under = Under(q, head, it) }
        return base.clone().also { Masks.stroke(p.strokes[n - 1], q.w, q.h, p.soft, it) }
    }

    // ---- spots ----

    /** Which spot is being worked on, or -1. */
    var chosen by mutableIntStateOf(-1)

    /** Adds a spot in the middle of what can be seen. @param x place in the photo as it was taken, 0 to 1 */
    fun addSpot(kind: Spot.Kind, x: Float, y: Float, wide: Float, box: Box? = null) {
        if (edit.spots.size >= Spot.MOST) { message = "This photo already has ${Spot.MOST} spots, and that's the most it can have."; return }
        val s = Spot().also { it.kind = kind; it.x = x; it.y = y; it.rx = wide * .22f; it.ry = wide * .22f; it.x2 = x; it.y2 = y }
        val o = original ?: return; val long = max(o.w, o.h).toFloat()
        if (kind == Spot.Kind.LINE) { val g = wide * .16f * long / o.h; s.y = (y - g).coerceIn(0f, 1f); s.y2 = (y + g).coerceIn(0f, 1f) }
        if (kind == Spot.Kind.POINT) s.colour = colourAt(x, y)
        if (kind == Spot.Kind.BRUSH) s.soft = .7f
        if (kind == Spot.Kind.SUBJECT && box != null) { s.soft = .5f; s.box = floatArrayOf(box.x0.toFloat(), box.y0.toFloat(), box.x1.toFloat(), box.y1.toFloat()); s.x = box.cx().toFloat(); s.y = box.cy().toFloat() }
        change { it.spots.add(s) }; settle(); chosen = edit.spots.size - 1
    }
    fun spot(what: (Spot) -> Unit) { val i = chosen; if (i in edit.spots.indices) change { val s = it.spots[i]; what(s); if (s != edit.spots[i]) s.made = false } }
    fun removeSpot() { val i = chosen; if (i in edit.spots.indices) { chosen = -1; change { it.spots.removeAt(i) }; settle() } }

    /** The average colour around a place, the way a colour point compares it. */
    fun colourAt(x: Float, y: Float): FloatArray {
        val s = small ?: return floatArrayOf(.5f, 0f, 0f); val o = FloatArray(3); val c = FloatArray(3); val cx = (x * s.w).toInt(); val cy = (y * s.h).toInt(); var n = 0
        for (j in cy - 3..cy + 3) for (i in cx - 3..cx + 3) if (i in 0 until s.w && j in 0 until s.h) { val k = (j * s.w + i) * 3; for (q in 0..2) c[q] += Colour.toLinear((s.px[k + q].toInt() and 255) / 255f); n++ }
        if (n > 0) Colour.toLab(c[0] / n, c[1] / n, c[2] / n, o); return o
    }

    // ---- repairs ----

    /** Which repair was made or tapped last, or -1. */
    var repair by mutableIntStateOf(-1)
    private var tries = 0; private var mending: Job? = null; private var toMend: List<Repair>? = null

    /** @param r radius as a share of the longer side */
    fun addRepair(x: Float, y: Float, r: Float) {
        val s = small ?: return; if (edit.repairs.size >= 60) { message = "That's as many repairs as one photo can have."; return }
        val f = Heal.find(s, x, y, r, edit.repairs, 0) ?: run { message = "There's no room next to it to copy from. Try a smaller size."; return }
        tries = 0; change { it.repairs.add(Repair(x, y, r, f[0], f[1])) }; settle(); repair = edit.repairs.size - 1
    }
    fun otherPatch() { val i = repair; val q = edit.repairs.getOrNull(i) ?: return; val s = small ?: return; val f = Heal.find(s, q.x, q.y, q.r, edit.repairs - q, ++tries) ?: return; change { it.repairs[i] = Repair(q.x, q.y, q.r, f[0], f[1]) }; settle() }
    fun removeRepair() { val i = repair; if (i in edit.repairs.indices) { repair = -1; change { it.repairs.removeAt(i) }; settle() } }

    private fun remend(was: Edit?, now: Edit) {
        if (was != null && was.repairs == now.repairs || was == null && now.repairs.isEmpty()) return
        toMend = now.repairs.toList(); if (table == null || mending?.isActive == true) return
        mending = viewModelScope.launch {
            while (true) { val l = toMend ?: break; toMend = null; val b = table ?: break; val m = withContext(Dispatchers.Default) { if (l.isEmpty()) null else Mender.of(l, b.width, b.height) { r -> Bitmap.createBitmap(b, r.left, r.top, r.width(), r.height()) }.mend(b.copy(Bitmap.Config.ARGB_8888, true), Rect(0, 0, b.width, b.height)) }; if (table === b) chip.mended(m) }
        }
    }

    /** Fetches a sharper piece for a close look. */
    private var closer: Job? = null
    fun lookClosely(part: Box?) {
        closer?.cancel(); val o = original ?: return
        if (part == null) { chip.near(null, null); return }
        closer = viewModelScope.launch {
            delay(180); val r = Rect((part.x0 * o.w).toInt() - 8, (part.y0 * o.h).toInt() - 8, (part.x1 * o.w).toInt() + 8, (part.y1 * o.h).toInt() + 8); if (!r.intersect(0, 0, o.w, o.h) || r.width().toLong() * r.height() > 9_000_000 || max(r.width(), r.height()) > chip.most) return@launch
            val l = edit.repairs.toList(); val b = withContext(Dispatchers.IO) { runCatching { val p = o.part(r); if (l.isEmpty()) p else Mender.of(l, o.w, o.h) { q -> o.part(q) }.mend(p, r) }.getOrNull() } ?: return@launch
            chip.near(b, Box(r.left / o.w.toDouble(), r.top / o.h.toDouble(), r.right / o.w.toDouble(), r.bottom / o.h.toDouble()))
        }
    }

    // ---- the cut ----

    var looking by mutableStateOf(false); private set
    private var frames: List<Box> = emptyList(); private var frame = -1; private var framesFor: Shape? = null

    /** Lets the finder choose the cut. Each further tap shows its next idea. */
    fun findFrame() {
        val s = small ?: return; val o = original ?: return; if (looking) return
        looking = true
        viewModelScope.launch {
            try {
                val now = edit.shape.copy().also { it.crop = Box(0.0, 0.0, 1.0, 1.0) }
                if (now != framesFor) {
                    val t = withContext(Dispatchers.Default) { cut(s, Warp(now, s.w, s.h)) }; val b = withContext(Dispatchers.Default) { picture(t) }
                    val l = finder(b)?.ideas?.map { it.frame.scaled(1.0 / t.w, 1.0 / t.h) } ?: emptyList(); if (small !== s) return@launch
                    frames = l; framesFor = now; frame = -1
                }
                if (frames.isEmpty()) { message = "I couldn't find a frame in this one."; return@launch }
                frame = (frame + 1) % frames.size; change { it.shape.crop = Warp.fit(it.shape, frames[frame], o.w, o.h) }; settle()
            } finally { looking = false }
        }
    }

    // ---- looks ----

    /** Small pictures of this photo in every look. */
    fun showLooks() {
        val s = small ?: return
        viewModelScope.launch(Dispatchers.Default) {
            val t = seen(edit.shape).fit(150); val out = LinkedHashMap<String, Bitmap>(); val l = store.loaded(); val c = FloatArray(4)
            for (k in listOf("") + l + Looks.ALL.map { it.id }) {
                val q = if (k.isEmpty()) null else store.cube(k) ?: continue; val px = IntArray(t.w * t.h)
                for (i in px.indices) { val r = (t.px[i * 3].toInt() and 255) / 255f; val g = (t.px[i * 3 + 1].toInt() and 255) / 255f; val b = (t.px[i * 3 + 2].toInt() and 255) / 255f; if (q == null) { c[0] = r; c[1] = g; c[2] = b } else q.at(r, g, b, c); px[i] = (255 shl 24) or ((c[0] * 255 + .5f).toInt() shl 16) or ((c[1] * 255 + .5f).toInt() shl 8) or (c[2] * 255 + .5f).toInt() }
                out[k] = Bitmap.createBitmap(px, t.w, t.h, Bitmap.Config.ARGB_8888)
            }
            withContext(Dispatchers.Main) { if (small === s) { looks = out; loaded = l } }
        }
    }
    fun loadLook(uri: Uri) {
        val o = original; viewModelScope.launch {
            try { val k = withContext(Dispatchers.IO) { store.load(uri) }; if (original === o) { change { it.look = k; it.lookStrength = 100f }; settle(); showLooks() } } catch (e: Exception) { message = e.message ?: "That look couldn't be read." }
        }
    }

    // ---- saving ----

    /** @param over replace the copy that this finish was saved to before, never the photo itself */
    fun save(over: Boolean = false) {
        val o = original ?: return; if (saving != null || opening) return
        val e = edit.copy(); val m = maps ?: return; val s = small ?: return; val which = id; val before = kept?.copy; saving = 0f; saved = null
        viewModelScope.launch {
            try {
                drawing?.join()
                val (k, remembered) = withContext(Dispatchers.IO) {
                    // A copy that another finish started from has to stay.
                    val old = if (over && before != null && store.all().none { number(it.photo) == number(before) }) before else null
                    val w = Warp(e.shape, o.w, o.h); val g = glow(e); val p = Plan(e, store.cube(e.look), m.air, o.w.toDouble() / o.h, if (g == null) null else bloom?.takeIf { it.kind == g } ?: Bloom(s, g)); val stamp = taken?.takeIf { e.print.date }?.let { Print.Stamp(it, w.outW(), w.outH()) }; o.hold()
                    val u = try { Pictures.finished(app, old) { out -> chip.save(o, p, w, Mender.of(e.repairs, o.w, o.h, all = true) { q -> o.part(q) }, e.print, stamp, out) { f -> saving = f } } } finally { o.letGo() }
                    val t = runCatching { Pictures.scaled(Pictures.open(app, u, 480), 320) }.getOrNull(); val k = Kept(which, o.uri, turn, u, System.currentTimeMillis()); k to runCatching { store.keep(k, e, t) }.isSuccess
                }
                kept = k; clean = e; saved = k.copy; withContext(Dispatchers.IO) { store.dropDraft(which) }; recall()
                if (!remembered) message = "The copy is saved. There was no room to remember how it was made, so it can't be changed later."
            } catch (x: kotlinx.coroutines.CancellationException) { throw x } catch (x: Exception) { Log.e(ShotModel.TAG, "save", x); message = "The copy wasn't saved: ${x.message ?: "no reason given"}" } catch (x: OutOfMemoryError) { message = "The photo was too big for this phone's memory." } finally { saving = null }
        }
    }
    /** The number of a photo in the gallery, however the app that chose it writes it down. */
    private fun number(u: Uri) = u.lastPathSegment?.substringAfterLast(':')
    val savedBefore get() = kept?.copy != null

    fun forget(k: Kept) { viewModelScope.launch { withContext(Dispatchers.IO) { store.forget(k.id) }; recall() } }

    /** Draws a test picture on the chip and by plain arithmetic, and says how far apart they are. */
    suspend fun chipCheck(b: Bitmap): String = withContext(Dispatchers.Default) {
        val s = Pictures.scaled(b, 320); val r = Pictures.rgb(s); val m = Maps(r); val e = Edit(); e.set(Dial.EXPOSURE, 25.0).set(Dial.SHADOWS, 60.0).set(Dial.HIGHLIGHTS, -50.0).set(Dial.WARMTH, 30.0).set(Dial.VIBRANCE, 40.0).set(Dial.CLARITY, 40.0); e.grade[0] = floatArrayOf(230f, 40f, 0f); e.set(Dial.GLOW, 40.0); e.bands[3][0] = 40f; e.look = "latesun"
        val w = Warp(e.shape, r.w, r.h); val p = Plan(e, store.cube(e.look), m.air, r.w.toDouble() / r.h, Bloom(r, Bloom.Kind(e, w))); val t = System.nanoTime()
        val a = try { chip.tryOut(s, m, p, w) } catch (x: Exception) { return@withContext "Editing: failed, ${x.message}" }; val ms = (System.nanoTime() - t) / 1_000_000; val c = Develop.picture(r, p, m, w); var worst = 0; var sum = 0L
        for (i in 0 until r.w * r.h) for (k in 0..2) { val d = kotlin.math.abs((a[i * 4 + k].toInt() and 255) - (c.px[i * 3 + k].toInt() and 255)); worst = max(worst, d); sum += d }
        "Editing: ${chip.about}\nColour check: at most $worst of 255 off, ${"%.2f".format(java.util.Locale.ROOT, sum / (r.w * r.h * 3.0))} on average, $ms ms"
    }

    companion object {
        /** Longer side of the picture on the table, in pixels. */
        const val SHOWN = 2048

        fun picture(t: Rgb): Bitmap { val px = IntArray(t.w * t.h) { i -> (255 shl 24) or ((t.px[i * 3].toInt() and 255) shl 16) or ((t.px[i * 3 + 1].toInt() and 255) shl 8) or (t.px[i * 3 + 2].toInt() and 255) }; return Bitmap.createBitmap(px, t.w, t.h, Bitmap.Config.ARGB_8888) }

        /** A small picture as the shape cuts and turns it. */
        fun cut(s: Rgb, w: Warp): Rgb {
            val ow = w.outW(); val oh = w.outH(); val o = ByteArray(ow * oh * 3)
            for (y in 0 until oh) for (x in 0 until ow) { val q = w.source((x + .5) / ow, (y + .5) / oh); val i = ((q[1] * s.h).toInt().coerceIn(0, s.h - 1) * s.w + (q[0] * s.w).toInt().coerceIn(0, s.w - 1)) * 3; val j = (y * ow + x) * 3; o[j] = s.px[i]; o[j + 1] = s.px[i + 1]; o[j + 2] = s.px[i + 2] }
            return Rgb(ow, oh, o)
        }
    }
}
