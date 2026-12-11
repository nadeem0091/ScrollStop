package com.scrollstop.app.ui.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.scrollstop.app.R
import com.scrollstop.app.detection.AppId
import com.scrollstop.app.ui.components.AppIcon
import com.scrollstop.app.ui.components.PrimaryButton
import com.scrollstop.app.ui.theme.Coral
import com.scrollstop.app.util.LocaleHelper
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(
    language: String,
    onLanguage: (String) -> Unit,
    onFinish: () -> Unit,
) {
    val pager = rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()

    Column(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.background),
                ),
            )
            .safeDrawingPadding()
            .padding(20.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (pager.currentPage < 2) {
                TextButton(onClick = { scope.launch { pager.animateScrollToPage(2) } }) {
                    Text(stringResource(R.string.btn_skip))
                }
            } else {
                Spacer(Modifier.height(48.dp))
            }
        }

        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
            when (page) {
                0 -> InfoPage(Icons.Rounded.HourglassBottom, R.string.onb_title_1, R.string.onb_body_1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AppId.entries.take(4).forEach { AppIcon(it, 48.dp) }
                    }
                }
                1 -> InfoPage(Icons.Rounded.Block, R.string.onb_title_2, R.string.onb_body_2) {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
                        AppIcon(AppId.YOUTUBE, 56.dp)
                        Icon(Icons.Rounded.Block, null, tint = Coral, modifier = Modifier.size(40.dp))
                    }
                }
                else -> LanguagePage(language, onLanguage)
            }
        }

        // Page dots
        Row(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            repeat(3) { i ->
                val selected = pager.currentPage == i
                val w by animateDpAsState(if (selected) 28.dp else 10.dp, spring(), label = "dot")
                Box(
                    Modifier
                        .padding(horizontal = 4.dp)
                        .height(10.dp)
                        .width(w)
                        .clip(CircleShape)
                        .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
                )
            }
        }

        if (pager.currentPage < 2) {
            PrimaryButton(stringResource(R.string.btn_next), onClick = {
                scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
            })
        } else {
            PrimaryButton(stringResource(R.string.btn_start), onClick = onFinish)
        }
    }
}

@Composable
private fun InfoPage(icon: ImageVector, title: Int, body: Int, illustration: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .size(160.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, Coral))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(84.dp))
        }
        Spacer(Modifier.height(28.dp))
        illustration()
        Spacer(Modifier.height(28.dp))
        Text(
            stringResource(title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(body),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LanguagePage(language: String, onLanguage: (String) -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Rounded.Translate, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(72.dp))
        Spacer(Modifier.height(16.dp))
        Text(
            stringResource(R.string.onb_title_3),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.onb_body_3),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))
        LanguageChoice(stringResource(R.string.lang_urdu), language == LocaleHelper.URDU) { onLanguage(LocaleHelper.URDU) }
        Spacer(Modifier.height(14.dp))
        LanguageChoice(stringResource(R.string.lang_english), language == LocaleHelper.ENGLISH) { onLanguage(LocaleHelper.ENGLISH) }
    }
}

@Composable
fun LanguageChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        label = "langbg",
    )
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(bg)
            .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = if (selected) 0f else 0.3f), RoundedCornerShape(24.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.titleLarge, color = fg, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = fg)
    }
}
