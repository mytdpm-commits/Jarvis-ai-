package com.example.ui.theme

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Full-screen atmospheric holographic grid background with radial arc glow and subtle scanlines.
 */
@Composable
fun HolographicBackdrop(
    scanlinesEnabled: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF0A2044),
                        DeepNavy,
                        VoidBlack
                    ),
                    radius = 1200f
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val gridStep = 44.dp.toPx()
            val gridColor = NeonCyan.copy(alpha = 0.045f)
            var x = 0f
            while (x < size.width) {
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += gridStep
            }
            var y = 0f
            while (y < size.height) {
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += gridStep
            }

            if (scanlinesEnabled) {
                val scanColor = Color.Black.copy(alpha = 0.14f)
                var sy = 0f
                while (sy < size.height) {
                    drawLine(scanColor, Offset(0f, sy), Offset(size.width, sy), strokeWidth = 1.5f)
                    sy += 6f
                }
            }

            // Corner HUD crosshairs
            val accent = ElectricBlue.copy(alpha = 0.25f)
            val m = 18.dp.toPx()
            val arm = 16.dp.toPx()
            drawLine(accent, Offset(m, m), Offset(m + arm, m), strokeWidth = 2f)
            drawLine(accent, Offset(m, m), Offset(m, m + arm), strokeWidth = 2f)
            drawLine(accent, Offset(size.width - m, m), Offset(size.width - m - arm, m), strokeWidth = 2f)
            drawLine(accent, Offset(size.width - m, m), Offset(size.width - m, m + arm), strokeWidth = 2f)
        }
        content()
    }
}

/**
 * Angular holographic panel with chamfered corners, thin neon border, and bright corner brackets.
 */
@Composable
fun HudPanel(
    modifier: Modifier = Modifier,
    title: String? = null,
    icon: ImageVector? = null,
    accentColor: Color = NeonCyan,
    cutSize: Dp = 10.dp,
    headerAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = CutCornerShape(topStart = cutSize, bottomEnd = cutSize)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        MidnightPanel.copy(alpha = 0.86f),
                        DeepNavy.copy(alpha = 0.90f)
                    )
                )
            )
            .drawBehind {
                val c = cutSize.toPx()
                val w = size.width
                val h = size.height
                val path = Path().apply {
                    moveTo(c, 0f)
                    lineTo(w, 0f)
                    lineTo(w, h - c)
                    lineTo(w - c, h)
                    lineTo(0f, h)
                    lineTo(0f, c)
                    close()
                }
                drawPath(
                    path = path,
                    color = accentColor.copy(alpha = 0.26f),
                    style = Stroke(width = 1.2.dp.toPx())
                )
                // Bright corner accent ticks
                val tick = 14.dp.toPx()
                val tickStroke = 2.dp.toPx()
                drawLine(accentColor.copy(alpha = 0.85f), Offset(w - tick, 0f), Offset(w, 0f), tickStroke, StrokeCap.Square)
                drawLine(accentColor.copy(alpha = 0.85f), Offset(w, 0f), Offset(w, tick), tickStroke, StrokeCap.Square)
                drawLine(accentColor.copy(alpha = 0.85f), Offset(0f, h - tick), Offset(0f, h), tickStroke, StrokeCap.Square)
                drawLine(accentColor.copy(alpha = 0.85f), Offset(0f, h), Offset(tick, h), tickStroke, StrokeCap.Square)
            }
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (title != null || headerAction != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    if (title != null) {
                        Text(
                            text = title.uppercase(),
                            style = MaterialTheme.typography.labelLarge,
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    headerAction?.invoke()
                }
            }
            content()
        }
    }
}

/**
 * Expandable holographic panel for dashboard telemetry modules.
 */
@Composable
fun ExpandableHudPanel(
    title: String,
    summary: String,
    icon: ImageVector,
    expanded: Boolean,
    onToggle: () -> Unit,
    accentColor: Color = NeonCyan,
    testTag: String = "expandable_panel",
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MidnightPanel.copy(alpha = 0.82f))
            .drawBehind {
                val c = 10.dp.toPx()
                val w = size.width
                val h = size.height
                val path = Path().apply {
                    moveTo(c, 0f)
                    lineTo(w, 0f)
                    lineTo(w, h - c)
                    lineTo(w - c, h)
                    lineTo(0f, h)
                    lineTo(0f, c)
                    close()
                }
                drawPath(
                    path = path,
                    color = accentColor.copy(alpha = if (expanded) 0.55f else 0.24f),
                    style = Stroke(width = 1.2.dp.toPx())
                )
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .clickable(onClick = onToggle)
                .testTag(testTag)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    color = IceBlue,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 12.dp)
            ) {
                content()
            }
        }
    }
}

@Composable
fun StatusBadge(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(CutCornerShape(4.dp))
            .background(color.copy(alpha = 0.14f))
            .drawBehind {
                drawRect(color = color.copy(alpha = 0.45f), style = Stroke(1.dp.toPx()))
            }
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Canvas(modifier = Modifier.size(6.dp)) {
            drawCircle(color = color)
        }
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1
        )
    }
}
