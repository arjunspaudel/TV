package app.himalayandawn.tv

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * The welcome block: greeting, a mountain line, the two names in gold with a flourish under them,
 * and a tagline. A wide band of colour sweeps slowly across the names, then they settle.
 * Timed with its own clock, so it works with the TV's system animations switched off.
 */
class WelcomeNamesView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val d = resources.displayMetrics.density
    private var word = ""
    private var names = ""
    private var tagline = ""
    private var zone: ZoneId = ZoneId.systemDefault()
    private var sizeDp = 52f
    private var palette = GOLD
    private var shimmerOn = true
    private var rainbow = true
    private var sweepMs = 5000L
    private var everyMs = 0L
    private var sweepStart = 0L

    private val typeface = resources.getFont(R.font.noto_serif_devanagari)
    private val greetPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.snow)
        textSize = 15f * d
        this.typeface = resources.getFont(R.font.mukta_regular)
        textAlign = Paint.Align.CENTER
        setShadowLayer(5f * d, 0f, d, 0xCC000000.toInt())
    }
    private val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.snow)
        textSize = 11f * d
        this.typeface = resources.getFont(R.font.mukta_regular)
        letterSpacing = 0.28f
        setShadowLayer(5f * d, 0f, d, 0xCC000000.toInt())
    }
    private val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = this@WelcomeNamesView.typeface
        setFontVariationSettings("'wght' 500")
        setShadowLayer(7f * d, 0f, 2f * d, 0xC0000000.toInt())
    }
    private val lightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = this@WelcomeNamesView.typeface
        setFontVariationSettings("'wght' 500")
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 1.5f * d
        color = 0xFFF2C266.toInt()
        setShadowLayer(4f * d, 0f, d, 0x99000000.toInt())
    }
    private val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCCF2C266.toInt() }
    private val mountain = Path()
    private val swoosh = Path()
    private val sweepMatrix = Matrix()

    private var nameShaderKey = 0f
    private var nameShader: Shader? = null
    private var swooshKey = 0f
    private var swooshShader: Shader? = null
    private var bandKey = 0f
    private var bandShader: Shader? = null
    private var bandRainbow = true

    private val minuteTick = object : Runnable {
        override fun run() {
            invalidate()
            postDelayed(this, 60_000L - (System.currentTimeMillis() % 60_000L) + 50)
        }
    }

    private val repeat = object : Runnable {
        override fun run() {
            shimmer()
            if (everyMs > 0) postDelayed(this, everyMs)
        }
    }

    /** Reads the settings and starts the minute tick, the first sweep and the repeat timer. */
    fun configure(prefs: Prefs, zone: ZoneId) {
        names = prefs.welcomeNames
        word = prefs.welcomeWord
        tagline = if (prefs.showTagline) prefs.tagline else ""
        sizeDp = when (prefs.nameSize) { 0 -> 40f; 2 -> 64f; 3 -> 76f; else -> 52f }
        palette = when (prefs.nameColor) { 1 -> ROSE; 2 -> WHITE; 3 -> SAFFRON; else -> GOLD }
        shimmerOn = prefs.shimmerOn
        rainbow = prefs.shimmerRainbow
        sweepMs = prefs.shimmerSeconds * 1000L
        everyMs = prefs.shimmerEveryMin * 60_000L
        this.zone = zone
        nameShader = null
        contentDescription = "$word $names"
        removeCallbacks(minuteTick)
        removeCallbacks(repeat)
        requestLayout()
        minuteTick.run()
        shimmer()
        if (everyMs > 0) postDelayed(repeat, everyMs)
    }

    fun shimmer() {
        if (!shimmerOn) return
        sweepStart = SystemClock.uptimeMillis() + START_DELAY_MS
        invalidate()
    }

    fun stop() {
        removeCallbacks(minuteTick)
        removeCallbacks(repeat)
        sweepStart = 0
    }

    private fun nameBaseline() = (54f + sizeDp * 0.95f) * d

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val h = (54f + sizeDp * 0.95f + 50f) * d
        setMeasuredDimension(resolveSize((460f * d).toInt(), widthMeasureSpec), resolveSize(h.toInt(), heightMeasureSpec))
    }

    /** Width of the names at the paint's current size; the " & " is drawn at half size. */
    private fun namesWidth(p: Paint): Float {
        val i = names.indexOf(" & ")
        if (i < 0) return p.measureText(names)
        val full = p.textSize
        val left = p.measureText(names.substring(0, i))
        val right = p.measureText(names.substring(i + 3))
        p.textSize = full * 0.5f
        val amp = p.measureText("&")
        p.textSize = full
        return left + right + amp + 2 * AMP_GAP * d
    }

    private fun drawNames(canvas: Canvas, p: Paint, x0: Float, baseline: Float) {
        val i = names.indexOf(" & ")
        if (i < 0) {
            canvas.drawText(names, x0, baseline, p)
            return
        }
        val full = p.textSize
        val left = names.substring(0, i)
        canvas.drawText(left, x0, baseline, p)
        var x = x0 + p.measureText(left) + AMP_GAP * d
        p.textSize = full * 0.5f
        canvas.drawText("&", x, baseline - full * 0.2f, p)
        x += p.measureText("&") + AMP_GAP * d
        p.textSize = full
        canvas.drawText(names.substring(i + 3), x, baseline, p)
    }

    override fun onDraw(canvas: Canvas) {
        if (names.isEmpty()) return
        val pad = 6f * d
        val room = width - 2 * pad
        namePaint.textSize = sizeDp * d
        var textW = namesWidth(namePaint)
        if (textW > room) {
            namePaint.textSize *= room / textW
            textW = namesWidth(namePaint)
        }
        val baseline = nameBaseline()
        val x0 = pad
        val cx = x0 + textW / 2f

        // Greeting
        val greeting = greetingFor(ZonedDateTime.now(zone).hour)
        canvas.drawText(if (word.isEmpty()) greeting else "$word  ·  $greeting", cx, 14f * d, greetPaint)

        // Mountain line
        val mx = cx - 55f * d
        val my = 56f * d
        mountain.reset()
        mountain.moveTo(mx, my)
        mountain.lineTo(mx + 22f * d, my - 18f * d)
        mountain.lineTo(mx + 30f * d, my - 11f * d)
        mountain.lineTo(mx + 52f * d, my - 36f * d)
        mountain.lineTo(mx + 62f * d, my - 22f * d)
        mountain.lineTo(mx + 72f * d, my - 29f * d)
        mountain.lineTo(mx + 110f * d, my)
        canvas.drawPath(mountain, strokePaint)

        // Names, gold gradient
        val key = baseline + namePaint.textSize
        if (nameShader == null || key != nameShaderKey) {
            nameShaderKey = key
            nameShader = LinearGradient(
                0f, baseline - namePaint.textSize, 0f, baseline + 8f * d,
                palette, null, Shader.TileMode.CLAMP,
            )
        }
        namePaint.shader = nameShader
        drawNames(canvas, namePaint, x0, baseline)

        // Flourish under the names
        if (swooshShader == null || swooshKey != textW) {
            swooshKey = textW
            swooshShader = LinearGradient(
                x0 - 10f * d, 0f, x0 + textW + 10f * d, 0f,
                intArrayOf(0x00F2C266, 0xFFF2C266.toInt(), 0xFFF2C266.toInt(), 0x00F2C266), floatArrayOf(0f, 0.2f, 0.8f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        val sy = baseline + 12f * d
        swoosh.reset()
        swoosh.moveTo(x0 - 10f * d, sy + 5f * d)
        swoosh.quadTo(cx, sy + 22f * d, x0 + textW + 10f * d, sy - 2f * d)
        strokePaint.shader = swooshShader
        canvas.drawPath(swoosh, strokePaint)
        strokePaint.shader = null

        // Tagline between two short rules
        if (tagline.isNotEmpty()) {
            val ty = baseline + 42f * d
            val tw = tagPaint.measureText(tagline)
            val tx = cx - tw / 2f
            canvas.drawText(tagline, tx, ty, tagPaint)
            val rule = 26f * d
            val ry = ty - 4f * d
            canvas.drawRect(tx - 12f * d - rule, ry, tx - 12f * d, ry + d, rulePaint)
            canvas.drawRect(tx + tw + 12f * d, ry, tx + tw + 12f * d + rule, ry + d, rulePaint)
        }

        drawSweep(canvas, x0, baseline, textW)
    }

    /** A wide band of colour that crosses the names once, slowly, and fades at both ends. */
    private fun drawSweep(canvas: Canvas, x0: Float, baseline: Float, textW: Float) {
        if (sweepStart == 0L) return
        val t = (SystemClock.uptimeMillis() - sweepStart) / sweepMs.toFloat()
        if (t >= 1f) {
            sweepStart = 0
            return
        }
        if (t >= 0f) {
            val band = maxOf(textW * 0.8f, 120f * d)
            if (bandShader == null || bandKey != band || bandRainbow != rainbow) {
                bandKey = band
                bandRainbow = rainbow
                bandShader = if (rainbow) {
                    LinearGradient(0f, 0f, band, 0f, RAINBOW, null, Shader.TileMode.CLAMP)
                } else {
                    LinearGradient(0f, 0f, band, 0f, SHINE, null, Shader.TileMode.CLAMP)
                }
            }
            val eased = t * t * (3f - 2f * t)
            val x = x0 - band + (textW + band) * eased
            sweepMatrix.setTranslate(x, 0f)
            bandShader?.setLocalMatrix(sweepMatrix)
            lightPaint.shader = bandShader
            lightPaint.textSize = namePaint.textSize
            drawNames(canvas, lightPaint, x0, baseline)
        }
        postInvalidateOnAnimation()
    }

    private companion object {
        const val START_DELAY_MS = 500L
        const val AMP_GAP = 10f

        val GOLD = intArrayOf(0xFFFFF3CF.toInt(), 0xFFF2C266.toInt(), 0xFFD98A3D.toInt())
        val ROSE = intArrayOf(0xFFFFE3E8.toInt(), 0xFFF4A3B5.toInt(), 0xFFD9667F.toInt())
        val WHITE = intArrayOf(0xFFFFFFFF.toInt(), 0xFFF2F2F2.toInt(), 0xFFCFCFCF.toInt())
        val SAFFRON = intArrayOf(0xFFFFE0B0.toInt(), 0xFFF2B66D.toInt(), 0xFFE0883A.toInt())

        /** Pink, orange, yellow, teal, blue, violet: transparent at both ends so the band has soft edges. */
        val RAINBOW = intArrayOf(
            Color.argb(0, 255, 77, 109), 0xFFFF4D6D.toInt(), 0xFFFF9F1C.toInt(), 0xFFFFD60A.toInt(),
            0xFF2EC4B6.toInt(), 0xFF3A86FF.toInt(), 0xFF8338EC.toInt(), Color.argb(0, 131, 56, 236),
        )
        val SHINE = intArrayOf(Color.argb(0, 255, 255, 255), 0xFFFFFFFF.toInt(), Color.argb(0, 255, 255, 255))
    }
}
