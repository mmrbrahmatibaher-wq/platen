package com.mahdi.platen.ime

import android.inputmethodservice.InputMethodService
import android.media.AudioAttributes
import android.media.SoundPool
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import com.mahdi.platen.R
import com.mahdi.platen.data.DataStoreSettingsRepository
import com.mahdi.platen.data.Settings
import com.mahdi.platen.ui.keyboard.KeyThemes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Phone-wide typewriter keyboard. It never logs the text it commits, including passwords. */
class PlatenInputMethodService : InputMethodService(), TypewriterKeyboardView.Listener {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var settingsRepo: DataStoreSettingsRepository
    private var settings = Settings()
    private var keyboard: TypewriterKeyboardView? = null
    private var sounds: SoundPool? = null
    private var clickId = 0

    override fun onCreate() {
        super.onCreate()
        settingsRepo = DataStoreSettingsRepository(this)
        sounds = SoundPool.Builder().setMaxStreams(3).setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
        ).build()
        clickId = sounds?.load(this, R.raw.key_01, 1) ?: 0
        scope.launch { settings = settingsRepo.settings.first(); keyboard?.let(::applySettings) }
    }

    override fun onCreateInputView(): View {
        val view = TypewriterKeyboardView(this, this)
        keyboard = view
        applySettings(view)
        return view
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        scope.launch {
            settings = settingsRepo.settings.first()
            keyboard?.let(::applySettings)
            keyboard?.enterLabel = enterLabel(info)
        }
    }

    override fun onEvaluateFullscreenMode() = false

    private fun applySettings(view: TypewriterKeyboardView) {
        view.theme = KeyThemes.of(settings.keyTheme)
        view.lang = settings.keyboardLang
    }

    override fun onText(text: String) {
        currentInputConnection?.commitText(text, 1)
    }

    override fun onBackspace() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) ic.commitText("", 1) else ic.deleteSurroundingText(1, 0)
    }

    override fun onEnter() {
        val info = currentInputEditorInfo
        val action = info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        val noEnter = info?.imeOptions?.and(EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        if (!noEnter && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            currentInputConnection?.performEditorAction(action)
        } else {
            currentInputConnection?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
            currentInputConnection?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
        }
    }

    override fun onLanguage(lang: String) {
        settings = settings.copy(keyboardLang = lang)
        keyboard?.lang = lang
        scope.launch { settingsRepo.update { it.copy(keyboardLang = lang) } }
    }

    override fun onPicker() {
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
    }

    override fun onFeedback() {
        if (settings.typewriterClick && settings.sound && clickId != 0) sounds?.play(clickId, 0.7f, 0.7f, 1, 0, 1f)
    }

    override fun onDestroy() {
        scope.cancel()
        sounds?.release()
        super.onDestroy()
    }

    private fun enterLabel(info: EditorInfo?): String {
        return when (info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION)) {
            EditorInfo.IME_ACTION_SEND -> "Send"
            EditorInfo.IME_ACTION_SEARCH -> "Search"
            EditorInfo.IME_ACTION_GO -> "Go"
            EditorInfo.IME_ACTION_NEXT -> "Next"
            EditorInfo.IME_ACTION_DONE -> "Done"
            else -> "↵"
        }
    }
}
