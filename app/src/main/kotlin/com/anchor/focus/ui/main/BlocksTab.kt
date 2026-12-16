package com.anchor.focus.ui.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.anchor.focus.data.usage.AppUsageSummary
import com.anchor.focus.ui.design.AnchorCard
import com.anchor.focus.ui.theme.AnchorSpacing

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BlocksTab(
    uiState: DashboardUiState,
    onEditAppRule: (AppUsageSummary) -> Unit,
    onOpenAddApp: () -> Unit,
    onToggleNoScroll: (Boolean) -> Unit,
    onSelectBudget: (Int) -> Unit,
    onToggleScrollPlatform: (Set<String>, Boolean) -> Unit,
    onAddBlockedWebsite: (String) -> Unit,
    onRemoveBlockedWebsite: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    val managedApps = remember(uiState.distractingApps, uiState.topApps) {
        val combined = (uiState.distractingApps + uiState.topApps).distinctBy { it.packageName }
        val commonAddictive = combined.filter { it.packageName in COMMON_ADDICTIVE_PACKAGES }
        (commonAddictive.ifEmpty { uiState.distractingApps }).take(3)
    }
    var showBudgetDialog by remember { mutableStateOf(false) }
    var showWebsitesDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = AnchorSpacing.lg, vertical = AnchorSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(AnchorSpacing.lg)
    ) {
        // Header
        item(key = "blocks_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Blocks",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Surface(
                    modifier = Modifier.clickable(onClick = onOpenSettings),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = "Settings",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        if (!uiState.permissions.accessibilityEnabled) {
            item(key = "blocks_accessibility_banner") {
                AnchorCard(
                    modifier = Modifier.clickable(onClick = onOpenSettings),
                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Accessibility off — tap to enable blocking",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        // 1. App Limits (top 2-3 addictive apps + 3-dots)
        item(key = "blocks_app_limits_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "App Limits",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenAddApp)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Add App",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        if (managedApps.isEmpty()) {
            item(key = "blocks_apps_empty") {
                AnchorCard(modifier = Modifier.clickable(onClick = onOpenAddApp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Add distracting apps",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        AddActionPill(isActive = false, onClick = onOpenAddApp)
                    }
                }
            }
        } else {
            items(managedApps, key = { "block_app_${it.packageName}" }) { app ->
                AnchorCard(modifier = Modifier.clickable { onEditAppRule(app) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIconBadge(
                                packageName = app.packageName,
                                appName = app.appName,
                                size = 38.dp
                            )
                            Column {
                                Text(
                                    text = app.appName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${app.foregroundMillis / 60_000L}m today",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = { onEditAppRule(app) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Manage ${app.appName} limit",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2. Block Shorts (without TikTok)
        item(key = "blocks_shorts_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Block Shorts",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Surface(
                    modifier = Modifier.clickable { showBudgetDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                ) {
                    Text(
                        text = "${uiState.settings.shortFormDailyLimitMinutes}m limit",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        items(SUPPORTED_SCROLL_PLATFORMS, key = { "short_${it.title}" }) { platform ->
            val enabled = uiState.settings.noScrollEnabled &&
                uiState.settings.isScrollPlatformEnabled(platform.packages)
            val badgeStyle = platformLogoStyle(platform.title)
            AnchorCard(
                modifier = Modifier.clickable {
                    if (!uiState.settings.noScrollEnabled) onToggleNoScroll(true)
                    onToggleScrollPlatform(platform.packages, !enabled)
                }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlatformLogoBadge(
                            icon = badgeStyle.icon,
                            colors = badgeStyle.colors
                        )
                        Text(
                            text = platform.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    AddActionPill(
                        isActive = enabled,
                        onClick = {
                            if (!uiState.settings.noScrollEnabled) onToggleNoScroll(true)
                            onToggleScrollPlatform(platform.packages, !enabled)
                        }
                    )
                }
            }
        }

        // 3. Other blocks — Block Websites
        item(key = "blocks_other") {
            val siteCount = uiState.settings.blockedWebsites.size
            Column(verticalArrangement = Arrangement.spacedBy(AnchorSpacing.sm)) {
                Text(
                    text = "Other blocks",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                AnchorCard(modifier = Modifier.clickable { showWebsitesDialog = true }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Language,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Block Websites",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (siteCount > 0) {
                                    Text(
                                        text = "$siteCount ${if (siteCount == 1) "site" else "sites"} blocked",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        AddActionPill(
                            isActive = siteCount > 0,
                            label = "Add",
                            activeLabel = "$siteCount",
                            onClick = { showWebsitesDialog = true }
                        )
                    }
                }
            }
        }
    }

    if (showBudgetDialog) {
        AlertDialog(
            onDismissRequest = { showBudgetDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Daily Shorts Budget") },
            text = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0, 5, 10, 15, 30).forEach { mins ->
                        FilterChip(
                            selected = uiState.settings.shortFormDailyLimitMinutes == mins,
                            onClick = {
                                onSelectBudget(mins)
                                showBudgetDialog = false
                            },
                            label = { Text("${mins}m") },
                            modifier = Modifier.heightIn(min = 40.dp)
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showBudgetDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showWebsitesDialog) {
        var domainInput by remember { mutableStateOf("") }
        val quickDomains = remember { listOf("youtube.com", "instagram.com", "reddit.com", "x.com") }
        AlertDialog(
            onDismissRequest = { showWebsitesDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Block Websites") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = domainInput,
                        onValueChange = { domainInput = it },
                        label = { Text("Domain (e.g. youtube.com)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickDomains.filter { it !in uiState.settings.blockedWebsites }.forEach { preset ->
                            FilterChip(
                                selected = false,
                                onClick = { onAddBlockedWebsite(preset) },
                                label = { Text("+ $preset") }
                            )
                        }
                    }
                    if (uiState.settings.blockedWebsites.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            uiState.settings.blockedWebsites.sorted().forEach { domain ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = domain,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    IconButton(
                                        onClick = { onRemoveBlockedWebsite(domain) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove $domain",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddBlockedWebsite(domainInput)
                        domainInput = ""
                    },
                    enabled = domainInput.trim().contains('.')
                ) {
                    Text("Block")
                }
            },
            dismissButton = {
                TextButton(onClick = { showWebsitesDialog = false }) {
                    Text("Done")
                }
            }
        )
    }
}

@Composable
private fun AddActionPill(
    isActive: Boolean,
    label: String = "Add",
    activeLabel: String = "Active",
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = if (isActive) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f)
        },
        border = if (isActive) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
        } else {
            null
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isActive) Icons.Rounded.Check else Icons.Rounded.Add,
                contentDescription = null,
                tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = if (isActive) activeLabel else label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private val COMMON_ADDICTIVE_PACKAGES = setOf(
    "com.instagram.android",
    "com.google.android.youtube",
    "com.snapchat.android",
    "com.whatsapp",
    "com.zhiliaoapp.musically",
    "com.ss.android.ugc.trill",
    "com.facebook.katana",
    "com.reddit.frontpage",
    "com.twitter.android"
)

private data class PlatformBadgeStyle(
    val icon: ImageVector,
    val colors: List<Color>
)

private fun platformLogoStyle(title: String): PlatformBadgeStyle = when {
    title.contains("YouTube", ignoreCase = true) -> PlatformBadgeStyle(
        icon = Icons.Rounded.PlayArrow,
        colors = listOf(Color(0xFFFF0033), Color(0xFFCC0000))
    )
    title.contains("Instagram", ignoreCase = true) -> PlatformBadgeStyle(
        icon = Icons.Rounded.SmartDisplay,
        colors = listOf(Color(0xFFF58529), Color(0xFFDD2A7B), Color(0xFF8134AF))
    )
    title.contains("Facebook", ignoreCase = true) -> PlatformBadgeStyle(
        icon = Icons.Rounded.SmartDisplay,
        colors = listOf(Color(0xFF1877F2), Color(0xFF0E53B0))
    )
    else -> PlatformBadgeStyle(
        icon = Icons.Rounded.Bolt,
        colors = listOf(Color(0xFFFFFC00), Color(0xFFE5C100))
    )
}

@Composable
private fun PlatformLogoBadge(
    icon: ImageVector,
    colors: List<Color>
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.linearGradient(colors)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
    }
}
