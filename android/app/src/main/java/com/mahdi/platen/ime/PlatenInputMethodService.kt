package com.mahdi.platen.ime

import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import com.mahdi.platen.MainActivity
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
    private var spaceId = 0
    private var backId = 0
    private var enterId = 0
    private var bellId = 0
    private val dictionary by lazy { WordDictionary(this) }
    private var typed = StringBuilder()
    private var speech: SpeechRecognizer? = null

    override fun onCreate() {
        super.onCreate()
        settingsRepo = DataStoreSettingsRepository(this)
        sounds = SoundPool.Builder().setMaxStreams(3).setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
        ).build()
        clickId = sounds?.load(this, R.raw.key_01, 1) ?: 0
        spaceId = sounds?.load(this, R.raw.space, 1) ?: 0
        backId = sounds?.load(this, R.raw.backspace, 1) ?: 0
        enterId = sounds?.load(this, R.raw.carriage_return, 1) ?: 0
        bellId = sounds?.load(this, R.raw.bell, 1) ?: 0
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
        view.keyScale = settings.keyboardSize
        view.waveStyle = settings.waveStyle
        refreshSuggestions()
    }

    override fun onText(text: String) {
        currentInputConnection?.commitText(text, 1)
        if (text == " " || text == "\n") {
            if (!passwordField()) dictionary.learn(typed.toString(), settings.keyboardLang)
            typed.clear()
        } else typed.append(text)
        refreshSuggestions()
    }

    override fun onSuggestion(word: String) {
        val ic = currentInputConnection ?: return
        if (typed.isNotEmpty()) ic.deleteSurroundingText(typed.length, 0)
        ic.commitText("$word ", 1)
        if (!passwordField()) dictionary.learn(word, settings.keyboardLang)
        typed.clear()
        refreshSuggestions()
    }

    override fun onBackspace() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) ic.commitText("", 1) else ic.deleteSurroundingText(1, 0)
        if (typed.isNotEmpty()) typed.deleteCharAt(typed.lastIndex)
        refreshSuggestions()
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

    override fun onFeedback(kind: String) {
        if (!settings.typewriterClick || !settings.sound) return
        val id = when (kind) {
            "space" -> spaceId
            "back" -> backId
            "enter" -> enterId
            else -> clickId
        }
        if (id != 0) sounds?.play(id, 0.9f, 0.9f, 1, 0, 1f)
        if (kind == "enter" && settings.bellOnEnter && bellId != 0) sounds?.play(bellId, 0.6f, 0.6f, 1, 0, 1f)
    }

    override fun onSettings() {
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    override fun onMic() {
        if (passwordField()) return
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            onSettings()
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return
        speech?.destroy()
        speech = SpeechRecognizer.createSpeechRecognizer(this)
        keyboard?.dictating = true
        speech?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) { keyboard?.voiceLevel = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f) }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) { keyboard?.dictating = false }
            override fun onResults(results: Bundle?) {
                val said = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                keyboard?.dictating = false
                ghostCommit(said)
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val locale = when (settings.keyboardLang) {
            "fa" -> "fa-IR"
            "ar" -> "ar"
            else -> "en-US"
        }
        speech?.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale).putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false))
    }

    override fun onStopDictation() {
        speech?.stopListening()
        keyboard?.dictating = false
    }

    private fun ghostCommit(text: String) {
        if (text.isEmpty()) return
        scope.launch {
            for (ch in text) {
                keyboard?.ghostPress(ch.toString())
                currentInputConnection?.commitText(ch.toString(), 1)
                kotlinx.coroutines.delay(45)
            }
            currentInputConnection?.commitText(" ", 1)
        }
    }

    private fun refreshSuggestions() {
        val view = keyboard ?: return
        view.suggestions = if (passwordField()) emptyList() else dictionary.suggest(typed.toString(), settings.keyboardLang)
    }

    private fun passwordField(): Boolean {
        val type = currentInputEditorInfo?.inputType ?: return false
        val variation = type and android.text.InputType.TYPE_MASK_VARIATION
        return variation == android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            variation == android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
            variation == android.text.InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
    }

    override fun onDestroy() {
        scope.cancel()
        speech?.destroy()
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
