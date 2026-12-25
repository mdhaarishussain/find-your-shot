package com.mdhaarishussain.findyourshot

import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.mdhaarishussain.findyourshot.core.Box as Part
import com.mdhaarishussain.findyourshot.core.edit.Guides
import com.mdhaarishussain.findyourshot.core.edit.Looks

@Composable
fun Glyph(@DrawableRes id: Int, says: String?, modifier: Modifier = Modifier, tint: Color = androidx.compose.material3.LocalContentColor.current) = Icon(painterResource(id), says, modifier, tint)

/** The shared shape of every working screen: a slim bar, one big picture, and what to do about it. */
@Composable
private fun Stagey(bar: @Composable RowScope.() -> Unit, picture: @Composable BoxScope.() -> Unit, panel: @Composable () -> Unit) = BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
    val tall = min(maxWidth * 4 / 3, maxHeight - 52.dp - 224.dp)
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) { bar() }
        Box(Modifier.height(tall).aspectRatio(3 / 4f, matchHeightConstraintsFirst = true).clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainerLowest), contentAlignment = Alignment.Center, content = picture)
        Column(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 20.dp, vertical = 14.dp), verticalArrangement = Arrangement.SpaceBetween) { panel() }
    }
}

// ---------------------------------------------------------------- camera

