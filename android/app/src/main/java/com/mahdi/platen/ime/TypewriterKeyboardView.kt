package com.mahdi.platen.ime

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import com.mahdi.platen.R
import com.mahdi.platen.ui.keyboard.KeyLayouts
import com.mahdi.platen.ui.keyboard.KeyTheme
import com.mahdi.platen.ui.keyboard.KeyThemes
import kotlin.math.min
import kotlin.math.sin

/** Photo-real typewriter keyboard: glass keys, metal stems, and a typebar basket. */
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
        set(value) { field = value; invalidate() }
    var dictating: Boolean = false
        set(value) { field = value; invalidate() }
    var voiceLevel: Float = 0f
        set(value) { field = value; invalidate() }
    var waveStyle: String = "blackwater"

    private data class Slot(
        val rect: RectF,
        val label: String,
        val kind: String,
        val payload: String = label,
        val bar: Int = 0,
        val scale: Float = 1f,
    )

    var theme: KeyTheme = KeyThemes.of("cream")
        set(value) { field = value; loadSprites(); invalidate() }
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
    private var held = false
    private val handler = Handler(Looper.getMainLooper())
    private var repeat: Runnable? = null
    private var langDownAt = 0L
    private var keysTop = 0f
    private var keyD = 0f

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val spritePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val dst = RectF()
    private val naskh = runCatching { androidx.core.content.res.ResourcesCompat.getFont(context, R.font.noto_naskh_arabic) }.getOrNull()
        ?: Typeface.create("serif", Typeface.NORMAL)
    private val latin = runCatching { androidx.core.content.res.ResourcesCompat.getFont(context, R.font.special_elite) }.getOrNull()
        ?: Typeface.create("serif", Typeface.NORMAL)

    private var keyBmp: Bitmap? = null
    private var redBmp: Bitmap? = null
    private var pillBmp: Bitmap? = null
    private var backBmp: Bitmap? = null
    private var barBmp: Bitmap? = null
    private var spaceBmp: Bitmap? = null
    private var enterBmp: Bitmap? = null
    private var stemBmp: Bitmap? = null

    init {
        isHapticFeedbackEnabled = true
        setBackgroundColor(Color.TRANSPARENT)
        loadSprites()
    }

    private fun darkTheme() = theme.id == "dark" || theme.id == "darkmatter" || theme.id == "gold"

    private fun loadSprites() {
        val dark = darkTheme()
        keyBmp = BitmapFactory.decodeResource(resources, if (dark) R.drawable.key_dark else R.drawable.key_cream)
        redBmp = BitmapFactory.decodeResource(resources, if (dark) R.drawable.key_red_dark else R.drawable.key_red)
        pillBmp = BitmapFactory.decodeResource(resources, if (dark) R.drawable.pill_dark else R.drawable.pill_cream)
        backBmp = BitmapFactory.decodeResource(resources, if (dark) R.drawable.back_red_dark else R.drawable.back_red)
        barBmp = BitmapFactory.decodeResource(resources, if (dark) R.drawable.typebar_dark else R.drawable.typebar)
        spaceBmp = BitmapFactory.decodeResource(resources, if (dark) R.drawable.space_dark else R.drawable.space_cream)
        enterBmp = BitmapFactory.decodeResource(resources, if (dark) R.drawable.enter_dark else R.drawable.enter_cream)
        stemBmp = BitmapFactory.decodeResource(resources, if (dark) R.drawable.stem_dark else R.drawable.stem_cream)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = (312 * resources.displayMetrics.density).toInt()
        setMeasuredDimension(w, h)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) { rebuild() }

    private fun rebuild() {
        slots.clear()
        if (width <= 0) return
        val d = resources.displayMetrics.density
        val rtl = KeyLayouts.language(lang).rtl && !symbols
        val rows = KeyLayouts.rows(lang, shift || caps, symbols)
        val side = 4f * d
        val gap = 0.7f * d
        // Size every row, including Persian's 12-key top row, so neighbouring caps nearly touch.
        var fitD = 46f * d
        rows.forEachIndexed { ri, row ->
            val units = if (ri == 2) 1.42f + row.size + 1f else row.size.toFloat()
            val gaps = if (ri == 2) row.size + 1 else (row.size - 1).coerceAtLeast(0)
            val avail = width - side * 2f - gap * gaps
            if (units > 0f) fitD = min(fitD, avail / units)
        }
        keyD = fitD * keyScale
        keysTop = 88f * d
        val pitch = keyD * 0.78f
        rows.forEachIndexed { ri, row ->
            val labels = if (rtl) row.reversed() else row
            // Farther rows sit higher and a little smaller, like the reference machine.
            val scale = 0.97f + ri * 0.015f
            val squash = 0.98f
            val dia = keyD * scale
            val capH = dia * squash
            val y = keysTop + ri * pitch
            if (ri == 2) {
                val shiftW = dia * 1.42f
                val backD = dia
                val lettersW = labels.size * dia + (labels.size - 1).coerceAtLeast(0) * gap
                val rowW = shiftW + gap + lettersW + gap + backD
                var x = (width - rowW) / 2f
                slots += Slot(RectF(x, y + capH * 0.08f, x + shiftW, y + capH * 0.92f), "shift", "shift", scale = scale)
                x += shiftW + gap
                labels.forEach { ch ->
                    slots += Slot(RectF(x, y, x + dia, y + capH), ch, "text", scale = scale)
                    x += dia + gap
                }
                slots += Slot(RectF(x, y, x + backD, y + capH), "back", "back", scale = scale)
            } else {
                val count = labels.size
                val rowW = count * dia + (count - 1) * gap
                var x = (width - rowW) / 2f
                labels.forEach { ch ->
                    slots += Slot(RectF(x, y, x + dia, y + capH), ch, "text", scale = scale)
                    x += dia + gap
                }
            }
        }
        val letterBottom = slots.maxOf { it.rect.bottom }
        val y = letterBottom + 4f * d
        val scale = 1.0f
        val dia = keyD * scale
        val capH = dia * 0.97f
        var x = side
        slots += Slot(RectF(x, y, x + dia, y + capH), if (symbols) "ABC" else "123", "sym", scale = scale)
        x += dia + gap
        slots += Slot(RectF(x, y, x + dia, y + capH), KeyLayouts.language(lang).short, "lang", scale = scale)
        x += dia + gap
        if (KeyLayouts.zwnj(lang) && !symbols) {
            slots += Slot(RectF(x, y, x + dia, y + capH), "نیم", "text", "\u200c", scale = scale)
            x += dia + gap
        }
        val enterW = dia * 2.35f
        val enterLeft = width - side - enterW
        val barH = capH * 0.76f
        val barTop = y + (capH - barH) / 2f
        val spaceLeft = x + 6f * d
        val spaceRight = enterLeft - 6f * d
        val spaceW = spaceRight - spaceLeft
        val spaceX = (spaceLeft + spaceRight - spaceW) / 2f
        slots += Slot(RectF(spaceX, barTop, spaceX + spaceW, barTop + barH), "", "space", scale = scale)
        slots += Slot(RectF(enterLeft, barTop, width - side, barTop + barH), enterLabel, "enter", scale = scale)
        val basketL = width * 0.18f
        val basketR = width * 0.82f
        slots.forEachIndexed { i, slot ->
            val bar = (((slot.rect.centerX() - basketL) / (basketR - basketL)) * 27f).toInt().coerceIn(0, 27)
            slots[i] = slot.copy(bar = bar)
        }
    }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        drawBody(canvas, d)
        drawBars(canvas, d, BarPass.REST)
        drawTopBar(canvas, d)
        val travel = pressTravel(d)
        // Struck shaft sits behind the keys so the pressed letter stays readable.
        drawBars(canvas, d, BarPass.STRUCK_SHAFT)
        // Stems first so nearer caps cover the stems of the row behind.
        slots.forEachIndexed { i, slot ->
            val down = i == pressed && (held || SystemClock.uptimeMillis() - pressAt < 180)
            drawStems(canvas, slot, if (down) travel else 0f, d)
        }
        slots.forEachIndexed { i, slot ->
            val down = i == pressed && (held || SystemClock.uptimeMillis() - pressAt < 180)
            drawSlot(canvas, slot, if (down) travel else 0f, d)
        }
        drawBars(canvas, d, BarPass.STRUCK_HEAD)
        drawDeckIcons(canvas, d)
        if (pressed >= 0 && !held) {
            postInvalidateOnAnimation()
            if (SystemClock.uptimeMillis() - pressAt > 200) pressed = -1
        } else if (dictating) {
            postInvalidateOnAnimation()
        }
    }

    private fun pressTravel(d: Float): Float {
        if (held) return 11f * d
        val t = ((SystemClock.uptimeMillis() - pressAt) / 90f).coerceIn(0f, 1f)
        val wave = if (t < 0.45f) t / 0.45f else (1f - t) / 0.55f
        return 11f * d * wave.coerceIn(0f, 1f)
    }

    private fun drawBody(canvas: Canvas, d: Float) {
        val dark = darkTheme()
        val top = if (dark) Color.rgb(58, 58, 62) else Color.rgb(228, 230, 234)
        val bot = if (dark) Color.rgb(36, 36, 40) else Color.rgb(208, 211, 216)
        fill.shader = LinearGradient(0f, 0f, 0f, height.toFloat(), top, bot, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)
        fill.shader = null
        // A faint shadow under the basket, blended into the deck.
        fill.color = if (dark) Color.argb(36, 0, 0, 0) else Color.argb(18, 60, 64, 72)
        canvas.drawOval(RectF(width * 0.18f, keysTop - 6f * d, width * 0.82f, keysTop + 8f * d), fill)
    }

    private enum class BarPass { REST, STRUCK_SHAFT, STRUCK_HEAD }

    private fun drawBars(canvas: Canvas, d: Float, pass: BarPass) {
        val bmp = barBmp ?: return
        val active = if (pressed >= 0) slots.getOrNull(pressed)?.bar ?: -1 else -1
        val travel = if (pressed >= 0) (pressTravel(d) / (11f * d)).coerceIn(0f, 1f) else 0f
        val count = 28
        val left = width * 0.18f
        val span = width * 0.64f
        val spaceBottom = slots.firstOrNull { it.kind == "space" }?.rect?.bottom ?: (keysTop + keyD * 3.4f)
        val footY = spaceBottom + 14f * d
        val headSrc = android.graphics.Rect(18, 4, bmp.width - 18, 116)
        val shaftSrc = android.graphics.Rect(26, 124, bmp.width - 26, bmp.height - 6)
        val headH = keyD * 0.92f
        val headW = (span / (count - 1f)) * 0.78f
        for (i in 0 until count) {
            val struck = i == active && travel > 0.05f
            if (pass == BarPass.REST && struck) continue
            if (pass != BarPass.REST && !struck) continue
            val t = i / (count - 1f)
            val arc = kotlin.math.sin(t * Math.PI).toFloat()
            // Lower part of each slug sits behind the top key row.
            val restHead = keysTop - headH * 0.98f - arc * 6f * d
            val liftCap = (restHead - 40f * d).coerceAtLeast(0f)
            val lift = if (struck) min(26f * d, liftCap) * travel else 0f
            val toward = if (struck) (0.5f - t) * width * 0.10f * travel else 0f
            val fan = (t - 0.5f) * 7f
            val lean = fan + if (struck) (0.5f - t) * 18f * travel else 0f
            val shaftW = keyD * (if (struck) 0.050f else 0.040f)
            val px = left + t * span + toward
            val head = restHead - lift
            canvas.save()
            canvas.rotate(lean, px, footY)
            if (pass != BarPass.STRUCK_HEAD) {
                dst.set(px - shaftW / 2f, head + headH * 0.78f, px + shaftW / 2f, footY)
                canvas.drawBitmap(bmp, shaftSrc, dst, spritePaint)
            }
            if (pass != BarPass.STRUCK_SHAFT) {
                val headBottom = if (pass == BarPass.STRUCK_HEAD) min(head + headH, keysTop - 1f * d) else head + headH
                if (headBottom > head) {
                    dst.set(px - headW / 2f, head, px + headW / 2f, headBottom)
                    canvas.drawBitmap(bmp, headSrc, dst, spritePaint)
                }
                if (pass == BarPass.STRUCK_HEAD) {
                    dst.set(px - shaftW / 2f, head + headH * 0.78f, px + shaftW / 2f, keysTop - 1f * d)
                    if (dst.bottom > dst.top) canvas.drawBitmap(bmp, shaftSrc, dst, spritePaint)
                }
            }
            canvas.restore()
        }
    }

    private fun drawTopBar(canvas: Canvas, d: Float) {
        val ink = if (darkTheme()) Color.rgb(226, 226, 230) else Color.rgb(52, 52, 56)
        text.typeface = latin
        text.color = ink
        text.textSize = 13f * d
        stroke.color = ink
        stroke.strokeWidth = 1.4f * d
        // Small settings mark, matching the reference keyboard's top-left control.
        val gx = 18f * d
        val gy = 18f * d
        for (ix in 0..1) for (iy in 0..1) {
            canvas.drawRoundRect(RectF(gx + ix * 6f * d, gy + iy * 6f * d, gx + ix * 6f * d + 4.2f * d, gy + iy * 6f * d + 4.2f * d), 1f * d, 1f * d, stroke)
        }
        if (!dictating && suggestions.isNotEmpty()) {
            fill.color = if (darkTheme()) Color.argb(48, 255, 255, 255) else Color.argb(150, 255, 255, 255)
            canvas.drawRoundRect(RectF(38f * d, 7f * d, width - 12f * d, 34f * d), 11f * d, 11f * d, fill)
        }
        if (dictating) {
            text.textAlign = Paint.Align.LEFT
            val label = KeyLayouts.language(lang).label
            canvas.drawText(label, 40f * d, 24f * d, text)
            val labelW = text.measureText(label)
            text.textAlign = Paint.Align.CENTER
            text.textSize = 11f * d
            canvas.drawText("˅", 40f * d + labelW + 9f * d, 23f * d, text)
            text.textSize = 13f * d
            drawWave(canvas, d)
            stroke.color = ink
            stroke.strokeWidth = 1.5f * d
            val lx = width - 24f * d
            val ly = 18f * d
            canvas.drawRoundRect(RectF(lx - 5f * d, ly - 1f * d, lx + 5f * d, ly + 8f * d), 1.6f * d, 1.6f * d, stroke)
            canvas.drawArc(RectF(lx - 4.2f * d, ly - 8f * d, lx + 4.2f * d, ly + 1.5f * d), 200f, 140f, false, stroke)
        } else {
            suggestions.take(3).forEachIndexed { i, word ->
                val x = width * (i + 1) / 4f
                text.textSize = 15f * d
                canvas.drawText(word, x, 25f * d, text)
                if (i < 2) {
                    stroke.color = Color.argb(70, Color.red(ink), Color.green(ink), Color.blue(ink))
                    stroke.strokeWidth = 1f * d
                    val dx = width * (i + 1.5f) / 4f
                    canvas.drawLine(dx, 14f * d, dx, 30f * d, stroke)
                }
            }
        }
    }

    private fun drawWave(canvas: Canvas, d: Float) {
        val mid = 18f * d
        val ink = if (darkTheme()) Color.rgb(236, 236, 238) else Color.rgb(22, 22, 24)
        stroke.style = Paint.Style.STROKE
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.strokeJoin = Paint.Join.ROUND
        stroke.strokeWidth = if (waveStyle == "redbow") 3.2f * d else 2.0f * d
        stroke.color = if (waveStyle == "redbow") Color.rgb(196, 48, 64) else ink
        val path = android.graphics.Path()
        val left = width * 0.40f
        val right = width * 0.84f
        val amp = 7.5f * d + voiceLevel * 8f * d
        val t = SystemClock.uptimeMillis() / 220f
        var x = left
        var started = false
        val colors = intArrayOf(Color.rgb(61, 107, 255), Color.rgb(226, 75, 138), Color.rgb(240, 193, 74), Color.rgb(60, 179, 113))
        while (x <= right) {
            val u = (x - left) / 28f
            val y = when (waveStyle) {
                "cursive", "script" -> mid + sin(u * 1.7f + t) * amp * 0.85f + sin(u * 3.4f + t * 1.3f) * amp * 0.35f
                "squiggles" -> mid + sin(u * 2.1f + t) * amp
                "talking" -> mid + sin(u * 3.2f + t) * amp * (0.35f + 0.65f * voiceLevel)
                else -> mid + sin(u * 1.3f + t) * amp * 0.75f
            }
            if (waveStyle == "blackwater") {
                fill.color = ink
                canvas.drawCircle(x, y, 1.5f * d + voiceLevel * 1.6f * d, fill)
            } else if (!started) {
                path.moveTo(x, y)
                started = true
            } else {
                path.lineTo(x, y)
            }
            x += 3f * d
        }
        if (waveStyle == "cursive" || waveStyle == "script") {
            val loops = android.graphics.Path()
            val span = right - left
            val n = if (waveStyle == "script") 11 else 10
            val drift = sin(t) * 1.1f * d
            val step = span / n
            loops.moveTo(left, mid + amp * 0.15f + drift)
            for (i in 0 until n) {
                val x0 = left + step * i
                val x1 = x0 + step
                // Connected cursive e: a small entry, a tall loop, then a join to the next letter.
                loops.cubicTo(
                    x0 + step * 0.15f, mid - amp * 1.35f + drift,
                    x0 + step * 0.72f, mid - amp * 1.25f + drift,
                    x0 + step * 0.62f, mid - amp * 0.15f + drift,
                )
                loops.cubicTo(
                    x0 + step * 0.52f, mid + amp * 0.85f + drift,
                    x0 + step * 0.08f, mid + amp * 0.55f + drift,
                    x0 + step * 0.28f, mid - amp * 0.05f + drift,
                )
                loops.cubicTo(
                    x0 + step * 0.48f, mid - amp * 0.55f + drift,
                    x0 + step * 0.78f, mid + amp * 0.35f + drift,
                    x1, mid + amp * 0.12f + drift,
                )
            }
            stroke.strokeWidth = 2.15f * d
            canvas.drawPath(loops, stroke)
        } else if (waveStyle == "beautiful") {
            colors.forEachIndexed { i, c ->
                stroke.color = c
                val ribbon = android.graphics.Path()
                var rx = left
                var first = true
                while (rx <= right) {
                    val u = (rx - left) / 11f
                    val y = mid + (i - 1.5f) * 2.2f * d + sin(u + t + i) * amp * 0.55f
                    if (first) { ribbon.moveTo(rx, y); first = false } else ribbon.lineTo(rx, y)
                    rx += 3f * d
                }
                canvas.drawPath(ribbon, stroke)
            }
        } else if (waveStyle != "blackwater") {
            canvas.drawPath(path, stroke)
        }
    }

    private fun drawStems(canvas: Canvas, slot: Slot, travel: Float, d: Float) {
        val bmp = stemBmp ?: return
        val stemW = keyD * (if (slot.kind == "space") 0.038f else 0.040f) * slot.scale
        val stemH = keyD * when (slot.kind) {
            "space" -> 0.38f
            "enter", "shift" -> 0.24f
            else -> 0.26f
        }
        val top = slot.rect.bottom - 2.2f * d + travel
        val xs = when (slot.kind) {
            "space" -> floatArrayOf(0.28f, 0.38f, 0.62f, 0.72f)
            else -> floatArrayOf(0.5f)
        }
        for (f in xs) {
            val cx = slot.rect.left + slot.rect.width() * f
            dst.set(cx - stemW / 2f, top, cx + stemW / 2f, top + stemH)
            canvas.drawBitmap(bmp, null, dst, spritePaint)
        }
    }

    private fun drawSlot(canvas: Canvas, slot: Slot, travel: Float, d: Float) {
        val bmp = when (slot.kind) {
            "space" -> spaceBmp
            "enter" -> enterBmp
            "back" -> redBmp
            "shift" -> pillBmp
            else -> keyBmp
        } ?: return
        dst.set(slot.rect)
        dst.offset(0f, travel)
        fill.color = Color.argb(if (darkTheme()) 90 else 46, 18, 18, 22)
        canvas.drawOval(
            RectF(
                dst.left + dst.width() * 0.22f,
                dst.bottom - 0.4f * d,
                dst.right - dst.width() * 0.18f,
                dst.bottom + 1.8f * d,
            ),
            fill,
        )
        canvas.drawBitmap(bmp, null, dst, spritePaint)
        val ink = when {
            slot.kind == "back" -> Color.WHITE
            darkTheme() -> Color.rgb(232, 232, 236)
            else -> Color.rgb(8, 8, 10)
        }
        when (slot.kind) {
            "shift" -> drawShift(canvas, dst, ink, d)
            "back" -> drawBack(canvas, dst, d)
            "enter" -> drawEnter(canvas, dst, ink, d)
            "lang" -> drawSmile(canvas, dst, ink)
            else -> if (slot.label.isNotEmpty()) {
                val rtl = slot.label.any { it.code > 0x0600 }
                val shown = if (!rtl && slot.label.length == 1 && slot.label[0].isLetter()) slot.label.uppercase() else slot.label
                text.typeface = if (rtl) naskh else latin
                text.isFakeBoldText = true
                val size = slot.rect.height()
                text.textSize = when {
                    shown.length > 2 -> size * 0.30f
                    slot.kind == "lang" -> size * 0.30f
                    slot.kind == "sym" -> size * 0.28f
                    else -> size * 0.50f
                }
                text.color = ink
                val maxW = dst.width() * 0.62f
                while (text.measureText(shown) > maxW && text.textSize > size * 0.22f) {
                    text.textSize -= 0.6f * d
                }
                val fm = text.fontMetrics
                val cy = dst.centerY() - (fm.ascent + fm.descent) / 2f - dst.height() * 0.01f
                canvas.drawText(shown, dst.centerX(), cy, text)
                text.isFakeBoldText = false
            }
        }
    }

    private fun drawShift(canvas: Canvas, box: RectF, ink: Int, d: Float) {
        stroke.color = ink
        stroke.strokeWidth = box.height() * 0.055f
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.strokeJoin = Paint.Join.ROUND
        val cx = box.centerX()
        val cy = box.centerY()
        val u = box.height()
        val path = android.graphics.Path()
        path.moveTo(cx, cy - u * 0.20f)
        path.lineTo(cx - u * 0.18f, cy + 0.01f * u)
        path.lineTo(cx - u * 0.07f, cy + 0.01f * u)
        path.lineTo(cx - u * 0.07f, cy + u * 0.18f)
        path.lineTo(cx + u * 0.07f, cy + u * 0.18f)
        path.lineTo(cx + u * 0.07f, cy + 0.01f * u)
        path.lineTo(cx + u * 0.18f, cy + 0.01f * u)
        path.close()
        if (shift || caps) canvas.drawPath(path, fill.apply { color = ink; style = Paint.Style.FILL })
        else canvas.drawPath(path, stroke)
        fill.style = Paint.Style.FILL
    }

    private fun drawBack(canvas: Canvas, box: RectF, d: Float) {
        stroke.color = Color.WHITE
        stroke.strokeWidth = box.height() * 0.05f
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.strokeJoin = Paint.Join.ROUND
        val cx = box.centerX()
        val cy = box.centerY()
        val u = box.height()
        val path = android.graphics.Path()
        path.moveTo(cx - u * 0.22f, cy)
        path.lineTo(cx - u * 0.06f, cy - u * 0.14f)
        path.lineTo(cx + u * 0.20f, cy - u * 0.14f)
        path.lineTo(cx + u * 0.20f, cy + u * 0.14f)
        path.lineTo(cx - u * 0.06f, cy + u * 0.14f)
        path.close()
        canvas.drawPath(path, stroke)
        canvas.drawLine(cx + u * 0.01f, cy - u * 0.06f, cx + u * 0.12f, cy + u * 0.06f, stroke)
        canvas.drawLine(cx + u * 0.12f, cy - u * 0.06f, cx + u * 0.01f, cy + u * 0.06f, stroke)
    }

    private fun drawSmile(canvas: Canvas, box: RectF, ink: Int) {
        stroke.color = ink
        stroke.strokeWidth = box.height() * 0.055f
        stroke.strokeCap = Paint.Cap.ROUND
        val cx = box.centerX()
        val cy = box.centerY()
        val u = box.height()
        canvas.drawCircle(cx, cy, u * 0.28f, stroke)
        fill.color = ink
        canvas.drawCircle(cx - u * 0.10f, cy - u * 0.06f, u * 0.035f, fill)
        canvas.drawCircle(cx + u * 0.10f, cy - u * 0.06f, u * 0.035f, fill)
        canvas.drawArc(RectF(cx - u * 0.14f, cy - u * 0.04f, cx + u * 0.14f, cy + u * 0.16f), 20f, 140f, false, stroke)
    }

    private fun drawEnter(canvas: Canvas, box: RectF, ink: Int, d: Float) {
        stroke.color = ink
        stroke.strokeWidth = box.height() * 0.055f
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.strokeJoin = Paint.Join.ROUND
        val cx = box.centerX()
        val cy = box.centerY()
        val u = box.height()
        canvas.drawLine(cx + u * 0.16f, cy - u * 0.14f, cx + u * 0.16f, cy + u * 0.04f, stroke)
        canvas.drawLine(cx + u * 0.16f, cy + u * 0.04f, cx - u * 0.14f, cy + u * 0.04f, stroke)
        canvas.drawLine(cx - u * 0.14f, cy + u * 0.04f, cx - u * 0.04f, cy - u * 0.05f, stroke)
        canvas.drawLine(cx - u * 0.14f, cy + u * 0.04f, cx - u * 0.04f, cy + u * 0.13f, stroke)
    }

    private fun drawDeckIcons(canvas: Canvas, d: Float) {
        val ink = if (darkTheme()) Color.rgb(196, 196, 200) else Color.rgb(48, 48, 52)
        stroke.color = ink
        stroke.strokeWidth = 1.6f * d
        val cy = height - 20f * d
        val gx = 28f * d
        canvas.drawCircle(gx, cy, 9f * d, stroke)
        canvas.drawOval(RectF(gx - 4f * d, cy - 9f * d, gx + 4f * d, cy + 9f * d), stroke)
        canvas.drawLine(gx - 9f * d, cy, gx + 9f * d, cy, stroke)
        val mx = width - 28f * d
        canvas.drawRoundRect(RectF(mx - 4f * d, cy - 9f * d, mx + 4f * d, cy + 2f * d), 4f * d, 4f * d, stroke)
        canvas.drawLine(mx, cy + 2f * d, mx, cy + 8f * d, stroke)
        canvas.drawLine(mx - 6f * d, cy + 8f * d, mx + 6f * d, cy + 8f * d, stroke)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val d = resources.displayMetrics.density
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (event.y < 36f * d) {
                    handleTopTap(event.x)
                    return true
                }
                if (event.y > height - 40f * d) {
                    if (event.x < 56f * d) listener.onPicker()
                    else if (event.x > width - 56f * d) {
                        if (dictating) listener.onStopDictation() else listener.onMic()
                    }
                    return true
                }
                val i = hit(event.x, event.y)
                if (i < 0) return true
                held = false
                pressed = i
                pressAt = SystemClock.uptimeMillis()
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
                if (!held) pressed = -1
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
            "lang" -> {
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
            x < 44f * d -> listener.onSettings()
            dictating -> listener.onStopDictation()
            suggestions.isNotEmpty() -> {
                val i = ((x / width) * suggestions.size).toInt().coerceIn(0, suggestions.lastIndex)
                listener.onSuggestion(suggestions[i])
            }
        }
    }

    fun ghostPress(label: String) { previewPress(label) }

    private fun hit(x: Float, y: Float): Int = slots.indexOfFirst {
        it.rect.contains(x, y) || (y > it.rect.bottom && y < it.rect.bottom + keyD * 0.35f && x > it.rect.left && x < it.rect.right)
    }

    /** Hold a key visually for screenshots. */
    fun previewPress(label: String) {
        rebuild()
        pressed = slots.indexOfFirst { it.label.equals(label, ignoreCase = true) || it.payload == label }
        pressAt = SystemClock.uptimeMillis()
        held = true
        invalidate()
    }
}
