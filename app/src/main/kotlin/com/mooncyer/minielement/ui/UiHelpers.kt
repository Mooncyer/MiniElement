package com.mooncyer.minielement.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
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

internal fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()

internal fun fullWidth(topMarginPx: Int = 0): LinearLayout.LayoutParams =
    LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = topMarginPx }

/**
 * Scales columns smoothly from 200dp watches (1 col) -> rectangular watches (2 cols)
 * -> phones (2 cols) -> tablets/car head units (3–4 cols).
 */
internal fun adaptiveColumns(availableWidthDp: Float, fontScale: Float, isRound: Boolean, maxCols: Int = 4): Int {
    if (isRound || !availableWidthDp.isFinite() || !fontScale.isFinite() || fontScale <= 0f) return 1
    if (fontScale > MiniLayout.MAX_TWO_COLUMN_FONT_SCALE) return 1
    return when {
        availableWidthDp >= 820f -> minOf(4, maxCols)
        availableWidthDp >= 560f -> minOf(3, maxCols)
        availableWidthDp >= MiniLayout.MIN_TWO_COLUMN_WIDTH_DP -> minOf(2, maxCols)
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
    onClick: (() -> Unit)? = null,
): TextView = TextView(context).apply {
    text = label
    setTextSize(TypedValue.COMPLEX_UNIT_SP, tokens.dimensions.captionSp.toFloat())
    setTextColor(textColor)
    if (bold) setTypeface(typeface, Typeface.BOLD)
    maxLines = 1
    ellipsize = TextUtils.TruncateAt.END
    gravity = Gravity.CENTER
    val hPad = context.dp(10)
    val vPad = context.dp(6)
    setPadding(hPad, vPad, hPad, vPad)
    background = GradientDrawable().apply {
        cornerRadius = context.dp(18).toFloat()
        setColor(fillColor)
    }
    if (onClick != null) {
        minimumHeight = context.dp(34)
        isClickable = true
        isFocusable = true
        setOnClickListener { onClick() }
    }
}

internal fun MiniUi.chipStrip(chips: List<View>): HorizontalScrollView =
    HorizontalScrollView(context).apply {
        isHorizontalScrollBarEnabled = false
        overScrollMode = View.OVER_SCROLL_NEVER
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            chips.forEachIndexed { idx, v ->
                addView(v, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
                    if (idx > 0) marginStart = context.dp(tokens.dimensions.spaceXs)
                })
            }
        }
        addView(row, ViewGroup.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
    }

internal fun MiniUi.kvRow(key: CharSequence, value: CharSequence, valueColor: Int = tokens.colors.onSurface): View =
    LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = context.dp(32)
        addView(makeText(key, tokens.dimensions.captionSp, tokens.colors.muted),
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginEnd = context.dp(8) })
        addView(makeText(value, tokens.dimensions.captionSp, valueColor, bold = true).apply {
            gravity = Gravity.END
        }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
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
