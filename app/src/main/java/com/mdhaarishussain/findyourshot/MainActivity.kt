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
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
        setContent { FindYourShotTheme { Surface(Modifier.fillMaxSize()) { Home() } } }
    }
}

@Composable
private fun Home(m: ShotModel = viewModel()) {
    val context = LocalContext.current; val view = LocalView.current
    fun allowed() = context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    var camera by remember { mutableStateOf(allowed()) }; var refused by rememberSaveable { mutableStateOf(false) }
    var settings by rememberSaveable { mutableStateOf(false) }; var choosing by rememberSaveable { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { camera = it; refused = !it }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { if (it != null) m.openPhoto(it) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { camera = allowed() }
    DisposableEffect(m) { m.onFit = { view.post { view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS) } }; onDispose { m.onFit = {} } }

    val bar = remember { SnackbarHostState() }
    LaunchedEffect(m.message) { m.message?.let { bar.showSnackbar(it, withDismissAction = true, duration = SnackbarDuration.Long); m.message = null } }

    Box(Modifier.fillMaxSize()) {
        when {
            m.opened != null -> PhotoScreen(m)
            camera -> CameraScreen(m, onSettings = { settings = true }, onPhotos = { choosing = true })
            else -> Welcome(refused, onAllow = {
                if (refused) context.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))) else ask.launch(Manifest.permission.CAMERA)
            }, onPhotos = { choosing = true }, onSettings = { settings = true })
        }
        if (choosing) ChooseSheet(onClose = { choosing = false }, onGallery = { choosing = false; pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, onSample = { choosing = false; m.openSample(it) })
        if (settings) SettingsScreen(m) { settings = false }
        SnackbarHost(bar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 12.dp, end = 12.dp, bottom = 104.dp))
    }
    BackHandler(enabled = settings || m.opened != null || m.stage !is Stage.Ready) {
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
