package com.mahdi.platen.ui.keyboard

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TypewriterKeyboard(
    themeId: String,
    langId: String,
    onType: (String) -> Unit,
    onBackspace: () -> Unit,
    onLanguage: (String) -> Unit,
    onDisable: () -> Unit,
) {
    val theme = KeyThemes.of(themeId)
    val lang = KeyLayouts.language(langId)
    var shift by remember { mutableStateOf(false) }
    var symbols by remember { mutableStateOf(false) }
    var joltX by remember { mutableFloatStateOf(0f) }
    var joltY by remember { mutableFloatStateOf(0f) }
    val jolt by animateFloatAsState(if (joltX != 0f || joltY != 0f) 1f else 0f, label = "jolt")
    fun bump() {
        joltX = (-1.5f + Math.random().toFloat() * 3f)
        joltY = (-1f + Math.random().toFloat() * 2f)
    }
    LaunchedEffect(joltX, joltY) {
        if (joltX != 0f || joltY != 0f) {
            delay(70)
            joltX = 0f
            joltY = 0f
        }
    }
    Column(
        Modifier.fillMaxWidth().offset(joltX.dp * jolt, joltY.dp * jolt).background(theme.base).padding(horizontal = 6.dp, vertical = 8.dp).testTag("typewriterKeyboard"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.padding(bottom = 4.dp)) {
            repeat(16) {
                Box(Modifier.width(7.dp).height(24.dp).clip(RoundedCornerShape(4.dp)).background(theme.bar))
            }
        }
        val rows = KeyLayouts.rows(langId, shift, symbols)
        rows.forEachIndexed { index, row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(vertical = 3.dp),
            ) {
                val keys = if (lang.rtl) row.reversed() else row
                if (index == 2) FnKey(if (shift) "⇧" else "shift", theme, wide = true) { shift = !shift }
                keys.forEach { ch ->
                    LetterKey(ch, theme) {
                        bump()
                        onType(ch)
                        if (shift && !symbols) shift = false
                    }
                }
                if (index == 2) BackKey(theme, onBackspace) { bump() }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 3.dp)) {
            FnKey(if (symbols) "ABC" else "123", theme, wide = true) { symbols = !symbols; shift = false }
            FnKey(lang.short, theme, wide = true) { onLanguage(KeyLayouts.next(langId)) }
            if (KeyLayouts.zwnj(langId)) FnKey("نیم", theme, wide = true) { bump(); onType("\u200c") }
            Box(
                Modifier.width(148.dp).height(36.dp).clip(RoundedCornerShape(18.dp)).background(theme.space).border(3.dp, theme.rim, RoundedCornerShape(18.dp))
                    .pointerInput(Unit) { detectTapGestures { bump(); onType(" ") } }
                    .testTag("tw-space"),
            )
            FnKey("↵", theme, wide = true) { bump(); onType("\n") }
            FnKey("⌨", theme, wide = true, onClick = onDisable)
        }
    }
}

@Composable
private fun LetterKey(label: String, theme: KeyTheme, onClick: () -> Unit) {
    var down by remember { mutableStateOf(false) }
    Box(
        Modifier.size(28.dp).offset(y = if (down) 4.dp else 0.dp).clip(CircleShape).background(theme.face).border(3.dp, theme.rim, CircleShape)
            .pointerInput(label) {
                detectTapGestures(onPress = {
                    down = true
                    tryAwaitRelease()
                    down = false
                    onClick()
                })
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = theme.ink, fontSize = if (label.length > 1) 9.sp else 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun FnKey(label: String, theme: KeyTheme, wide: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.height(32.dp).width(if (wide) 44.dp else 32.dp).clip(RoundedCornerShape(16.dp)).background(theme.face).border(3.dp, theme.rim, RoundedCornerShape(16.dp))
            .pointerInput(label) { detectTapGestures { onClick() } },
        contentAlignment = Alignment.Center,
    ) { Text(label, color = theme.ink, fontSize = 11.sp, maxLines = 1) }
}

@Composable
private fun BackKey(theme: KeyTheme, onBackspace: () -> Unit, bump: () -> Unit) {
    val scope = rememberCoroutineScope()
    Box(
        Modifier.height(32.dp).width(44.dp).clip(RoundedCornerShape(16.dp)).background(theme.back).border(3.dp, Color(0xFF6D1515), RoundedCornerShape(16.dp))
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    bump()
                    onBackspace()
                    val job: Job = scope.launch {
                        delay(380)
                        while (true) {
                            onBackspace()
                            delay(55)
                        }
                    }
                    tryAwaitRelease()
                    job.cancel()
                })
            }
            .testTag("tw-back"),
        contentAlignment = Alignment.Center,
    ) { Text("⌫", color = theme.backInk, fontSize = 14.sp) }
}
