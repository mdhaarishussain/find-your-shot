package com.mdhaarishussain.findyourshot

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        shared.value = if (savedInstanceState == null) photoIn(intent) else androidx.core.os.BundleCompat.getParcelable(savedInstanceState, SHARED, Uri::class.java)
        setContent { FindYourShotTheme { Surface(Modifier.fillMaxSize()) { Home(shared) } } }
    }

    /** A photo that came from another app, by way of its share or edit button. */
    private val shared = mutableStateOf<Uri?>(null)
    override fun onSaveInstanceState(outState: Bundle) { super.onSaveInstanceState(outState); outState.putParcelable(SHARED, shared.value) }          // it may still wait for an answer
    private companion object { const val SHARED = "shared" }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); photoIn(intent)?.let { shared.value = it } }
    private fun photoIn(i: Intent?): Uri? = if (i == null || i.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) null else when (i.action) { Intent.ACTION_SEND -> androidx.core.content.IntentCompat.getParcelableExtra(i, Intent.EXTRA_STREAM, Uri::class.java); Intent.ACTION_EDIT -> i.data; else -> null }?.takeIf { it.scheme == "content" }
}

@Composable
private fun Home(shared: MutableState<Uri?>, m: ShotModel = viewModel(), edit: EditModel = viewModel()) {
    val context = LocalContext.current; val view = LocalView.current
    fun allowed() = context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    var camera by remember { mutableStateOf(allowed()) }; var refused by rememberSaveable { mutableStateOf(false) }
    var settings by rememberSaveable { mutableStateOf(false) }; var choosing by rememberSaveable { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { camera = it; refused = !it }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { if (it != null) m.openPhoto(it) }
    val finish = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { if (it != null) edit.open(ToFinish(it)) }
    remember(m, edit) { m.looks = edit.store; edit.finder = m::onPhone; true }
    // A photo from another app is opened at once, unless a finish would be lost. While a copy is being saved it waits.
    LaunchedEffect(Unit) { edit.takeUp() }
    val free = edit.awake && !edit.opening && edit.saving == null; val loses = shared.value != null && free && edit.unsaved
    LaunchedEffect(shared.value, free, loses) { val s = shared.value; if (s != null && free && !loses) { shared.value = null; settings = false; choosing = false; edit.open(ToFinish(s)) } }
    if (loses) AlertDialog({ shared.value = null }, { Button({ edit.save(edit.savedBefore) }) { Text("Save it first") } }, dismissButton = { TextButton({ edit.close() }) { Text("Don't save it") } }, title = { Text("Open the other photo?") }, text = { Text("The finish you're working on isn't saved yet.") })
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { edit.putDown() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { camera = allowed() }
    DisposableEffect(m) { m.onFit = { view.post { view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS) } }; onDispose { m.onFit = {} } }

    val bar = remember { SnackbarHostState() }
    LaunchedEffect(edit.message) { edit.message?.let { bar.showSnackbar(it, withDismissAction = true, duration = SnackbarDuration.Long); edit.message = null } }
    LaunchedEffect(m.message) { m.message?.let { bar.showSnackbar(it, withDismissAction = true, duration = SnackbarDuration.Long); m.message = null } }

    Box(Modifier.fillMaxSize()) {
        when {
            edit.original != null || edit.opening -> EditScreen(edit) { edit.close(); if (m.stage is Stage.Taken) m.afterTaken() }
            m.opened != null -> PhotoScreen(m) { edit.open(it) }
            camera -> CameraScreen(m, edit.loaded, onSettings = { settings = true }, onPhotos = { choosing = true }) { edit.open(it) }
            else -> Welcome(refused, onAllow = {
                if (refused) context.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))) else ask.launch(Manifest.permission.CAMERA)
            }, onPhotos = { choosing = true }, onSettings = { settings = true })
        }
        if (choosing) ChooseSheet(edit.recent, edit.store::small, onClose = { choosing = false }, onFind = { choosing = false; pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, onFinish = { choosing = false; finish.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, onSample = { choosing = false; m.openSample(it) }, onKept = { choosing = false; edit.open(ToFinish(it.photo, it.turn, kept = it)) })
        if (settings) SettingsScreen(m, edit) { settings = false }
        SnackbarHost(bar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 12.dp, end = 12.dp, bottom = 104.dp))
    }
    BackHandler(enabled = settings || edit.original == null && !edit.opening && (m.opened != null || m.stage !is Stage.Ready)) {
        when {
            settings -> settings = false
            m.stage is Stage.Taken -> m.afterTaken()
            m.opened != null -> m.closePhoto()
            else -> m.startOver()
        }
    }
}

fun share(context: android.content.Context, uri: Uri) {
    val send = Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    runCatching { context.startActivity(Intent.createChooser(send, null)) }
}
