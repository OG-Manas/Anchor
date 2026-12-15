package com.anchor.focus.ui.theme

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.min

/**
 * G2-continuous rounded rectangle (squircle) using cubic Bezier smoothing.
 * Extends CornerBasedShape so it works directly inside Material 3 Shapes.
 * @param cornerRadius Visual corner radius.
 * @param smoothing 0.0f = standard G1 circle, 0.6f = iOS-like G2 continuous curve, 1.0f = full superellipse.
 */
class G2RoundedCornerShape(
    cornerSize: CornerSize,
    private val smoothing: Float = 0.6f
) : CornerBasedShape(
    topStart = cornerSize,
    topEnd = cornerSize,
    bottomEnd = cornerSize,
    bottomStart = cornerSize
) {
    constructor(cornerRadius: Dp = 20.dp, smoothing: Float = 0.6f) : this(
        cornerSize = CornerSize(cornerRadius),
        smoothing = smoothing
    )

    override fun createOutline(
        size: Size,
        topStart: Float,
        topEnd: Float,
        bottomEnd: Float,
        bottomStart: Float,
        layoutDirection: LayoutDirection
    ): Outline {
        val w = size.width
        val h = size.height
        val r = min(topStart, min(w, h) / 2f)
        val p = min(r * (1f + smoothing * 0.52f), min(w, h) / 2f)
        val c1 = r * 0.45f
        val c2 = r * 0.14f

        val path = Path().apply {
            moveTo(p, 0f)
            lineTo(w - p, 0f)
            cubicTo(w - c1, 0f, w, c2, w, p)
            lineTo(w, h - p)
            cubicTo(w, h - c1, w - c2, h, w - p, h)
            lineTo(p, h)
            cubicTo(c1, h, 0f, h - c2, 0f, h - p)
            lineTo(0f, p)
            cubicTo(0f, c1, c2, 0f, p, 0f)
            close()
        }
        return Outline.Generic(path)
    }

    override fun copy(
        topStart: CornerSize,
        topEnd: CornerSize,
        bottomEnd: CornerSize,
        bottomStart: CornerSize
    ): CornerBasedShape = G2RoundedCornerShape(topStart, smoothing)
}

val AnchorShapes = Shapes(
    extraSmall = G2RoundedCornerShape(8.dp, smoothing = 0.6f),
    small = G2RoundedCornerShape(10.dp, smoothing = 0.6f),
    medium = G2RoundedCornerShape(14.dp, smoothing = 0.6f),
    large = G2RoundedCornerShape(22.dp, smoothing = 0.6f),
    extraLarge = G2RoundedCornerShape(28.dp, smoothing = 0.6f)
)

val AnchorPillShape = RoundedCornerShape(999.dp)
