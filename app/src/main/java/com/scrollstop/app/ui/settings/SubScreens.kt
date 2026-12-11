package com.scrollstop.app.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.scrollstop.app.BuildConfig
import com.scrollstop.app.R
import com.scrollstop.app.data.TimeWindow
import com.scrollstop.app.ui.MainViewModel
import com.scrollstop.app.ui.UiState
import com.scrollstop.app.ui.components.BigCard
import com.scrollstop.app.ui.components.HapticSwitch
import com.scrollstop.app.ui.components.PinInput
import com.scrollstop.app.ui.components.PrimaryButton
import com.scrollstop.app.ui.components.VSpace
import com.scrollstop.app.ui.permission.OemTipsCard
import com.scrollstop.app.util.DateUtil

// ---------------------------------------------------------------------- PIN setup

/** Step 1: PIN, step 2: same PIN again, step 3: security question + answer. */
@Composable
fun PinSetupScreen(onSave: (pin: String, question: Int, answer: String) -> Unit) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var first by rememberSaveable { mutableStateOf("") }
    var pin by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val mismatch = stringResource(R.string.pin_mismatch)

    AnimatedContent(targetState = step, label = "pinstep", modifier = Modifier.fillMaxSize()) { s ->
        when (s) {
            0, 1 -> Column(
                Modifier.fillMaxSize().padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                PinInput(
                    title = stringResource(if (s == 0) R.string.pin_setup_title else R.string.pin_confirm_title),
                    errorText = error,
                    onComplete = { entered ->
                        if (!MainViewModel.isValidPin(entered)) return@PinInput false
                        if (s == 0) {
                            first = entered
                            error = null
                            step = 1
                        } else if (entered == first) {
                            pin = entered
                            error = null
                            step = 2
                        } else {
                            error = mismatch
                            first = ""
                            step = 0
                        }
                        true
                    },
                )
            }
            else -> SecurityQuestionStep(onSave = { q, a -> onSave(pin, q, a) })
        }
    }
}

@Composable
private fun SecurityQuestionStep(onSave: (Int, String) -> Unit) {
    val questions = stringArrayResource(R.array.security_questions)
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var answer by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.pin_question_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.pin_question_hint), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            VSpace(8.dp)
            BigCard {
                questions.forEachIndexed { i, q ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(selected = selected == i, role = Role.RadioButton) { selected = i }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = selected == i, onClick = null)
                        Spacer(Modifier.width(10.dp))
                        Text(q, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            VSpace(8.dp)
            OutlinedTextField(
                value = answer,
                onValueChange = { answer = it },
                label = { Text(stringResource(R.string.pin_answer_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        VSpace(12.dp)
        PrimaryButton(stringResource(R.string.btn_save), onClick = { onSave(selected, answer) }, enabled = answer.isNotBlank())
    }
}

// ---------------------------------------------------------------------- Schedule

@Composable
fun ScheduleScreen(state: UiState, onNight: (TimeWindow) -> Unit, onStudy: (TimeWindow) -> Unit, onDone: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(stringResource(R.string.settings_schedule), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.schedule_intro), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            WindowCard(Icons.Rounded.Bedtime, stringResource(R.string.schedule_night), state.prefs.nightSchedule, onNight)
            WindowCard(Icons.AutoMirrored.Rounded.MenuBook, stringResource(R.string.schedule_study), state.prefs.studySchedule, onStudy)
        }
        PrimaryButton(stringResource(R.string.btn_done), onClick = onDone)
    }
}

@Composable
private fun WindowCard(icon: ImageVector, title: String, window: TimeWindow, onChange: (TimeWindow) -> Unit) {
    var editing by remember { mutableStateOf<Boolean?>(null) } // true = start, false = end
    BigCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            HapticSwitch(window.enabled, { onChange(window.copy(enabled = it)) })
        }
        VSpace(12.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TimeButton(stringResource(R.string.schedule_from), window.startMinute, Modifier.weight(1f)) { editing = true }
            TimeButton(stringResource(R.string.schedule_to), window.endMinute, Modifier.weight(1f)) { editing = false }
        }
    }
    editing?.let { isStart ->
        TimePickerDialog(
            initialMinute = if (isStart) window.startMinute else window.endMinute,
            onDismiss = { editing = null },
            onConfirm = { m ->
                editing = null
                onChange(if (isStart) window.copy(startMinute = m) else window.copy(endMinute = m))
            },
        )
    }
}

@Composable
private fun TimeButton(label: String, minute: Int, modifier: Modifier, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, modifier = modifier) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(DateUtil.formatMinuteOfDay(minute), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun TimePickerDialog(initialMinute: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val state = rememberTimePickerState(initialHour = initialMinute / 60, initialMinute = initialMinute % 60, is24Hour = false)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.schedule_pick_time)) },
        text = { TimePicker(state = state) },
        confirmButton = { TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) { Text(stringResource(R.string.btn_ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancel)) } },
    )
}

// ---------------------------------------------------------------------- Info pages

@Composable
fun InfoScreen(page: InfoPage) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        val title = when (page) {
            InfoPage.HOW -> R.string.settings_how
            InfoPage.PRIVACY -> R.string.settings_privacy
            InfoPage.ABOUT -> R.string.settings_about
            InfoPage.BATTERY -> R.string.settings_battery
        }
        Text(stringResource(title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        when (page) {
            InfoPage.BATTERY -> OemTipsCard()
            else -> BigCard {
                val body = when (page) {
                    InfoPage.HOW -> stringResource(R.string.how_body)
                    InfoPage.PRIVACY -> stringResource(R.string.privacy_body)
                    else -> stringResource(R.string.about_body, BuildConfig.VERSION_NAME)
                }
                Text(body, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Start)
            }
        }
    }
}
