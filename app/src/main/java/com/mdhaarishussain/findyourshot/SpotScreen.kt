package com.mdhaarishussain.findyourshot

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.mdhaarishussain.findyourshot.core.Thing
import com.mdhaarishussain.findyourshot.core.edit.Repair
import com.mdhaarishussain.findyourshot.core.edit.Spot
import com.mdhaarishussain.findyourshot.core.edit.Warp
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** What the finger holds while it works on a part of the photo: how big the brush is, whether it takes away, and whether the reach should be seen right now. */
@Stable
class Hand {
    var brush by mutableFloatStateOf(35f); var erase by mutableStateOf(false); var mend by mutableFloatStateOf(25f)
    var showing by mutableStateOf(false); var sizing by mutableStateOf(false)

    /** Half the brush's width on the screen, in dp. It stays the same when the photo is made bigger, which is how to work finely. */
    val brushDp get() = 6f + brush * .54f
    val mendDp get() = 5f + mend * .33f

    /** The spot whose reach is painted over the photo: while it is being shaped, and as long as it changes nothing yet. */
    fun shows(m: EditModel): Int { val s = m.edit.spots.getOrNull(m.chosen) ?: return -1; return if (showing || s.by.all { it == 0f }) m.chosen else -1 }
}
@Composable fun rememberHand(o: Original) = remember(o) { Hand() }

/** What one finger does on the photo while a tool is open. All places are in pixels on the screen. */
interface Tool { fun start(p: Offset): Boolean; fun move(p: Offset); fun end(); fun drop(); fun tap(p: Offset); fun DrawScope.paint(ink: Color) }

@Composable
fun ToolLayer(t: Tool) { val ink = MaterialTheme.colorScheme.primary; Canvas(Modifier.fillMaxSize()) { with(t) { paint(ink) } } }

/** Turns places on the screen into places in the photo as it was taken, and back. */
class Spots(private val o: Original, private val warp: Warp, private val lay: Lay) {
    private val long = max(o.w, o.h).toFloat(); private val ax = o.w / long; private val ay = o.h / long
    /** Pixels on the screen for one longer side of the photo. */
    val scale = lay.rect.width / warp.outW() * long
    fun photo(p: Offset): Offset { val q = lay.photo(p); val s = warp.source(q.x.toDouble(), q.y.toDouble()); return Offset(s[0].toFloat(), s[1].toFloat()) }
    fun screen(x: Float, y: Float): Offset { val q = warp.output(x.toDouble(), y.toDouble()); return lay.screen(q[0], q[1]) }
    /** A place that lies this far from another one, in shares of the longer side. */
    fun off(x: Float, y: Float, dx: Float, dy: Float) = screen(x + dx / ax, y + dy / ay)
    fun away(from: Offset, to: Offset) = Offset((to.x - from.x) * ax, (to.y - from.y) * ay)
    fun inside(p: Offset): Offset = Offset(p.x.coerceIn(0f, 1f), p.y.coerceIn(0f, 1f))
}

private fun DrawScope.line(p: Path, ink: Color, wide: Float = 1.6f) { drawPath(p, Color.Black.copy(alpha = .45f), style = Stroke((wide + 1.6f).dp.toPx())); drawPath(p, ink, style = Stroke(wide.dp.toPx())) }
private fun DrawScope.knob(p: Offset, ink: Color, big: Boolean = false) { val r = (if (big) 9 else 6.5f).toFloat().dp.toPx(); drawCircle(Color.Black.copy(alpha = .45f), r + 1.5.dp.toPx(), p); drawCircle(ink, r, p); if (big) drawCircle(Color(0xFF2A1D00), 3.dp.toPx(), p) }

class SpotTool(private val m: EditModel, private val hand: Hand, o: Original, warp: Warp, private val lay: Lay, private val density: Float) : Tool {
    private val at = Spots(o, warp, lay); private val reach = 30 * density; private var grip = 0; private var from = Spot(); private var began = Offset.Zero; private var last = Offset.Zero
    private val spot get() = m.edit.spots.getOrNull(m.chosen)

