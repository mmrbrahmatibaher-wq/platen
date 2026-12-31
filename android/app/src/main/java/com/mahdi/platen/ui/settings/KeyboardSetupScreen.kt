package com.mahdi.platen.ui.settings

import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.mahdi.platen.ui.theme.LocalPalette

private const val IME_ID = "com.mahdi.platen/.ime.PlatenInputMethodService"

@Composable
fun KeyboardSetupScreen(onBack: () -> Unit) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current
    var enabled by remember { mutableStateOf(imeEnabled(context)) }
    var isDefault by remember { mutableStateOf(imeDefault(context)) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                enabled = imeEnabled(context)
                isDefault = imeDefault(context)
            }
        }
        lifecycle.lifecycle.addObserver(observer)
        onDispose { lifecycle.lifecycle.removeObserver(observer) }
    }
    Column(Modifier.fillMaxSize().background(p.background).statusBarsPadding().navigationBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(4.dp)) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("back")) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = p.onBackground)
            }
            Text("Platen keyboard", style = MaterialTheme.typography.titleLarge, color = p.onBackground)
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp)) {
            Text("Use Platen as the phone keyboard, in every app.", color = p.onBackground, style = MaterialTheme.typography.bodyLarge)
            Text("از صفحه‌کلید پلاتن در همه‌ی برنامه‌ها استفاده کن.", color = p.onBackground, modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(16.dp))
            StatusLine(if (enabled) "Platen is enabled." else "Platen is not enabled yet.", if (enabled) "پلاتن فعال است." else "پلاتن هنوز فعال نشده.", enabled)
            StatusLine(if (isDefault) "Platen is the current keyboard." else "Platen is not the current keyboard.", if (isDefault) "پلاتن صفحه‌کلید فعلی است." else "پلاتن صفحه‌کلید فعلی نیست.", isDefault)
            Spacer(Modifier.height(16.dp))
            Text("Step 1. Enable Platen.", color = p.onBackground)
            Text("گام ۱. پلاتن را فعال کن.", color = p.muted)
            val mic = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) {}
            Button(
                onClick = { mic.launch(android.Manifest.permission.RECORD_AUDIO) },
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("ime_mic"),
                shape = RoundedCornerShape(16.dp),
            ) { Text("Allow microphone for dictation") }
            Button(
                onClick = { context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("ime_enable"),
                shape = RoundedCornerShape(16.dp),
            ) { Text("Open keyboard settings") }
            Spacer(Modifier.height(16.dp))
            Text("Step 2. Choose Platen as the keyboard.", color = p.onBackground)
            Text("گام ۲. پلاتن را به‌عنوان صفحه‌کلید انتخاب کن.", color = p.muted)
            Button(
                onClick = { (context.getSystemService(InputMethodManager::class.java)).showInputMethodPicker() },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("ime_picker"),
                shape = RoundedCornerShape(16.dp),
            ) { Text("Show keyboard picker") }
        }
    }
}

@Composable
private fun StatusLine(en: String, fa: String, ok: Boolean) {
    val p = LocalPalette.current
    Text(en, color = if (ok) p.indicator else p.onBackground, modifier = Modifier.padding(top = 6.dp))
    Text(fa, color = p.muted)
}

private fun imeEnabled(context: android.content.Context): Boolean {
    val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_INPUT_METHODS).orEmpty()
    return enabled.split(':').any { it.substringBefore(';') == IME_ID || it.contains("com.mahdi.platen") }
}

private fun imeDefault(context: android.content.Context): Boolean {
    val current = Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD).orEmpty()
    return current == IME_ID || current.startsWith("com.mahdi.platen/")
}
