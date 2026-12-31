package com.mahdi.platen.ui.settings

import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.mahdi.platen.data.Settings
import com.mahdi.platen.ime.TypewriterKeyboardView
import com.mahdi.platen.ui.keyboard.KeyThemes
import com.mahdi.platen.ui.theme.LocalPalette

@Composable
fun KeyboardAppearanceScreen(settings: Settings, onChange: ((Settings) -> Settings) -> Unit, onBack: () -> Unit, onOpenWave: () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().background(p.background).statusBarsPadding().navigationBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(4.dp)) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("back")) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = p.onBackground)
            }
            Text("Appearance", style = MaterialTheme.typography.titleLarge, color = p.onBackground)
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
            KeyThemes.all.forEach { theme ->
                Text(
                    theme.label,
                    color = if (settings.keyTheme == theme.id) p.indicator else p.onBackground,
                    modifier = Modifier.fillMaxWidth().clickable { onChange { it.copy(keyTheme = theme.id) } }.padding(vertical = 8.dp).testTag("appear_${theme.id}"),
                )
            }
            Text("Keyboard Size", color = p.onBackground, modifier = Modifier.padding(top = 12.dp))
            Text("Adjust how wide the keys appear on screen", color = p.muted, style = MaterialTheme.typography.bodySmall)
            Slider(
                value = settings.keyboardSize,
                onValueChange = { v -> onChange { it.copy(keyboardSize = v) } },
                valueRange = 0.85f..1.15f,
                modifier = Modifier.testTag("keyboard_size"),
            )
            Text("Dictation wave", color = p.onBackground, modifier = Modifier.clickable(onClick = onOpenWave).padding(vertical = 8.dp).testTag("open_wave"))
            AndroidView(
                factory = { ctx ->
                    TypewriterKeyboardView(ctx, object : TypewriterKeyboardView.Listener {
                        override fun onText(text: String) {}
                        override fun onBackspace() {}
                        override fun onEnter() {}
                        override fun onLanguage(lang: String) {}
                        override fun onPicker() {}
                        override fun onFeedback(kind: String) {}
                    })
                },
                update = { view ->
                    view.theme = KeyThemes.of(settings.keyTheme)
                    view.lang = settings.keyboardLang
                    view.keyScale = settings.keyboardSize
                    view.suggestions = listOf("hello", "سلام", "the")
                },
                modifier = Modifier.fillMaxWidth().height(300.dp).testTag("keyboard_preview"),
            )
        }
    }
}

@Composable
fun WaveSettingsScreen(settings: Settings, onChange: ((Settings) -> Settings) -> Unit, onBack: () -> Unit) {
    val p = LocalPalette.current
    val styles = listOf("blackwater", "redbow", "squiggles", "cursive", "script", "beautiful", "talking")
    Column(Modifier.fillMaxSize().background(p.background).statusBarsPadding().navigationBarsPadding().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("back")) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = p.onBackground)
            }
            Text("Wave", style = MaterialTheme.typography.titleLarge, color = p.onBackground)
        }
        AndroidView(
            factory = { ctx ->
                object : View(ctx) {
                    override fun onDraw(canvas: Canvas) {
                        canvas.drawColor(android.graphics.Color.rgb(244, 236, 220))
                        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            color = if (settings.waveStyle == "redbow") android.graphics.Color.rgb(180, 40, 40) else android.graphics.Color.BLACK
                            strokeWidth = 4f
                            style = android.graphics.Paint.Style.STROKE
                        }
                        val mid = height / 2f
                        var x = 0f
                        var prev = mid
                        while (x < width) {
                            val y = mid + kotlin.math.sin(x / 28f) * (height * 0.28f)
                            canvas.drawLine(x - 8f, prev, x, y, paint)
                            prev = y
                            x += 8f
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().height(180.dp).padding(vertical = 12.dp).testTag("wave_preview"),
        )
        styles.forEach { style ->
            Text(
                style,
                color = if (settings.waveStyle == style) p.indicator else p.onBackground,
                modifier = Modifier.fillMaxWidth().clickable { onChange { it.copy(waveStyle = style) } }.padding(vertical = 8.dp).testTag("wave_$style"),
            )
        }
    }
}