    private fun middle(s: Spot) = if (s.kind == Spot.Kind.LINE) (at.screen(s.x, s.y) + at.screen(s.x2, s.y2)) / 2f else at.screen(s.x, s.y)
    private fun right(s: Spot): Offset { val t = Math.toRadians(s.turn.toDouble()); return at.off(s.x, s.y, (s.rx * cos(t)).toFloat(), (s.rx * sin(t)).toFloat()) }
    private fun low(s: Spot): Offset { val t = Math.toRadians(s.turn.toDouble()); return at.off(s.x, s.y, (-s.ry * sin(t)).toFloat(), (s.ry * cos(t)).toFloat()) }
    private fun d(a: Offset, b: Offset) = (a - b).getDistance()

    /** What is under the finger: 1 the middle, 2 the right knob, 3 the lower knob, 4 and 5 the two ends of a straight blend, 0 nothing. */
    private fun grip(s: Spot, p: Offset): Int = when (s.kind) {
        Spot.Kind.LINE -> { val a = at.screen(s.x, s.y); val b = at.screen(s.x2, s.y2); if (d(p, a) < reach && d(p, a) <= d(p, b)) 4 else if (d(p, b) < reach) 5 else if (d(p, (a + b) / 2f) < max(reach, d(a, b) / 2)) 1 else 0 }
        Spot.Kind.POINT, Spot.Kind.ROUND -> {
            val r = right(s); val l = low(s); val c = at.screen(s.x, s.y)
            if (d(p, r) < reach && d(p, r) < d(p, c)) 2 else if (s.kind == Spot.Kind.ROUND && d(p, l) < reach && d(p, l) < d(p, c)) 3 else { val q = at.away(Offset(s.x, s.y), at.photo(p)); val t = Math.toRadians(s.turn.toDouble()); val u = q.x * cos(t) + q.y * sin(t); val v = -q.x * sin(t) + q.y * cos(t); if (d(p, c) < reach || hypot(u / s.rx, v / (if (s.kind == Spot.Kind.ROUND) s.ry else s.rx)) < 1) 1 else 0 }
        }
        else -> 9
    }

    override fun start(p: Offset): Boolean {
        val s = spot ?: return false; grip = grip(s, p); if (grip == 0) return false
        from = s.copy(); began = at.photo(p); last = p; hand.showing = true
        if (grip == 9) { val q = Spot.Stroke(); q.r = hand.brushDp * density / at.scale; q.erase = hand.erase; q.path.add(began.x); q.path.add(began.y); m.spot { it.strokes.add(q) } }
        return true
    }

    override fun move(p: Offset) {
        val q = at.photo(p); val dx = q.x - began.x; val dy = q.y - began.y
        when (grip) {
            9 -> { if (d(p, last) < max(2f, hand.brushDp * density * .16f)) return; last = p; m.spot { val k = it.strokes.lastOrNull() ?: return@spot; k.path.add(q.x); k.path.add(q.y) } }
            1 -> if (from.kind == Spot.Kind.LINE) m.spot { it.x = from.x + dx; it.y = from.y + dy; it.x2 = from.x2 + dx; it.y2 = from.y2 + dy }
                else { val c = at.inside(Offset(from.x + dx, from.y + dy)); m.spot { it.x = c.x; it.y = c.y; if (it.kind == Spot.Kind.POINT) it.colour = m.colourAt(c.x, c.y) } }
            2 -> { val a = at.away(Offset(from.x, from.y), q); val r = hypot(a.x, a.y).coerceIn(.012f, 1.2f); m.spot { it.rx = r; if (it.kind == Spot.Kind.ROUND) it.turn = Math.toDegrees(atan2(a.y, a.x).toDouble()).toFloat() } }
            3 -> { val a = at.away(Offset(from.x, from.y), q); val t = Math.toRadians(from.turn.toDouble()); m.spot { it.ry = abs(-a.x * sin(t) + a.y * cos(t)).toFloat().coerceIn(.012f, 1.2f) } }
            4 -> m.spot { it.x = q.x; it.y = q.y }
            5 -> m.spot { it.x2 = q.x; it.y2 = q.y }
        }
    }

    override fun end() { hand.showing = false; m.settle() }
    override fun drop() { hand.showing = false; m.drop() }

