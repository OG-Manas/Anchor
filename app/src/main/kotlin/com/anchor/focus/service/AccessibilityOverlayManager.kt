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
 * Draws mindful friction & time-boxed unlock overlays directly via
 * WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY (no SYSTEM_ALERT_WINDOW needed).
 */
class AccessibilityOverlayManager(private val service: AccessibilityService) {

    private val windowManager =
        service.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var currentOverlay: View? = null

    fun isShowing(): Boolean = currentOverlay != null

    fun showTimeBoxedPrompt(
        appName: String,
        subtitle: String,
        allowTimeBoxedUnlocks: Boolean,
        onUnlockMinutes: (Int) -> Unit,
        onGoBack: () -> Unit
    ) {
        dismiss()

        val root = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#F50D1117"))
            setPadding(64, 96, 64, 96)
        }

        val badge = TextView(service).apply {
            text = "ANCHOR \u2022 MINDFUL PAUSE"
            textSize = 12f
            setTextColor(Color.parseColor("#4FD1C5"))
            gravity = Gravity.CENTER
        }

        val title = TextView(service).apply {
            text = appName
            textSize = 26f
            setTextColor(Color.parseColor("#F0F6FC"))
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 12)
        }

        val message = TextView(service).apply {
            text = subtitle
            textSize = 15f
            setTextColor(Color.parseColor("#8B949E"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 48)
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
                    bgHex = "#21262D",
                    textHex = "#4FD1C5",
                    strokeHex = "#30363D"
                ) {
                    dismiss()
                    onUnlockMinutes(mins)
                }
                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(12, 0, 12, 0) }
                buttonRow.addView(btn, lp)
            }
            root.addView(buttonRow)
        }

        val backBtn = createStyledButton("Step Back", "#4FD1C5", "#062926") {
            dismiss()
            onGoBack()
        }
        val backLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(0, 40, 0, 0) }
        root.addView(backBtn, backLp)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_FULLSCREEN,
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
