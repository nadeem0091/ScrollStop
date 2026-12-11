package com.scrollstop.app.ui.permission

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.scrollstop.app.R
import com.scrollstop.app.ui.components.BigCard
import com.scrollstop.app.ui.components.PrimaryButton
import com.scrollstop.app.ui.components.VSpace
import com.scrollstop.app.ui.theme.LocalStatusColors
import com.scrollstop.app.util.ProtectionStatus
import kotlinx.coroutines.delay

@Composable
fun PermissionScreen(
    disclosureAccepted: Boolean,
    serviceEnabled: Boolean,
    onAgree: () -> Unit,
    onNotNow: () -> Unit,
    onRefresh: () -> Unit,
    onDone: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
    ) {
        AnimatedContent(
            targetState = disclosureAccepted,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "perm",
            modifier = Modifier.weight(1f),
        ) { accepted ->
            if (!accepted) {
                Disclosure(onAgree = onAgree, onNotNow = onNotNow)
            } else {
                Guide(serviceEnabled = serviceEnabled, onRefresh = onRefresh, onDone = onDone, onNotNow = onNotNow)
            }
        }
    }
}

/** Google Play "prominent disclosure": shown BEFORE the user is sent to Accessibility settings. */
@Composable
private fun Disclosure(onAgree: () -> Unit, onNotNow: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            VSpace(12.dp)
            Box(
                Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .align(Alignment.CenterHorizontally),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Shield, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
            }
            VSpace(16.dp)
            Text(
                stringResource(R.string.perm_disclosure_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            VSpace(12.dp)
            Text(stringResource(R.string.perm_disclosure_intro), style = MaterialTheme.typography.bodyLarge)
            VSpace(16.dp)
            BigCard {
                Point(Icons.Rounded.Visibility, stringResource(R.string.perm_point_1))
                Point(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.perm_point_2))
                Point(Icons.Rounded.CloudOff, stringResource(R.string.perm_point_3))
                Point(Icons.Rounded.PowerSettingsNew, stringResource(R.string.perm_point_4))
            }
            VSpace(16.dp)
        }
        PrimaryButton(stringResource(R.string.btn_agree), onClick = onAgree)
        TextButton(onClick = onNotNow, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Text(stringResource(R.string.btn_not_now))
        }
    }
}

@Composable
private fun Point(icon: ImageVector, text: String) {
    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.Top) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(14.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun Guide(serviceEnabled: Boolean, onRefresh: () -> Unit, onDone: () -> Unit, onNotNow: () -> Unit) {
    val context = LocalContext.current
    var notifGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notifGranted = it }

    // Auto-detect: poll while this screen is visible and move on once the service is on.
    LaunchedEffect(Unit) {
        while (true) {
            onRefresh()
            delay(1_000)
        }
    }
    LaunchedEffect(serviceEnabled) {
        if (serviceEnabled) {
            delay(1_200)
            onDone()
        }
    }

    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                stringResource(R.string.perm_guide_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            SwitchDemo(serviceEnabled)
            BigCard {
                Step(1, stringResource(R.string.perm_step_1))
                Step(2, stringResource(R.string.perm_step_2))
                Step(3, stringResource(R.string.perm_step_3))
            }
            // "Restricted settings" only exists on Android 13+ for sideloaded apps.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) BigCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                Text(stringResource(R.string.perm_restricted_tip), style = MaterialTheme.typography.bodyMedium)
                VSpace(8.dp)
                OutlinedButton(onClick = {
                    runCatching {
                        context.startActivity(ProtectionStatus.appDetailsIntent(context).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }) { Text(stringResource(R.string.btn_app_info)) }
            }
            if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                BigCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.NotificationsActive, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.perm_notif_title), fontWeight = FontWeight.Bold)
                            Text(stringResource(R.string.perm_notif_body), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    VSpace(8.dp)
                    FilledTonalButton(onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                        Text(stringResource(R.string.btn_allow))
                    }
                }
            }
            OemTipsCard()
        }
        VSpace(12.dp)
        if (serviceEnabled) {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 18.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.CheckCircle, null, tint = LocalStatusColors.current.on, modifier = Modifier.size(32.dp))
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.perm_done), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        } else {
            PrimaryButton(stringResource(R.string.btn_open_settings), onClick = { ProtectionStatus.openAccessibilitySettings(context) })
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.perm_waiting), style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = onNotNow) { Text(stringResource(R.string.btn_not_now)) }
            }
        }
    }
}

@Composable
private fun Step(n: Int, text: String) {
    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
        ) {
            Text(n.toString(), color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(14.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

/** A tiny animated "picture" of the Settings row being switched on. */
@Composable
private fun SwitchDemo(done: Boolean) {
    val t = rememberInfiniteTransition(label = "demo")
    val phase by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart), label = "phase")
    val pulse by t.animateFloat(1f, 1.08f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "pulse")
    val on = done || phase > 0.5f
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(18.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Shield, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Switch(checked = on, onCheckedChange = null, modifier = Modifier.scale(if (done) 1f else pulse))
        }
    }
}

/** Battery / autostart help for Xiaomi, Oppo, Vivo, Samsung. Also used from Settings. */
@Composable
fun OemTipsCard() {
    val context = LocalContext.current
    BigCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.BatteryChargingFull, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.oem_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        VSpace(8.dp)
        Text(stringResource(R.string.oem_intro), style = MaterialTheme.typography.bodyMedium)
        VSpace(6.dp)
        listOf(R.string.oem_xiaomi, R.string.oem_oppo, R.string.oem_vivo, R.string.oem_samsung).forEach {
            Text("• " + stringResource(it), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 3.dp))
        }
        VSpace(10.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledTonalButton(onClick = { ProtectionStatus.openAutostartSettings(context) }) {
                Text(stringResource(R.string.btn_autostart))
            }
            FilledTonalButton(onClick = { ProtectionStatus.openBatterySettings(context) }) {
                Text(stringResource(R.string.btn_battery))
            }
        }
        VSpace(4.dp)
        Spacer(Modifier.height(0.dp))
    }
}
