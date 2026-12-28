package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay

/** Launcher injected at root so every PIN entry screen/modal can open Forgot PIN cleanly. */
val LocalForgotPinLauncher = compositionLocalOf<((onSuccess: () -> Unit) -> Unit)?> { null }

enum class ForgotPinStep {
    SEND_CODE,
    VERIFY_CODE,
    SET_NEW_PIN
}

data class ForgotPinUiState(
    val isVisible: Boolean = false,
    val step: ForgotPinStep = ForgotPinStep.SEND_CODE,
    val maskedEmail: String = "",
    val isLoadingEmail: Boolean = false,
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val resendAvailableAtMs: Long = 0L,
    val lockedUntilMs: Long = 0L,
    val failedAttempts: Int = 0,
    val codeVerifiedForReset: Boolean = false
)

/** Masks an email like d••••l@gmail.com so the full address is never exposed. */
fun maskEmailAddress(email: String): String {
    val clean = email.trim()
    val at = clean.indexOf('@')
    if (at <= 0 || at == clean.lastIndex) return "your email"
    val local = clean.substring(0, at)
    val domain = clean.substring(at)
    val maskedLocal = when {
        local.length <= 1 -> "••••"
        local.length == 2 -> "${local.first()}••••"
        else -> "${local.first()}••••${local.last()}"
    }
    return "$maskedLocal$domain"
}

