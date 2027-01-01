package com.mahdi.platen.ui.keyboard

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.mahdi.platen.ime.TypewriterKeyboardView

@Composable
fun TypewriterKeyboard(
    themeId: String,
    langId: String,
    onType: (String) -> Unit,
    onBackspace: () -> Unit,
    onLanguage: (String) -> Unit,
    onDisable: () -> Unit,
) {
    AndroidView(
        factory = { ctx ->
            TypewriterKeyboardView(ctx, object : TypewriterKeyboardView.Listener {
                override fun onText(text: String) = onType(text)
                override fun onBackspace() = onBackspace()
                override fun onEnter() = onType("\n")
                override fun onLanguage(lang: String) = onLanguage(lang)
                override fun onPicker() {}
                override fun onFeedback(kind: String) {}
                override fun onSettings() = onDisable()
            })
        },
        update = { view ->
            view.theme = KeyThemes.of(themeId)
            view.lang = langId
        },
        modifier = Modifier.fillMaxWidth().height(286.dp).testTag("typewriterKeyboard"),
    )
}
