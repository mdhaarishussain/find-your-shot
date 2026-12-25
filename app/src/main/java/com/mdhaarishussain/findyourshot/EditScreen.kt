package com.mdhaarishussain.findyourshot

import android.graphics.SurfaceTexture
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.viewinterop.AndroidView
import com.mdhaarishussain.findyourshot.core.Box as Part
import com.mdhaarishussain.findyourshot.core.edit.Colour
import com.mdhaarishussain.findyourshot.core.edit.Curve
import com.mdhaarishussain.findyourshot.core.edit.Dial
import com.mdhaarishussain.findyourshot.core.edit.Edit
import com.mdhaarishussain.findyourshot.core.edit.Guides
import com.mdhaarishussain.findyourshot.core.edit.Looks
import com.mdhaarishussain.findyourshot.core.edit.Print
import com.mdhaarishussain.findyourshot.core.edit.Warp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private enum class Tab(val label: String, @DrawableRes val icon: Int) { Finish("Finish", R.drawable.ic_finish), Crop("Crop", R.drawable.ic_crop), Light("Light", R.drawable.ic_light), Colour("Colour", R.drawable.ic_colour), Look("Looks", R.drawable.ic_look), Glow("Glow", R.drawable.ic_glow), Spots("Spots", R.drawable.ic_spot), Repair("Repair", R.drawable.ic_repair), Detail("Detail", R.drawable.ic_detail), Print("Print", R.drawable.ic_print) }

/** Where the finished photo lies on the screen, with the paper around it, and which part of it can be seen. @param paper the paper on each side, as shares of the photo's width and height */
class Lay(view: IntSize, aspect: Double, zoom: Float, pan: Offset, room: Float, paper: FloatArray = FloatArray(4)) {
    val rect: Rect; val sheet: Rect; val seen: Part; val target: android.graphics.Rect
    init {
        val w = max(1f, view.width - room * 2); val h = max(1f, view.height - room * 2); val along = 1 + paper[0] + paper[2]; val down = 1 + paper[1] + paper[3]; val k = min(w / (aspect.toFloat() * along), h / down); val pw = k * aspect.toFloat() * zoom; val ph = k * zoom; val c = Offset(view.width / 2f, view.height / 2f) + pan
        sheet = Rect(c.x - pw * along / 2, c.y - ph * down / 2, c.x + pw * along / 2, c.y + ph * down / 2); rect = Rect(sheet.left + pw * paper[0], sheet.top + ph * paper[1], sheet.left + pw * (paper[0] + 1), sheet.top + ph * (paper[1] + 1))
        target = android.graphics.Rect(max(0f, rect.left).roundToInt(), max(0f, rect.top).roundToInt(), min(view.width.toFloat(), rect.right).roundToInt(), min(view.height.toFloat(), rect.bottom).roundToInt())
        seen = Part(((target.left - rect.left) / pw).toDouble(), ((target.top - rect.top) / ph).toDouble(), ((target.right - rect.left) / pw).toDouble(), ((target.bottom - rect.top) / ph).toDouble())
    }
    /** Screen to photo, 0 to 1, and back. */
    fun photo(p: Offset) = Offset((p.x - rect.left) / rect.width, (p.y - rect.top) / rect.height)
    fun screen(x: Double, y: Double) = Offset((rect.left + x * rect.width).toFloat(), (rect.top + y * rect.height).toFloat())
}