@Composable
fun CameraScreen(m: ShotModel, loaded: List<String>, onSettings: () -> Unit, onPhotos: () -> Unit, onFinish: (ToFinish) -> Unit) {
    val context = LocalContext.current; val owner = LocalLifecycleOwner.current; val view = remember { PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE; scaleType = PreviewView.ScaleType.FIT_CENTER } }
    var rig by remember { mutableStateOf<Rig?>(null) }
    LaunchedEffect(owner, m.restarts) {
        try { m.rig?.stop(); m.rig = null; rig = null; m.cameraTrouble = null; rig = Rig.start(context, owner, view, m::frame).also { m.rig = it; m.cameraSeen = it.describe() } } catch (e: CancellationException) { throw e } catch (e: Exception) { android.util.Log.e(ShotModel.TAG, "camera", e); m.cameraTrouble = e.message ?: e.javaClass.simpleName }
    }
    DisposableEffect(owner) { onDispose { m.rig?.stop(); m.rig = null; if (m.opened == null) m.startOver() } }
    // The camera goes back to no zoom while the app is hidden.
    LifecycleEventEffect(Lifecycle.Event.ON_START) { m.rig?.let { it.zoomTo(it.zoom) } }

    // The look lies over the moving picture only. The photo itself is taken without it, and a second copy gets it.
    LaunchedEffect(m.film) { LiveLook.over(view, m.film?.let { withContext(Dispatchers.Default) { m.looks.cube(it) } }) }

    val stage = m.stage; val zoomed = remember { mutableStateOf(1f) }
    Stagey(
        bar = {
            TextButton(onClick = onSettings, contentPadding = PaddingValues(horizontal = 12.dp)) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(if (m.connected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)); Spacer(Modifier.width(8.dp))
                Text(if (m.connected) "${m.service.label} connected" else "AI not connected yet", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.weight(1f))
            IconButton(m::nextLines) { Icon(painterResource(R.drawable.ic_guide), "Guide lines: ${guideName(m.lines)}", tint = if (m.lines == Guides.Kind.NONE) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary) }
            IconButton(onSettings) { Glyph(R.drawable.ic_settings, "Settings") }
        },
        picture = {
            AndroidView({ view }, Modifier.fillMaxSize().pointerInput(rig) { detectTapGestures { if (m.stage is Stage.Ready) rig?.focus(it.x, it.y) } })
            when (stage) {
                is Stage.Looking -> TryingFrames()
                is Stage.Guiding -> {
                    if (!m.lost) PinnedFrame({ m.look }, { m.missing })
                    val say by remember { derivedStateOf { when { m.lost -> "I lost the spot"; m.missing -> "Hold steady"; else -> m.look?.say ?: "" } } }; val fits by remember { derivedStateOf { m.look?.fits == true && !m.missing } }
                    if (say.isNotEmpty()) Says(say, fits, Modifier.align(Alignment.TopCenter).padding(top = 14.dp))
                }
                is Stage.Taken -> Image(stage.picture.asImageBitmap(), "The photo you took", Modifier.fillMaxSize().background(Color.Black), contentScale = ContentScale.Fit)
                Stage.Ready -> rig?.let { r -> if (m.lines != Guides.Kind.NONE) Canvas(Modifier.fillMaxSize()) { guideLines(m.lines, m.linesTurn, Rect(0f, 0f, size.width, size.height), .4f) }; Dials(m, r, loaded, zoomed.value, Modifier.align(Alignment.BottomCenter)) { z -> zoomed.value = z; r.zoomTo(z) } }
            }
            if (m.cameraTrouble != null) Column(Modifier.align(Alignment.Center).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("The camera didn't start", style = MaterialTheme.typography.titleLarge); Spacer(Modifier.height(8.dp))
                Text("Another app may be using it. Close that app and try again, or restart the phone. You can still find the shot in a photo.", color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center); Spacer(Modifier.height(20.dp))
                FilledTonalButton(m::restartCamera, Modifier.height(52.dp)) { Text("Try again") }
            }
        },
        panel = {
            val shoot = { m.take(ContextCompat.getMainExecutor(context)) }
            when (stage) {
                Stage.Ready -> {
                    Words("There's a photo in here", "Point at the whole scene. I'll show you where it is.")
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        FilledTonalIconButton(onPhotos, Modifier.size(56.dp)) { Glyph(R.drawable.ic_photo, "Use a photo instead") }
                        Button(m::find, Modifier.weight(1f).height(64.dp), enabled = rig != null, shape = CircleShape) { Glyph(R.drawable.ic_frame, null); Spacer(Modifier.width(10.dp)); Text("Find the shot", style = MaterialTheme.typography.titleMedium) }
                        Shutter(56, false, rig != null && !m.busy, shoot)
                    }
                }
                is Stage.Looking -> Waiting(stage.by, "Keep pointing at the scene.") { m.startOver() }
                is Stage.Guiding -> {
                    IdeaWords(stage)
                    if (m.lost) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        FilledTonalButton({ m.startOver() }, Modifier.weight(1f).height(56.dp)) { Text("Start over") }
                        Button({ m.startOver(); m.find() }, Modifier.weight(1f).height(56.dp)) { Text("Look again") }
                    } else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Labelled(R.drawable.ic_next, "Another idea", stage.found.ideas.size > 1, act = m::nextIdea)
                        val fits by remember { derivedStateOf { m.look?.fits == true } }; Shutter(76, fits, !m.busy, shoot)
                        Labelled(R.drawable.ic_close, "Start over", true) { m.startOver() }
                    }
                }
                is Stage.Taken -> TakenPanel(m, stage, "Take another", onFinish)
            }
        },
    )
}

/** The live instruction. It is read out, too. */
@Composable
private fun Says(text: String, fits: Boolean, modifier: Modifier) {
    val back by animateColorAsState(if (fits) Marker else Color(0xD9181915), label = "says"); val ink = if (fits) Color(0xFF2A1D00) else Color.White
    Surface(modifier.semantics { liveRegion = LiveRegionMode.Polite }, shape = CircleShape, color = back, contentColor = ink) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) { if (fits) { Glyph(R.drawable.ic_check, null, Modifier.size(20.dp)); Spacer(Modifier.width(6.dp)) }; Text(text, style = MaterialTheme.typography.titleMedium) }
    }
}

private enum class Under { Nothing, Looks, Light }

