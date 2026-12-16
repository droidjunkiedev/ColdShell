package com.droidjunkie.multitool.ui.home

import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.droidjunkie.multitool.core.DeviceHardwareProfile
import com.droidjunkie.multitool.core.HomeTelemetryPoller
import com.droidjunkie.multitool.core.StorageManager
import com.droidjunkie.multitool.ui.components.ShimmerPlaceholderCard
import com.droidjunkie.multitool.ui.components.StatusPill
import com.droidjunkie.multitool.ui.theme.BadgeHardened
import com.droidjunkie.multitool.ui.theme.BadgeKernelProtected
import com.droidjunkie.multitool.ui.theme.BadgeVerified
import com.droidjunkie.multitool.ui.theme.ElectricCyan
import com.droidjunkie.multitool.ui.theme.LocalAccentGradient
import com.droidjunkie.multitool.ui.theme.TelemetryTypography
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Tactile Telemetry Device & Silicon Hero Banner (24.dp radius, 1.dp gradient hairline border):
 * Displays `<Device Name> • Command Center`, detected SoC lab badge (Tensor, Snapdragon,
 * MediaTek, Exynos), security/root posture pill, live max refresh rate pill, and battery strip.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SiliconHeroBanner(
    hardwareProfile: DeviceHardwareProfile,
    biometricLockEnabled: Boolean,
    isRooted: Boolean,
    onClickSecurity: () -> Unit,
    onClickHardware: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val telemetry by HomeTelemetryPoller.state.collectAsStateWithLifecycle()
    val accentGradient = LocalAccentGradient.current

    val deviceName = remember(context) {
        runCatching {
            Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)
        }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"
    }

    val borderBrush = Brush.linearGradient(
        colors = listOf(
            accentGradient.startColor.copy(alpha = 0.55f),
            accentGradient.endColor.copy(alpha = 0.30f),
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
        )
    )

    if (!telemetry.initialized) {
        ShimmerPlaceholderCard(height = 136.dp, modifier = modifier)
        return
    }

    val batt = telemetry.battery
    val watts = abs((batt.voltageMv / 1000f) * (batt.currentMa / 1000f))
    val freeStorage = if (telemetry.storage.freeBytes > 0L) {
        StorageManager.formatBytes(telemetry.storage.freeBytes)
    } else {
        "—"
    }
    val hzLabel = "${hardwareProfile.maxRefreshRateHz.roundToInt()}Hz"

    Surface(
        onClick = onClickHardware,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, borderBrush),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Memory,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "$deviceName • Command Center",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${hardwareProfile.osLabel} • ${hardwareProfile.socModelLabel.ifBlank { hardwareProfile.socFamily.displayName }} • $freeStorage Free",
                            style = TelemetryTypography.metricSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (biometricLockEnabled) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(BadgeVerified.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Vault Lock Active",
                            tint = BadgeVerified,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            // Live Silicon, Posture & Refresh Pills
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusPill(
                    text = "${hardwareProfile.socFamily.displayName} Lab",
                    color = ElectricCyan,
                    pulsing = false
                )

                val (postureLabel, postureColor) = when {
                    hardwareProfile.isGrapheneOS -> "Hardened • GrapheneOS" to BadgeHardened
                    isRooted -> "Root Active" to BadgeVerified
                    else -> "Offline Sandbox" to BadgeKernelProtected
                }
                StatusPill(
                    text = postureLabel,
                    color = postureColor,
                    pulsing = true,
                    onClick = onClickSecurity
                )

                StatusPill(
                    text = hzLabel,
                    color = MaterialTheme.colorScheme.primary,
                    pulsing = false
                )
            }

            // Live Tabular Battery Telemetry Strip
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BatteryChargingFull,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${batt.levelPercent}%",
                            style = TelemetryTypography.metricMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = batt.statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = String.format(
                            Locale.US,
                            "%.1f°C • %dmA • %.1fW",
                            batt.tempCelsius,
                            batt.currentMa.toInt(),
                            watts
                        ),
                        style = TelemetryTypography.metricSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
