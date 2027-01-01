package com.mooncyer.minielement.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.mooncyer.minielement.R
import mini.ui.MiniLayout
import mini.ui.MiniTokens
import mini.ui.MiniUi
import kotlin.math.roundToInt

/** Width threshold below which rectangular watches use single-column cards & single header action. */
internal const val NARROW_WATCH_MAX_WIDTH_DP = 260f

/** Width threshold required before placing two key-value property cards side-by-side. */
internal const val MIN_TWO_COLUMN_KV_WIDTH_DP = 320f

internal fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()

internal fun fullWidth(topMarginPx: Int = 0): LinearLayout.LayoutParams =
    LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = topMarginPx }

internal fun isNarrowWatch(contentWidthDp: Float): Boolean =
    !contentWidthDp.isFinite() || contentWidthDp < NARROW_WATCH_MAX_WIDTH_DP

/**
 * Scales columns conservatively so narrow rectangular watches (189–259dp) stay crisp single-column
 * while phones (260–559dp), tablets (560–819dp), and car head units (820dp+) expand smoothly.
 */
internal fun adaptiveColumns(availableWidthDp: Float, fontScale: Float, isRound: Boolean, maxCols: Int = 4): Int {
    if (isRound || !availableWidthDp.isFinite() || !fontScale.isFinite() || fontScale <= 0f) return 1
    if (fontScale > MiniLayout.MAX_TWO_COLUMN_FONT_SCALE) return 1
    return when {
        availableWidthDp >= 820f -> minOf(4, maxCols)
        availableWidthDp >= 560f -> minOf(3, maxCols)
        availableWidthDp >= NARROW_WATCH_MAX_WIDTH_DP -> minOf(2, maxCols)
        else -> 1
    }
}

internal fun MiniUi.makeText(
    value: CharSequence,
    sizeSp: Int = tokens.dimensions.bodySp,
    color: Int = tokens.colors.onBackground,
    bold: Boolean = false,
): TextView = TextView(context).apply {
    text = value
    setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp.toFloat())
    setTextColor(color)
    if (bold) setTypeface(typeface, Typeface.BOLD)
    letterSpacing = 0f
}

internal fun MiniUi.card(paddingDp: Int = tokens.dimensions.spaceMd, gapDp: Int = tokens.dimensions.spaceXs): LinearLayout =
    column(gapDp).apply {
        val p = context.dp(paddingDp)
        setPadding(p, p, p, p)
        background = GradientDrawable().apply {
            cornerRadius = context.dp(tokens.dimensions.radius).toFloat()
            setColor(tokens.colors.surface)
        }
    }

internal fun MiniUi.tintedIcon(drawableRes: Int, tint: Int = tokens.colors.accent, sizeDp: Int = 22): ImageView =
    ImageView(context).apply {
        val s = context.dp(sizeDp)
        layoutParams = ViewGroup.LayoutParams(s, s)
        setImageResource(drawableRes)
        imageTintList = ColorStateList.valueOf(tint)
        scaleType = ImageView.ScaleType.FIT_CENTER
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }

internal fun MiniUi.pill(
    label: CharSequence,
    fillColor: Int = tokens.colors.surface,
    textColor: Int = tokens.colors.onSurface,
    bold: Boolean = true,
    selected: Boolean = false,
    description: CharSequence? = null,
    minHeightDp: Int = 36,
    horizontalPadDp: Int = 10,
    onClick: (() -> Unit)? = null,
): TextView = TextView(context).apply {
    text = label
    setTextSize(TypedValue.COMPLEX_UNIT_SP, tokens.dimensions.captionSp.toFloat())
    setTextColor(textColor)
    if (bold) setTypeface(typeface, Typeface.BOLD)
    maxLines = 1
    ellipsize = TextUtils.TruncateAt.END
    gravity = Gravity.CENTER
    val hPad = context.dp(horizontalPadDp)
    val vPad = context.dp(6)
    setPadding(hPad, vPad, hPad, vPad)
    val radius = context.dp(18).toFloat()
    val base = GradientDrawable().apply {
        cornerRadius = radius
        setColor(fillColor)
    }
    if (onClick != null) {
        val rippleColor = if (fillColor == tokens.colors.accent) tokens.colors.pressOverlay else tokens.colors.neutralRipple
        val mask = GradientDrawable().apply {
            cornerRadius = radius
            setColor(Color.WHITE)
        }
        background = RippleDrawable(ColorStateList.valueOf(rippleColor), base, mask).mutate()
        minimumHeight = context.dp(minHeightDp)
        isClickable = true
        isFocusable = true
        isSelected = selected
        if (description != null) contentDescription = description
        setOnClickListener { onClick() }
    } else {
        background = base
    }
}

internal fun MiniUi.chipStrip(chips: List<View>): HorizontalScrollView =
    HorizontalScrollView(context).apply {
        isHorizontalScrollBarEnabled = false
        isHorizontalFadingEdgeEnabled = true
        setFadingEdgeLength(context.dp(14))
        overScrollMode = View.OVER_SCROLL_NEVER
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPaddingRelative(0, 0, context.dp(8), 0)
            chips.forEachIndexed { idx, v ->
                addView(v, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
                    if (idx > 0) marginStart = context.dp(tokens.dimensions.spaceXs)
                })
            }
        }
        addView(row, ViewGroup.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
    }