@Composable
fun ForgotPinDialog(
    state: ForgotPinUiState,
    onSendCode: () -> Unit,
    onVerifyCode: (String) -> Unit,
    onResendCode: () -> Unit,
    onSaveNewPin: (newPin: String, confirmPin: String) -> Unit,
    onClearError: () -> Unit,
    onDismiss: () -> Unit
) {
    if (!state.isVisible) return

    var code by remember(state.isVisible, state.step) { mutableStateOf("") }
    var newPin by remember(state.isVisible, state.step) { mutableStateOf("") }
    var confirmPin by remember(state.isVisible, state.step) { mutableStateOf("") }
    var localError by remember(state.isVisible, state.step) { mutableStateOf<String?>(null) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(state.isVisible, state.resendAvailableAtMs, state.lockedUntilMs) {
        while (state.isVisible && (state.resendAvailableAtMs > System.currentTimeMillis() || state.lockedUntilMs > System.currentTimeMillis())) {
            nowMs = System.currentTimeMillis()
            delay(500L)
        }
        nowMs = System.currentTimeMillis()
    }

    val resendSecondsLeft = ((state.resendAvailableAtMs - nowMs + 999L) / 1000L).coerceAtLeast(0L)
    val lockoutMillisLeft = (state.lockedUntilMs - nowMs).coerceAtLeast(0L)
    val isLockedOut = lockoutMillisLeft > 0L
    val lockoutMinutesLeft = ((lockoutMillisLeft + 59_999L) / 60_000L).coerceAtLeast(1L)
    val lockoutSecondsLeft = ((lockoutMillisLeft + 999L) / 1000L).coerceAtLeast(0L)
    val lockoutText = if (lockoutSecondsLeft >= 60L) {
        "Too many incorrect attempts. Try again in $lockoutMinutesLeft minute${if (lockoutMinutesLeft == 1L) "" else "s"}."
    } else {
        "Too many incorrect attempts. Try again in ${lockoutSecondsLeft}s."
    }

    AlertDialog(
        onDismissRequest = { if (!state.isBusy) onDismiss() },
        properties = DialogProperties(dismissOnClickOutside = !state.isBusy),
        icon = {
            val icon = when (state.step) {
                ForgotPinStep.SEND_CODE -> Icons.Filled.LockReset
                ForgotPinStep.VERIFY_CODE -> Icons.Filled.MarkEmailRead
                ForgotPinStep.SET_NEW_PIN -> Icons.Filled.VerifiedUser
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = when (state.step) {
                    ForgotPinStep.SEND_CODE -> "Reset Transaction PIN"
                    ForgotPinStep.VERIFY_CODE -> "Enter Verification Code"
                    ForgotPinStep.SET_NEW_PIN -> "Set New Transaction PIN"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AnimatedContent(
                    targetState = state.step,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "forgot_pin_step"
                ) { step ->
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        when (step) {
                            ForgotPinStep.SEND_CODE -> {
                                if (state.isLoadingEmail) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Text(
                                            "Checking your account email...",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    Text(
                                        "We will send a one-time verification code to the email address on your account:",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (state.maskedEmail.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = state.maskedEmail,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                                                    .testTag("forgot_pin_masked_email")
                                            )
                                        }
                                    }
                                    Text(
                                        "The code works once and expires soon. You will stay signed in on this screen.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            ForgotPinStep.VERIFY_CODE -> {
                                Text(
                                    "Enter the verification code sent to ${state.maskedEmail}. It works once and expires soon.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = code,
                                    onValueChange = {
                                        val digits = it.filter(Char::isDigit).take(8)
                                        code = digits
                                        localError = null
                                        onClearError()
                                    },
                                    enabled = !state.isBusy && !isLockedOut,
                                    label = { Text("Verification code") },
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            if (code.length >= 6 && !isLockedOut && !state.isBusy) {
                                                onVerifyCode(code)
                                            }
                                        }
                                    ),
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        letterSpacing = 4.sp
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("forgot_pin_otp_input")
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = {
                                            code = ""
                                            localError = null
                                            onResendCode()
                                        },
                                        enabled = !state.isBusy && resendSecondsLeft == 0L && !isLockedOut,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("forgot_pin_resend_btn")
                                    ) {
                                        Text(
                                            if (resendSecondsLeft > 0L) "Resend code (${resendSecondsLeft}s)" else "Resend code",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                            }

                            ForgotPinStep.SET_NEW_PIN -> {
                                Text(
                                    "Verification complete. Choose a new 4-digit Transaction PIN.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = newPin,
                                    onValueChange = {
                                        if (it.length <= 4 && it.all(Char::isDigit)) {
                                            newPin = it
                                            localError = null
                                            onClearError()
                                        }
                                    },
                                    enabled = !state.isBusy,
                                    label = { Text("Set new PIN") },
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.NumberPassword,
                                        imeAction = ImeAction.Next
                                    ),
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        letterSpacing = 6.sp
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("forgot_pin_new_pin_input")
                                )
                                OutlinedTextField(
                                    value = confirmPin,
                                    onValueChange = {
                                        if (it.length <= 4 && it.all(Char::isDigit)) {
                                            confirmPin = it
                                            localError = null
                                            onClearError()
                                        }
                                    },
                                    enabled = !state.isBusy,
                                    label = { Text("Confirm new PIN") },
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.NumberPassword,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            if (newPin.length == 4 && confirmPin.length == 4 && newPin == confirmPin && !state.isBusy) {
                                                onSaveNewPin(newPin, confirmPin)
                                            }
                                        }
                                    ),
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        letterSpacing = 6.sp
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("forgot_pin_confirm_pin_input")
                                )
                            }
                        }
                    }
                }

                if (isLockedOut && state.step != ForgotPinStep.SET_NEW_PIN) {
                    Text(
                        text = lockoutText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("forgot_pin_lockout_msg")
                    )
                } else {
                    val errText = localError ?: state.errorMessage
                    if (!errText.isNullOrBlank()) {
                        Text(
                            text = errText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("forgot_pin_error_msg")
                        )
                    }
                }

                if (!state.infoMessage.isNullOrBlank() && !isLockedOut) {
                    Text(
                        text = state.infoMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !state.isBusy,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("forgot_pin_cancel_btn")
            ) {
                Text("Cancel")
            }
        },
        confirmButton = {
            when (state.step) {
                ForgotPinStep.SEND_CODE -> {
                    Button(
                        onClick = onSendCode,
                        enabled = !state.isBusy && !state.isLoadingEmail && state.maskedEmail.isNotBlank() && !isLockedOut && resendSecondsLeft == 0L,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("forgot_pin_send_btn")
                    ) {
                        if (state.isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            if (resendSecondsLeft > 0L) "Wait ${resendSecondsLeft}s" else "Send code"
                        )
                    }
                }

                ForgotPinStep.VERIFY_CODE -> {
                    Button(
                        onClick = {
                            if (code.length < 6) {
                                localError = "Enter the full verification code."
                                return@Button
                            }
                            onVerifyCode(code)
                        },
                        enabled = !state.isBusy && !isLockedOut && code.isNotBlank(),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("forgot_pin_verify_btn")
                    ) {
                        if (state.isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text("Verify code")
                    }
                }

                ForgotPinStep.SET_NEW_PIN -> {
                    Button(
                        onClick = {
                            if (newPin.length != 4 || !newPin.all(Char::isDigit)) {
                                localError = "New PIN must be exactly 4 digits."
                                return@Button
                            }
                            if (newPin != confirmPin) {
                                localError = "PIN confirmation does not match."
                                return@Button
                            }
                            onSaveNewPin(newPin, confirmPin)
                        },
                        enabled = !state.isBusy && state.codeVerifiedForReset && newPin.length == 4 && confirmPin.length == 4,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("forgot_pin_save_btn")
                    ) {
                        if (state.isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text("Save PIN")
                    }
                }
            }
        }
    )
}
