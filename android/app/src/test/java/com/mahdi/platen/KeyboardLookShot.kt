package com.mahdi.platen

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mahdi.platen.ime.TypewriterKeyboardView
import com.mahdi.platen.ui.keyboard.KeyThemes
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestPlatenApp::class, qualifiers = "w390dp-h844dp-port-xxhdpi", sdk = [34])
class KeyboardLookShot {
    @Test fun shots() {
        val ctx = ApplicationProvider.getApplicationContext<TestPlatenApp>()
        shot(ctx, "cream", "en", null, "/tmp/shots/kb_cream.png")
        shot(ctx, "darkmatter", "en", null, "/tmp/shots/kb_dark.png")
        shot(ctx, "cream", "en", "g", "/tmp/shots/kb_press.png")
        shot(ctx, "cream", "fa", null, "/tmp/shots/kb_fa.png")
        shot(ctx, "cream", "en", null, "/tmp/shots/kb_dictation.png", dictating = true)
    }

    private fun shot(ctx: android.content.Context, theme: String, lang: String, press: String?, path: String, dictating: Boolean = false) {
        File("/tmp/shots").mkdirs()
        val view = TypewriterKeyboardView(ctx, object : TypewriterKeyboardView.Listener {
            override fun onText(text: String) {}
            override fun onBackspace() {}
            override fun onEnter() {}
            override fun onLanguage(lang: String) {}
            override fun onPicker() {}
            override fun onFeedback(kind: String) {}
        })
        view.theme = KeyThemes.of(theme)
        view.lang = lang
        view.suggestions = if (lang == "en") listOf("I'm", "The", "hello") else listOf("سلام", "امروز", "ممنون")
        view.dictating = dictating
        view.voiceLevel = if (dictating) 0.7f else 0f
        if (dictating) view.waveStyle = "cursive"
        val w = 1170
        val h = 858
        view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, w, h)
        if (press != null) view.previewPress(press)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        FileOutputStream(File(path)).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
