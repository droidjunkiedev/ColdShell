package com.droidjunkie.multitool.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.droidjunkie.multitool.ui.theme.BadgeCritical
import com.droidjunkie.multitool.ui.theme.BadgeHardened
import com.droidjunkie.multitool.ui.theme.BadgeKernelProtected
import com.droidjunkie.multitool.ui.theme.BadgeVerified
import com.droidjunkie.multitool.ui.theme.ElectricCyan
import com.droidjunkie.multitool.ui.theme.OledStealthConsoleBg
import com.droidjunkie.multitool.ui.theme.OledStealthOutlineVariant
import com.droidjunkie.multitool.ui.theme.TelemetryTypography

/**
 * Reusable Tactile Telemetry status pill with optional pulsing 6.dp indicator dot.
 */
@Composable
fun StatusPill(
    text: String,
    color: Color,
    pulsing: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val dotAlpha = if (pulsing) {
        val transition = rememberInfiniteTransition(label = "status_pill_pulse")
        val a by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1050, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "dot_alpha"
        )
        a
    } else {
        1f
    }

    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .alpha(dotAlpha)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(
                text = text,
                style = TelemetryTypography.metricSmall,
                color = color,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = color.copy(alpha = 0.14f),
            border = BorderStroke(0.8.dp, color.copy(alpha = 0.35f)),
            modifier = modifier
        ) { content() }
    } else {
        Surface(
            shape = CircleShape,
            color = color.copy(alpha = 0.14f),
            border = BorderStroke(0.8.dp, color.copy(alpha = 0.35f)),
            modifier = modifier
        ) { content() }
    }
}

/**
 * Semantic posture pills aligned with 0.6.0-beta Hardened / Kernel Protected / Verified palette.
 */
@Composable
fun SemanticPostureBadge(
    label: String,
    modifier: Modifier = Modifier
) {
    val color = when {
        label.contains("Hardened", ignoreCase = true) ||
            label.contains("Graphene", ignoreCase = true) ||
            label.contains("Unrooted", ignoreCase = true) ||
            label.contains("Standard Mode", ignoreCase = true) -> BadgeHardened

        label.contains("Kernel Protected", ignoreCase = true) ||
            label.contains("Read-Only", ignoreCase = true) -> BadgeKernelProtected

        label.contains("Error", ignoreCase = true) ||
            label.contains("Fail", ignoreCase = true) ||
            label.contains("Blocked", ignoreCase = true) -> BadgeCritical

        else -> BadgeVerified
    }
    StatusPill(text = label, color = color, pulsing = false, modifier = modifier)
}

/**
 * Pitch-black OLED terminal console box (#05070A background, 16.dp radius, 1.dp hairline border)
 * with auto-scrolling monospace output and color-coded prefixes (`>`, `[OK]`, `[!]`).
 */
@Composable
fun OledConsoleBox(
    logs: List<String>,
    modifier: Modifier = Modifier,
    title: String = "LIVE SHELL CONSOLE",
    minHeight: Dp = 140.dp,
    maxHeight: Dp = 260.dp,
    emptyPlaceholder: String = "> Ready. Output streams line-by-line in real time."
) {
    val listState = rememberLazyListState()
    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty()) {
            listState.animateScrollToItem(logs.lastIndex)
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = OledStealthConsoleBg,
        border = BorderStroke(1.dp, OledStealthOutlineVariant.copy(alpha = 0.85f))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White.copy(alpha = 0.03f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(BadgeVerified)
                    )
                    Text(
                        text = title,
                        style = TelemetryTypography.metricSmall,
                        color = Color(0xFF94A3B8)
                    )
                }
                Text(
                    text = "${logs.size} lines",
                    style = TelemetryTypography.metricSmall,
                    color = Color(0xFF64748B)
                )
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = minHeight, max = maxHeight)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (logs.isEmpty()) {
                    item(key = "console_empty") {
                        Text(
                            text = emptyPlaceholder,
                            style = TelemetryTypography.consoleLine,
                            color = Color(0xFF64748B)
                        )
                    }
                } else {
                    items(logs.indices.toList(), key = { it }) { idx ->
                        val line = logs[idx]
                        val lineColor = when {
                            line.trimStart().startsWith("[OK]") ||
                                line.contains("SUCCESS", ignoreCase = true) ||
                                line.contains("DONE", ignoreCase = true) -> BadgeVerified

                            line.trimStart().startsWith("[!]") ||
                                line.trimStart().startsWith("ERR", ignoreCase = true) ||
                                line.contains("FAIL", ignoreCase = true) ||
                                line.contains("DENIED", ignoreCase = true) -> BadgeCritical

                            line.trimStart().startsWith(">") ||
                                line.trimStart().startsWith("$") ||
                                line.trimStart().startsWith("#") -> ElectricCyan

                            line.trimStart().startsWith("[WARN]") -> BadgeHardened

                            else -> Color(0xFFCBD5E1)
                        }
                        Text(
                            text = line,
                            style = TelemetryTypography.consoleLine,
                            color = lineColor
                        )
                    }
                }
            }
        }
    }
}

/**
 * Animated (i) feature explanation drawer with fade + vertical expand/shrink transitions.
 */
@Composable
fun AnimatedFeatureInfoDrawer(
    visible: Boolean,
    title: String? = null,
    description: String,
    modifier: Modifier = Modifier,
    extraContent: (@Composable ColumnScope.() -> Unit)? = null
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(16.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (!title.isNullOrBlank()) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                extraContent?.invoke(this)
            }
        }
    }
}

/**
 * Shimmer loading placeholder card for telemetry/scanner initialization states.
 */
@Composable
fun ShimmerPlaceholderCard(
    height: Dp = 96.dp,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "shimmer_placeholder")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_x"
    )
    val base = MaterialTheme.colorScheme.surfaceContainerLow
    val highlight = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)
    val brush = Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(shift - 300f, 0f),
        end = Offset(shift, 120f)
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(20.dp))
            .background(brush)
    )
}
