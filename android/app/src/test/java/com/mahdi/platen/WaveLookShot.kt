package com.mahdi.platen

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.mahdi.platen.data.PaperTheme
import com.mahdi.platen.data.Settings
import com.mahdi.platen.ui.settings.WaveSettingsScreen
import com.mahdi.platen.ui.theme.PlatenTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestPlatenApp::class, qualifiers = "w393dp-h852dp-xxhdpi", sdk = [34])
class WaveLookShot {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun wave() {
        System.setProperty("platen.wave.animate", "0")
        rule.setContent {
            PlatenTheme(PaperTheme.CREAM) {
                WaveSettingsScreen(Settings(waveStyle = "cursive"), onChange = {}, onBack = {})
            }
        }
        rule.waitForIdle()
        var drawn: Bitmap? = null
        rule.runOnUiThread {
            val root = rule.activity.window.decorView
            val w = root.width.coerceAtLeast(1179)
            val h = root.height.coerceAtLeast(2556)
            root.measure(
                android.view.View.MeasureSpec.makeMeasureSpec(w, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(h, android.view.View.MeasureSpec.EXACTLY),
            )
            root.layout(0, 0, w, h)
            val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            root.draw(Canvas(b))
            drawn = b
        }
        File("/tmp/shots").mkdirs()
        FileOutputStream(File("/tmp/shots/kb_wave.png")).use {
            drawn!!.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