    /** A tap paints a dot, moves a point to another colour, or takes up another spot. */
    override fun tap(p: Offset) {
        val s = spot; val other = m.edit.spots.indices.filter { it != m.chosen }.minByOrNull { d(p, middle(m.edit.spots[it])) }?.takeIf { d(p, middle(m.edit.spots[it])) < reach }
        if (s != null && s.drawn()) { if (start(p)) end(); return }
        if (other != null) { m.chosen = other; return }
        if (s != null && s.kind != Spot.Kind.LINE) { val q = at.photo(p); if (q == at.inside(q)) { m.spot { it.x = q.x; it.y = q.y; if (it.kind == Spot.Kind.POINT) it.colour = m.colourAt(q.x, q.y) }; m.settle() } }
    }

    override fun DrawScope.paint(ink: Color) {
        m.edit.spots.forEachIndexed { i, s -> if (i != m.chosen) knob(middle(s), Color.White) }
        val s = spot ?: run { return }
        when (s.kind) {
            Spot.Kind.LINE -> {
                val a = at.screen(s.x, s.y); val b = at.screen(s.x2, s.y2); val n = (b - a).let { v -> val l = max(1f, v.getDistance()); Offset(-v.y / l, v.x / l) }
                for ((c, w) in listOf(a to 2.2f, b to 1.2f)) { val e = size.maxDimension; line(Path().apply { moveTo(c.x - n.x * e, c.y - n.y * e); lineTo(c.x + n.x * e, c.y + n.y * e) }, if (w > 2) ink else Color.White, w) }
                line(Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y) }, Color.White.copy(alpha = .6f), 1f); knob(a, ink, true); knob(b, Color.White)
            }
            Spot.Kind.POINT, Spot.Kind.ROUND -> {
                val t = Math.toRadians(s.turn.toDouble()); val ry = if (s.kind == Spot.Kind.ROUND) s.ry else s.rx
                val p = Path(); for (k in 0..72) { val a = k * Math.PI / 36; val u = s.rx * cos(a); val v = ry * sin(a); val q = at.off(s.x, s.y, (u * cos(t) - v * sin(t)).toFloat(), (u * sin(t) + v * cos(t)).toFloat()); if (k == 0) p.moveTo(q.x, q.y) else p.lineTo(q.x, q.y) }
                line(p, ink); knob(right(s), Color.White); if (s.kind == Spot.Kind.ROUND) knob(low(s), Color.White); knob(at.screen(s.x, s.y), ink, true)
            }
            else -> if (hand.sizing) { val c = Offset(size.width / 2, size.height / 2); drawCircle(Color.Black.copy(alpha = .45f), hand.brushDp * density, c, style = Stroke(3.2.dp.toPx())); drawCircle(ink, hand.brushDp * density, c, style = Stroke(1.6.dp.toPx())) }
        }
    }
}

class RepairTool(private val m: EditModel, private val hand: Hand, o: Original, warp: Warp, lay: Lay, private val density: Float) : Tool {
    private val at = Spots(o, warp, lay)
    private fun ring(q: Repair) = at.screen(q.x, q.y) to max(6 * density, q.r * at.scale)
    override fun start(p: Offset) = false
    override fun move(p: Offset) {}
    override fun end() {}
    override fun drop() {}
    override fun tap(p: Offset) {
        val i = m.edit.repairs.indexOfLast { val (c, r) = ring(it); (c - p).getDistance() < max(r, 14 * density) }
        if (i >= 0) { m.repair = i; return }
        val q = at.photo(p); if (q == at.inside(q)) m.addRepair(q.x, q.y, hand.mendDp * density / at.scale)
    }
    override fun DrawScope.paint(ink: Color) {
        m.edit.repairs.forEachIndexed { i, q ->
            val (c, r) = ring(q); val on = i == m.repair; drawCircle(Color.Black.copy(alpha = .4f), r, c, style = Stroke((if (on) 3.2f else 2.4f).dp.toPx())); drawCircle(if (on) ink else Color.White.copy(alpha = .7f), r, c, style = Stroke((if (on) 1.8f else 1f).dp.toPx()))
            if (on) { val f = at.screen(q.fromX, q.fromY); drawCircle(Color.White.copy(alpha = .55f), r, f, style = Stroke(1.dp.toPx())) }
        }
        if (hand.sizing) { val c = Offset(size.width / 2, size.height / 2); drawCircle(Color.Black.copy(alpha = .45f), hand.mendDp * density, c, style = Stroke(3.2.dp.toPx())); drawCircle(ink, hand.mendDp * density, c, style = Stroke(1.6.dp.toPx())) }
    }
}

