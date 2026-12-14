package com.anchor.focus.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Draws calm, theme-matched mindful friction, NoScroll boundary, and Focus shield overlays
 * directly via TYPE_ACCESSIBILITY_OVERLAY (no SYSTEM_ALERT_WINDOW needed).
 */
class AccessibilityOverlayManager(private val service: AccessibilityService) {

    private val windowManager =
        service.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var currentOverlay: View? = null

    fun isShowing(): Boolean = currentOverlay != null

    private data class OverlayPalette(
        val bgHex: String,
        val titleHex: String,
        val subtitleHex: String,
        val primaryHex: String,
        val onPrimaryHex: String,
        val secondaryBgHex: String,
        val outlineHex: String
    )

    private fun paletteFor(isDarkTheme: Boolean): OverlayPalette {
        return if (isDarkTheme) {
            OverlayPalette(
                bgHex = "#F5131416",
                titleHex = "#F3F2EE",
                subtitleHex = "#9BA0A8",
                primaryHex = "#6FC2A3",
                onPrimaryHex = "#0A291E",
                secondaryBgHex = "#25282D",
                outlineHex = "#34383F"
            )
        } else {
            OverlayPalette(
                bgHex = "#F7FAF8F5",
                titleHex = "#1C1D1F",
                subtitleHex = "#63676D",
                primaryHex = "#3F7D67",
                onPrimaryHex = "#FFFFFF",
                secondaryBgHex = "#F0EDE6",
                outlineHex = "#DCD7CC"
            )
        }
    }

