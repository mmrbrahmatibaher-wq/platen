package com.mahdi.platen.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
                modifier = Modifier.fillMaxWidth().height(312.dp).testTag("keyboard_preview"),
            )
        }
    }
}

@Composable
fun WaveSettingsScreen(settings: Settings, onChange: ((Settings) -> Settings) -> Unit, onBack: () -> Unit) {
    val p = LocalPalette.current
    val styles = listOf("blackwater", "redbow", "squiggles", "cursive", "script", "beautiful", "talking")
    val cream = androidx.compose.ui.graphics.Color(0xFFF6F1E8)
    Column(Modifier.fillMaxSize().background(cream).statusBarsPadding().navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.align(Alignment.CenterStart)) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("back")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Dictation", tint = androidx.compose.ui.graphics.Color(0xFF2A2A2C))
                }
                Text("Dictation", color = androidx.compose.ui.graphics.Color(0xFF2A2A2C))
            }
            Text(
                "Wave",
                color = androidx.compose.ui.graphics.Color(0xFF1C1C1E),
                modifier = Modifier.align(Alignment.Center),
            )
        }
        WavePreview(
            style = settings.waveStyle,
            smear = true,
            compact = false,
            modifier = Modifier.fillMaxWidth().height(92.dp).padding(horizontal = 20.dp, vertical = 8.dp).testTag("wave_preview"),
        )
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            styles.forEach { style ->
                val kind = when (style) {
                    "blackwater" -> "Ink"
                    "redbow" -> "rainbow"
                    "squiggles" -> "blue"
                    "cursive" -> "blue"
                    "script" -> "blue"
                    "beautiful" -> "cyan"
                    else -> "purple"
                }
                val tile = when (style) {
                    "blackwater" -> androidx.compose.ui.graphics.Color(0xFF2A2A2E)
                    "redbow" -> androidx.compose.ui.graphics.Color(0xFFE24B8A)
                    "squiggles" -> androidx.compose.ui.graphics.Color(0xFF3D6BFF)
                    "cursive" -> androidx.compose.ui.graphics.Color(0xFF3D6BFF)
                    "script" -> androidx.compose.ui.graphics.Color(0xFF2F6FE0)
                    "beautiful" -> androidx.compose.ui.graphics.Color(0xFF3EC6E0)
                    else -> androidx.compose.ui.graphics.Color(0xFF8B5CF6)
                }
                Row(
                    Modifier.fillMaxWidth().clickable { onChange { it.copy(waveStyle = style) } }.padding(vertical = 10.dp).testTag("wave_$style"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WavePreview(
                        style = style,
                        smear = false,
                        compact = true,
                        modifier = Modifier.size(42.dp).background(tile.copy(alpha = 0.16f), RoundedCornerShape(10.dp)),
                    )
                    Column(Modifier.padding(start = 14.dp)) {
                        Text(style, color = if (settings.waveStyle == style) androidx.compose.ui.graphics.Color(0xFFB4332A) else androidx.compose.ui.graphics.Color(0xFF2A2A2C))
                        Text(kind, color = p.muted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun WavePreview(style: String, smear: Boolean, compact: Boolean, modifier: Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        val cream = androidx.compose.ui.graphics.Color(0xFFF6F1E8)
        drawRect(cream)
        if (smear) {
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(size.width * 0.08f, size.height * 0.62f)
                cubicTo(size.width * 0.28f, size.height * 0.18f, size.width * 0.46f, size.height * 0.78f, size.width * 0.62f, size.height * 0.42f)
                cubicTo(size.width * 0.74f, size.height * 0.16f, size.width * 0.86f, size.height * 0.58f, size.width * 0.94f, size.height * 0.36f)
            }
            drawPath(
                path,
                brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                    listOf(
                        androidx.compose.ui.graphics.Color(0xFFE24B8A),
                        androidx.compose.ui.graphics.Color(0xFFF0C14A),
                        androidx.compose.ui.graphics.Color(0xFF3CB371),
                        androidx.compose.ui.graphics.Color(0xFF3D6BFF),
                        androidx.compose.ui.graphics.Color(0xFFE24B8A),
                    ),
                ),
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = size.height * 0.28f,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                ),
            )
            return@Canvas
        }
        val mid = size.height / 2f
        val ink = androidx.compose.ui.graphics.Color(0xFF1C1C1E)
        when (style) {
            "blackwater" -> {
                var x = 8f
                while (x < size.width - 8f) {
                    val y = mid + kotlin.math.sin(x / 18f) * size.height * 0.22f
                    drawCircle(ink, if (compact) 2.2f else 3.4f, androidx.compose.ui.geometry.Offset(x, y))
                    x += if (compact) 7f else 11f
                }
            }
            "redbow" -> drawWave(mid, 0.26f, if (compact) 4f else 8f, androidx.compose.ui.graphics.Color(0xFFE24B8A))
            "beautiful" -> {
                val colors = listOf(0xFF3D6BFF, 0xFFE24B8A, 0xFFF0C14A, 0xFF3CB371)
                colors.forEachIndexed { i, c ->
                    drawWave(mid + (i - 1.5f) * (if (compact) 3f else 6f), 0.18f, if (compact) 3f else 5f, androidx.compose.ui.graphics.Color(c))
                }
            }
            "talking" -> {
                val bars = if (compact) 8 else 18
                val gap = size.width / (bars + 1f)
                val purple = androidx.compose.ui.graphics.Color(0xFF7C4ED6)
                for (i in 0 until bars) {
                    val h = size.height * (0.18f + 0.22f * (0.5f + 0.5f * kotlin.math.sin(i * 0.7f)))
                    drawRoundRect(
                        purple,
                        topLeft = androidx.compose.ui.geometry.Offset(i * gap + gap * 0.4f, mid - h),
                        size = androidx.compose.ui.geometry.Size(gap * 0.3f, h * 2f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f),
                    )
                }
            }
            else -> {
                val amp = when (style) {
                    "squiggles" -> 0.30f
                    "cursive" -> 0.22f
                    "script" -> 0.16f
                    else -> 0.24f
                }
                drawWave(mid, amp, if (compact) 2.4f else 3.6f, androidx.compose.ui.graphics.Color(0xFF305CDC))
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawWave(
    mid: Float,
    amp: Float,
    stroke: Float,
    color: androidx.compose.ui.graphics.Color,
) {
    val path = androidx.compose.ui.graphics.Path()
    var x = 6f
    path.moveTo(x, mid)
    while (x < size.width - 6f) {
        val y = mid + kotlin.math.sin(x / 22f) * size.height * amp
        path.lineTo(x, y)
        x += 6f
    }
    drawPath(path, color, style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round))
}
