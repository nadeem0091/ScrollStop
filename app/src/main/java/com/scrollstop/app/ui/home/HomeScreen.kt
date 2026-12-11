package com.scrollstop.app.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.BatteryAlert
import com.scrollstop.app.R
import com.scrollstop.app.data.BlockMode
import com.scrollstop.app.data.Prefs
import com.scrollstop.app.detection.AppId
import com.scrollstop.app.ui.UiState
import com.scrollstop.app.ui.components.AppIcon
import com.scrollstop.app.ui.components.BigCard
import com.scrollstop.app.ui.components.HapticSwitch
import com.scrollstop.app.ui.components.SectionTitle
import com.scrollstop.app.ui.components.VSpace
import com.scrollstop.app.ui.components.appVisual
import com.scrollstop.app.ui.components.modeLabel
import com.scrollstop.app.ui.theme.LocalStatusColors
import com.scrollstop.app.util.DateUtil
import com.scrollstop.app.util.ProtectionStatus

@Composable
fun HomeScreen(
    state: UiState,
    onMainSwitch: () -> Unit,
    onCancelCountdown: () -> Unit,
    onAppToggle: (AppId, Boolean) -> Unit,
    onOpenApp: (AppId) -> Unit,
    onOpenStats: () -> Unit,
    onFixProtection: () -> Unit,
    onFixBattery: () -> Unit = {},
) {
    val p = state.prefs
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Red banner when the user wants protection but Android has the service switched off.
        AnimatedVisibility(
            visible = state.protectionActive && !state.serviceEnabled,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            ProtectionOffBanner(onFixProtection)
        }

        // Amber banner: the phone may put ScrollStop to sleep (Samsung, Xiaomi, ...).
        AnimatedVisibility(
            visible = state.serviceEnabled && !state.batteryOk,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            BatteryBanner(onFixBattery)
        }

        MainSwitch(
            on = state.protectionActive && !state.countdownRunning,
            onClick = onMainSwitch,
        )

        AnimatedVisibility(visible = state.countdownRunning) {
            CountdownCard(remainingMs = p.pendingOffAt - state.now, onCancel = onCancelCountdown)
        }

        AnimatedVisibility(visible = state.protectionActive && p.isScheduleActive(DateUtil.minuteOfDay())) {
            BigCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Bedtime, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(R.string.home_schedule_active), color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }

        // 2x2 grid of the main apps.
        Prefs.MAIN_APPS.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { app ->
                    AppCard(
                        app = app,
                        state = state,
                        onToggle = { onAppToggle(app, it) },
                        onClick = { onOpenApp(app) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        StatsCard(state, onOpenStats)

        SectionTitle(stringResource(R.string.home_more))
        Prefs.EXTRA_APPS.forEach { app ->
            SmallAppRow(app, state, onToggle = { onAppToggle(app, it) }, onClick = { onOpenApp(app) })
        }
        VSpace(8.dp)
    }
}

@Composable
private fun ProtectionOffBanner(onFix: () -> Unit) {
    val c = LocalStatusColors.current
    BigCard(containerColor = c.dangerSoft) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Warning, null, tint = c.danger, modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.banner_off_title), fontWeight = FontWeight.Bold, color = c.danger, style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.banner_off_body), style = MaterialTheme.typography.bodyMedium)
            }
        }
        VSpace(10.dp)
        Button(
            onClick = onFix,
            colors = ButtonDefaults.buttonColors(containerColor = c.danger),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.btn_turn_on), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun BatteryBanner(onFix: () -> Unit) {
    BigCard(containerColor = MaterialTheme.colorScheme.tertiaryContainer) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.BatteryAlert,
                null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(32.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.banner_battery_title),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    stringResource(R.string.banner_battery_body),
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        VSpace(10.dp)
        Button(onClick = onFix, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.btn_allow), fontWeight = FontWeight.Bold)
        }
    }
}