    fun showTimeBoxedPrompt(
        badgeText: String = "ANCHOR \u2022 BEPRESENT",
        headline: String,
        subtitle: String,
        allowTimeBoxedUnlocks: Boolean,
        isDarkTheme: Boolean = true,
        onUnlockMinutes: (Int) -> Unit,
        onGoBack: () -> Unit
    ) {
        dismiss()
        val p = paletteFor(isDarkTheme)
        val density = service.resources.displayMetrics.density

        val root = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor(p.bgHex))
            setPadding((28 * density).toInt(), (48 * density).toInt(), (28 * density).toInt(), (48 * density).toInt())
        }

        val badge = TextView(service).apply {
            text = badgeText
            textSize = 11f
            letterSpacing = 0.08f
            setTextColor(Color.parseColor(p.primaryHex))
            gravity = Gravity.CENTER
        }

        val title = TextView(service).apply {
            text = headline
            textSize = 26f
            setTextColor(Color.parseColor(p.titleHex))
            gravity = Gravity.CENTER
            setPadding(0, (14 * density).toInt(), 0, (10 * density).toInt())
        }

        val message = TextView(service).apply {
            text = subtitle
            textSize = 15f
            setTextColor(Color.parseColor(p.subtitleHex))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, (28 * density).toInt())
        }

        root.addView(badge)
        root.addView(title)
        root.addView(message)

        if (allowTimeBoxedUnlocks) {
            val buttonRow = LinearLayout(service).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            listOf(2, 5, 10).forEach { mins ->
                val btn = createStyledButton(
                    label = "${mins}m",
                    bgHex = p.secondaryBgHex,
                    textHex = p.primaryHex,
                    strokeHex = p.outlineHex
                ) {
                    dismiss()
                    onUnlockMinutes(mins)
                }
                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins((6 * density).toInt(), 0, (6 * density).toInt(), 0) }
                buttonRow.addView(btn, lp)
            }
            root.addView(buttonRow)
        }

        val backBtn = createStyledButton(
            label = "Step Back",
            bgHex = p.primaryHex,
            textHex = p.onPrimaryHex
        ) {
            dismiss()
            onGoBack()
        }
        val backLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(0, (24 * density).toInt(), 0, 0) }
        root.addView(backBtn, backLp)

        attachOverlay(root)
    }

    fun showNoScrollOverlay(
        stage: NoScrollStagePolicy.Stage,
        feedLabel: String,
        usedSeconds: Int,
        limitMinutes: Int,
        isDarkTheme: Boolean,
        onContinue: () -> Unit,
        onTempUnlock2m: () -> Unit,
        onLeaveFeed: () -> Unit
    ) {
        dismiss()
        val p = paletteFor(isDarkTheme)
        val density = service.resources.displayMetrics.density

        val root = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor(p.bgHex))
            setPadding((28 * density).toInt(), (48 * density).toInt(), (28 * density).toInt(), (48 * density).toInt())
        }

        val badge = TextView(service).apply {
            text = "ANCHOR \u2022 NOSCROLL"
            textSize = 11f
            letterSpacing = 0.08f
            setTextColor(Color.parseColor(p.primaryHex))
            gravity = Gravity.CENTER
        }

        val title = TextView(service).apply {
            text = stage.headline
            textSize = 26f
            setTextColor(Color.parseColor(p.titleHex))
            gravity = Gravity.CENTER
            setPadding(0, (14 * density).toInt(), 0, (10 * density).toInt())
        }

        val usedText = if (limitMinutes > 0) {
            val usedM = usedSeconds / 60
            "$feedLabel \u2022 ${usedM}m of ${limitMinutes}m used today"
        } else {
            "$feedLabel \u2022 0m daily budget"
        }

        val message = TextView(service).apply {
            text = "${stage.message}\n\n$usedText"
            textSize = 15f
            setTextColor(Color.parseColor(p.subtitleHex))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, (28 * density).toInt())
        }

        root.addView(badge)
        root.addView(title)
        root.addView(message)

        val leaveBtn = createStyledButton(
            label = "Leave Feed",
            bgHex = p.primaryHex,
            textHex = p.onPrimaryHex
        ) {
            dismiss()
            onLeaveFeed()
        }
        root.addView(
            leaveBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        if (stage == NoScrollStagePolicy.Stage.AWARENESS) {
            val contBtn = createStyledButton(
                label = "Continue",
                bgHex = p.secondaryBgHex,
                textHex = p.titleHex,
                strokeHex = p.outlineHex
            ) {
                dismiss()
                onContinue()
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, (12 * density).toInt(), 0, 0) }
            root.addView(contBtn, lp)
        } else if (stage == NoScrollStagePolicy.Stage.BOUNDARY) {
            val unlockBtn = createStyledButton(
                label = "Allow 2 more minutes",
                bgHex = p.secondaryBgHex,
                textHex = p.primaryHex,
                strokeHex = p.outlineHex
            ) {
                dismiss()
                onTempUnlock2m()
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, (12 * density).toInt(), 0, 0) }
            root.addView(unlockBtn, lp)
        }

        attachOverlay(root)
    }

    private fun attachOverlay(root: View) {
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        try {
            windowManager.addView(root, params)
            currentOverlay = root
        } catch (_: Exception) {
            currentOverlay = null
        }
    }

    fun dismiss() {
        val view = currentOverlay ?: return
        currentOverlay = null
        try {
            windowManager.removeView(view)
        } catch (_: Exception) {
            // Already detached
        }
    }

    private fun createStyledButton(
        label: String,
        bgHex: String,
        textHex: String,
        strokeHex: String? = null,
        onClick: () -> Unit
    ): Button {
        val density = service.resources.displayMetrics.density
        val minTouchPx = (48 * density).toInt()
        return Button(service).apply {
            text = label
            textSize = 15f
            isAllCaps = false
            minHeight = minTouchPx
            minimumHeight = minTouchPx
            minWidth = minTouchPx
            minimumWidth = minTouchPx
            setTextColor(Color.parseColor(textHex))
            background = GradientDrawable().apply {
                setColor(Color.parseColor(bgHex))
                cornerRadius = 14f * density
                if (strokeHex != null) {
                    setStroke((1 * density).toInt().coerceAtLeast(1), Color.parseColor(strokeHex))
                }
            }
            setPadding((22 * density).toInt(), (12 * density).toInt(), (22 * density).toInt(), (12 * density).toInt())
            setOnClickListener { onClick() }
        }
    }
}
