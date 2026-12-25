package com.mdhaarishussain.findyourshot

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mdhaarishussain.findyourshot.core.edit.Colour
import com.mdhaarishussain.findyourshot.core.edit.Curve
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

fun signed(v: Float) = v.roundToInt().let { if (it > 0) "+$it" else if (it < 0) "\u2212${-it}" else "0" }

/**
 * One slider: a bar as wide as the screen with its name and number inside it, so that the whole of it can be dragged. It moves with the finger from where it
 * stands and never jumps. A double tap puts it back.
 */
@Composable
fun Bar(name: String, value: Float, change: (Float) -> Unit, done: () -> Unit, modifier: Modifier = Modifier, from: Float = -100f, to: Float = 100f, rest: Float = 0f, faded: Boolean = false, hold: (Boolean) -> Unit = {}, tint: Color = Marker, says: (Float) -> String = ::signed) {
    val now by rememberUpdatedState(value); val set by rememberUpdatedState(change); val end by rememberUpdatedState(done); val held by rememberUpdatedState(hold); var active by remember { mutableStateOf(false) }; val touch = LocalHapticFeedback.current
    val back by animateColorAsState(if (active) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainer, label = "bar")
    val changed = abs(value - rest) > (to - from) * .002f
    Row(
        modifier.fillMaxWidth().height(46.dp).alpha(if (faded) .32f else 1f).systemGestureExclusion().clip(MaterialTheme.shapes.medium).background(back)
            .drawBehind {
                val x = { v: Float -> (v - from) / (to - from) * size.width }; val a = x(rest.coerceIn(from, to)); val b = x(value.coerceIn(from, to))
                if (changed) drawRect(tint.copy(alpha = .20f), Offset(minOf(a, b), 0f), Size(abs(b - a), size.height))
                if (rest > from) drawLine(Color.White.copy(alpha = .22f), Offset(a, size.height - 7.dp.toPx()), Offset(a, size.height), 1.5.dp.toPx())
                val w = (if (active) 5 else 3.5f).toFloat().dp.toPx(); val c = b.coerceIn(w, size.width - w); drawRoundRect(if (changed || active) tint else Color.White.copy(alpha = .5f), Offset(c - w / 2, 9.dp.toPx()), Size(w, size.height - 18.dp.toPx()), CornerRadius(w))
            }
            .pointerInput(from, to) { detectTapGestures(onDoubleTap = { set(rest); end(); touch.performHapticFeedback(HapticFeedbackType.LongPress) }) }
            .pointerInput(from, to) {
                var raw = 0f
                detectHorizontalDragGestures(onDragStart = { raw = now; active = true; held(true) }, onDragEnd = { active = false; held(false); end() }, onDragCancel = { active = false; held(false); end() }) { c, d ->
                    c.consume(); val was = raw; raw = (raw + d / size.width * (to - from)).coerceIn(from, to)
                    if ((was - rest) * (raw - rest) < 0) touch.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    set(if (abs(raw - rest) < (to - from) * .006f) rest else raw)
                }
            }
            .clearAndSetSemantics { contentDescription = name; stateDescription = says(value); progressBarRangeInfo = ProgressBarRangeInfo(value, from..to); setProgress { set(it.coerceIn(from, to)); end(); true } }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(says(value), color = if (changed) tint else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"))
    }
}

/** A row of choices, of which one is on. */
@Composable
fun Pills(names: List<String>, on: Int, pick: (Int) -> Unit, modifier: Modifier = Modifier) = Row(modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
    names.forEachIndexed { i, n ->
        val me = i == on
        Box(Modifier.height(38.dp).clip(CircleShape).background(if (me) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceContainerHigh).clickable(role = Role.Tab) { pick(i) }.semantics { selected = me }.padding(horizontal = 13.dp), Alignment.Center) {
            Text(n, color = if (me) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

/** The tone curve. Tap to add a point, drag it, double tap to take it away. */
@Composable
fun CurveBox(curve: Curve, ink: Color, change: (Curve) -> Unit, done: () -> Unit, modifier: Modifier = Modifier) {
    val now by rememberUpdatedState(curve); val set by rememberUpdatedState(change); val end by rememberUpdatedState(done); val grid = Color.White.copy(alpha = .10f)
    Canvas(
        modifier.clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainer).systemGestureExclusion().semantics { contentDescription = "Tone curve" }
            .pointerInput(Unit) { detectTapGestures(onTap = { p -> val x = p.x / size.width; val c = now.copy(); if (abs(1 - p.y / size.height - c.at(x)) < .2f) { c.grab(x, c.at(x), .075f); if (c.points.size > now.points.size) { set(c); end() } } }, onDoubleTap = { p -> val i = now.points.indices.minByOrNull { abs(now.points[it][0] - p.x / size.width) } ?: -1; if (i > 0 && i < now.points.size - 1 && abs(now.points[i][0] - p.x / size.width) < .1f) { set(now.copy().also { it.points.removeAt(i) }); end() } }) }
            .pointerInput(Unit) {
                var i = -1; var c = now
                detectDragGestures(onDragStart = { p -> c = now.copy(); i = c.grab(p.x / size.width, c.at(p.x / size.width), .075f) }, onDragEnd = { i = -1; end() }, onDragCancel = { i = -1; end() }) { e, d ->
                    e.consume(); if (i >= 0) { c = c.copy(); val q = c.points[i]; c.move(i, q[0] + d.x / size.width, q[1] - d.y / size.height); set(c) }
                }
            },
    ) {
        for (k in 1..3) { drawLine(grid, Offset(size.width * k / 4, 0f), Offset(size.width * k / 4, size.height)); drawLine(grid, Offset(0f, size.height * k / 4), Offset(size.width, size.height * k / 4)) }
        drawLine(grid, Offset(0f, size.height), Offset(size.width, 0f))
        val p = Path(); for (k in 0..64) { val x = k / 64f; val y = size.height * (1 - curve.at(x)); if (k == 0) p.moveTo(0f, y) else p.lineTo(x * size.width, y) }
        drawPath(p, ink, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
        for (q in curve.points) { val o = Offset(q[0] * size.width, (1 - q[1]) * size.height); drawCircle(Color(0xFF11120F), 8.dp.toPx(), o); drawCircle(ink, 5.5.dp.toPx(), o) }
    }
}

/** A round field of colours. The further from the middle, the more of the colour. */
@Composable
fun Wheel(hue: Float, much: Float, change: (Float, Float) -> Unit, done: () -> Unit, modifier: Modifier = Modifier) {
    val set by rememberUpdatedState(change); val end by rememberUpdatedState(done); val ring = remember { List(49) { Color(Colour.show(.74, .15, it % 48 * 7.5)) } }
    fun at(p: Offset, r: Float): Pair<Float, Float> { val d = p - Offset(r, r); return ((Math.toDegrees(atan2(d.y, d.x).toDouble()) + 360) % 360).toFloat() to (hypot(d.x, d.y) / (r * .92f) * 100).coerceIn(0f, 100f) }
    Canvas(
        modifier.aspectRatio(1f).semantics { contentDescription = "Colour wheel"; stateDescription = "${much.roundToInt()} of 100" }
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { set(0f, 0f); end() }, onTap = { val (h, a) = at(it, size.width / 2f); set(h, a); end() }) }
            .pointerInput(Unit) { detectDragGestures(onDragEnd = { end() }, onDragCancel = { end() }) { e, _ -> e.consume(); val (h, a) = at(e.position, size.width / 2f); set(h, a) } },
    ) {
        val r = size.minDimension / 2; drawCircle(Brush.sweepGradient(ring), r); drawCircle(Brush.radialGradient(0f to Color(0xFF8D8C86), .25f to Color(0xD98D8C86), 1f to Color(0x008D8C86)), r)
        val a = Math.toRadians(hue.toDouble()); val o = center + Offset((cos(a) * r * .92 * much / 100).toFloat(), (sin(a) * r * .92 * much / 100).toFloat())
        drawCircle(Color.Black.copy(alpha = .35f), 12.dp.toPx(), o); drawCircle(Color.White, 10.dp.toPx(), o, style = Stroke(3.dp.toPx()))
    }
}

/** A round button that shows a colour. */
@Composable
fun Dot(c: Color, on: Boolean, changed: Boolean, says: String, pick: () -> Unit) = Box(Modifier.size(38.dp).clip(CircleShape).clickable(onClick = pick).semantics { contentDescription = says; selected = on }, Alignment.Center) {
    Canvas(Modifier.fillMaxSize()) { val r = size.minDimension / 2; drawCircle(c, if (on) r - 7.dp.toPx() else r - 5.dp.toPx()); if (on) drawCircle(Color.White, r - 2.dp.toPx(), style = Stroke(2.5.dp.toPx())); if (changed && !on) drawCircle(Color.White, 2.5.dp.toPx()) }
}
