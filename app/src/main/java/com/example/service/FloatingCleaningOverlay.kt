package com.example.service

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import com.example.R
import com.example.data.formatBytes
import kotlin.math.roundToInt

/**
 * Right-side docked Floating Progress Window rendered via TYPE_ACCESSIBILITY_OVERLAY
 * while Automatic Cache Cleaning steps through App Info -> Storage & cache -> Clear cache.
 */
class FloatingCleaningOverlay(
    private val context: Context,
    private val onCancelClicked: () -> Unit
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var rootView: LinearLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var titleText: TextView? = null
    private var modeBadgeText: TextView? = null
    private var cancelButton: ImageButton? = null
    private var appIconView: ImageView? = null
    private var appNameText: TextView? = null
    private var progressBadgeText: TextView? = null
    private var stepStatusText: TextView? = null
    private var beforeSizeText: TextView? = null
    private var horizontalProgressBar: ProgressBar? = null
    private var cleanedTotalText: TextView? = null
    private var loadingSpinner: ProgressBar? = null
    private var lastIconPackage: String? = null

    @SuppressLint("ClickableViewAccessibility")
    fun showOrUpdate(state: CleaningSessionState) {
        if (rootView == null) {
            createAndAttachView()
        }
        bindState(state)
    }

    fun hide() {
        val view = rootView ?: return
        runCatching { windowManager.removeViewImmediate(view) }
            .onFailure { runCatching { windowManager.removeView(view) } }
        rootView = null
        layoutParams = null
        lastIconPackage = null
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createAndAttachView() {
        val cardWidthPx = dp(202)
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(12))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#F50A1322"))
                setStroke(dp(1.5f), Color.parseColor("#00E5FF"))
            }
            elevation = dp(14).toFloat()
        }

        // Header row: Green live dot + "Clear Cache" main title + mode chip + Close
        val headerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val liveDot = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(8), dp(8)).apply {
                marginEnd = dp(6)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#00E676"))
            }
        }

        val headerTitle = TextView(context).apply {
            text = "Clear Cache"
            setTextColor(Color.parseColor("#00E5FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }.also { titleText = it }

        val badge = TextView(context).apply {
            text = "AUTO"
            setTextColor(Color.parseColor("#FFC107"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(5), dp(2), dp(5), dp(2))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(6).toFloat()
                setColor(Color.parseColor("#22FFC107"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = dp(5)
            }
        }.also { modeBadgeText = it }

        val closeBtn = ImageButton(context).apply {
            setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
            imageTintList = ColorStateList.valueOf(Color.parseColor("#C8D8EA"))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#24FFFFFF"))
            }
            contentDescription = "Cancel Cleaning"
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(dp(26), dp(26))
            setOnClickListener { onCancelClicked() }
        }.also { cancelButton = it }

        headerRow.addView(liveDot)
        headerRow.addView(headerTitle)
        headerRow.addView(badge)
        headerRow.addView(closeBtn)
        container.addView(headerRow)

        // App Icon + Spinning Ring + App Name & "3/8 • 37%" Counter
        val appRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(9)
            }
        }

        val iconBox = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply {
                marginEnd = dp(10)
            }
        }

        val spinner = ProgressBar(context, null, android.R.attr.progressBarStyle).apply {
            isIndeterminate = true
            indeterminateTintList = ColorStateList.valueOf(Color.parseColor("#00E5FF"))
            layoutParams = FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER)
        }.also { loadingSpinner = it }

        val iconImg = ImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER)
        }.also { appIconView = it }

        iconBox.addView(spinner)
        iconBox.addView(iconImg)

        val metaCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val appName = TextView(context).apply {
            text = "Preparing..."
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }.also { appNameText = it }

        val progressBadge = TextView(context).apply {
            text = "0/0 • 0%"
            setTextColor(Color.parseColor("#00E5FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.DEFAULT_BOLD
        }.also { progressBadgeText = it }

        metaCol.addView(appName)
        metaCol.addView(progressBadge)

        appRow.addView(iconBox)
        appRow.addView(metaCol)
        container.addView(appRow)

        // Processing Status label
        val stepTv = TextView(context).apply {
            text = "Waiting for Settings..."
            setTextColor(Color.parseColor("#AEC0D6"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(7)
            }
        }.also { stepStatusText = it }
        container.addView(stepTv)

        // Horizontal progress bar
        val linearProgress = ProgressBar(
            context,
            null,
            android.R.attr.progressBarStyleHorizontal
        ).apply {
            max = 100
            progress = 5
            progressTintList = ColorStateList.valueOf(Color.parseColor("#00E5FF"))
            progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor("#33FFFFFF"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(6)
            ).apply {
                topMargin = dp(7)
            }
        }.also { horizontalProgressBar = it }
        container.addView(linearProgress)

        // Cache Before Cleaning label
        val beforeTv = TextView(context).apply {
            text = "Before: 0 B"
            setTextColor(Color.parseColor("#90A4BF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(6)
            }
        }.also { beforeSizeText = it }
        container.addView(beforeTv)

        // Total Cache Cleared Pill
        val cleanedBanner = TextView(context).apply {
            text = "Cleared: 0 B"
            setTextColor(Color.parseColor("#10E896"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(6), dp(8), dp(6))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#2410E896"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(6)
            }
        }.also { cleanedTotalText = it }
        container.addView(cleanedBanner)

        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_SYSTEM_ALERT
        }

        val params = WindowManager.LayoutParams(
            cardWidthPx,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            x = dp(8)
            y = -dp(36)
        }

        // Draggable vertically along the right edge
        var startY = 0
        var touchStartY = 0f
        container.setOnTouchListener { _, event ->
            val currentParams = layoutParams ?: return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startY = currentParams.y
                    touchStartY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    currentParams.y = startY + (event.rawY - touchStartY).roundToInt()
                    runCatching { windowManager.updateViewLayout(container, currentParams) }
                    true
                }
                else -> false
            }
        }

        runCatching {
            windowManager.addView(container, params)
            rootView = container
            layoutParams = params
        }
    }

    private fun bindState(state: CleaningSessionState) {
        titleText?.text = "Clear Cache"
        modeBadgeText?.text = when {
            state.isFinished -> "DONE"
            state.turboMode -> "TURBO"
            else -> "AUTO"
        }

        val stepNum = state.currentStepDisplayNumber
        val pct = if (state.isFinished) 100 else state.progressPercent
        progressBadgeText?.text = "$stepNum/${state.totalCount} • $pct%"

        appNameText?.text = if (state.isFinished) {
            "All ${state.totalCount} Apps Done"
        } else {
            state.currentAppName.ifBlank { "Preparing..." }
        }

        stepStatusText?.text = state.currentStepLabel
        horizontalProgressBar?.progress = pct.coerceAtLeast(4)

        beforeSizeText?.text = if (state.isFinished) {
            "Cache Before: ${formatBytes(state.totalInitialCacheBytes)}"
        } else {
            "Before: ${formatBytes(state.currentCacheBytes)} (Total ${formatBytes(state.totalInitialCacheBytes)})"
        }

        cleanedTotalText?.text = if (state.isFinished) {
            "Total Cleared: ${formatBytes(state.cleanedBytesTotal)}"
        } else {
            "Cleared: ${formatBytes(state.cleanedBytesTotal)}"
        }

        loadingSpinner?.visibility = if (state.isActive) View.VISIBLE else View.GONE
        cancelButton?.visibility = if (state.isActive) View.VISIBLE else View.GONE

        val pkg = state.currentPackage
        if (!pkg.isNullOrBlank() && pkg != lastIconPackage) {
            lastIconPackage = pkg
            val drawable = runCatching {
                context.packageManager.getApplicationIcon(pkg)
            }.getOrNull()
            if (drawable != null) {
                appIconView?.setImageDrawable(drawable)
            } else {
                appIconView?.setImageResource(R.mipmap.ic_launcher)
            }
        }
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).roundToInt()

    private fun dp(value: Float): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value,
            context.resources.displayMetrics
        ).roundToInt()
}
