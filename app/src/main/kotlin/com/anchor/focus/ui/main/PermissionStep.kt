package com.anchor.focus.ui.main

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anchor.focus.core.permissions.PermissionHealthState
import com.anchor.focus.ui.design.AnchorCard

@Composable
internal fun PermissionStep(
    permissions: PermissionHealthState,
    onGrantUsage: () -> Unit,
    onGrantAccessibility: () -> Unit,
    onGrantBattery: () -> Unit,
    onGrantNotifications: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OnboardingPermissionCard(
            title = "Usage Access",
            why = "Reads daily app foreground time and opens.",
            without = "Without this: Screen time and top apps show Unavailable.",
            granted = permissions.usageAccessGranted,
            onEnable = onGrantUsage
        )
        OnboardingPermissionCard(
            title = "Accessibility Service",
            why = "Detects short-video feeds and enforces app rules on-device.",
            without = "Without this: Scroll Blocking and Take-a-Pause prompts stay inactive.",
            granted = permissions.accessibilityEnabled,
            onEnable = onGrantAccessibility
        )
        OnboardingPermissionCard(
            title = "Battery Exemption",
            why = "Reduces background stops while protection is active.",
            without = "Without this: Some OEM phones may pause monitoring in the background.",
            granted = permissions.batteryOptimizationIgnored,
            onEnable = onGrantBattery
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            OnboardingPermissionCard(
                title = "Notifications",
                why = "Shows Anchor's quiet foreground guard status.",
                without = "Without this: Android 13+ may hide the guard status notification.",
                granted = permissions.notificationGranted,
                onEnable = onGrantNotifications
            )
        }
    }
}

@Composable
private fun OnboardingPermissionCard(
    title: String,
    why: String,
    without: String,
    granted: Boolean,
    onEnable: () -> Unit
) {
    AnchorCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = why,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = without,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (granted) {
                Text(
                    text = "Enabled",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                Button(
                    onClick = onEnable,
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.heightIn(min = 40.dp)
                ) {
                    Text("Enable")
                }
            }
        }
    }
}