/** What can be set before the photo is taken: the look, the zoom and the brightness. */
@Composable
private fun Dials(m: ShotModel, r: Rig, loaded: List<String>, now: Float, modifier: Modifier, zoom: (Float) -> Unit) = Column(modifier.fillMaxWidth().padding(12.dp), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
    var open by rememberSaveable { mutableStateOf(Under.Nothing) }; var stops by remember(r) { mutableStateOf(0f) }
    when (open) {
        Under.Looks -> { val all = remember(loaded) { listOf<String?>(null) + loaded + Looks.ALL.map { it.id } }; Pills(all.map { if (it == null) "None" else filmName(it) }, all.indexOf(m.film), { m.useFilm(all[it]) }) }
        Under.Light -> Bar("Brightness", stops, { stops = it; r.lightTo(it) }, {}, from = r.darkest, to = r.brightest, says = { (if (it > .04f) "+" else if (it < -.04f) "\u2212" else "") + "%.1f".format(java.util.Locale.ROOT, kotlin.math.abs(it)) })
        Under.Nothing -> {}
    }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Round(R.drawable.ic_look, "Look: ${m.film?.let(::filmName) ?: "none"}", m.film != null, open == Under.Looks) { open = if (open == Under.Looks) Under.Nothing else Under.Looks }
        Zooms(r, now, Modifier, zoom)
        if (r.brightest > r.darkest) Round(R.drawable.ic_light, "Brightness", kotlin.math.abs(stops) > .04f, open == Under.Light) { open = if (open == Under.Light) Under.Nothing else Under.Light } else Spacer(Modifier.size(50.dp))
    }
}

@Composable
private fun Round(@DrawableRes id: Int, says: String, set: Boolean, open: Boolean, act: () -> Unit) = Box(Modifier.size(50.dp).clip(CircleShape).background(if (open) Color(0xFF3E3F38) else Color(0x99181915)).clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = act).semantics { contentDescription = says }, Alignment.Center) { Glyph(id, null, tint = if (set) Marker else Color.White) }

@Composable
private fun Zooms(r: Rig, now: Float, modifier: Modifier, set: (Float) -> Unit) {
    val steps = remember(r) { listOfNotNull(r.least.takeIf { it < .9f }, 1f, 2f.takeIf { r.most >= 2f }) }
    if (steps.size > 1) Row(modifier.clip(CircleShape).background(Color(0x99181915)).padding(3.dp)) {
        steps.forEach { z ->
            val on = kotlin.math.abs(z - now) < .05f; val label = if (z < 1f) ".${(z * 10).toInt()}" else "${z.toInt()}"
            Box(Modifier.size(44.dp).clip(CircleShape).background(if (on) Color(0xFF3E3F38) else Color.Transparent).clickable { set(z) }.semantics { contentDescription = "Zoom $label times" }, Alignment.Center) { Text("$label\u00D7", color = if (on) Marker else Color.White, style = MaterialTheme.typography.labelLarge) }
        }
    }
}

@Composable
private fun Shutter(size: Int, ready: Boolean, enabled: Boolean, take: () -> Unit) {
    val fill by animateColorAsState(if (ready) Marker else Color.White, label = "shutter")
    Box(Modifier.size(size.dp).clip(CircleShape).border(3.dp, if (enabled) fill else Color.Gray, CircleShape).clickable(enabled, onClick = take).semantics { contentDescription = "Take the photo" }.padding(6.dp).clip(CircleShape).background(if (enabled) fill else Color.Gray))
}

@Composable
fun Labelled(@DrawableRes id: Int, label: String, enabled: Boolean, wide: androidx.compose.ui.unit.Dp = 96.dp, act: () -> Unit) = Column(Modifier.width(wide).clip(MaterialTheme.shapes.medium).clickable(enabled, onClick = act).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    val ink = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline
    Icon(painterResource(id), null, tint = ink); Spacer(Modifier.height(4.dp)); Text(label, color = ink, style = MaterialTheme.typography.labelMedium)
}

