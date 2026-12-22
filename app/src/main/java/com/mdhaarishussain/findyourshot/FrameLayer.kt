package com.mdhaarishussain.findyourshot

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp
import com.mdhaarishussain.findyourshot.core.Box as Part
import com.mdhaarishussain.findyourshot.core.Guide
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Dims everything but the photo and marks its corners. Corners run clockwise from the top left, 0 to 1 across the view. */
fun DrawScope.photoFrame(c: DoubleArray, fits: Boolean, faded: Boolean = false) {
    val p = List(4) { Offset((c[it * 2] * size.width).toFloat(), (c[it * 2 + 1] * size.height).toFloat()) }
    val inside = Path().apply { moveTo(p[0].x, p[0].y); for (i in 1..3) lineTo(p[i].x, p[i].y); close() }
    val round = Path().apply { fillType = PathFillType.EvenOdd; addRect(Rect(0f, 0f, size.width, size.height)); addPath(inside) }
    clipRect {
        drawPath(round, Color.Black.copy(alpha = if (faded) .35f else .56f))
        val a = if (faded) .45f else 1f
        if (fits) { drawPath(inside, Marker, style = Stroke(4.dp.toPx(), join = StrokeJoin.Round)); return@clipRect }
        drawPath(inside, Color.White.copy(alpha = .55f * a), style = Stroke(1.2.dp.toPx()))
        for (i in 0..3) for (n in listOf(p[(i + 1) % 4], p[(i + 3) % 4])) {
            val d = n - p[i]; val len = d.getDistance(); if (len < 1f) continue
            drawLine(Marker.copy(alpha = a), p[i], p[i] + d * (minOf(26.dp.toPx(), len * .3f) / len), 4.dp.toPx(), StrokeCap.Round)
        }
    }
}

/** The pinned frame over the live camera, or an arrow when it is out of view. */
@Composable
fun PinnedFrame(look: () -> Guide.Look?, missing: () -> Boolean) = Canvas(Modifier.fillMaxSize()) {
    val l = look() ?: return@Canvas
    photoFrame(l.corners, l.fits, missing())
    if (!l.inView && !missing()) {
        val s = minOf(size.width / 2 / maxOf(abs(l.wayX), .01), size.height / 2 / maxOf(abs(l.wayY), .01)).toFloat() - 40.dp.toPx()
        val at = center + Offset(l.wayX.toFloat(), l.wayY.toFloat()) * s; val way = Offset(l.wayX.toFloat(), l.wayY.toFloat()); val side = Offset(-way.y, way.x); val u = 11.dp.toPx()
        drawCircle(Marker, 24.dp.toPx(), at)
        drawPath(Path().apply { val a = at + way * u; val b = at - way * (u * .75f) + side * u; val c = at - way * (u * .75f) - side * u; moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); close() }, Color(0xFF2A1D00))
    }
}

/** While the scene is being looked at: one frame that tries different spots, which is what is really going on. */
@Composable
fun TryingFrames() {
    val e = remember { List(4) { i -> Animatable(TRIES[0][i]) } }
    LaunchedEffect(Unit) {
        var k = 0
        while (true) {
            k = (k + 1) % TRIES.size
            val jobs = e.mapIndexed { i, a -> launch { a.animateTo(TRIES[k][i], tween(620, easing = FastOutSlowInEasing)) } }
            jobs.forEach { it.join() }
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        val (l, t, r, b) = e.map { it.value * 1.0 }
        photoFrame(doubleArrayOf(l, t, r, t, r, b, l, b), fits = false, faded = true)
    }
}

private val TRIES = listOf(floatArrayOf(.1f, .2f, .9f, .8f), floatArrayOf(.42f, .12f, .94f, .5f), floatArrayOf(.08f, .4f, .56f, .88f), floatArrayOf(.3f, .3f, .84f, .7f), floatArrayOf(.06f, .1f, .5f, .54f), floatArrayOf(.36f, .5f, .96f, .95f))

/** A frame on a still picture. */
@Composable
fun StillFrame(part: Part, w: Int, h: Int) {
    val target = floatArrayOf((part.x0 / w).toFloat(), (part.y0 / h).toFloat(), (part.x1 / w).toFloat(), (part.y1 / h).toFloat()); val e = remember { List(4) { Animatable(target[it]) } }
    LaunchedEffect(part) { e.forEachIndexed { i, a -> launch { a.animateTo(target[i], tween(420, easing = FastOutSlowInEasing)) } } }
    Canvas(Modifier.fillMaxSize()) { val (l, t, r, b) = e.map { it.value * 1.0 }; photoFrame(doubleArrayOf(l, t, r, t, r, b, l, b), fits = false) }
}