@Composable
fun EditScreen(m: EditModel, onClose: () -> Unit) {
    val o = m.original
    if (o == null || m.opening) { Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding(), Arrangement.Center, Alignment.CenterHorizontally) { CircularProgressIndicator(); Spacer(Modifier.height(20.dp)); Text("Opening the photo") }; return }
    // Each photo starts on its suggestion. One that the phone stopped in the background comes back where it was left.
    val which = o.uri.toString(); var tab by rememberSaveable(which) { mutableStateOf(Tab.Finish) }; var tools by rememberSaveable(which) { mutableStateOf(false) }; var leaving by remember { mutableStateOf(false) }; var comparing by remember { mutableStateOf(false) }
    var zoom by remember(o) { mutableFloatStateOf(1f) }; var pan by remember(o) { mutableStateOf(Offset.Zero) }; var size by remember { mutableStateOf(IntSize.Zero) }; var held by remember { mutableStateOf<String?>(null) }; var shows by remember(o) { mutableStateOf(false) }
    var guide by rememberSaveable { mutableStateOf(Guides.Kind.THIRDS) }; var guideTurn by rememberSaveable { mutableIntStateOf(0) }; var ratio by remember(o) { mutableIntStateOf(0) }
    val e = m.edit; val cropping = tools && tab == Tab.Crop
    LaunchedEffect(cropping) { zoom = 1f; pan = Offset.Zero }
    fun leave() { if (m.saving != null) return; if (m.unsaved) leaving = true else onClose() }
    BackHandler { when { m.saved != null -> onClose(); tools -> { tools = false; tab = Tab.Finish }; else -> leave() } }

    val hand = rememberHand(o)
    // What is drawn: the edit as it is, or the photo as it was in the same cut while comparing.
    val shown = if (comparing) remember(e) { e.copy().also { it.takeFinish(Edit(), 1f); it.spots.clear(); it.repairs.clear(); it.print.date = false } } else e
    val warp = remember(shown.shape, cropping, o) { if (cropping) Warp(shown.shape, Part(0.0, 0.0, 1.0, 1.0), o.w, o.h) else Warp(shown.shape, o.w, o.h) }
    val plan = remember(shown, o, m.bloom) { m.plan(shown) }; val density = androidx.compose.ui.platform.LocalDensity.current; val room = with(density) { (if (cropping) 22.dp else if (e.print.paper != Print.Paper.NONE) 12.dp else 0.dp).toPx() }
    val paper = remember(warp, shown.print, cropping) { if (cropping) FloatArray(4) else shown.print.margins(warp.outW(), warp.outH()).let { floatArrayOf(it[0].toFloat() / warp.outW(), it[1].toFloat() / warp.outH(), it[2].toFloat() / warp.outW(), it[3].toFloat() / warp.outH()) } }
    val lay = remember(size, warp, zoom, pan, room, paper) { Lay(size, warp.outW().toDouble() / warp.outH(), zoom, pan, room, paper) }
    SideEffect { if (plan != null && size.width > 0) m.chip.draw(Chip.Wish(plan, warp, lay.seen, lay.target, if (tools && tab == Tab.Spots && !comparing) hand.shows(m) else -1, !comparing)) }
    // Zoomed in further than the picture on the table can show, a sharper piece is fetched.
    val close = zoom > 1.05f && lay.rect.width * 1.1f > EditModel.SHOWN * (warp.outW().toFloat() / max(o.w, o.h))
    LaunchedEffect(close, lay, o, e.repairs) { m.lookClosely(if (close) warp.needs(lay.seen.x0, lay.seen.y0, lay.seen.x1, lay.seen.y1) else null) }

    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
        val panel = (maxHeight * .27f).coerceIn(178.dp, 212.dp)
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(::leave) { Glyph(R.drawable.ic_close, "Close") }
                IconButton(m::undo, enabled = m.canUndo && m.saving == null) { Glyph(R.drawable.ic_undo, "Undo") }; IconButton(m::redo, enabled = m.canRedo && m.saving == null) { Glyph(R.drawable.ic_redo, "Redo") }
                Hold(R.drawable.ic_compare, "Hold to see the photo as it was") { comparing = it }
                Spacer(Modifier.weight(1f))
                More(m)
                if (tools) Button({ m.save(m.savedBefore) }, Modifier.height(40.dp).padding(end = 8.dp), enabled = m.saving == null && m.saved == null, contentPadding = PaddingValues(horizontal = 18.dp)) { Text("Save") }
            }
            Box(Modifier.fillMaxWidth().weight(1f).padding(horizontal = if (cropping) 0.dp else 6.dp).clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainerLowest).onSizeChanged { size = it }) {
                Picture(m.chip) { shows = true }
                val trouble = m.chip.trouble
                if (trouble != null) Text(trouble, Modifier.align(Alignment.Center).padding(32.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                else if (!cropping && shows && !shown.print.untouched()) PrintLayer(shown.print, lay, zoom, if (shown.print.date) m.taken else null)
                if (trouble == null && !shows) CircularProgressIndicator(Modifier.align(Alignment.Center).semantics { contentDescription = "Drawing the photo" })
                if (cropping && m.saving == null && m.saved == null) CropLayer(m, o, lay, guide, guideTurn, RATIOS[ratio])
                else {
                    val tool = if (!tools || comparing || m.saving != null || m.saved != null) null else if (tab == Tab.Spots) SpotTool(m, hand, o, warp, lay, density.density) else if (tab == Tab.Repair) RepairTool(m, hand, o, warp, lay, density.density) else null
                    Touch(lay, zoom, pan, size, { z, p -> zoom = z; pan = p }, tool) { comparing = it }
                    if (tool != null) ToolLayer(tool)
                }
                if (comparing) Note("As it was", Modifier.align(Alignment.TopCenter)) else held?.let { Note(it, Modifier.align(Alignment.TopCenter)) }
                if (m.thinking && !tools) Note("Looking at the photo", Modifier.align(Alignment.TopCenter))
            }
            val saved = m.saved; val saving = m.saving
            when {
                saved != null -> SavedPanel(m, saved, Modifier.height(max(panel + 8.dp, 224.dp)), onClose)
                saving != null -> Column(Modifier.fillMaxWidth().height(if (tools) panel + 60.dp else max(panel + 8.dp, 224.dp)).padding(horizontal = 20.dp, vertical = 14.dp), Arrangement.SpaceBetween) { Lines("Saving your copy", if (o.reduced) "At ${warpSize(e, o)}. This kind of file can't be saved larger here." else "At full size, ${warpSize(e, o)}."); LinearProgressIndicator({ saving }, Modifier.fillMaxWidth()); Spacer(Modifier.height(8.dp)) }
                !tools -> FinishPanel(m, Modifier.height(max(panel + 8.dp, 224.dp))) { tools = true; tab = Tab.Light }
                else -> {
                    Box(Modifier.fillMaxWidth().height(panel).padding(horizontal = 16.dp)) {
                        val hold: (String?) -> Unit = { held = it }
                        when (tab) {
                            Tab.Crop -> CropPanel(m, o, guide, { if (it == guide && it == Guides.Kind.SPIRAL) guideTurn = (guideTurn + 1) % 4; guide = it }, ratio) { ratio = it }
                            Tab.Light -> LightPanel(m, hold)
                            Tab.Colour -> ColourPanel(m, hold)
                            Tab.Look -> LookPanel(m)
                            Tab.Glow -> GlowPanel(m, hold)
                            Tab.Print -> PrintPanel(m)
                            Tab.Detail -> Dials(m, DETAIL, hold)
                            Tab.Spots -> SpotPanel(m, hand, o, warp, lay, hold)
                            Tab.Repair -> RepairPanel(m, hand, zoom)
                            Tab.Finish -> {}
                        }
                    }
                    Tabs(tab) { if (it == Tab.Finish) { tools = false }; tab = it }
                }
            }
        }
    }
    if (leaving) AlertDialog({ leaving = false }, { Button({ leaving = false; m.save(m.savedBefore) }) { Text("Save a copy") } }, dismissButton = { TextButton({ leaving = false; onClose() }) { Text("Leave without saving") } }, title = { Text("Keep this finish?") }, text = { Text("Your photo itself stays as it is either way.") })
}