// ---------------------------------------------------------------- the panels

private val DOES = listOf(Spot.Does.LIGHT to "Light", Spot.Does.WARMTH to "Warmth", Spot.Does.COLOUR to "Colour", Spot.Does.CONTRAST to "Contrast", Spot.Does.HIGHLIGHTS to "Highlights", Spot.Does.SHADOWS to "Shadows", Spot.Does.CLARITY to "Clarity", Spot.Does.GLOW to "Glow", Spot.Does.HAZE to "Clear the haze", Spot.Does.TINT to "Green to pink")

private fun name(s: Spot, things: List<Thing>) = when (s.kind) { Spot.Kind.POINT -> "Colour point"; Spot.Kind.ROUND -> "Circle"; Spot.Kind.LINE -> "Straight blend"; Spot.Kind.BRUSH -> "Brush"; else -> s.box?.let { b -> things.firstOrNull { abs(it.box.x0 - b[0]) < 1e-3 && abs(it.box.y0 - b[1]) < 1e-3 } }?.let { called(it) } ?: "Subject" }
/** Two people get a word for where they stand, so that the names can be told apart. */
private fun called(t: Thing, all: List<Thing>): String { val same = all.filter { it.name == t.name }.sortedBy { it.box.cx() }; if (same.size < 2) return called(t); val i = same.indexOf(t); return called(t) + if (i == 0) ", left" else if (i == same.size - 1) ", right" else ", middle" }
private fun called(t: Thing) = t.name.replace('_', ' ').replaceFirstChar { it.uppercase() }

/** Up to three things worth choosing by themselves, the most important first. */
private fun worth(l: List<Thing>) = l.filter { it.sure > .45 && it.box.w() * it.box.h() > .008 }.sortedByDescending { it.sure * kotlin.math.sqrt(it.box.w() * it.box.h()) * (if (it.name == "person") 1.6 else 1.0) }.distinctBy { if (it.name == "person") it.box.toString() else it.name }.take(3)

