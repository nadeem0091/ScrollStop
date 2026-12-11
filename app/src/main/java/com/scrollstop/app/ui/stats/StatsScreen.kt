package com.scrollstop.app.ui.stats

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.scrollstop.app.R
import com.scrollstop.app.data.WeekDay
import com.scrollstop.app.ui.UiState
import com.scrollstop.app.ui.components.BigCard
import com.scrollstop.app.ui.components.EmptyState
import com.scrollstop.app.ui.components.VSpace
import com.scrollstop.app.ui.theme.Coral
import com.scrollstop.app.util.DateUtil
import java.time.format.TextStyle

@Composable
fun StatsScreen(state: UiState) {
    val s = state.stats
    val streak = DateUtil.streakDays(state.prefs.streakStartDay)
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(stringResource(R.string.stats_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        // Streak
        BigCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.LocalFireDepartment, null, tint = Coral, modifier = Modifier.height(40.dp).width(40.dp))
                Spacer(Modifier.width(12.dp))
                Text(
                    if (streak > 0) pluralStringResource(R.plurals.stats_streak, streak, streak) else stringResource(R.string.stats_streak_zero),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }

        // Tiles
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            StatTile(stringResource(R.string.stats_today), s.todayBlocks.toString(), Modifier.weight(1f))
            StatTile(stringResource(R.string.stats_total_blocks), s.allTimeBlocks.toString(), Modifier.weight(1f))
        }
        StatTile(stringResource(R.string.stats_time_saved), formatMinutes(s.allTimeBlocks), Modifier.fillMaxWidth())

        // Weekly chart
        BigCard {
            Text(stringResource(R.string.stats_week), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            VSpace(12.dp)
            if (s.allTimeBlocks == 0) {
                EmptyState(Icons.Rounded.BarChart, stringResource(R.string.stats_empty_title), stringResource(R.string.stats_empty_body))
            } else {
                WeekChart(s.week)
            }
        }

        Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Rounded.Info, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(R.string.stats_estimate_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun formatMinutes(minutes: Int): String =
    if (minutes < 60) stringResource(R.string.stats_minutes, minutes)
    else stringResource(R.string.stats_hours, minutes / 60, minutes % 60)

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier) {
    BigCard(modifier = modifier) {
        Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Simple bar chart drawn with Canvas (no chart library). Oldest day first, in reading order. */
@Composable
private fun WeekChart(week: List<WeekDay>) {
    val max = (week.maxOfOrNull { it.blocks } ?: 0).coerceAtLeast(1)
    val progress = remember { Animatable(0f) }
    LaunchedEffect(week) {
        progress.snapTo(0f)
        progress.animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow))
    }
    val barColor = MaterialTheme.colorScheme.primary
    val todayColor = Coral
    val track = MaterialTheme.colorScheme.surfaceVariant
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val locale = LocalConfiguration.current.locales[0]
    val description = week.joinToString { "${it.date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)} ${it.blocks}" }

    Column {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(160.dp)
                .semantics { contentDescription = description },
        ) {
            val n = week.size.coerceAtLeast(1)
            val slot = size.width / n
            val barW = slot * 0.55f
            week.forEachIndexed { i, day ->
                val index = if (rtl) n - 1 - i else i
                val x = slot * index + (slot - barW) / 2
                drawRoundRect(track, Offset(x, 0f), Size(barW, size.height), CornerRadius(barW / 2))
                val h = size.height * (day.blocks.toFloat() / max) * progress.value
                if (h > 0f) {
                    drawRoundRect(
                        if (i == week.lastIndex) todayColor else barColor,
                        Offset(x, size.height - h),
                        Size(barW, h),
                        CornerRadius(barW / 2),
                    )
                }
            }
        }
        VSpace(6.dp)
        Row(Modifier.fillMaxWidth()) {
            week.forEach { day ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(day.blocks.toString(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Text(
                        day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale),
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
