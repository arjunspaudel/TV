package app.himalayandawn.tv

import android.content.Context
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** Tiles and buttons for the home screen and app list. Each focusable part grows slightly when focused. */
object Tiles {
    fun dp(context: Context, v: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, context.resources.displayMetrics).toInt()

    private fun makeShape(context: Context, fill: Int, strokeColor: Int, strokeDp: Float, radiusDp: Float, oval: Boolean): GradientDrawable =
        GradientDrawable().apply {
            if (oval) shape = GradientDrawable.OVAL else cornerRadius = dp(context, radiusDp).toFloat()
            setColor(fill)
            setStroke(dp(context, strokeDp), strokeColor)
        }

    /** Dark glass whose opacity is [glassPct] percent; a bright saffron border and lighter fill when focused. */
    fun glass(context: Context, glassPct: Int, radiusDp: Float, oval: Boolean = false): StateListDrawable {
        val a = glassPct.coerceIn(0, 100) * 255 / 100
        return StateListDrawable().apply {
            addState(
                intArrayOf(android.R.attr.state_focused),
                makeShape(context, Color.argb(minOf(255, a + 80), 30, 36, 70), context.getColor(R.color.saffron), 2.5f, radiusDp, oval),
            )
            addState(intArrayOf(), makeShape(context, Color.argb(a, 14, 18, 40), 0x40FFFFFF, 1f, radiusDp, oval))
        }
    }

    private fun caption(context: Context, text: String, sp: Float, lines: Int): TextView = TextView(context).apply {
        this.text = text
        setTextColor(context.getColor(R.color.snow))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
        typeface = context.resources.getFont(R.font.mukta_medium)
        gravity = Gravity.CENTER
        maxLines = lines
        ellipsize = android.text.TextUtils.TruncateAt.END
        setShadowLayer(8f, 0f, 2f, 0xCC000000.toInt())
    }

    /** A large glass tile with a small app icon and its name. Size follows [scalePct] (80, 100, 120). */
    fun makeBig(
        context: Context,
        label: String,
        icon: Drawable?,
        scalePct: Int,
        glassPct: Int,
        onClick: () -> Unit,
        onLongClick: (() -> Unit)? = null,
    ): View {
        val k = scalePct / 100f
        val iconSize = dp(context, 36f * k)
        val tile = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            isFocusable = true
            isClickable = true
            contentDescription = label
            background = glass(context, glassPct, 16f)
            layoutParams = LinearLayout.LayoutParams(dp(context, 200f * k), dp(context, 100f * k)).apply { marginEnd = dp(context, 12f) }
        }
        if (icon != null) {
            tile.addView(ImageView(context).apply {
                setImageDrawable(icon)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }, LinearLayout.LayoutParams(iconSize, iconSize))
        }
        val text = caption(context, label, 13f, 1)
        tile.addView(text, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(context, 6f)
            marginStart = dp(context, 8f)
            marginEnd = dp(context, 8f)
        })
        tile.setOnClickListener { onClick() }
        if (onLongClick != null) tile.setOnLongClickListener { onLongClick(); true }
        tile.setOnFocusChangeListener { _, focused ->
            val s = if (focused) 1.06f else 1f
            tile.scaleX = s
            tile.scaleY = s
        }
        tile.tag = tile
        return tile
    }

    /** A round glass button with a small icon and a caption underneath. */
    fun makeRound(
        context: Context,
        label: String,
        icon: Drawable,
        glassPct: Int,
        onClick: () -> Unit,
        onLongClick: (() -> Unit)? = null,
    ): View {
        val size = dp(context, 40f)
        val circle = FrameLayout(context).apply {
            isFocusable = true
            isClickable = true
            contentDescription = label
            background = glass(context, glassPct, 0f, oval = true)
        }
        val s = dp(context, 22f)
        circle.addView(ImageView(context).apply {
            setImageDrawable(icon)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }, FrameLayout.LayoutParams(s, s, Gravity.CENTER))

        val text = caption(context, label, 11f, 2)
        val wrapper = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            clipChildren = false
            layoutParams = LinearLayout.LayoutParams(dp(context, 76f), ViewGroup.LayoutParams.WRAP_CONTENT)
            addView(circle, LinearLayout.LayoutParams(size, size))
            addView(text, LinearLayout.LayoutParams(dp(context, 72f), ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(context, 4f) })
        }
        circle.setOnClickListener { onClick() }
        if (onLongClick != null) circle.setOnLongClickListener { onLongClick(); true }
        circle.setOnFocusChangeListener { _, focused ->
            val k = if (focused) 1.15f else 1f
            circle.scaleX = k
            circle.scaleY = k
        }
        wrapper.tag = circle
        return wrapper
    }

    /** A 16:9 app tile with its label underneath; used by the All apps list. */
    fun make(
        context: Context,
        label: String,
        banner: Drawable?,
        icon: Drawable?,
        widthDp: Float = 112f,
        tintIcon: Boolean = false,
        onClick: () -> Unit,
        onLongClick: (() -> Unit)? = null,
    ): View {
        val w = dp(context, widthDp)
        val h = w * 9 / 16
        val radius = dp(context, 12f).toFloat()

        val frame = FrameLayout(context).apply {
            setBackgroundResource(R.drawable.tile_bg)
            isFocusable = true
            isClickable = true
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) = outline.setRoundRect(0, 0, view.width, view.height, radius)
            }
        }
        if (banner != null) {
            frame.addView(ImageView(context).apply {
                setImageDrawable(banner)
                scaleType = ImageView.ScaleType.CENTER_CROP
                isDuplicateParentStateEnabled = true
            }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        } else if (icon != null) {
            val s = (h * 0.6f).toInt()
            frame.addView(ImageView(context).apply {
                setImageDrawable(icon)
                scaleType = ImageView.ScaleType.FIT_CENTER
                isDuplicateParentStateEnabled = true
                if (tintIcon) imageTintList = context.getColorStateList(R.color.tile_icon)
            }, FrameLayout.LayoutParams(s, s, Gravity.CENTER))
        }

        val text = TextView(context).apply {
            this.text = label
            setTextColor(context.getColor(R.color.snow_dim))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = context.resources.getFont(R.font.mukta_regular)
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }

        val wrapper = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            clipChildren = false
            addView(frame, LinearLayout.LayoutParams(w, h))
            addView(text, LinearLayout.LayoutParams(w, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(context, 6f) })
        }

        frame.setOnClickListener { onClick() }
        if (onLongClick != null) frame.setOnLongClickListener { onLongClick(); true }
        frame.setOnFocusChangeListener { _, focused ->
            val scale = if (focused) 1.1f else 1f
            frame.scaleX = scale
            frame.scaleY = scale
            frame.elevation = if (focused) dp(context, 8f).toFloat() else 0f
            text.setTextColor(context.getColor(if (focused) R.color.snow else R.color.snow_dim))
        }
        wrapper.tag = frame
        return wrapper
    }

    /** The focusable part of a tile made by [make], [makeBig] or [makeRound]. */
    fun focusTarget(tile: View): View = tile.tag as View
}