/** The huge round main switch: green ON / grey OFF. */
@Composable
private fun MainSwitch(on: Boolean, onClick: () -> Unit) {
    val c = LocalStatusColors.current
    val haptics = LocalHapticFeedback.current
    val color by animateColorAsState(if (on) c.on else c.off, spring(stiffness = Spring.StiffnessLow), label = "main")
    val scale by animateFloatAsState(if (on) 1f else 0.94f, spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "scale")
    val label = stringResource(if (on) R.string.home_protection_on else R.string.home_protection_off)
    val hint = stringResource(if (on) R.string.home_tap_to_turn_off else R.string.home_tap_to_turn_on)

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .padding(top = 8.dp)
                .size(200.dp)
                .scale(scale)
                .shadow(if (on) 18.dp else 4.dp, CircleShape, ambientColor = color, spotColor = color)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(color.copy(alpha = 0.85f), color)))
                .border(6.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = androidx.compose.material3.ripple(),
                    role = Role.Switch,
                ) {
                    haptics.performHapticFeedback(if (on) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                    onClick()
                }
                .semantics {
                    contentDescription = label
                    stateDescription = hint
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.PowerSettingsNew, null, tint = Color.White, modifier = Modifier.size(96.dp))
        }
        VSpace(14.dp)
        Text(label, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = color)
        Text(hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CountdownCard(remainingMs: Long, onCancel: () -> Unit) {
    val total = (remainingMs.coerceAtLeast(0) / 1000).toInt()
    val text = "%d:%02d".format(total / 60, total % 60)
    BigCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Timer, null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.countdown_title, text), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.countdown_body), style = MaterialTheme.typography.bodyMedium)
            }
        }
        VSpace(10.dp)
        Button(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.btn_cancel), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AppCard(
    app: AppId,
    state: UiState,
    onToggle: (Boolean) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val setting = state.prefs.setting(app)
    val v = appVisual(app)
    val enabled = setting.mode != BlockMode.OFF
    BigCard(modifier = modifier, onClick = onClick) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            AppIcon(app, 48.dp)
            Spacer(Modifier.weight(1f))
            HapticSwitch(checked = enabled, onCheckedChange = onToggle)
        }
        VSpace(12.dp)
        Text(stringResource(v.name), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            stringResource(v.sub) + " • " + modeLabel(setting),
            style = MaterialTheme.typography.bodyMedium,
            color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (setting.mode == BlockMode.INTERVAL) {
            val c = com.scrollstop.app.data.IntervalCycle.of(setting, com.scrollstop.app.util.DateUtil.minuteOfDay())
            Text(
                stringResource(if (c.open) R.string.interval_open_now else R.string.interval_break_now, c.minutesLeft),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (setting.mode == BlockMode.DAILY_LIMIT) {
            val usedMin = ((state.stats.today[app]?.usedSeconds ?: 0L) / 60).toInt()
            Text(
                stringResource(R.string.used_today, usedMin.coerceAtMost(setting.limitMinutes), setting.limitMinutes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SmallAppRow(app: AppId, state: UiState, onToggle: (Boolean) -> Unit, onClick: () -> Unit) {
    val setting = state.prefs.setting(app)
    val v = appVisual(app)
    BigCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(app, 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(v.name), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(stringResource(v.sub) + " • " + modeLabel(setting), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HapticSwitch(checked = setting.mode != BlockMode.OFF, onCheckedChange = onToggle)
        }
    }
}

@Composable
private fun StatsCard(state: UiState, onOpen: () -> Unit) {
    val blocks = state.stats.todayBlocks
    BigCard(onClick = onOpen, containerColor = MaterialTheme.colorScheme.primaryContainer) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Rounded.TrendingUp, null, tint = MaterialTheme.colorScheme.onPrimary)
            }
            Spacer(Modifier.width(14.dp))
            Text(
                pluralStringResource(R.plurals.home_stats_blocks, blocks, blocks) + " • " +
                    pluralStringResource(R.plurals.home_stats_minutes, blocks, blocks),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                textAlign = TextAlign.Start,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Opens system settings so the user can switch the service on again. */
fun fixProtection(context: android.content.Context) = ProtectionStatus.openAccessibilitySettings(context)