private fun warpSize(e: Edit, o: Original): String { val w = Warp(e.shape, o.w, o.h); val p = e.print.margins(w.outW(), w.outH()); return "${w.outW() + p[0] + p[2]} by ${w.outH() + p[1] + p[3]} pixels" }

// ---------------------------------------------------------------- the picture

@Composable
private fun Picture(chip: Chip, onShown: () -> Unit) { val shown by rememberUpdatedState(onShown); AndroidView({ c ->
    TextureView(c).apply {
        isOpaque = true; contentDescription = "Your photo, finished"
        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            private var s: Surface? = null
            override fun onSurfaceTextureAvailable(t: SurfaceTexture, w: Int, h: Int) { s = Surface(t); chip.window(s, h) }
            override fun onSurfaceTextureSizeChanged(t: SurfaceTexture, w: Int, h: Int) { chip.window(s, h) }
            override fun onSurfaceTextureDestroyed(t: SurfaceTexture): Boolean { val old = s; s = null; chip.window(null, 0) { old?.release(); t.release() }; return false }
            override fun onSurfaceTextureUpdated(t: SurfaceTexture) = shown()
        }
    }
}, Modifier.fillMaxSize()) }

/** Two fingers zoom and move the photo, a double tap looks closely, and a resting finger shows the photo as it was. */
@Composable
private fun Touch(lay: Lay, zoom: Float, pan: Offset, size: IntSize, move: (Float, Offset) -> Unit, tool: Tool?, compare: (Boolean) -> Unit) {
    val with by rememberUpdatedState(tool)
    val l by rememberUpdatedState(lay); val z by rememberUpdatedState(zoom); val p by rememberUpdatedState(pan); val s by rememberUpdatedState(size); val go by rememberUpdatedState(move); val show by rememberUpdatedState(compare)
    fun set(nz: Float, np: Offset) { val k = nz.coerceIn(1f, 12f); val w = l.sheet.width / z * k; val h = l.sheet.height / z * k; val mx = max(0f, (w - s.width) / 2); val my = max(0f, (h - s.height) / 2); go(k, Offset(np.x.coerceIn(-mx, mx), np.y.coerceIn(-my, my))) }
    Box(Modifier.fillMaxSize().pointerInput(Unit) {
        var last = 0L; var lastAt = Offset.Zero
        awaitEachGesture {
            val d = awaitFirstDown(); var moved = false; var many = false; val t = with
            if (t != null) {                                                                          // one finger works with the tool, two always move the photo
                var at = d.position
                while (true) { val ev = awaitPointerEvent(); if (ev.changes.count { it.pressed } > 1) { many = true; break }; val c = ev.changes.firstOrNull { it.id == d.id } ?: return@awaitEachGesture; if (!c.pressed) { c.consume(); t.tap(d.position); return@awaitEachGesture }; at = c.position; if ((at - d.position).getDistance() > viewConfiguration.touchSlop) break }
                if (!many && t.start(d.position)) {
                    var quit = false                                                                 // a second finger right after the first means that the photo should move
                    try {
                        t.move(at)
                        while (true) { val ev = awaitPointerEvent(); if (ev.changes.count { it.pressed } > 1) { quit = ev.changes.maxOf { it.uptimeMillis } - d.uptimeMillis < 250; many = true; break }; val c = ev.changes.firstOrNull { it.id == d.id }; if (c == null || !c.pressed) return@awaitEachGesture; if (c.positionChanged()) { c.historical.forEach { h -> t.move(h.position) }; t.move(c.position); c.consume() } }
                    } finally { if (quit) t.drop() else t.end() }
                }
            }
            val quick = if (t != null) true else withTimeoutOrNull(260) {
                while (true) { val ev = awaitPointerEvent(); if (ev.changes.size > 1) { many = true; break }; val c = ev.changes[0]; if (!c.pressed) break; if ((c.position - d.position).getDistance() > viewConfiguration.touchSlop) { moved = true; break } }
                true
            }
            if (quick == null) {                                                                    // resting: show the photo as it was
                try { show(true); while (true) { val ev = awaitPointerEvent(); ev.changes.forEach { it.consume() }; if (ev.changes.size > 1) { many = true; break }; if (ev.changes.none { it.pressed }) break } } finally { show(false) }; if (!many) return@awaitEachGesture
            }
            if (!moved && !many) {
                val now = d.uptimeMillis; if (now - last < 320 && (d.position - lastAt).getDistance() < 80) { last = 0; if (z > 1.05f) go(1f, Offset.Zero) else { val c = Offset(s.width / 2f, s.height / 2f); set(3f, (c - d.position) * 2f + Offset.Zero) } } else { last = now; lastAt = d.position }; return@awaitEachGesture
            }
            while (true) {
                val ev = awaitPointerEvent(); if (ev.changes.none { it.pressed }) break
                val by = ev.calculateZoom(); val mv = ev.calculatePan(); val c = ev.calculateCentroid(useCurrent = false)
                if (by != 1f || mv != Offset.Zero) { val mid = Offset(s.width / 2f, s.height / 2f); val nz = (z * by).coerceIn(1f, 12f); val k = nz / z; val from = if (c == Offset.Unspecified) Offset.Zero else c - mid; set(nz, from + (p - from) * k + mv) }
                ev.changes.forEach { if (it.positionChanged()) it.consume() }
            }
        }
    })
}

