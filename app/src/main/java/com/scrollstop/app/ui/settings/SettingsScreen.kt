package com.scrollstop.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.scrollstop.app.R
import com.scrollstop.app.ui.UiState
import com.scrollstop.app.ui.components.BigCard
import com.scrollstop.app.ui.components.HapticSwitch
import com.scrollstop.app.ui.components.PrimaryButton
import com.scrollstop.app.ui.components.SectionTitle
import com.scrollstop.app.ui.components.SettingRow
import com.scrollstop.app.ui.components.VSpace
import com.scrollstop.app.util.LocaleHelper

enum class InfoPage { HOW, PRIVACY, ABOUT, BATTERY }

@Composable
fun SettingsScreen(
    state: UiState,
    onLanguage: (String) -> Unit,
    onUnlock: () -> Unit,
    onPin: () -> Unit,
    onRemovePin: () -> Unit,
    onSelfControl: (Boolean) -> Unit,
    onSchedule: () -> Unit,
    onUninstall: (Boolean) -> Unit,
    onHideIcon: (Boolean) -> Unit,
    onHideFeeds: (Boolean) -> Unit,
    onSilent: (Boolean) -> Unit,
    onInfo: (InfoPage) -> Unit,
) {
    val p = state.prefs
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        VSpace(6.dp)

        // Language: always available (harmless, even when locked).
        BigCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Translate, null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    stringResource(R.string.settings_language),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
            VSpace(10.dp)
            val options = listOf(LocaleHelper.ENGLISH to R.string.lang_english, LocaleHelper.URDU to R.string.lang_urdu)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                options.forEachIndexed { i, (code, label) ->
                    SegmentedButton(
                        selected = p.language == code,
                        onClick = { onLanguage(code) },
                        shape = SegmentedButtonDefaults.itemShape(i, options.size),
                    ) { Text(stringResource(label)) }
                }
            }
        }

        SectionTitle(stringResource(R.string.settings_protection_settings))
        if (state.needsUnlock) {
            BigCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(stringResource(R.string.settings_locked_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.settings_locked_body), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                VSpace(12.dp)
                PrimaryButton(stringResource(R.string.btn_unlock), onClick = onUnlock)
            }
        } else {
            BigCard {
                SettingRow(
                    icon = if (p.hasPin) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                    title = stringResource(R.string.settings_pin),
                    subtitle = stringResource(if (p.hasPin) R.string.settings_pin_on else R.string.settings_pin_off),
                    onClick = onPin,
                )
                if (p.hasPin) {
                    SettingRow(
                        icon = Icons.Rounded.DeleteForever,
                        title = stringResource(R.string.settings_remove_pin),
                        onClick = onRemovePin,
                    )
                }
                SettingRow(
                    icon = Icons.Rounded.SelfImprovement,
                    title = stringResource(R.string.settings_self_control),
                    subtitle = stringResource(R.string.settings_self_control_desc),
                    onClick = { onSelfControl(!p.selfControl) },
                    trailing = { HapticSwitch(p.selfControl, onSelfControl) },
                )
                SettingRow(
                    icon = Icons.Rounded.VisibilityOff,
                    title = stringResource(R.string.settings_hide_feeds),
                    subtitle = stringResource(R.string.settings_hide_feeds_desc),
                    onClick = { onHideFeeds(!p.hideShortsInFeeds) },
                    trailing = { HapticSwitch(p.hideShortsInFeeds, onHideFeeds) },
                )
                SettingRow(
                    icon = Icons.Rounded.NotificationsOff,
                    title = stringResource(R.string.settings_silent),
                    subtitle = stringResource(R.string.settings_silent_desc),
                    onClick = { onSilent(!p.silentMode) },
                    trailing = { HapticSwitch(p.silentMode, onSilent) },
                )
                SettingRow(
                    icon = Icons.Rounded.Schedule,
                    title = stringResource(R.string.settings_schedule),
                    subtitle = stringResource(R.string.settings_schedule_desc),
                    onClick = onSchedule,
                )
                val uninstallOn = p.uninstallProtection && state.adminActive
                SettingRow(
                    icon = Icons.Rounded.DeleteForever,
                    title = stringResource(R.string.settings_uninstall),
                    subtitle = stringResource(if (p.hasPin) R.string.settings_uninstall_desc else R.string.settings_need_pin),
                    onClick = { onUninstall(!uninstallOn) },
                    trailing = { HapticSwitch(uninstallOn, onUninstall, enabled = p.hasPin) },
                )
                SettingRow(
                    icon = Icons.Rounded.Block,
                    title = stringResource(R.string.settings_hide_icon),
                    subtitle = if (p.hasPin) stringResource(R.string.settings_hide_icon_desc) else stringResource(R.string.settings_need_pin),
                    onClick = { onHideIcon(!state.iconHidden) },
                    trailing = { HapticSwitch(state.iconHidden, onHideIcon, enabled = p.hasPin || state.iconHidden) },
                )
            }
        }

        SectionTitle(stringResource(R.string.settings_about))
        BigCard {
            SettingRow(Icons.Rounded.BatteryChargingFull, stringResource(R.string.settings_battery), stringResource(R.string.settings_battery_desc), onClick = { onInfo(InfoPage.BATTERY) })
            SettingRow(Icons.AutoMirrored.Rounded.HelpOutline, stringResource(R.string.settings_how), onClick = { onInfo(InfoPage.HOW) })
            SettingRow(Icons.Rounded.PrivacyTip, stringResource(R.string.settings_privacy), onClick = { onInfo(InfoPage.PRIVACY) })
            SettingRow(Icons.Rounded.Info, stringResource(R.string.settings_about), onClick = { onInfo(InfoPage.ABOUT) })
        }
        VSpace(12.dp)
    }
}
