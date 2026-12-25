package com.mdhaarishussain.findyourshot

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.mdhaarishussain.findyourshot.core.SceneAi
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(m: ShotModel, edit: EditModel, onBack: () -> Unit) = Scaffold(topBar = { TopAppBar({ Text("Settings") }, navigationIcon = { IconButton(onBack) { Glyph(R.drawable.ic_back, "Back") } }) }) { room ->
    Column(Modifier.fillMaxSize().padding(room).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        m.crash?.let { CrashCard(it, m::forgetCrash) }
        Heading("AI that looks at the scene")
        AiCard(m)
        Heading("Photos")
        var whole by remember { mutableStateOf(m.settings.keepWhole) }
        fun flip() { whole = !whole; m.settings.keepWhole = whole }
        ListItem({ Text("Also keep the whole picture") }, Modifier.clickable { flip() }, supportingContent = { Text("Saves the full view next to the framed photo.") }, trailingContent = { Switch(whole, { flip() }) }, colors = ListItemDefaults.colors(containerColor = Color.Transparent))
        Heading("This phone")
        PhoneCheck(m, edit)
        Heading("About")
        Text("Version ${BuildConfig.VERSION_NAME}, an early version.\n\nWithout an AI connected, nothing leaves your phone. With one connected, each scan sends one small picture to that service with your key, and nothing else goes anywhere.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(CREDITS, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun Heading(t: String) = Text(t, Modifier.padding(top = 14.dp), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AiCard(m: ShotModel) = Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
    val scope = rememberCoroutineScope(); val s = m.service; var key by remember(s) { mutableStateOf("") }; var model by remember(s) { mutableStateOf(m.settings.model(s)) }; var trying by remember { mutableStateOf(false) }; var trouble by remember(s) { mutableStateOf<String?>(null) }
    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (m.connected) "${s.label} is connected and picks the photo." else "Not connected yet. Until then this phone picks on its own, and its picks are weaker.")
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            SceneAi.Service.entries.forEachIndexed { i, e -> SegmentedButton(e == s, { m.useService(e) }, SegmentedButtonDefaults.itemShape(i, SceneAi.Service.entries.size), enabled = !trying) { Text(e.label) } }
        }
        Text(COST.getValue(s), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        if (m.connected) {
            TextButton({ m.disconnect() }) { Text("Remove the key from this phone") }
        } else {
            OutlinedTextField(key, { key = it.trim(); trouble = null }, Modifier.fillMaxWidth(), label = { Text("Your ${s.label} API key") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false), isError = trouble != null, supportingText = { Text(trouble ?: "Kept locked on this phone. It is not part of the app.") })
            OutlinedTextField(model, { model = it.trim() }, Modifier.fillMaxWidth(), label = { Text("Model") }, singleLine = true)
            Button({ trying = true; scope.launch { trouble = m.connect(key, model); if (trouble == null) key = ""; trying = false } }, Modifier.fillMaxWidth().height(52.dp), enabled = key.length > 8 && !trying) { Text(if (trying) "Checking the key" else "Connect ${s.label}") }
        }
    }
}

@Composable
private fun PhoneCheck(m: ShotModel, edit: EditModel) = Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
    val context = LocalContext.current; val scope = rememberCoroutineScope(); var report by remember { mutableStateOf<String?>(null) }; var running by remember { mutableStateOf(false) }
    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Measures how fast the app runs here, so you can send the numbers when something is slow or broken.")
        report?.let { SelectionContainer { Text(it, Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLowest, MaterialTheme.shapes.small).padding(12.dp), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall) } }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton({ running = true; scope.launch { report = m.phoneCheck() + "\n" + edit.chipCheck(Pictures.sample(context, "meadow")); running = false } }, enabled = !running) { Text(if (running) "Checking" else "Check this phone") }
            if (report != null) TextButton({ copy(context, report!!) }) { Text("Copy") }
        }
    }
}

@Composable
private fun CrashCard(note: String, forget: () -> Unit) = Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
    val context = LocalContext.current
    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("The app stopped last time. Copy the note and send it, so it can be fixed.")
        Row { TextButton({ copy(context, note) }) { Text("Copy the note") }; TextButton(forget) { Text("Delete it") } }
    }
}

private fun copy(context: android.content.Context, text: String) = context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Find Your Shot", text))

private val COST = mapOf(
    SceneAi.Service.CLAUDE to "You need your own key from Anthropic's console, with a little credit on it. A scan with the default model costs roughly one to two US cents.",
    SceneAi.Service.GEMINI to "You need your own key from Google AI Studio. It has a free tier with limits, and Google may use what you send on the free tier to improve its products.",
)

private val CREDITS = """
Runs on this phone:
Crop ranking: Grid Anchor based Image Cropping by Hui Zeng and others, PyTorch version by lld533, MIT.
Photo rating: NIMA by idealo, Apache 2.0.
Object finder: YOLOX by Megvii, Apache 2.0.
ONNX Runtime by Microsoft, MIT. Android libraries by Google, Apache 2.0.

Example photos, all free of copyright (CC0):
${Sample.entries.joinToString("\n") { "${it.title}: ${it.credit.removeSuffix(", CC0")}" }}

This app is free software under the GNU GPL, version 3. Its code is at github.com/mdhaarishussain/find-your-shot.
""".trim()