@Composable
private fun Note(text: String, modifier: Modifier) = Surface(modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }, shape = CircleShape, color = Color(0xD9181915), contentColor = Color.White) { Text(text, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.titleSmall) }

@Composable
private fun Hold(@DrawableRes id: Int, says: String, on: (Boolean) -> Unit) {
    val set by rememberUpdatedState(on)
    Box(Modifier.size(48.dp).clip(CircleShape).pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume(); try { set(true); while (true) { val ev = awaitPointerEvent(); ev.changes.forEach { it.consume() }; if (ev.changes.none { it.pressed }) break } } finally { set(false) } } }.semantics { contentDescription = says }, Alignment.Center) { Glyph(id, null) }
}

// ---------------------------------------------------------------- the suggestion

@Composable
private fun Lines(title: String, body: String) = Column {
    Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    if (body.isNotEmpty()) Text(body, Modifier.padding(top = 2.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun FinishPanel(m: EditModel, modifier: Modifier, tools: () -> Unit) = Column(modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp), Arrangement.SpaceBetween) {
    val f = m.ideas.getOrNull(m.idea)
    when {
        f != null -> Lines(f.name, f.why)
        m.thinking -> Lines("Finding a finish", "One that suits this photo.")
        m.savedBefore && !m.unsaved -> Lines("Your finish", "Change anything, then save it again.")
        !m.edit.plain() -> Lines("Your own finish", if (m.ideas.isEmpty()) "Change anything, then save it." else "Another idea replaces it. Undo brings it back.")
        else -> Lines("Your photo", "Choose a tool, or ask for an idea.")
    }
    if (f != null) Bar("How much", m.strength, m::howMuch, m::settle, from = 0f, to = 130f, rest = 100f, says = { "${it.roundToInt()}%" })
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Labelled(R.drawable.ic_next, "Another idea", m.ideas.isNotEmpty(), act = m::nextIdea)
        Box(Modifier.size(64.dp).clip(CircleShape).border(3.dp, Marker, CircleShape).clickable(role = Role.Button) { m.save(m.savedBefore) }.semantics { contentDescription = "Save a copy" }.padding(6.dp).clip(CircleShape).background(Marker), Alignment.Center) { Icon(painterResource(R.drawable.ic_check), null, Modifier.size(30.dp), tint = Color(0xFF2A1D00)) }
        Labelled(R.drawable.ic_light, "All tools", true, act = tools)
    }
}

@Composable
private fun SavedPanel(m: EditModel, uri: android.net.Uri, modifier: Modifier, done: () -> Unit) = Column(modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), Arrangement.SpaceBetween) {
    val context = LocalContext.current; Lines("Saved as a copy", "It's in Pictures, in the folder ${Pictures.FOLDER}. Your photo is as it was.")
    TextButton({ m.saved = null }) { Text("Change something else") }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
        FilledTonalButton({ share(context, uri) }, Modifier.weight(1f).height(52.dp)) { Glyph(R.drawable.ic_share, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text("Share") }
        Button(done, Modifier.weight(1f).height(52.dp)) { Text("Done") }
    }
}

@Composable
private fun More(m: EditModel) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton({ open = true }, enabled = m.saving == null) { Glyph(R.drawable.ic_more, "More") }
        DropdownMenu(open, { open = false }) {
            DropdownMenuItem({ Text("Copy this finish") }, { open = false; m.copyFinish() }, enabled = !m.edit.plain())
            DropdownMenuItem({ Text("Use the copied finish") }, { open = false; m.useCopied() }, enabled = m.copied != null)
            if (m.savedBefore) DropdownMenuItem({ Text("Save as another copy") }, { open = false; m.save(false) })
            DropdownMenuItem({ Text("Start over") }, { open = false; m.startOver() }, enabled = !m.edit.untouched())
        }
    }
}

@Composable
private fun Tabs(on: Tab, pick: (Tab) -> Unit) {
    // The chosen tool moves to the middle, so that the ones to its right come into sight.
    val along = rememberScrollState(); LaunchedEffect(on, along.maxValue) { if (along.maxValue in 1 until Int.MAX_VALUE) { val wide = (along.maxValue + along.viewportSize).toFloat() / Tab.entries.size; along.animateScrollTo(((on.ordinal + .5f) * wide - along.viewportSize / 2f).roundToInt().coerceIn(0, along.maxValue)) } }
    Row(Modifier.fillMaxWidth().height(60.dp).horizontalScroll(along).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Tab.entries.forEach { t ->
            val ink = if (t == on) Marker else MaterialTheme.colorScheme.onSurfaceVariant
            Column(Modifier.widthIn(min = 56.dp).fillMaxHeight().clip(MaterialTheme.shapes.medium).clickable(role = Role.Tab) { pick(t) }.semantics { selected = t == on }.padding(horizontal = 4.dp), Arrangement.Center, Alignment.CenterHorizontally) { Icon(painterResource(t.icon), null, Modifier.size(23.dp), tint = ink); Spacer(Modifier.height(3.dp)); Text(t.label, color = ink, style = MaterialTheme.typography.labelMedium, maxLines = 1) }
        }
    }
}

// ---------------------------------------------------------------- sliders