@Composable
fun SpotPanel(m: EditModel, hand: Hand, o: Original, warp: Warp, lay: Lay, hold: (String?) -> Unit) {
    LaunchedEffect(o) { m.lookForThings() }
    val s = m.edit.spots.getOrNull(m.chosen)
    if (s == null) Column(Modifier.fillMaxSize().padding(top = 6.dp, bottom = 6.dp), Arrangement.spacedBy(8.dp)) {
        // A new spot starts in the middle of what can be seen, and as big as suits it.
        val mid = remember(lay, warp) { val q = warp.source((lay.seen.x0 + lay.seen.x1) / 2, (lay.seen.y0 + lay.seen.y1) / 2); Offset(q[0].toFloat().coerceIn(0f, 1f), q[1].toFloat().coerceIn(0f, 1f)) }
        val wide = (min(lay.seen.w() * warp.outW(), lay.seen.h() * warp.outH()) / max(o.w, o.h)).toFloat()
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            val l = worth(m.things); l.forEach { t -> Labelled(if (t.name == "person") R.drawable.ic_person else R.drawable.ic_frame, called(t, l), true, if (l.count { it.name == t.name } > 1) 104.dp else 84.dp) { m.addSpot(Spot.Kind.SUBJECT, 0f, 0f, wide, t.box) } }
            Labelled(R.drawable.ic_brush, "Brush", true, 72.dp) { hand.erase = false; m.addSpot(Spot.Kind.BRUSH, mid.x, mid.y, wide) }
            Labelled(R.drawable.ic_spot, "Colour point", true, 88.dp) { m.addSpot(Spot.Kind.POINT, mid.x, mid.y, wide) }
            Labelled(R.drawable.ic_round, "Circle", true, 72.dp) { m.addSpot(Spot.Kind.ROUND, mid.x, mid.y, wide) }
            Labelled(R.drawable.ic_blend, "Straight", true, 76.dp) { m.addSpot(Spot.Kind.LINE, mid.x, mid.y, wide) }
        }
        if (m.edit.spots.isNotEmpty()) Pills(m.edit.spots.mapIndexed { i, q -> "${i + 1}  ${name(q, m.things)}" }, -1, { m.chosen = it })
        else Text("Changes one part and leaves the rest alone. Choose how to pick that part.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
    else key(m.chosen) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().height(48.dp), Arrangement.spacedBy(2.dp), Alignment.CenterVertically) {
                Tap(R.drawable.ic_back, "All spots") { m.chosen = -1 }
                if (s.drawn()) Two("Paint", "Rub out", hand.erase) { hand.erase = it } else Text(name(s, m.things), style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Spacer(Modifier.weight(1f))
                Tap(R.drawable.ic_swap, if (s.outside) "Work on the spot itself" else "Work on everything but the spot", s.outside) { m.spot { it.outside = !it.outside }; m.settle() }
                Tap(R.drawable.ic_trash, "Remove this spot") { m.removeSpot() }
            }
            Bars {
                val percent = { v: Float -> "${v.roundToInt()}" }; val size = @Composable { Bar("Brush size", hand.brush, { hand.brush = it }, {}, from = 0f, rest = 35f, hold = { hand.sizing = it }, says = percent) }
                if (s.kind == Spot.Kind.BRUSH) size()
                DOES.forEach { (d, n) -> val i = d.ordinal; Bar(n, s.by[i], { v -> m.spot { it.by[i] = v.roundToInt().toFloat() }; hold("$n ${signed(v)}") }, m::settle, hold = { hold(if (it) "$n ${signed(s.by[i])}" else null) }) }
                if (s.kind == Spot.Kind.SUBJECT) size()
                if (s.kind == Spot.Kind.POINT) Bar("How alike", 100 - s.reach * 100, { v -> m.spot { it.reach = 1 - v / 100 } }, m::settle, from = 0f, rest = 50f, hold = { hand.showing = it }, says = percent)
                if (s.kind != Spot.Kind.LINE) Bar("Soft edge", s.soft * 100, { v -> m.spot { it.soft = v / 100 } }, m::settle, from = 0f, rest = if (s.kind == Spot.Kind.BRUSH) 70f else if (s.kind == Spot.Kind.SUBJECT) 50f else 60f, hold = { hand.showing = it }, says = percent)
            }
        }
    }
}

@Composable
fun RepairPanel(m: EditModel, hand: Hand, zoom: Float) = Column(Modifier.fillMaxSize().padding(top = 10.dp, bottom = 6.dp), Arrangement.spacedBy(10.dp)) {
    Bar("Size", hand.mend, { hand.mend = it }, {}, from = 0f, rest = 25f, hold = { hand.sizing = it }, says = { "${it.roundToInt()}" })
    if (m.edit.repairs.getOrNull(m.repair) != null) Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
        Labelled(R.drawable.ic_next, "Another patch", true, act = m::otherPatch); Labelled(R.drawable.ic_trash, "Take it away", true, act = m::removeRepair)
    }
    else Text("Tap a spot, a speck or a bit of litter. It's covered with picture from close by." + if (zoom < 1.5f) " Zoom in with two fingers for small ones." else "", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun Tap(icon: Int, says: String, on: Boolean = false, act: () -> Unit) = Box(Modifier.size(48.dp).clip(CircleShape).background(if (on) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent).clickable(role = Role.Button, onClick = act).semantics { contentDescription = says; stateDescription = if (on) "On" else "" }, Alignment.Center) { Glyph(icon, null, tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) }

/** A switch between two words. */
@Composable
private fun Two(a: String, b: String, second: Boolean, pick: (Boolean) -> Unit) = Row(Modifier.height(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
    listOf(a to false, b to true).forEach { (n, v) -> Box(Modifier.height(36.dp).clip(CircleShape).background(if (v == second) MaterialTheme.colorScheme.secondary else Color.Transparent).clickable(role = Role.Tab) { pick(v) }.padding(horizontal = 16.dp), Alignment.Center) { Text(n, color = if (v == second) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelLarge) } }
}
