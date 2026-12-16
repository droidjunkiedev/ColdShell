package com.droidjunkie.multitool.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidjunkie.multitool.core.RiskLevel
import com.droidjunkie.multitool.core.SystemActionRisk
import com.droidjunkie.multitool.ui.theme.BadgeCritical
import com.droidjunkie.multitool.ui.theme.BadgeHardened
import com.droidjunkie.multitool.ui.theme.BadgeKernelProtected
import com.droidjunkie.multitool.ui.theme.BadgeVerified
import com.droidjunkie.multitool.ui.theme.TelemetryTypography
import kotlinx.coroutines.delay

fun riskAccentColor(level: RiskLevel): Color = when (level) {
    RiskLevel.SAFE -> BadgeVerified
    RiskLevel.CAUTION -> BadgeHardened
    RiskLevel.CRITICAL -> BadgeCritical
    RiskLevel.PROTECTED -> BadgeKernelProtected
}

@Composable
fun RiskLevelBadge(level: RiskLevel, modifier: Modifier = Modifier) {
    StatusPill(
        text = level.label.uppercase(),
        color = riskAccentColor(level),
        pulsing = level == RiskLevel.CRITICAL || level == RiskLevel.PROTECTED,
        modifier = modifier
    )
}

@Composable
fun SystemWarningBanner(
    risk: SystemActionRisk,
    modifier: Modifier = Modifier
) {
    val accent = riskAccentColor(risk.level)
    val icon = when (risk.level) {
        RiskLevel.SAFE -> Icons.Filled.CheckCircle
        RiskLevel.CAUTION -> Icons.Filled.Warning
        RiskLevel.CRITICAL, RiskLevel.PROTECTED -> Icons.Filled.Error
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.42f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = risk.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                    RiskLevelBadge(risk.level)
                }
                Text(
                    text = risk.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (risk.sideEffects.isNotBlank()) {
                    Text(
                        text = "Impact: ${risk.sideEffects}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun CriticalActionDialog(
    risk: SystemActionRisk,
    confirmLabel: String = "I Understand, Proceed",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = riskAccentColor(risk.level)
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (risk.level == RiskLevel.CRITICAL) Icons.Filled.Error else Icons.Filled.Warning,
                contentDescription = null,
                tint = accent
            )
        },
        title = {
            Text(
                text = "${risk.level.label.uppercase()}: ${risk.title}",
                color = accent,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(risk.summary, style = MaterialTheme.typography.bodyMedium)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accent.copy(alpha = 0.10f),
                    border = BorderStroke(0.75.dp, accent.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            "Side Effects: ${risk.sideEffects}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "Recovery: ${risk.recoveryHint}",
                            style = TelemetryTypography.metricSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (risk.level == RiskLevel.CRITICAL) BadgeCritical else accent,
                    contentColor = Color(0xFF0A0D12)
                )
            ) {
                Text(confirmLabel, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

/**
 * 15-second auto-revert safety dialog for display resolution (`wm size`) or DPI (`wm density`) overrides.
 */
@Composable
fun DisplayOverrideCountdownDialog(
    description: String,
    countdownSeconds: Int = 15,
    onKeep: () -> Unit,
    onRevert: () -> Unit
) {
    var remaining by remember { mutableIntStateOf(countdownSeconds) }

    LaunchedEffect(Unit) {
        while (remaining > 0) {
            delay(1000L)
            remaining--
        }
        onRevert()
    }

    AlertDialog(
        onDismissRequest = onRevert,
        icon = { Icon(Icons.Filled.Warning, contentDescription = null, tint = BadgeHardened) },
        title = { Text("Keep Display Override?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "$description\n\nReverting automatically in ${remaining}s if unconfirmed.",
                    style = MaterialTheme.typography.bodyMedium
                )
                LinearProgressIndicator(
                    progress = { (remaining.toFloat() / countdownSeconds.toFloat()).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = BadgeHardened
                )
            }
        },
        confirmButton = {
            Button(onClick = onKeep) {
                Text("Keep Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onRevert) {
                Text("Revert Now (${remaining}s)")
            }
        }
    )
}