internal fun MiniUi.selectionRow(
    label: CharSequence,
    selected: Boolean,
    onClick: () -> Unit,
): View {
    val c = tokens.colors
    val trailing = if (selected) tintedIcon(R.drawable.ic_check, c.accent, sizeDp = 20) else null
    val fill = if (selected) compositeAlpha(c.accent, c.surface, 0.14f) else c.surface
    val radius = context.dp(tokens.dimensions.radius).toFloat()
    val base = GradientDrawable().apply {
        cornerRadius = radius
        setColor(fill)
    }
    val mask = GradientDrawable().apply {
        cornerRadius = radius
        setColor(Color.WHITE)
    }
    return LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = context.dp(tokens.dimensions.touchMin)
        val h = context.dp(tokens.dimensions.spaceMd)
        val v = context.dp(tokens.dimensions.spaceSm)
        setPaddingRelative(h, v, h, v)
        background = RippleDrawable(ColorStateList.valueOf(c.neutralRipple), base, mask).mutate()
        isClickable = true
        isFocusable = true
        isSelected = selected
        contentDescription = label
        addView(
            makeText(label, tokens.dimensions.bodySp, if (selected) c.accent else c.onSurface, bold = selected).apply {
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            },
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply {
                if (trailing != null) marginEnd = context.dp(tokens.dimensions.spaceSm)
            },
        )
        if (trailing != null) {
            addView(trailing, LinearLayout.LayoutParams(context.dp(20), context.dp(20)))
        }
        setOnClickListener { onClick() }
    }
}

private fun compositeAlpha(overlay: Int, base: Int, alpha: Float): Int {
    val inv = 1f - alpha
    val r = (Color.red(base) * inv + Color.red(overlay) * alpha).roundToInt().coerceIn(0, 255)
    val g = (Color.green(base) * inv + Color.green(overlay) * alpha).roundToInt().coerceIn(0, 255)
    val b = (Color.blue(base) * inv + Color.blue(overlay) * alpha).roundToInt().coerceIn(0, 255)
    return Color.rgb(r, g, b)
}

/** Displays a key-value pair horizontally when compact, or stacks cleanly when value is long. */
internal fun MiniUi.kvRow(
    key: CharSequence,
    value: CharSequence,
    valueColor: Int = tokens.colors.onSurface,
    autoStackThreshold: Int = 20,
): View {
    val combinedLen = visualUnits(key) + visualUnits(value)
    if (combinedLen > autoStackThreshold || value.contains('\n')) {
        return kvStacked(key, value, valueColor)
    }
    return LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = context.dp(28)
        addView(
            makeText(key, tokens.dimensions.captionSp, tokens.colors.muted),
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginEnd = context.dp(8) },
        )
        addView(
            makeText(value, tokens.dimensions.captionSp, valueColor, bold = true).apply {
                gravity = Gravity.END
            },
            LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT),
        )
    }
}

private fun visualUnits(text: CharSequence): Int {
    var total = 0
    for (i in 0 until text.length) {
        total += if (text[i].code > 0x7F) 2 else 1
    }
    return total
}

internal fun MiniUi.kvStacked(key: CharSequence, value: CharSequence, valueColor: Int = tokens.colors.onSurface): View =
    column(2).apply {
        addView(makeText(key, tokens.dimensions.captionSp, tokens.colors.muted), fullWidth())
        addView(makeText(value, tokens.dimensions.bodySp, valueColor, bold = false).apply {
            setLineSpacing(context.dp(2).toFloat(), 1f)
        }, fullWidth())
    }

internal fun MiniUi.badgeBox(
    label: CharSequence,
    fillColor: Int,
    textColor: Int,
    widthDp: Int = 42,
    heightDp: Int = 38,
): TextView = TextView(context).apply {
    text = label
    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
    setTextColor(textColor)
    setTypeface(typeface, Typeface.BOLD)
    gravity = Gravity.CENTER
    maxLines = 1
    layoutParams = ViewGroup.LayoutParams(context.dp(widthDp), context.dp(heightDp))
    background = GradientDrawable().apply {
        cornerRadius = context.dp(9).toFloat()
        setColor(fillColor)
    }
    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
}

internal fun MiniUi.addResponsiveGrid(
    parent: LinearLayout,
    items: List<View>,
    columns: Int,
    gapDp: Int = tokens.dimensions.mediaGap,
) {
    val safeCols = columns.coerceAtLeast(1)
    val gap = context.dp(gapDp)
    for (start in items.indices step safeCols) {
        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        for (c in 0 until safeCols) {
            val view = items.getOrNull(start + c) ?: View(context)
            row.addView(view, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply {
                if (c > 0) marginStart = gap
            })
        }
        parent.addView(row, fullWidth().apply { if (start > 0) topMargin = gap })
    }
}

internal fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
}

internal fun accentBg(tokens: MiniTokens): Int = tokens.colors.accent
