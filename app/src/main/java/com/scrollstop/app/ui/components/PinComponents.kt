package com.scrollstop.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.scrollstop.app.R
import com.scrollstop.app.security.PinResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** One dot per PIN digit; dots fill up as digits are typed. Shakes on error. */
@Composable
fun PinDots(length: Int, error: Boolean, total: Int = com.scrollstop.app.security.PinHasher.PIN_LENGTH) {
    val shake by animateFloatAsState(targetValue = if (error) 1f else 0f, label = "shake")
    Row(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.graphicsLayer { translationX = if (error) (kotlin.math.sin(shake * 18f) * 14f) else 0f },
    ) {
        repeat(total) { i ->
            val filled = i < length
            Box(
                Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            error -> MaterialTheme.colorScheme.error
                            filled -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                    ),
            )
        }
    }
}

/** Big number pad. Always left-to-right so digits stay in phone order in Urdu too. */
@Composable
fun NumberPad(onDigit: (Char) -> Unit, onDelete: () -> Unit, enabled: Boolean = true) {
    val haptics = LocalHapticFeedback.current
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            listOf("123", "456", "789", " 0<").forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    row.forEach { c ->
                        when (c) {
                            ' ' -> Spacer(Modifier.size(68.dp))
                            '<' -> IconButton(onClick = onDelete, enabled = enabled, modifier = Modifier.size(68.dp)) {
                                Icon(Icons.AutoMirrored.Rounded.Backspace, stringResource(R.string.cd_delete_digit))
                            }
                            else -> FilledTonalButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onDigit(c)
                                },
                                enabled = enabled,
                                shape = CircleShape,
                                modifier = Modifier.size(68.dp),
                            ) {
                                Text(c.toString(), fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Reusable PIN input: collects the PIN digits and calls [onComplete]. Returns to empty after
 * [onComplete] unless it returns true (= accepted).
 */
@Composable
fun PinInput(
    title: String,
    errorText: String?,
    onComplete: suspend (String) -> Boolean,
    enabled: Boolean = true,
    footer: (@Composable () -> Unit)? = null,
    length: Int = com.scrollstop.app.security.PinHasher.PIN_LENGTH,
) {
    var pin by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        PinDots(pin.length, error = errorText != null && pin.isEmpty(), total = length)
        Text(
            errorText ?: " ",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        NumberPad(
            enabled = enabled && !busy,
            onDigit = { d ->
                if (pin.length < length) {
                    pin += d
                    if (pin.length == length) {
                        val entered = pin
                        busy = true
                        scope.launch {
                            delay(120)
                            val ok = onComplete(entered)
                            if (!ok) pin = ""
                            busy = false
                        }
                    }
                }
            },
            onDelete = { if (pin.isNotEmpty()) pin = pin.dropLast(1) },
        )
        footer?.invoke()
    }
}

/** Full-screen-ish dialog that asks for the PIN. */
@Composable
fun PinEntryDialog(
    message: String?,
    onSubmit: suspend (String) -> PinResult,
    onForgot: () -> Unit,
    onDismiss: () -> Unit,
    pinLength: Int = com.scrollstop.app.security.PinHasher.PIN_LENGTH,
) {
    var error by remember { mutableStateOf<String?>(null) }
    var lockedUntil by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(lockedUntil) {
        while (lockedUntil > System.currentTimeMillis()) {
            now = System.currentTimeMillis()
            delay(500)
        }
        now = System.currentTimeMillis()
    }
    val wrong = stringResource(R.string.pin_wrong)
    val lockedSeconds = ((lockedUntil - now) / 1000).toInt() + 1
    val lockedText = if (lockedUntil > now) pluralStringResource(R.plurals.pin_locked, lockedSeconds, lockedSeconds) else null

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RoundedCornerShape(32.dp), modifier = Modifier.padding(20.dp)) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (message != null) {
                    Text(
                        message,
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }
                PinInput(
                    title = stringResource(R.string.pin_enter_title),
                    errorText = lockedText ?: error,
                    enabled = lockedText == null,
                    length = pinLength,
                    onComplete = { pin ->
                        when (val r = onSubmit(pin)) {
                            PinResult.Ok -> true
                            PinResult.Wrong -> { error = wrong; false }
                            is PinResult.LockedOut -> { lockedUntil = r.untilMs; error = null; false }
                        }
                    },
                    footer = {
                        Row {
                            TextButton(onClick = onForgot) { Text(stringResource(R.string.pin_forgot)) }
                            TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancel)) }
                        }
                    },
                )
            }
        }
    }
}

@Composable
fun ForgotPinDialog(
    questionIndex: Int,
    onSubmit: suspend (String) -> PinResult,
    onDismiss: () -> Unit,
) {
    val questions = stringArrayResource(R.array.security_questions)
    var answer by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val wrong = stringResource(R.string.forgot_wrong)
    val lockedTemplate = pluralStringResource(R.plurals.pin_locked, 30, 30)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.forgot_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(questions.getOrElse(questionIndex) { questions.first() }, style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = answer,
                    onValueChange = { answer = it; error = null },
                    label = { Text(stringResource(R.string.pin_answer_label)) },
                    singleLine = true,
                    isError = error != null,
                    supportingText = { if (error != null) Text(error!!) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = answer.isNotBlank(),
                onClick = {
                    scope.launch {
                        error = when (onSubmit(answer)) {
                            PinResult.Ok -> null
                            PinResult.Wrong -> wrong
                            is PinResult.LockedOut -> lockedTemplate
                        }
                    }
                },
            ) { Text(stringResource(R.string.btn_continue)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancel)) } },
    )
}

/** Simple two-button dialog with a big friendly icon. */
@Composable
fun ConfirmDialog(
    title: String,
    body: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismiss: String? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(body, style = MaterialTheme.typography.bodyLarge) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm, fontWeight = FontWeight.Bold) } },
        dismissButton = dismiss?.let { { TextButton(onClick = onDismiss) { Text(it) } } },
    )
}

@Composable
fun FullWidthCentered(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { content() }
}