private val NAMES = mapOf(
    Dial.EXPOSURE to "Exposure", Dial.CONTRAST to "Contrast", Dial.HIGHLIGHTS to "Highlights", Dial.SHADOWS to "Shadows", Dial.WHITES to "Whites", Dial.BLACKS to "Blacks", Dial.WARMTH to "Warmth", Dial.TINT to "Green to pink", Dial.VIBRANCE to "Quiet colours", Dial.SATURATION to "All colours",
    Dial.TEXTURE to "Texture", Dial.CLARITY to "Clarity", Dial.HAZE to "Clear the haze", Dial.SHARPEN to "Sharpen", Dial.NOISE to "Smooth noise", Dial.COLOUR_NOISE to "Smooth colour specks", Dial.GRAIN to "Film grain", Dial.GRAIN_SIZE to "Grain size", Dial.VIGNETTE to "Corners",
    Dial.GLOW to "Glow", Dial.GLOW_RANGE to "How many lights", Dial.GLOW_REACH to "How far it reaches", Dial.GLOW_WARMTH to "Its warmth", Dial.STREAKS to "Streaks", Dial.STREAK_ANGLE to "Angle of the streaks",
)
private val LIGHT = listOf(Dial.EXPOSURE, Dial.CONTRAST, Dial.HIGHLIGHTS, Dial.SHADOWS, Dial.WHITES, Dial.BLACKS)
private val COLOUR = listOf(Dial.WARMTH, Dial.TINT, Dial.VIBRANCE, Dial.SATURATION)
private val DETAIL = listOf(Dial.CLARITY, Dial.TEXTURE, Dial.HAZE, Dial.SHARPEN, Dial.NOISE, Dial.COLOUR_NOISE, Dial.VIGNETTE, Dial.GRAIN, Dial.GRAIN_SIZE)

private val GLOW = listOf(Dial.GLOW, Dial.GLOW_WARMTH, Dial.GLOW_REACH, Dial.GLOW_RANGE, Dial.STREAKS)

/** Sliders under each other. While one is held, the others step back and its name and number stand over the photo. */
@Composable
fun Bars(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 10.dp, bottom = 6.dp), Arrangement.spacedBy(8.dp), content = content)

@Composable
private fun Dials(m: EditModel, which: List<Dial>, hold: (String?) -> Unit) = Bars { DialBars(m, which, hold) }

@Composable
private fun DialBars(m: EditModel, which: List<Dial>, hold: (String?) -> Unit) {
    var on by remember { mutableStateOf<Dial?>(null) }
    which.forEach { d ->
        val v = m.edit.get(d); val name = NAMES.getValue(d); val says = { x: Float -> signed(x) + if (d == Dial.STREAK_ANGLE) "\u00B0" else "" }
        Bar(name, v, { x -> m.change { it.set(d, x.roundToInt().toDouble()) }; if (on == d) hold("$name ${says(x)}") }, m::settle, from = d.least.toFloat(), to = d.most.toFloat(), faded = on != null && on != d, hold = { on = if (it) d else null; hold(if (it) "$name ${says(v)}" else null) }, says = says)
    }
}

