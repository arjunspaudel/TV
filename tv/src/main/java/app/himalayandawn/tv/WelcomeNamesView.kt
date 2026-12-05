package app.himalayandawn.tv

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Welcome line, greeting and two names in gold. A band of light sweeps across the names once,
 * then they settle. Timed with its own clock, so it works with system animations switched off.
 */
class WelcomeNamesView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val density = resources.displayMetrics.density
    private var word = ""
    private var names = ""
    private var zone: ZoneId = ZoneId.systemDefault()
    private var sweepStart = 0L

    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.snow)
        textSize = 16f * density
        typeface = resources.getFont(R.font.mukta_regular)
        setShadowLayer(4f * density, 0f, density, Color.BLACK)
    }
    private val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = resources.getFont(R.font.noto_serif_devanagari)
        isFakeBoldText = true
        setShadowLayer(6f * density, 0f, 2f * density, 0xB0000000.toInt())
    }
    private val light = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = gold.typeface
        isFakeBoldText = true
    }
    private val line = Paint()

    private val minuteTick = object : Runnable {
        override fun run() {
            invalidate()
            postDelayed(this, 60_000L - (System.currentTimeMillis() % 60_000L) + 50)
        }
    }

    fun show(word: String, names: String, zone: ZoneId) {
        this.word = word
        this.names = names
        this.zone = zone
        contentDescription = "$word $names"
        removeCallbacks(minuteTick)
        minuteTick.run()
        shimmer()
    }

    fun shimmer() {
        sweepStart = SystemClock.uptimeMillis() + DELAY_MS
        invalidate()
    }

    fun stop() {
        removeCallbacks(minuteTick)
        sweepStart = 0
    }

    override fun onDraw(canvas: Canvas) {
        if (names.isEmpty()) return
        val greeting = greetingFor(ZonedDateTime.now(zone).hour)
        canvas.drawText("$word  ·  $greeting", 2f * density, 20f * density, small)

        // Shrink long names to fit the view.
        gold.textSize = 52f * density
        val room = width - 12f * density
        val wide = gold.measureText(names)
        if (wide > room) gold.textSize *= room / wide
        val textWidth = gold.measureText(names)
        val baseline = 86f * density

        gold.shader = LinearGradient(
            0f, baseline - gold.textSize, 0f, baseline + 8f * density,
            intArrayOf(0xFFFFF3CF.toInt(), 0xFFF2C266.toInt(), 0xFFD98A3D.toInt()), null, Shader.TileMode.CLAMP,
        )
        canvas.drawText(names, 2f * density, baseline, gold)

        line.shader = LinearGradient(0f, 0f, textWidth, 0f, 0xFFF2C266.toInt(), 0x00F2C266, Shader.TileMode.CLAMP)
        canvas.drawRect(2f * density, height - 2f * density, textWidth, height - density, line)

        if (sweepStart == 0L) return
        val t = (SystemClock.uptimeMillis() - sweepStart) / SWEEP_MS.toFloat()
        if (t >= 1f) {
            sweepStart = 0
            return
        }
        if (t >= 0f) {
            val band = 70f * density
            val x = -band + (textWidth + 2 * band) * t
            light.textSize = gold.textSize
            light.shader = LinearGradient(
                x - band, 0f, x + band, band * 0.5f,
                intArrayOf(0x00FFFFFF, 0xF0FFFFFF.toInt(), 0x00FFFFFF), null, Shader.TileMode.CLAMP,
            )
            canvas.drawText(names, 2f * density, baseline, light)
        }
        postInvalidateOnAnimation()
    }

    private companion object {
        const val DELAY_MS = 700L
        const val SWEEP_MS = 1800L
    }
}
