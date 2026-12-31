package com.mahdi.platen.ime

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import com.mahdi.platen.ui.keyboard.KeyLayouts
import com.mahdi.platen.ui.keyboard.KeyTheme
import com.mahdi.platen.ui.keyboard.KeyThemes
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** System and preview keyboard: glass keys, chrome rings, arced typebars, visible key travel. */
@SuppressLint("ViewConstructor")
class TypewriterKeyboardView(
    context: Context,
    private val listener: Listener,
) : View(context) {
    interface Listener {
        fun onText(text: String)
        fun onBackspace()
        fun onEnter()
        fun onLanguage(lang: String)
        fun onPicker()
        fun onFeedback(kind: String)
        fun onSuggestion(word: String) {}
        fun onSettings() {}
        fun onMic() {}
        fun onStopDictation() {}
    }

    var keyScale: Float = 1f
        set(value) { field = value.coerceIn(0.85f, 1.15f); rebuild(); invalidate() }
    var suggestions: List<String> = emptyList()
        set(value) { field = value; rebuild(); invalidate() }
    var dictating: Boolean = false
        set(value) { field = value; invalidate() }
    var voiceLevel: Float = 0f
        set(value) { field = value; invalidate() }
    var waveStyle: String = "blackwater"

    private data class Slot(val rect: RectF, val label: String, val kind: String, val payload: String = label)

    var theme: KeyTheme = KeyThemes.of("classic")
        set(value) { field = value; invalidate() }
    var lang: String = "en"
        set(value) { field = value; rebuild(); invalidate() }
    var enterLabel: String = "↵"
        set(value) { field = value; rebuild(); invalidate() }

    private var shift = false
    private var caps = false
    private var symbols = false
    private val slots = ArrayList<Slot>()
    private var pressed = -1
    private var pressAt = 0L
    private var struckBar = -1
    private var thunk = 0f
    private val handler = Handler(Looper.getMainLooper())
    private var repeat: Runnable? = null
    private var langDownAt = 0L

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val legendFace = Typeface.create("serif", Typeface.BOLD)
    private val naskh = runCatching { androidx.core.content.res.ResourcesCompat.getFont(context, com.mahdi.platen.R.font.noto_naskh_arabic) }.getOrNull()
        ?: Typeface.create("serif", Typeface.NORMAL)
    private val latin = runCatching { androidx.core.content.res.ResourcesCompat.getFont(context, com.mahdi.platen.R.font.special_elite) }.getOrNull()
        ?: legendFace

    init {
        isHapticFeedbackEnabled = true
        setBackgroundColor(Color.TRANSPARENT)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = (292 * resources.displayMetrics.density).toInt()
        setMeasuredDimension(w, h)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) { rebuild() }

    private fun rebuild() {
        slots.clear()
        if (width <= 0) return
        val d = resources.displayMetrics.density
        val rtl = KeyLayouts.language(lang).rtl && !symbols
        val rows = KeyLayouts.rows(lang, shift || caps, symbols)
        val top = 108 * d
        val longest = rows.mapIndexed { i, row -> row.size + if (i == 2) 3 else 0 }.maxOrNull() ?: 10
        val key = min(34 * d, (width - 18 * d) / longest) * keyScale
        val gap = 3 * d
        rows.forEachIndexed { ri, row ->
            val labels = if (rtl) row.reversed() else row
            val extras = if (ri == 2) 2 else 0
            val count = labels.size + extras
            val rowW = count * key + (count - 1) * gap
            var x = (width - rowW) / 2f
            val y = top + ri * (key + 7 * d)
            if (ri == 2) {
                slots += Slot(RectF(x, y, x + key * 1.25f, y + key), if (caps) "CAPS" else "shift", "shift")
                x += key * 1.25f + gap
            }
            labels.forEach { ch ->
                slots += Slot(RectF(x, y, x + key, y + key), ch, "text")
                x += key + gap
            }
            if (ri == 2) slots += Slot(RectF(x, y, x + key * 1.25f, y + key), "⌫", "back")
        }
        val y = top + 3 * (key + 7 * d)
        val bottom = listOf(
            Triple(if (symbols) "ABC" else "123", "sym", ""),
            Triple(KeyLayouts.language(lang).short, "lang", ""),
        ).toMutableList()
        if (KeyLayouts.zwnj(lang) && !symbols) bottom += Triple("نیم", "text", "\u200c")
        var x = 8 * d
        bottom.forEach { (label, kind, payload) ->
            val w = 42 * d
            slots += Slot(RectF(x, y, x + w, y + key), label, kind, payload.ifEmpty { label })
            x += w + gap
        }
        val enterW = 46 * d
        val spaceRight = width - 8 * d - enterW - gap
        slots += Slot(RectF(x, y, spaceRight, y + key), "", "space")
        slots += Slot(RectF(spaceRight + gap, y, width - 8 * d, y + key), enterLabel, "enter")
    }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        canvas.save()
        canvas.translate(0f, thunk)
        drawBody(canvas, d)
        drawBars(canvas, d)
        drawTopBar(canvas, d)
        val now = SystemClock.uptimeMillis()
        slots.forEachIndexed { i, slot ->
            val down = i == pressed && now - pressAt < 160
            drawStem(canvas, slot, down, d)
            drawKey(canvas, slot, down, d)
        }
        canvas.restore()
        if (pressed >= 0 || thunk != 0f || struckBar >= 0) postInvalidateOnAnimation()
        if (now - pressAt > 180) { thunk *= 0.6f; if (thunk < 0.2f) thunk = 0f; if (now - pressAt > 220) struckBar = -1 }
    }

    private fun drawBody(canvas: Canvas, d: Float) {
        val base = theme.base.toArgbCompat()
        fill.shader = LinearGradient(0f, 0f, 0f, height.toFloat(), lighten(base, 0.12f), darken(base, 0.18f), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)
        fill.shader = null
        stroke.color = Color.argb(40, 255, 255, 255)
        stroke.strokeWidth = 1f
        var y = 0f
        while (y < height) {
            canvas.drawLine(0f, y, width.toFloat(), y, stroke)
            y += 7 * d
        }
        fill.color = Color.argb(50, 0, 0, 0)
        canvas.drawRect(0f, 0f, width.toFloat(), 3 * d, fill)
    }

    private fun drawBars(canvas: Canvas, d: Float) {
        val cx = width / 2f
        val cy = 86 * d
        val radius = width * 0.42f
        for (i in 0 until 15) {
            val t = (i / 14f) - 0.5f
            val angle = Math.toRadians((-78 + t * 156).toDouble())
            val lift = if (pressed >= 0 && i == (pressed % 15)) 16 * d else if (i == struckBar) 10 * d else 0f
            // comb grooves
            stroke.strokeWidth = 1f * d
            val x = cx + sin(angle).toFloat() * radius
            val y = cy - cos(angle).toFloat() * (18 * d) - lift
            stroke.strokeWidth = 3.2f * d
            stroke.color = theme.bar.toArgbCompat()
            canvas.drawLine(x, cy + 8 * d, x, y, stroke)
            fill.color = darken(theme.bar.toArgbCompat(), 0.25f)
            canvas.drawCircle(x, y, 3.2f * d, fill)
        }
    }

    private fun drawTopBar(canvas: Canvas, d: Float) {
        fill.color = Color.argb(40, 0, 0, 0)
        canvas.drawRect(0f, 0f, width.toFloat(), 36 * d, fill)
        text.typeface = latin
        text.textSize = 16 * d
        text.color = theme.ink.toArgbCompat()
        canvas.drawText("⌨", 22 * d, 24 * d, text)
        canvas.drawText(if (dictating) "■" else "♩", width - 22 * d, 24 * d, text)
        if (dictating) {
            fill.color = Color.rgb(210, 40, 40)
            val pulse = 4 * d + (SystemClock.uptimeMillis() % 700) / 700f * 3 * d
            canvas.drawCircle(width / 2f - 36 * d, 18 * d, pulse, fill)
            text.textSize = 12 * d
            canvas.drawText(KeyLayouts.language(lang).label, width / 2f + 8 * d, 22 * d, text)
            drawWave(canvas, d)
        } else {
            suggestions.forEachIndexed { i, word ->
                val x = width * (i + 1) / (suggestions.size + 1f)
                text.textSize = 13 * d
                text.color = theme.ink.toArgbCompat()
                canvas.drawText(word, x, 24 * d, text)
            }
        }
    }

    private fun drawWave(canvas: Canvas, d: Float) {
        val mid = 52 * d
        stroke.strokeWidth = 2 * d
        stroke.color = when (waveStyle) {
            "redbow" -> Color.rgb(190, 40, 40)
            else -> Color.rgb(20, 20, 20)
        }
        var x = 12 * d
        var prevY = mid
        while (x < width - 12 * d) {
            val y = mid + sin((x / 18f) + SystemClock.uptimeMillis() / 180f) * (6 * d + voiceLevel * 16 * d)
            if (waveStyle == "blackwater") {
                fill.color = Color.argb(180, 10, 10, 10)
                canvas.drawCircle(x, y, 2.2f * d + voiceLevel * 3 * d, fill)
            } else {
                canvas.drawLine(x - 8 * d, prevY, x, y, stroke)
            }
            prevY = y
            x += 8 * d
        }
    }

    private fun drawStem(canvas: Canvas, slot: Slot, down: Boolean, d: Float) {
        if (slot.kind == "space") return
        val travel = if (down) 7f * d else 0f
        val cx = slot.rect.centerX()
        val top = slot.rect.bottom - 2 * d + travel
        fill.shader = LinearGradient(cx - 5 * d, top, cx + 5 * d, top, Color.rgb(210, 210, 214), Color.rgb(90, 94, 100), Shader.TileMode.CLAMP)
        canvas.drawRoundRect(RectF(cx - 5 * d, top, cx + 5 * d, top + 10 * d), 2 * d, 2 * d, fill)
        fill.shader = null
    }

    private fun drawKey(canvas: Canvas, slot: Slot, down: Boolean, d: Float) {
        val travel = if (down) 7f * d else 0f
        val r = RectF(slot.rect)
        r.offset(0f, travel)
        val radius = if (slot.kind == "space" || slot.kind == "shift" || slot.kind == "back" || slot.kind == "sym" || slot.kind == "lang" || slot.kind == "enter") 16 * d else r.height() / 2f
        fill.color = Color.argb(if (down) 40 else 90, 0, 0, 0)
        canvas.drawRoundRect(RectF(r.left, r.top + 3 * d, r.right, r.bottom + 3 * d), radius, radius, fill)
        val rim = if (slot.kind == "back") Color.rgb(120, 28, 28) else theme.rim.toArgbCompat()
        fill.shader = LinearGradient(r.left, r.top, r.right, r.bottom, lighten(rim, 0.45f), darken(rim, 0.25f), Shader.TileMode.CLAMP)
        canvas.drawRoundRect(r, radius, radius, fill)
        fill.shader = null
        val inset = 3.2f * d
        val face = RectF(r.left + inset, r.top + inset, r.right - inset, r.bottom - inset)
        val faceColor = when (slot.kind) {
            "back" -> theme.back.toArgbCompat()
            "space" -> theme.space.toArgbCompat()
            else -> theme.face.toArgbCompat()
        }
        val shown = if (down) darken(faceColor, 0.16f) else faceColor
        fill.shader = RadialGradient(face.centerX(), face.top + face.height() * 0.35f, face.width() * 0.7f, lighten(shown, 0.18f), shown, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(face, radius - inset, radius - inset, fill)
        fill.shader = null
        fill.color = Color.argb(70, 255, 255, 255)
        canvas.drawOval(RectF(face.left + face.width() * 0.18f, face.top + 2 * d, face.right - face.width() * 0.18f, face.top + face.height() * 0.42f), fill)
        if (slot.kind == "space") {
            stroke.color = Color.argb(90, 80, 80, 80)
            stroke.strokeWidth = 1.4f * d
            var yy = face.top + 6 * d
            while (yy < face.bottom - 4 * d) {
                canvas.drawLine(face.left + 10 * d, yy, face.right - 10 * d, yy, stroke)
                yy += 4 * d
            }
        }
        if (slot.kind == "back") {
            text.color = Color.WHITE
            text.textSize = 16 * d
            canvas.drawText("×", face.centerX(), face.centerY() + 5 * d, text)
        } else if (slot.label.isNotEmpty()) {
            val rtl = slot.label.any { it.code > 0x0600 }
            text.typeface = if (rtl) naskh else latin
            text.textSize = if (slot.label.length > 2) 10 * d else 15 * d
            text.color = if (slot.kind == "back") theme.backInk.toArgbCompat() else theme.ink.toArgbCompat()
            canvas.drawText(slot.label, face.centerX(), face.centerY() + 5 * d, text)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (event.y < 36 * resources.displayMetrics.density) {
                    handleTopTap(event.x)
                    return true
                }
                val i = hit(event.x, event.y)
                if (i < 0) return true
                pressed = i
                pressAt = SystemClock.uptimeMillis()
                struckBar = (i * 3) % 15
                thunk = 2.2f * resources.displayMetrics.density
                fire(slots[i])
                if (slots[i].kind == "back") startRepeat()
                if (slots[i].kind == "lang") langDownAt = pressAt
                listener.onFeedback(slots[i].kind)
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (pressed >= 0 && slots.getOrNull(pressed)?.kind == "lang" && SystemClock.uptimeMillis() - langDownAt > 450) listener.onPicker()
                stopRepeat()
                pressed = -1
                invalidate()
            }
        }
        return true
    }

    private fun fire(slot: Slot) {
        when (slot.kind) {
            "text" -> { listener.onText(slot.payload); if (shift && !caps && !symbols) { shift = false; rebuild() } }
            "space" -> listener.onText(" ")
            "back" -> listener.onBackspace()
            "enter" -> listener.onEnter()
            "shift" -> {
                if (caps) { caps = false; shift = false }
                else if (shift) { caps = true; shift = false }
                else shift = true
                rebuild()
            }
            "sym" -> { symbols = !symbols; shift = false; rebuild() }
            "lang" -> { /* click switches on release unless the press was a long globe hold */ 
                handler.postDelayed({
                    if (SystemClock.uptimeMillis() - langDownAt < 450) listener.onLanguage(KeyLayouts.next(lang))
                }, 460)
            }
        }
    }

    private fun startRepeat() {
        stopRepeat()
        val task = object : Runnable {
            override fun run() {
                listener.onBackspace()
                handler.postDelayed(this, 55)
            }
        }
        repeat = task
        handler.postDelayed(task, 380)
    }

    private fun stopRepeat() {
        repeat?.let { handler.removeCallbacks(it) }
        repeat = null
    }

    private fun handleTopTap(x: Float) {
        val d = resources.displayMetrics.density
        when {
            x < 44 * d -> listener.onSettings()
            x > width - 44 * d -> if (dictating) listener.onStopDictation() else listener.onMic()
            dictating -> listener.onStopDictation()
            suggestions.isNotEmpty() -> {
                val i = ((x / width) * suggestions.size).toInt().coerceIn(0, suggestions.lastIndex)
                listener.onSuggestion(suggestions[i])
            }
        }
    }

    fun ghostPress(label: String) {
        previewPress(label)
    }

    private fun hit(x: Float, y: Float): Int = slots.indexOfFirst { it.rect.contains(x, y) }

    /** Hold a key visually for screenshots. */
    fun previewPress(label: String) {
        rebuild()
        pressed = slots.indexOfFirst { it.label == label || it.payload == label }
        pressAt = SystemClock.uptimeMillis()
        struckBar = 7
        thunk = 2f
        invalidate()
    }

    private fun androidx.compose.ui.graphics.Color.toArgbCompat(): Int = android.graphics.Color.argb(
        (alpha * 255).toInt(), (red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt(),
    )

    private fun lighten(color: Int, amount: Float): Int {
        fun ch(v: Int) = (v + ((255 - v) * amount)).toInt().coerceIn(0, 255)
        return Color.rgb(ch(Color.red(color)), ch(Color.green(color)), ch(Color.blue(color)))
    }

    private fun darken(color: Int, amount: Float): Int {
        fun ch(v: Int) = (v * (1 - amount)).toInt().coerceIn(0, 255)
        return Color.rgb(ch(Color.red(color)), ch(Color.green(color)), ch(Color.blue(color)))
    }
}