@Composable
private fun LightPanel(m: EditModel, hold: (String?) -> Unit) {
    var part by rememberSaveable { mutableIntStateOf(0) }; var line by rememberSaveable { mutableIntStateOf(0) }
    if (part == 0) Bars { DialBars(m, LIGHT.take(2), hold); DialBars(m, LIGHT.drop(2), hold); Pills(listOf("Sliders", "Curve"), 0, { part = it }) }
    else Row(Modifier.fillMaxSize().padding(top = 10.dp, bottom = 6.dp), Arrangement.spacedBy(12.dp)) {
        val inks = listOf(MaterialTheme.colorScheme.onSurface, Color(0xFFFF8A80), Color(0xFF8FE3A0), Color(0xFF8AB4FF))
        CurveBox(m.edit.curves[line], inks[line], { c -> m.change { it.curves[line] = c } }, m::settle, Modifier.weight(1f).fillMaxHeight())
        Column(Modifier.width(96.dp).fillMaxHeight(), Arrangement.SpaceBetween) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) { listOf("All light", "Red", "Green", "Blue").forEachIndexed { i, n -> Text(n, Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(if (i == line) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent).clickable(role = Role.Tab) { line = i }.semantics { selected = i == line }.padding(horizontal = 12.dp, vertical = 7.dp), color = inks[i], style = MaterialTheme.typography.labelLarge) } }
            Text(if (m.edit.curves[line].flat()) "Sliders" else "Straighten", Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(role = Role.Button) { if (m.edit.curves[line].flat()) part = 0 else { m.change { it.curves[line] = Curve() }; m.settle() } }.padding(horizontal = 12.dp, vertical = 8.dp), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun ColourPanel(m: EditModel, hold: (String?) -> Unit) {
    var part by rememberSaveable { mutableIntStateOf(0) }; var band by rememberSaveable { mutableIntStateOf(1) }; var tone by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().padding(top = 10.dp)) {
        Pills(listOf("Whole photo", "One colour", "Dark and light"), part, { part = it })
        when (part) {
            0 -> Dials(m, COLOUR, hold)
            1 -> Bars {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Edit.BANDS.forEachIndexed { i, n -> Dot(Color(Colour.show(if (i == 2) .86 else .7, .16, Edit.BAND_AT[i])), i == band, m.edit.bands[i].any { it != 0f }, n) { band = i } } }
                val ink = Color(Colour.show(.78, .13, Edit.BAND_AT[band]))
                listOf("Hue", "Strength", "Brightness").forEachIndexed { k, n -> Bar("${Edit.BANDS[band]}: ${n.lowercase()}", m.edit.bands[band][k], { v -> m.change { it.bands[band][k] = v.roundToInt().toFloat() } }, m::settle, tint = ink) }
                val only = m.edit.only() == band; Pills(listOf(if (only) "Bring the other colours back" else "Keep only ${Edit.BANDS[band].lowercase()}"), if (only) 0 else -1, { m.only(band) })
            }
            else -> Row(Modifier.fillMaxSize().padding(top = 10.dp, bottom = 6.dp), Arrangement.spacedBy(14.dp)) {
                val g = m.edit.grade[tone]; Wheel(g[0], g[1], { h, a -> m.change { it.grade[tone][0] = h; it.grade[tone][1] = a } }, m::settle, Modifier.fillMaxHeight())
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth().height(38.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh)) { listOf("Dark", "Middle", "Light").forEachIndexed { i, n -> Box(Modifier.weight(1f).fillMaxHeight().clip(CircleShape).background(if (i == tone) MaterialTheme.colorScheme.secondary else Color.Transparent).clickable(role = Role.Tab) { tone = i }.semantics { selected = i == tone }, Alignment.Center) { Text(n, color = if (i == tone) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelLarge, maxLines = 1) } } }
                    Bar("Light", g[2], { v -> m.change { it.grade[tone][2] = v.roundToInt().toFloat() } }, m::settle)
                    Bar("Balance", m.edit.gradeBalance, { v -> m.change { it.gradeBalance = v.roundToInt().toFloat() } }, m::settle)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- looks

@Composable
private fun LookPanel(m: EditModel) {
    LaunchedEffect(m.original, m.edit.shape) { m.showLooks() }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { if (it != null) m.loadLook(it) }
    Column(Modifier.fillMaxSize().padding(top = 10.dp, bottom = 6.dp), Arrangement.SpaceBetween) {
        Row(Modifier.fillMaxWidth().weight(1f).horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
            m.looks.forEach { (id, b) ->
                val on = (m.edit.look ?: "") == id; val name = if (id.isEmpty()) "None" else filmName(id)
                Column(Modifier.width(78.dp).clip(MaterialTheme.shapes.small).clickable(role = Role.Button) { m.change { it.look = id.ifEmpty { null }; if (it.lookStrength == 0f) it.lookStrength = 100f }; m.settle() }.semantics { selected = on; contentDescription = "Look: $name" }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(remember(b) { b.asImageBitmap() }, null, Modifier.fillMaxWidth().weight(1f).clip(MaterialTheme.shapes.small).border(if (on) 3.dp else 0.dp, if (on) Marker else Color.Transparent, MaterialTheme.shapes.small), contentScale = ContentScale.Crop)
                    Text(name, Modifier.padding(top = 4.dp), color = if (on) Marker else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Column(Modifier.width(78.dp).fillMaxHeight().clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceContainer).clickable(role = Role.Button) { pick.launch(arrayOf("*/*")) }.padding(6.dp), Arrangement.Center, Alignment.CenterHorizontally) { Glyph(R.drawable.ic_plus, null); Text("Load a\n.cube file", Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
        }
        Spacer(Modifier.height(8.dp))
        if (m.edit.look != null) Bar("How much", m.edit.lookStrength, { v -> m.change { it.lookStrength = v.roundToInt().toFloat() } }, m::settle, from = 0f, rest = 100f, says = { "${it.roundToInt()}%" })
        else Text("A look changes all colours at once. Your own changes stay underneath.", Modifier.height(46.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

// ---------------------------------------------------------------- glow

@Composable
private fun GlowPanel(m: EditModel, hold: (String?) -> Unit) = Bars {
    // The other sliders shape a glow, so they wait until there is one.
    val on = com.mdhaarishussain.findyourshot.core.edit.Bloom.wanted(m.edit)
    DialBars(m, if (!on) GLOW.take(1) else if (m.edit.get(Dial.STREAKS) > 0) GLOW + Dial.STREAK_ANGLE else GLOW, hold)
    if (!on) Text("Lamps, the sun and shining edges spill soft light around them. Best with a dark background.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
}

// ---------------------------------------------------------------- paper and date

private val PAPERS = listOf(Print.Paper.NONE to "No border", Print.Paper.THIN to "Thin", Print.Paper.WIDE to "Wide", Print.Paper.CARD to "Card")

@Composable
private fun PrintPanel(m: EditModel) = Column(Modifier.fillMaxSize().padding(top = 10.dp, bottom = 6.dp), Arrangement.spacedBy(10.dp)) {
    val p = m.edit.print; fun put(what: (Print) -> Unit) { m.change { what(it.print) }; m.settle() }
    Pills(PAPERS.map { it.second }, PAPERS.indexOfFirst { it.first == p.paper }, { i -> put { it.paper = PAPERS[i].first } })
    if (p.paper != Print.Paper.NONE) Pills(listOf("White paper", "Black paper"), if (p.dark) 1 else 0, { i -> put { it.dark = i == 1 } })
    if (m.taken != null) Pills(listOf("No date", "Date in the corner"), if (p.date) 1 else 0, { i -> put { it.date = i == 1 } })
    if (p.paper == Print.Paper.NONE) Text(if (m.taken == null) "Paper goes around your photo and covers none of it. This photo doesn't say when it was taken, so it can't have a date." else "Paper goes around your photo and covers none of it. The date is the day it was taken, or the day it came to this phone if the photo doesn't say.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
}

/** The paper around the photo and the date in its corner, laid over the picture the way they will be saved. */
@Composable
private fun PrintLayer(p: Print, lay: Lay, zoom: Float, taken: String?) {
    val w = (lay.rect.width / zoom * 2).roundToInt(); val h = (lay.rect.height / zoom * 2).roundToInt()
    val stamp = remember(taken, w, h) { if (taken == null || w < 20 || h < 20) null else Print.Stamp(taken, w, h) }; val image = remember(stamp) { stamp?.let { android.graphics.Bitmap.createBitmap(it.px, it.w, it.h, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap() } }
    Canvas(Modifier.fillMaxSize()) {
        val s = lay.sheet; val r = lay.rect; val ink = Color(p.ink())
        if (p.paper != Print.Paper.NONE) for ((a, b) in listOf(s.topLeft to Offset(s.right, r.top), Offset(s.left, r.bottom) to s.bottomRight, Offset(s.left, r.top) to Offset(r.left, r.bottom), Offset(r.right, r.top) to Offset(s.right, r.bottom))) {
            // Half a pixel over the rim, or a hair of the dark table shows between photo and paper.
            val x0 = kotlin.math.floor(a.x); val y0 = kotlin.math.floor(a.y); drawRect(ink, Offset(x0, y0), androidx.compose.ui.geometry.Size(kotlin.math.ceil(b.x) - x0, kotlin.math.ceil(b.y) - y0))
        }
        if (stamp != null && image != null) { val k = r.width / w; drawImage(image, dstOffset = androidx.compose.ui.unit.IntOffset((r.left + stamp.x * k).roundToInt(), (r.top + stamp.y * k).roundToInt()), dstSize = IntSize((stamp.w * k).roundToInt().coerceAtLeast(1), (stamp.h * k).roundToInt().coerceAtLeast(1))) }
    }
}

// ---------------------------------------------------------------- the cut

/** Width over height, 0 for free and -1 for the photo's own shape. */
private val RATIOS = listOf(0.0, -1.0, 1.0, 4 / 5.0, 3 / 4.0, 2 / 3.0, 9 / 16.0, 5 / 4.0, 4 / 3.0, 3 / 2.0, 16 / 9.0)
private val RATIO_NAMES = listOf("Free", "As taken", "1:1", "4:5", "3:4", "2:3", "9:16", "5:4", "4:3", "3:2", "16:9")
private val GUIDES = listOf(Guides.Kind.NONE to "No lines", Guides.Kind.THIRDS to "Thirds", Guides.Kind.GOLDEN to "Golden ratio", Guides.Kind.SPIRAL to "Golden spiral", Guides.Kind.DIAGONALS to "Diagonals", Guides.Kind.CENTRE to "Middle")

fun DrawScope.guideLines(k: Guides.Kind, turn: Int, r: Rect, a: Float = .5f) {
    for (l in Guides.lines(k, turn, (r.width / r.height).toDouble())) for (pass in 0..1) for (i in 0 until l.size - 3 step 2) {
        val p = Offset(r.left + l[i] * r.width, r.top + l[i + 1] * r.height); val q = Offset(r.left + l[i + 2] * r.width, r.top + l[i + 3] * r.height)
        if (pass == 0) drawLine(Color.Black.copy(alpha = a * .5f), p, q, 2.2.dp.toPx()) else drawLine(Color.White.copy(alpha = a), p, q, 1.dp.toPx())
    }
}

@Composable
private fun CropPanel(m: EditModel, o: Original, guide: Guides.Kind, setGuide: (Guides.Kind) -> Unit, ratio: Int, setRatio: (Int) -> Unit) {
    var part by rememberSaveable { mutableIntStateOf(0) }; var base by remember(o) { mutableStateOf<Part?>(null) }; val s = m.edit.shape
    // Straightening shrinks the cut just enough to keep empty corners out, always starting from the cut it had when the finger came down.
    fun shape(v: Float, set: (com.mdhaarishussain.findyourshot.core.edit.Shape, Float) -> Unit) { val b = base ?: s.crop.also { base = it }; m.change { set(it.shape, v); it.shape.crop = Warp.fit(it.shape, b, o.w, o.h) } }
    fun turned(change: (com.mdhaarishussain.findyourshot.core.edit.Shape) -> Unit) { m.change { change(it.shape); it.shape.crop = Warp.fit(it.shape, it.shape.crop, o.w, o.h) }; m.settle() }
    Column(Modifier.fillMaxSize().padding(top = 10.dp)) {
        Pills(listOf("Straighten", "Shape", "Lines"), part, { part = it })
        when (part) {
            0 -> Bars {
                val done = { base = null; m.settle() }
                Bar("Level", s.tilt, { v -> shape(v) { q, x -> q.tilt = (x * 10).roundToInt() / 10f } }, done, from = -45f, to = 45f, says = { "%.1f\u00B0".format(java.util.Locale.ROOT, it) })
                Bar("Upright walls", s.rise, { v -> shape(v) { q, x -> q.rise = x.roundToInt().toFloat() } }, done)
                Bar("Side to side", s.swing, { v -> shape(v) { q, x -> q.swing = x.roundToInt().toFloat() } }, done)
            }
            1 -> Column(Modifier.fillMaxSize().padding(top = 8.dp), Arrangement.spacedBy(6.dp)) {
                Pills(RATIO_NAMES, ratio, { i -> setRatio(i); val r = if (RATIOS[i] < 0) (if (s.quarter % 2 == 1) o.h.toDouble() / o.w else o.w.toDouble() / o.h) else RATIOS[i]; if (r > 0) { m.change { it.shape.crop = Warp.fit(it.shape, shaped(it.shape, r, o), o.w, o.h) }; m.settle() } })
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Labelled(R.drawable.ic_turn, "Turn", true, 80.dp) { turned { it.turn() } }
                    Labelled(R.drawable.ic_flip, "Mirror", true, 80.dp) { turned { it.mirror() } }
                    Labelled(R.drawable.ic_frame, if (m.looking) "Looking" else "Find the shot", !m.looking, 84.dp) { setRatio(0); m.findFrame() }
                    Labelled(R.drawable.ic_undo, "Whole photo", !s.untouched(), 80.dp) { setRatio(0); m.change { it.shape = com.mdhaarishussain.findyourshot.core.edit.Shape() }; m.settle() }
                }
            }
            else -> Column(Modifier.fillMaxSize().padding(top = 10.dp), Arrangement.spacedBy(8.dp)) {
                Pills(GUIDES.map { it.second }, GUIDES.indexOfFirst { it.first == guide }, { setGuide(GUIDES[it].first) })
                Text(if (guide == Guides.Kind.SPIRAL) "Tap Golden spiral again to turn it into another corner." else "These lines are only a help. They are never saved.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** The largest cut with these sides around the middle of the cut there is now. */
private fun shaped(s: com.mdhaarishussain.findyourshot.core.edit.Shape, r: Double, o: Original): Part {
    val side = s.quarter % 2 == 1; val cw = (if (side) o.h else o.w).toDouble(); val ch = (if (side) o.w else o.h).toDouble(); val c = s.crop; val area = c.w() * cw * c.h() * ch
    var h = kotlin.math.sqrt(area / r); var w = h * r; val k = min(1.0, min(cw / w, ch / h)); w *= k; h *= k
    val x = c.cx().within(w / cw / 2, 1 - w / cw / 2); val y = c.cy().within(h / ch / 2, 1 - h / ch / 2); return Part(max(0.0, x - w / cw / 2), max(0.0, y - h / ch / 2), min(1.0, x + w / cw / 2), min(1.0, y + h / ch / 2))
}

/** Like coerceIn, but it takes the middle road instead of stopping the app when rounding has put the lower end a hair above the upper one. */
private fun Double.within(lo: Double, hi: Double) = max(lo, min(hi, this))

/** The frame that is dragged to choose the cut. It is the same frame that the camera pins to a scene. */
@Composable
private fun CropLayer(m: EditModel, o: Original, lay: Lay, guide: Guides.Kind, turn: Int, ratio: Double) {
    val l by rememberUpdatedState(lay); val wanted by rememberUpdatedState(ratio)
    Canvas(Modifier.fillMaxSize().semantics { contentDescription = "Drag the corners to choose the cut" }.pointerInput(o) {
        val reach = 30.dp.toPx()
        awaitEachGesture {
            val d = awaitFirstDown(); val c = m.edit.shape.crop; val a = l.screen(c.x0, c.y0); val b = l.screen(c.x1, c.y1); val p = d.position
            val left = kotlin.math.abs(p.x - a.x) < reach; val right = !left && kotlin.math.abs(p.x - b.x) < reach; val top = kotlin.math.abs(p.y - a.y) < reach; val low = !top && kotlin.math.abs(p.y - b.y) < reach; val near = p.x > a.x - reach && p.x < b.x + reach && p.y > a.y - reach && p.y < b.y + reach
            if (!near) return@awaitEachGesture
            val whole = !(left || right || top || low); var at = p; val start = c; d.consume()
            while (true) {
                val ev = awaitPointerEvent(); val q = ev.changes.firstOrNull { it.id == d.id } ?: break; if (!q.pressed) break; at = q.position; q.consume()
                val dx = ((at.x - p.x) / l.rect.width).toDouble(); val dy = ((at.y - p.y) / l.rect.height).toDouble()
                var n = if (whole) { val mx = dx.within(-start.x0, 1 - start.x1); val my = dy.within(-start.y0, 1 - start.y1); Part(start.x0 + mx, start.y0 + my, start.x1 + mx, start.y1 + my) }
                else Part(if (left) (start.x0 + dx).within(0.0, start.x1 - .06) else start.x0, if (top) (start.y0 + dy).within(0.0, start.y1 - .06) else start.y0, if (right) (start.x1 + dx).within(start.x0 + .06, 1.0) else start.x1, if (low) (start.y1 + dy).within(start.y0 + .06, 1.0) else start.y1)
                if (!whole && wanted != 0.0) n = keepRatio(n, start, left, right, top, low)
                val s = m.edit.shape; val was = s.crop
                if (!Warp.fits(s, n, o.w, o.h)) { var lo = 0.0; var hi = 1.0; repeat(10) { val k = (lo + hi) / 2; if (Warp.fits(s, between(was, n, k), o.w, o.h)) lo = k else hi = k }; n = between(was, n, lo) }
                if (Warp.fits(s, n, o.w, o.h)) m.change { it.shape.crop = n }
            }
            m.settle()
        }
    }) {
        val c = m.edit.shape.crop; val a = l.screen(c.x0, c.y0); val b = l.screen(c.x1, c.y1)
        val x0 = (a.x / size.width).toDouble(); val y0 = (a.y / size.height).toDouble(); val x1 = (b.x / size.width).toDouble(); val y1 = (b.y / size.height).toDouble()
        guideLines(guide, turn, Rect(a.x, a.y, b.x, b.y)); photoFrame(doubleArrayOf(x0, y0, x1, y0, x1, y1, x0, y1), fits = false)
    }
}

private fun between(a: Part, b: Part, k: Double) = Part(a.x0 + (b.x0 - a.x0) * k, a.y0 + (b.y0 - a.y0) * k, a.x1 + (b.x1 - a.x1) * k, a.y1 + (b.y1 - a.y1) * k)

/** Keeps the sides of the cut in step while a corner or an edge is dragged. */
private fun keepRatio(n: Part, was: Part, left: Boolean, right: Boolean, top: Boolean, low: Boolean): Part {
    val r = was.w() / was.h(); var w = n.w(); var h = n.h()
    if (left || right) { if (top || low) { if (w / h > r) w = h * r else h = w / r } else h = w / r } else w = h * r
    val x0 = if (left) was.x1 - w else if (right) was.x0 else was.cx() - w / 2; val y0 = if (top) was.y1 - h else if (low) was.y0 else was.cy() - h / 2
    if (x0 < -1e-9 || y0 < -1e-9 || x0 + w > 1 + 1e-9 || y0 + h > 1 + 1e-9) return was
    return Part(x0, y0, x0 + w, y0 + h)
}
