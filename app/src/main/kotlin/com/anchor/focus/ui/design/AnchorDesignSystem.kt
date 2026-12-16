package com.anchor.focus.ui.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anchor.focus.ui.theme.AnchorDimens
import com.anchor.focus.ui.theme.AnchorSpacing

enum class AnchorButtonVariant {
    PRIMARY,
    SECONDARY,
    TONAL,
    DESTRUCTIVE,
    TEXT
}

data class AnchorNavigationItem(
    val id: String,
    val label: String,
    val icon: ImageVector
)

data class AnchorChartDayEntry(
    val dateKey: String,
    val dayLabel: String,
    val actualScreenMinutes: Int,
    val estimatedReclaimedMinutes: Int?,
    val goalMinutes: Int,
    val hasData: Boolean
)

@Composable
fun AnchorCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        color = containerColor,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(AnchorDimens.borderStroke, borderColor),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(content = content)
    }
}

@Composable
fun AnchorButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: AnchorButtonVariant = AnchorButtonVariant.PRIMARY,
    enabled: Boolean = true,
    fillMaxWidth: Boolean = false
) {
    val sizedModifier = (if (fillMaxWidth) modifier.fillMaxWidth() else modifier)
        .heightIn(min = AnchorDimens.minTouchTarget)

    when (variant) {
        AnchorButtonVariant.PRIMARY -> {
            Button(
                onClick = onClick,
                enabled = enabled,
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = AnchorSpacing.lg, vertical = AnchorSpacing.md),
                modifier = sizedModifier
            ) {
                Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        AnchorButtonVariant.TONAL -> {
            Button(
                onClick = onClick,
                enabled = enabled,
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                contentPadding = PaddingValues(horizontal = AnchorSpacing.lg, vertical = AnchorSpacing.md),
                modifier = sizedModifier
            ) {
                Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        AnchorButtonVariant.SECONDARY -> {
            OutlinedButton(
                onClick = onClick,
                enabled = enabled,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(AnchorDimens.borderStroke, MaterialTheme.colorScheme.outline),
                contentPadding = PaddingValues(horizontal = AnchorSpacing.lg, vertical = AnchorSpacing.md),
                modifier = sizedModifier
            ) {
                Text(
                    text = text,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        AnchorButtonVariant.DESTRUCTIVE -> {
            Button(
                onClick = onClick,
                enabled = enabled,
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                contentPadding = PaddingValues(horizontal = AnchorSpacing.lg, vertical = AnchorSpacing.md),
                modifier = sizedModifier
            ) {
                Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        AnchorButtonVariant.TEXT -> {
            TextButton(
                onClick = onClick,
                enabled = enabled,
                shape = MaterialTheme.shapes.medium,
                modifier = sizedModifier
            ) {
                Text(
                    text = text,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun AnchorTopBar(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = AnchorSpacing.md),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() }
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (trailingContent != null) {
            trailingContent()
        }
    }
}

@Composable
fun AnchorBottomNavigation(
    items: List<AnchorNavigationItem>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryItems = if (items.size > 1) items.dropLast(1) else items
    val detachedItem = if (items.size > 1) items.last() else null
    val borderBrush = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f),
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
        )
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = AnchorSpacing.lg, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            tonalElevation = 6.dp,
            shadowElevation = 10.dp,
            border = BorderStroke(width = 1.dp, brush = borderBrush),
            modifier = Modifier.weight(1f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f),
                                Color.Transparent
                            )
                        )
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                primaryItems.forEach { item ->
                    LiquidNavItem(
                        item = item,
                        isSelected = item.id == selectedId,
                        onClick = { onSelect(item.id) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (detachedItem != null) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                tonalElevation = 6.dp,
                shadowElevation = 10.dp,
                border = BorderStroke(width = 1.dp, brush = borderBrush)
            ) {
                LiquidNavItem(
                    item = detachedItem,
                    isSelected = detachedItem.id == selectedId,
                    onClick = { onSelect(detachedItem.id) },
                    modifier = Modifier
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                        .width(74.dp)
                )
            }
        }
    }
}

@Composable
private fun LiquidNavItem(
    item: AnchorNavigationItem,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pillColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "navPillColor"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "navContentColor"
    )
    Box(
        modifier = modifier
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(pillColor)
            .selectable(
                selected = isSelected,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(vertical = 6.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(21.dp)
            )
            Text(
                text = item.label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AnchorProgressIndicator(
    progress: Float,
    modifier: Modifier = Modifier,
    circular: Boolean = false,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    height: Dp = 8.dp,
    size: Dp = 64.dp,
    strokeWidth: Dp = 6.dp,
    semanticsLabel: String? = null
) {
    val clamped = progress.coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "anchorProgress"
    )
    val baseMod = if (!semanticsLabel.isNullOrBlank()) {
        modifier.semantics { contentDescription = semanticsLabel }
    } else {
        modifier
    }

    if (circular) {
        Canvas(modifier = baseMod.size(size)) {
            val strokePx = strokeWidth.toPx()
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (animated > 0f) {
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 360f * animated,
                    useCenter = false,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
    } else {
        LinearProgressIndicator(
            progress = { animated },
            modifier = baseMod
                .fillMaxWidth()
                .height(height)
                .clip(CircleShape),
            color = color,
            trackColor = trackColor,
            strokeCap = StrokeCap.Round
        )
    }
}

@Composable
fun AnchorStatCard(
    eyebrow: String,
    primaryValue: String,
    supportingText: String,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null,
    footerContent: (@Composable () -> Unit)? = null
) {
    AnchorCard(modifier = modifier) {
        Column(
            modifier = Modifier.padding(AnchorSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(AnchorSpacing.md)
        ) {
            Text(
                text = eyebrow,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = AnchorSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = primaryValue,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = supportingText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (trailingContent != null) {
                    trailingContent()
                }
            }
            if (footerContent != null) {
                footerContent()
            }
        }
    }
}

@Composable
fun AnchorSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() }
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            AnchorButton(
                text = actionLabel,
                onClick = onAction,
                variant = AnchorButtonVariant.TEXT
            )
        }
    }
}

@Composable
fun AnchorEmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    AnchorCard(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AnchorSpacing.lg, vertical = AnchorSpacing.base),
            horizontalArrangement = Arrangement.spacedBy(AnchorSpacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (actionLabel != null && onAction != null) {
                AnchorButton(
                    text = actionLabel,
                    onClick = onAction,
                    variant = AnchorButtonVariant.TEXT
                )
            }
        }
    }
}

@Composable
fun AnchorLoadingState(
    message: String = "Refreshing local usage...",
    modifier: Modifier = Modifier
) {
    AnchorCard(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AnchorSpacing.lg),
            horizontalArrangement = Arrangement.spacedBy(AnchorSpacing.base),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                strokeWidth = 2.5.dp,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Dual-series zero-origin 7-day chart displaying:
 * 1. Daily actual screen time (primary neutral/slate-sage column)
 * 2. Daily estimated reclaimed time (accent sage companion bar)
 * 3. Daily screen-time goal reference line drawn accurately on the same zero-origin scale
 */
@Composable
fun AnchorChart(
    entries: List<AnchorChartDayEntry>,
    selectedIndex: Int,
    onSelectDay: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (entries.isEmpty()) return

    val maxActualMins = entries.maxOfOrNull { it.actualScreenMinutes } ?: 0
    val maxReclaimedMins = entries.maxOfOrNull { it.estimatedReclaimedMinutes ?: 0 } ?: 0
    val goalMins = entries.lastOrNull()?.goalMinutes ?: 120
    // Honest zero-origin y-axis ceiling: includes actual, reclaimed, and goal cleanly without distorting small bars
    val scaleMaxMinutes = maxOf(maxActualMins, maxReclaimedMins, goalMins, 60)

    val actualColor = MaterialTheme.colorScheme.secondary
    val actualSelectedColor = MaterialTheme.colorScheme.onSurface
    val reclaimedColor = MaterialTheme.colorScheme.primary
    val goalLineColor = MaterialTheme.colorScheme.outline
    val emptySlotColor = MaterialTheme.colorScheme.surfaceVariant
    val selectedBg = MaterialTheme.colorScheme.primary.copy(alpha = 0.09f)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AnchorSpacing.sm)
    ) {
        val goalRatio = (goalMins.toFloat() / scaleMaxMinutes.toFloat()).coerceIn(0f, 1f)
        val chartPlotHeight = 112.dp

        Box(modifier = Modifier.fillMaxWidth()) {
            // Goal reference dashed line rendered strictly on zero-origin scale
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(chartPlotHeight)
            ) {
                val y = size.height * (1f - goalRatio)
                drawLine(
                    color = goalLineColor.copy(alpha = 0.7f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                entries.forEachIndexed { index, entry ->
                    val isSelected = index == selectedIndex
                    val actualFraction = (entry.actualScreenMinutes.toFloat() / scaleMaxMinutes.toFloat())
                        .coerceIn(0f, 1f)
                    val reclaimedFraction = ((entry.estimatedReclaimedMinutes ?: 0).toFloat() / scaleMaxMinutes.toFloat())
                        .coerceIn(0f, 1f)

                    val a11ySummary = buildString {
                        append(entry.dateKey)
                        append(": ")
                        if (entry.hasData) {
                            append("${entry.actualScreenMinutes} min screen time")
                        } else {
                            append("no screen time recorded")
                        }
                        val rec = entry.estimatedReclaimedMinutes
                        if (rec != null && rec > 0) {
                            append(", estimated $rec min reclaimed")
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(MaterialTheme.shapes.small)
                            .background(if (isSelected) selectedBg else Color.Transparent)
                            .clickable(role = Role.Button) { onSelectDay(index) }
                            .semantics(mergeDescendants = true) {
                                contentDescription = a11ySummary
                            }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(chartPlotHeight),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                // Actual screen time bar
                                val actualBarHeight = if (entry.actualScreenMinutes > 0) {
                                    (108f * actualFraction).dp.coerceAtLeast(4.dp)
                                } else {
                                    4.dp
                                }
                                Box(
                                    modifier = Modifier
                                        .width(11.dp)
                                        .height(actualBarHeight)
                                        .clip(MaterialTheme.shapes.extraSmall)
                                        .background(
                                            when {
                                                entry.actualScreenMinutes <= 0 -> emptySlotColor
                                                isSelected -> actualSelectedColor.copy(alpha = 0.85f)
                                                else -> actualColor.copy(alpha = 0.58f)
                                            }
                                        )
                                )

                                // Estimated reclaimed companion bar
                                val recMins = entry.estimatedReclaimedMinutes ?: 0
                                val reclaimedBarHeight = if (recMins > 0) {
                                    (108f * reclaimedFraction).dp.coerceAtLeast(4.dp)
                                } else {
                                    4.dp
                                }
                                Box(
                                    modifier = Modifier
                                        .width(7.dp)
                                        .height(reclaimedBarHeight)
                                        .clip(MaterialTheme.shapes.extraSmall)
                                        .background(
                                            if (recMins > 0) {
                                                if (isSelected) reclaimedColor else reclaimedColor.copy(alpha = 0.72f)
                                            } else {
                                                emptySlotColor.copy(alpha = 0.65f)
                                            }
                                        )
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = entry.dayLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // Honest chart legend & zero-origin scale caption
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(AnchorSpacing.md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendChip(color = actualColor.copy(alpha = 0.7f), label = "Screen time")
                LegendChip(color = reclaimedColor, label = "Reclaimed (est.)")
                LegendChip(color = goalLineColor, label = "Goal (${goalMins}m)")
            }
            Text(
                text = "0–${scaleMaxMinutes}m",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LegendChip(color: Color, label: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun AnchorDialog(
    title: String,
    onDismissRequest: () -> Unit,
    confirmLabel: String,
    onConfirm: () -> Unit,
    confirmEnabled: Boolean = true,
    dismissLabel: String? = "Cancel",
    onDismissClick: (() -> Unit)? = onDismissRequest,
    destructive: Boolean = false,
    content: @Composable () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = content,
        confirmButton = {
            AnchorButton(
                text = confirmLabel,
                onClick = onConfirm,
                enabled = confirmEnabled,
                variant = if (destructive) AnchorButtonVariant.DESTRUCTIVE else AnchorButtonVariant.PRIMARY
            )
        },
        dismissButton = if (dismissLabel != null && onDismissClick != null) {
            {
                AnchorButton(
                    text = dismissLabel,
                    onClick = onDismissClick,
                    variant = AnchorButtonVariant.TEXT
                )
            }
        } else {
            null
        }
    )
}
