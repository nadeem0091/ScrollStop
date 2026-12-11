package com.scrollstop.app.ui.appdetail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.scrollstop.app.R
import com.scrollstop.app.data.BlockMode
import com.scrollstop.app.data.Prefs
import com.scrollstop.app.detection.AppId
import com.scrollstop.app.ui.UiState
import com.scrollstop.app.ui.components.AppIcon
import com.scrollstop.app.ui.components.BigCard
import com.scrollstop.app.ui.components.PrimaryButton
import com.scrollstop.app.ui.components.VSpace
import com.scrollstop.app.ui.components.appVisual

@Composable
fun AppDetailScreen(
    app: AppId,
    state: UiState,
    onMode: (BlockMode) -> Unit,
    onLimit: (Int) -> Unit,
    onInterval: (on: Int, off: Int) -> Unit,
    onDone: () -> Unit,
) {
    val setting = state.prefs.setting(app)
    val v = appVisual(app)
    val name = stringResource(v.name)
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(app, 64.dp)
                Spacer(Modifier.width(16.dp))
                Text(
                    stringResource(R.string.detail_choose_mode, name),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            VSpace(4.dp)
            ModeCard(Icons.Rounded.Block, R.string.mode_always_title, R.string.mode_always_desc, setting.mode == BlockMode.ALWAYS) {
                onMode(BlockMode.ALWAYS)
            }
            ModeCard(Icons.Rounded.Timer, R.string.mode_limit_title, R.string.mode_limit_desc, setting.mode == BlockMode.DAILY_LIMIT) {
                onMode(BlockMode.DAILY_LIMIT)
            }
            AnimatedVisibility(visible = setting.mode == BlockMode.DAILY_LIMIT) {
                BigCard {
                    Text(stringResource(R.string.detail_limit_label), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    VSpace(8.dp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Prefs.LIMIT_CHOICES.forEach { m ->
                            FilterChip(
                                selected = setting.limitMinutes == m,
                                onClick = { onLimit(m) },
                                label = {
                                    Text(
                                        stringResource(R.string.limit_minutes, m),
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                    )
                                },
                            )
                        }
                    }
                }
            }
            ModeCard(Icons.Rounded.Repeat, R.string.mode_interval_title, R.string.mode_interval_desc, setting.mode == BlockMode.INTERVAL) {
                onMode(BlockMode.INTERVAL)
            }
            AnimatedVisibility(visible = setting.mode == BlockMode.INTERVAL) {
                BigCard {
                    Text(stringResource(R.string.detail_interval_on), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    VSpace(8.dp)
                    MinuteChips(Prefs.INTERVAL_ON_CHOICES, setting.onMinutes) { onInterval(it, setting.offMinutes) }
                    VSpace(12.dp)
                    Text(stringResource(R.string.detail_interval_off), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    VSpace(8.dp)
                    MinuteChips(Prefs.INTERVAL_OFF_CHOICES, setting.offMinutes) { onInterval(setting.onMinutes, it) }
                    VSpace(12.dp)
                    Text(
                        stringResource(R.string.detail_interval_tip),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            ModeCard(Icons.Rounded.PlayCircle, R.string.mode_off_title, R.string.mode_off_desc, setting.mode == BlockMode.OFF) {
                onMode(BlockMode.OFF)
            }
            BigCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.Info, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        when (app) {
                            AppId.TIKTOK -> stringResource(R.string.detail_note_tiktok)
                            AppId.SNAPCHAT -> stringResource(R.string.detail_note_snapchat)
                            AppId.BROWSER -> stringResource(R.string.detail_note_browser)
                            else -> stringResource(R.string.detail_note_default, stringResource(v.sub))
                        },
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        }
        VSpace(12.dp)
        PrimaryButton(stringResource(R.string.btn_done), onClick = onDone)
    }
}

@Composable
private fun MinuteChips(choices: List<Int>, selected: Int, onPick: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        choices.forEach { m ->
            FilterChip(
                selected = selected == m,
                onClick = { onPick(m) },
                label = {
                    Text(
                        stringResource(R.string.limit_minutes, m),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                    )
                },
            )
        }
    }
}

/** Large radio card: whole card is the touch target. */
@Composable
private fun ModeCard(icon: ImageVector, title: Int, desc: Int, selected: Boolean, onClick: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val border by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        label = "border",
    )
    val bg by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        label = "bg",
    )
    val shape = RoundedCornerShape(24.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .border(2.dp, border, shape)
            .selectable(selected = selected, role = Role.RadioButton) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onClick()
            }
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(stringResource(desc), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        RadioButton(selected = selected, onClick = null)
    }
}
