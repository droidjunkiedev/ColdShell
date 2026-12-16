package com.droidjunkie.multitool.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.HideImage
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.droidjunkie.multitool.core.SectionCollapseStore
import com.droidjunkie.multitool.data.ToolDestination
import kotlinx.coroutines.launch

private val DailyHairline = Color(0xFF1E1E24)

private data class DailyToolRowSpec(
    val destination: ToolDestination,
    val title: String,
    val subtitle: String,
    val icon: ImageVector
)

/**
 * Tab 2: Daily & Field (Everyday Lifestyle & Personal Privacy)
 * Three DataStore-persisted collapsible sections:
 * 1. Privacy & Media Hygiene
 * 2. Vault & Capture (Receipts & Docs absorbs the unified PDF/document/media reader)
 * 3. Pocket & Field Kit
 */
@Composable
fun DailyFieldHubScreen(
    onNavigate: (ToolDestination) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val privacyExpanded by remember(context) {
        SectionCollapseStore.observeSectionExpanded(context, SectionCollapseStore.SEC_PRIVACY_MEDIA, true)
    }.collectAsStateWithLifecycle(initialValue = true)

    val vaultExpanded by remember(context) {
        SectionCollapseStore.observeSectionExpanded(context, SectionCollapseStore.SEC_VAULT_CAPTURE, true)
    }.collectAsStateWithLifecycle(initialValue = true)

    val pocketExpanded by remember(context) {
        SectionCollapseStore.observeSectionExpanded(context, SectionCollapseStore.SEC_POCKET_FIELD, true)
    }.collectAsStateWithLifecycle(initialValue = true)

    val privacyItems = remember {
        listOf(
            DailyToolRowSpec(
                ToolDestination.MEDIA_SCRUBBER,
                "Media Scrubber",
                "Strip EXIF, GPS, and device metadata locally with an in-tab gallery preview.",
                Icons.Filled.Shield
            ),
            DailyToolRowSpec(
                ToolDestination.CLEANLINK_QR,
                "CleanLink & QR",
                "Strip tracking parameters from URLs and generate offline QR codes.",
                Icons.Filled.Link
            ),
            DailyToolRowSpec(
                ToolDestination.PRIVACY_TEXT_LAB,
                "Privacy, 2FA & Crypto",
                "Offline TOTP authenticator and local text/file encryption.",
                Icons.Filled.HideImage
            )
        )
    }

    val vaultItems = remember {
        listOf(
            DailyToolRowSpec(
                ToolDestination.RECEIPTS_DOCS,
                "Receipts & Docs",
                "Unified offline scanner, receipt/warranty tracker, and local PDF/document/media reader.",
                Icons.AutoMirrored.Filled.ReceiptLong
            ),
            DailyToolRowSpec(
                ToolDestination.ALERT_CLIP_CATCHER,
                "Alert & Clip Catcher",
                "Local notification history and clipboard manager.",
                Icons.Filled.Notifications
            ),
            DailyToolRowSpec(
                ToolDestination.OFFLINE_LEDGER,
                "Offline Ledger",
                "Private expense, mileage, and session tracker.",
                Icons.Filled.Calculate
            )
        )
    }

    val pocketItems = remember {
        listOf(
            DailyToolRowSpec(
                ToolDestination.INTERVALS_BENCH,
                "Intervals & Bench",
                "Custom interval timers, workout/fasting counters, and stopwatch.",
                Icons.Filled.Timer
            ),
            DailyToolRowSpec(
                ToolDestination.GPS_COMPASS,
                "Pocket Field Tools",
                "Compass, bubble level, decibel meter, and offline unit converters.",
                Icons.Filled.Explore
            ),
            DailyToolRowSpec(
                ToolDestination.TORCH_BEACON,
                "Torch & Beacon",
                "Adjustable flashlight, screen light, and SOS strobe.",
                Icons.Filled.FlashlightOn
            )
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "sec_privacy") {
            CollapsibleCategoryCard(
                title = "Privacy & Media Hygiene",
                expanded = privacyExpanded,
                onToggle = {
                    scope.launch {
                        SectionCollapseStore.setSectionExpanded(context, SectionCollapseStore.SEC_PRIVACY_MEDIA, !privacyExpanded)
                    }
                },
                items = privacyItems,
                onNavigate = onNavigate
            )
        }

        item(key = "sec_vault") {
            CollapsibleCategoryCard(
                title = "Vault & Capture",
                expanded = vaultExpanded,
                onToggle = {
                    scope.launch {
                        SectionCollapseStore.setSectionExpanded(context, SectionCollapseStore.SEC_VAULT_CAPTURE, !vaultExpanded)
                    }
                },
                items = vaultItems,
                onNavigate = onNavigate
            )
        }

        item(key = "sec_pocket") {
            CollapsibleCategoryCard(
                title = "Pocket & Field Kit",
                expanded = pocketExpanded,
                onToggle = {
                    scope.launch {
                        SectionCollapseStore.setSectionExpanded(context, SectionCollapseStore.SEC_POCKET_FIELD, !pocketExpanded)
                    }
                },
                items = pocketItems,
                onNavigate = onNavigate
            )
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun CollapsibleCategoryCard(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    items: List<DailyToolRowSpec>,
    onNavigate: (ToolDestination) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, DailyHairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = "Toggle $title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items.forEach { spec ->
                        Surface(
                            onClick = { onNavigate(spec.destination) },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(0.75.dp, DailyHairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(spec.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(spec.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(spec.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
