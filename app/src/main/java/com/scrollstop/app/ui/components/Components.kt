package com.scrollstop.app.ui.components

import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.scrollstop.app.R
import com.scrollstop.app.data.AppSetting
import com.scrollstop.app.data.BlockMode
import com.scrollstop.app.detection.AppId

/** Visual identity per app: generic colored icons with the app name (no trademark logos). */
data class AppVisual(
    @StringRes val name: Int,
    @StringRes val sub: Int,
    val icon: ImageVector,
    val brush: Brush,
)

fun appVisual(app: AppId): AppVisual = when (app) {
    AppId.YOUTUBE -> AppVisual(R.string.app_youtube, R.string.app_sub_youtube, Icons.Rounded.PlayArrow, Brush.linearGradient(listOf(Color(0xFFFF3B30), Color(0xFFD70015))))
    AppId.INSTAGRAM -> AppVisual(R.string.app_instagram, R.string.app_sub_instagram, Icons.Rounded.CameraAlt, Brush.linearGradient(listOf(Color(0xFF8B5CF6), Color(0xFFEC4899), Color(0xFFF59E0B))))
    AppId.FACEBOOK -> AppVisual(R.string.app_facebook, R.string.app_sub_facebook, Icons.Rounded.ThumbUp, Brush.linearGradient(listOf(Color(0xFF3B82F6), Color(0xFF1D4ED8))))
    AppId.TIKTOK -> AppVisual(R.string.app_tiktok, R.string.app_sub_tiktok, Icons.Rounded.MusicNote, Brush.linearGradient(listOf(Color(0xFF111827), Color(0xFF0E7490))))
    AppId.SNAPCHAT -> AppVisual(R.string.app_snapchat, R.string.app_sub_snapchat, Icons.Rounded.WbSunny, Brush.linearGradient(listOf(Color(0xFFFACC15), Color(0xFFEAB308))))
    AppId.BROWSER -> AppVisual(R.string.app_browser, R.string.app_sub_browser, Icons.Rounded.Language, Brush.linearGradient(listOf(Color(0xFF14B8A6), Color(0xFF0F766E))))
}

@Composable
fun AppIcon(app: AppId, size: Dp = 52.dp) {
    val v = appVisual(app)
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(size / 3.2f))
            .background(v.brush),
        contentAlignment = Alignment.Center,
    ) {
        Icon(v.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.56f))
    }
}

@Composable
fun modeLabel(setting: AppSetting): String = when (setting.mode) {
    BlockMode.ALWAYS -> stringResource(R.string.mode_short_always)
    BlockMode.DAILY_LIMIT -> stringResource(R.string.mode_short_limit, setting.limitMinutes)
    BlockMode.INTERVAL -> stringResource(R.string.mode_short_interval, setting.onMinutes, setting.offMinutes)
    BlockMode.OFF -> stringResource(R.string.mode_short_off)
}

/** Rounded 24dp card used everywhere. */
@Composable
fun BigCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    val colors = CardDefaults.cardColors(containerColor = containerColor)
    val inner: @Composable ColumnScope.() -> Unit = {
        Column(
            modifier = Modifier
                .padding(20.dp)
                .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow)),
            content = content,
        )
    }
    if (onClick != null) {
        Card(onClick = onClick, modifier = modifier, shape = shape, colors = colors, content = inner)
    } else {
        Card(modifier = modifier, shape = shape, colors = colors, content = inner)
    }
}

/** Switch with haptic feedback. */
@Composable
fun HapticSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, enabled: Boolean = true) {
    val haptics = LocalHapticFeedback.current
    Switch(
        checked = checked,
        enabled = enabled,
        onCheckedChange = {
            haptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
            onCheckedChange(it)
        },
    )
}

/** The one clear primary action of a screen. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp),
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color),
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

/** A settings row: icon, title, subtitle and a trailing control (switch or arrow). */
@Composable
fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(8.dp))
        if (trailing != null) {
            trailing()
        } else if (onClick != null) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 8.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
fun VSpace(h: Dp) = Spacer(Modifier.height(h))

/** Friendly "nothing here yet" state. */
@Composable
fun EmptyState(icon: ImageVector, title: String, body: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(44.dp))
        }
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
