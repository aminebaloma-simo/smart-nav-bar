package com.smartnavbar.app

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import kotlin.math.roundToInt

/**
 * Applies visual style, theme, opacity, dimensions, and button order to [overlay_navbar].
 * Shared by both [NavBarAccessibilityService] and the live preview in [MainActivity].
 */
object NavBarStyler {

    fun applyStyle(
        context: Context,
        rootView: View,
        prefs: NavBarPrefs,
        isPreview: Boolean = false
    ) {
        val barContainer = rootView.findViewById<LinearLayout>(R.id.barContainer)
        val buttonsContainer = rootView.findViewById<LinearLayout>(R.id.buttonsContainer)
        val divider = rootView.findViewById<View>(R.id.groupDivider)
        val btnCollapse = rootView.findViewById<ImageButton>(R.id.btnCollapse)
        val btnExpand = rootView.findViewById<ImageButton>(R.id.btnExpand)

        val btnHome = rootView.findViewById<LinearLayout>(R.id.btnHome)
        val btnBack = rootView.findViewById<LinearLayout>(R.id.btnBack)
        val btnRecents = rootView.findViewById<LinearLayout>(R.id.btnRecents)
        val btnVolDown = rootView.findViewById<LinearLayout>(R.id.btnVolDown)
        val btnVolUp = rootView.findViewById<LinearLayout>(R.id.btnVolUp)

        val icons = listOf(
            rootView.findViewById<ImageView>(R.id.iconHome),
            rootView.findViewById<ImageView>(R.id.iconBack),
            rootView.findViewById<ImageView>(R.id.iconRecents),
            rootView.findViewById<ImageView>(R.id.iconVolDown),
            rootView.findViewById<ImageView>(R.id.iconVolUp)
        )

        val labels = listOf(
            rootView.findViewById<TextView>(R.id.labelHome),
            rootView.findViewById<TextView>(R.id.labelBack),
            rootView.findViewById<TextView>(R.id.labelRecents),
            rootView.findViewById<TextView>(R.id.labelVolDown),
            rootView.findViewById<TextView>(R.id.labelVolUp)
        )

        val buttons = listOf(btnHome, btnBack, btnRecents, btnVolDown, btnVolUp)

        val useDark = when (prefs.themeMode) {
            NavBarPrefs.THEME_DARK -> true
            NavBarPrefs.THEME_LIGHT -> false
            else -> {
                val nightMode =
                    context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                nightMode == Configuration.UI_MODE_NIGHT_YES
            }
        }

        val baseBgColor = ContextCompat.getColor(
            context,
            if (useDark) R.color.bar_dark_bg else R.color.bar_light_bg
        )
        val strokeColor = ContextCompat.getColor(
            context,
            if (useDark) R.color.bar_dark_stroke else R.color.bar_light_stroke
        )
        val iconColor = ContextCompat.getColor(
            context,
            if (useDark) R.color.bar_dark_icon else R.color.bar_light_icon
        )
        val labelColor = ContextCompat.getColor(
            context,
            if (useDark) R.color.bar_dark_label else R.color.bar_light_label
        )
        val rippleColor = ContextCompat.getColor(
            context,
            if (useDark) R.color.bar_dark_ripple else R.color.bar_light_ripple
        )

        val alpha = (prefs.backgroundOpacityPercent * 255f / 100f).roundToInt().coerceIn(0, 255)
        val bgWithAlpha = Color.argb(
            alpha,
            Color.red(baseBgColor),
            Color.green(baseBgColor),
            Color.blue(baseBgColor)
        )

        val heightPx = dpToPx(context, prefs.barHeightDp)
        val iconSizePx = dpToPx(context, prefs.iconSizeDp)
        val isPill = prefs.isPillStyle

        // Bar container layout & margins
        val barLp = (barContainer.layoutParams as FrameLayout.LayoutParams).apply {
            width = ViewGroup.LayoutParams.MATCH_PARENT
            height = heightPx
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            val hMargin = if (isPill) dpToPx(context, 12) else 0
            val bMargin = if (isPreview) {
                if (isPill) dpToPx(context, 10) else 0
            } else {
                dpToPx(context, prefs.bottomMarginDp)
            }
            setMargins(hMargin, 0, hMargin, bMargin)
        }
        barContainer.layoutParams = barLp

        // Bar background drawable
        val cornerRadius = if (isPill) heightPx / 2f else 0f
        val barBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(bgWithAlpha)
            setCornerRadius(cornerRadius)
            setStroke(
                dpToPx(context, 1),
                Color.argb(
                    (alpha * 0.65f).roundToInt(),
                    Color.red(strokeColor),
                    Color.green(strokeColor),
                    Color.blue(strokeColor)
                )
            )
        }
        barContainer.background = barBg

        // Expand pill style
        val expandBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(bgWithAlpha)
            setCornerRadius(dpToPx(context, 14).toFloat())
            setStroke(dpToPx(context, 1), strokeColor)
        }
        btnExpand.background = expandBg
        btnExpand.imageTintList = ColorStateList.valueOf(iconColor)
        val expandLp = (btnExpand.layoutParams as FrameLayout.LayoutParams).apply {
            bottomMargin = if (isPreview) dpToPx(context, 10) else dpToPx(context, prefs.bottomMarginDp)
        }
        btnExpand.layoutParams = expandLp

        // Icons & labels
        icons.forEach { icon ->
            icon.imageTintList = ColorStateList.valueOf(iconColor)
            val lp = icon.layoutParams
            lp.width = iconSizePx
            lp.height = iconSizePx
            icon.layoutParams = lp
        }

        val showLabels = prefs.showLabels && prefs.barHeightDp >= 48
        labels.forEach { label ->
            label.setTextColor(labelColor)
            label.visibility = if (showLabels) View.VISIBLE else View.GONE
        }

        divider.setBackgroundColor(strokeColor)

        // Ripples for touch feedback
        val buttonCorner = if (isPill) dpToPx(context, 18).toFloat() else dpToPx(context, 10).toFloat()
        buttons.forEach { button ->
            val mask = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(Color.WHITE)
                setCornerRadius(buttonCorner)
            }
            button.background = RippleDrawable(ColorStateList.valueOf(rippleColor), null, mask)
        }

        // Collapse button visibility & tint
        btnCollapse.visibility = if (prefs.showCollapseButton) View.VISIBLE else View.GONE
        btnCollapse.imageTintList = ColorStateList.valueOf(labelColor)
        val collapseMask = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.WHITE)
        }
        btnCollapse.background = RippleDrawable(ColorStateList.valueOf(rippleColor), null, collapseMask)

        // Reorder buttons strictly LTR inside buttonsContainer
        val ordered = if (prefs.buttonOrder == NavBarPrefs.ORDER_CLASSIC) {
            listOf(btnBack, btnHome, btnRecents, divider, btnVolDown, btnVolUp)
        } else {
            listOf(btnHome, btnBack, btnRecents, divider, btnVolDown, btnVolUp)
        }
        buttonsContainer.removeAllViews()
        ordered.forEach { child ->
            buttonsContainer.addView(child)
        }
    }

    fun dpToPx(context: Context, dp: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            context.resources.displayMetrics
        ).roundToInt()
    }
}