@Composable
private fun Words(title: String, body: String) = Column {
    Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
    if (body.isNotEmpty()) Text(body, Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun IdeaWords(g: Stage.Guiding) = Words(g.idea.tip, g.found.note ?: "${if (g.found.worth) "" else "Nothing here stands out, so this is my best try. "}${g.idea.why} Picked by ${g.found.by}.".trim())

@Composable
private fun Waiting(by: String, body: String, cancel: () -> Unit) {
    Words(if (by == "phone") "Looking for the photo" else "$by is looking for the photo", body)
    LinearProgressIndicator(Modifier.fillMaxWidth())
    TextButton(cancel, Modifier.fillMaxWidth()) { Text("Cancel") }
}

@Composable
private fun TakenPanel(m: ShotModel, t: Stage.Taken, again: String, onFinish: (ToFinish) -> Unit) {
    val context = LocalContext.current
    Words("Saved to your photos", if (t.film == null) "It's in Pictures, in the folder ${Pictures.FOLDER}." else "Twice: as it was, and in the look ${t.film}. Both are in the folder ${Pictures.FOLDER}.")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FilledTonalIconButton({ share(context, t.uri) }, Modifier.size(56.dp)) { Glyph(R.drawable.ic_share, "Share") }
        FilledTonalButton({ m.afterTaken() }, Modifier.weight(1f).height(56.dp), contentPadding = PaddingValues(horizontal = 8.dp)) { Text(again) }
        Button({ onFinish(t.finish) }, Modifier.weight(1f).height(56.dp), contentPadding = PaddingValues(horizontal = 8.dp)) { Glyph(R.drawable.ic_finish, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text("Finish it") }
    }
}

// ---------------------------------------------------------------- a photo from the gallery

@Composable
fun PhotoScreen(m: ShotModel, onFinish: (ToFinish) -> Unit) {
    val o = m.opened ?: return; val stage = m.stage; val b = o.picture
    Stagey(
        bar = { IconButton({ m.closePhoto() }) { Glyph(R.drawable.ic_back, "Back") }; Text("Your photo", style = MaterialTheme.typography.titleMedium); if (o.credit != null) Text(o.credit, Modifier.padding(start = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, maxLines = 2) },
        picture = {
            val shown = (stage as? Stage.Taken)?.picture ?: b
            Box(Modifier.aspectRatio(shown.width.toFloat() / shown.height, matchHeightConstraintsFirst = shown.width < shown.height * .75f)) {
                Image(remember(shown) { shown.asImageBitmap() }, "Your photo", Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                if (stage is Stage.Looking) TryingFrames()
                if (stage is Stage.Guiding) StillFrame(stage.idea.frame, b.width, b.height)
            }
        },
        panel = {
            when (stage) {
                is Stage.Looking -> Waiting(stage.by, "") { m.closePhoto() }
                is Stage.Guiding -> {
                    IdeaWords(stage)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        FilledTonalButton(m::nextIdea, Modifier.weight(1f).height(56.dp), enabled = stage.found.ideas.size > 1) { Text("Another idea") }
                        Button(m::saveCut, Modifier.weight(1f).height(56.dp), enabled = !m.busy) { Text("Save this photo") }
                    }
                }
                is Stage.Taken -> TakenPanel(m, stage, "Done", onFinish)
                Stage.Ready -> { Words("I couldn't read this one", "Try another photo."); Button({ m.closePhoto() }, Modifier.fillMaxWidth().height(56.dp)) { Text("Back") } }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChooseSheet(recent: List<Kept>, small: (String) -> Bitmap?, onClose: () -> Unit, onFind: () -> Unit, onFinish: () -> Unit, onSample: (Sample) -> Unit, onKept: (Kept) -> Unit) = ModalBottomSheet(onDismissRequest = onClose) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
        Text("Start from a photo", style = MaterialTheme.typography.titleLarge)
        Button(onFind, Modifier.fillMaxWidth().padding(top = 16.dp).height(56.dp)) { Glyph(R.drawable.ic_frame, null); Spacer(Modifier.width(10.dp)); Text("Find the shot in it") }
        FilledTonalButton(onFinish, Modifier.fillMaxWidth().padding(top = 10.dp).height(56.dp)) { Glyph(R.drawable.ic_finish, null); Spacer(Modifier.width(10.dp)); Text("Finish its light and colour") }
        if (recent.isNotEmpty()) {
            Text("Change a finish you made", Modifier.padding(top = 20.dp, bottom = 10.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) { recent.take(20).forEach { k -> KeptPicture(k, small, Modifier.size(92.dp).clip(MaterialTheme.shapes.medium).clickable { onKept(k) }) } }
        }
        Text("Or try one of these", Modifier.padding(top = 20.dp, bottom = 10.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Sample.entries.forEach { s -> SamplePicture(s, Modifier.weight(1f).aspectRatio(1f).clip(MaterialTheme.shapes.medium).clickable { onSample(s) }) } }
    }
}

@Composable
private fun KeptPicture(k: Kept, small: (String) -> Bitmap?, modifier: Modifier) {
    val b by produceState<Bitmap?>(null, k.id, k.at) { value = withContext(Dispatchers.IO) { small(k.id) } }
    b?.let { Image(remember(it) { it.asImageBitmap() }, "A finish you made", modifier, contentScale = ContentScale.Crop) } ?: Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant))
}

fun guideName(k: Guides.Kind) = when (k) { Guides.Kind.NONE -> "none"; Guides.Kind.THIRDS -> "thirds"; Guides.Kind.GOLDEN -> "golden ratio"; Guides.Kind.SPIRAL -> "golden spiral"; Guides.Kind.DIAGONALS -> "diagonals"; Guides.Kind.CENTRE -> "middle" }

@Composable
private fun SamplePicture(s: Sample, modifier: Modifier) {
    val context = LocalContext.current; val b by produceState<Bitmap?>(null, s) { value = withContext(Dispatchers.IO) { Pictures.sample(context, s.file) } }
    b?.let { Image(remember(it) { it.asImageBitmap() }, "Example: ${s.title}", modifier, contentScale = ContentScale.Crop) } ?: Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant))
}

// ---------------------------------------------------------------- first time

@Composable
fun Welcome(refused: Boolean, onAllow: () -> Unit, onPhotos: () -> Unit, onSettings: () -> Unit) {
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().height(52.dp)) { Spacer(Modifier.weight(1f)); IconButton(onSettings) { Glyph(R.drawable.ic_settings, "Settings") } }
        // The app's own pick on this scene, so that the picture shows exactly what the app does.
        Box(Modifier.fillMaxWidth().aspectRatio(4 / 3f).clip(MaterialTheme.shapes.large)) { SamplePicture(Sample.Meadow, Modifier.fillMaxSize()); StillFrame(Part(256.0, 48.0, 544.0, 336.0), 640, 480) }
        Text("You can feel there's a photo here. This shows you where.", Modifier.padding(top = 28.dp).widthIn(max = 460.dp), style = MaterialTheme.typography.headlineMedium)
        Text("Point your phone at a scene and tap once. A frame appears around the best photo in it. Turn and zoom until it fits.", Modifier.padding(top = 12.dp).widthIn(max = 460.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
        Button(onAllow, Modifier.fillMaxWidth().padding(top = 28.dp).height(56.dp)) { Text(if (refused) "Open the phone's settings to allow the camera" else "Allow the camera", textAlign = TextAlign.Center) }
        TextButton(onPhotos, Modifier.fillMaxWidth().padding(top = 4.dp).height(52.dp)) { Text("Try it on a photo first") }
        Text(Sample.Meadow.credit, Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outline, style = MaterialTheme.typography.labelSmall)
    }
}
