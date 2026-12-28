package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AppLockMode
import com.example.core.SecurityGuards
import com.example.core.findFragmentActivity
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay

internal fun formatLockoutCountdown(remainingMs: Long): String {
    val totalSeconds = ((remainingMs + 999L) / 1000L).coerceAtLeast(0L)
    val mins = totalSeconds / 60L
    val secs = totalSeconds % 60L
    return "%02d:%02d".format(mins, secs)
}

@Composable
fun AppLockScreen(
    userName: String,
    appLockMode: AppLockMode,
    lockedUntilMs: Long,
    errorMessage: String?,
    infoMessage: String?,
    onBiometricPromptActive: (Boolean) -> Unit,
    onUnlockPin: (String) -> Boolean,
    onUnlockBiometric: () -> Unit,
    onClearMessages: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() }
    val strongBioReady = remember(activity, context) {
        activity != null && SecurityGuards.canAuthenticateStrongBiometric(activity)
    }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(lockedUntilMs) {
        while (lockedUntilMs > System.currentTimeMillis()) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
        nowMs = System.currentTimeMillis()
    }
    val remainingLockoutMs = (lockedUntilMs - nowMs).coerceAtLeast(0L)
    val isLockedOut = remainingLockoutMs > 0L

    var pin by remember { mutableStateOf("") }
    var usePinView by remember(appLockMode, strongBioReady) {
        mutableStateOf(appLockMode != AppLockMode.BIOMETRIC || !strongBioReady)
    }
    var autoPrompted by remember { mutableStateOf(false) }
    var bioStatusMsg by remember { mutableStateOf<String?>(null) }
    val openForgotPin = LocalForgotPinLauncher.current

    fun triggerBiometric() {
        val hostActivity = activity ?: return
        if (isLockedOut || appLockMode != AppLockMode.BIOMETRIC || !strongBioReady) return
        bioStatusMsg = null
        onClearMessages()
        onBiometricPromptActive(true)
        SecurityGuards.promptStrongBiometric(
            activity = hostActivity,
            title = "Unlock Dr Data",
            subtitle = "Verify your fingerprint or face to continue",
            negativeButtonText = "Use PIN instead",
            onSuccess = onUnlockBiometric,
            onError = { msg ->
                bioStatusMsg = msg
            },
            onUsePin = {
                bioStatusMsg = null
                usePinView = true
            },
            onCancel = {
                bioStatusMsg = null
            },
            onFinished = {
                onBiometricPromptActive(false)
            }
        )
    }

    LaunchedEffect(appLockMode, strongBioReady, isLockedOut) {
        if (appLockMode == AppLockMode.BIOMETRIC && strongBioReady && !isLockedOut && !autoPrompted) {
            autoPrompted = true
            triggerBiometric()
        }
        if (isLockedOut) {
            pin = ""
            usePinView = true
        }
    }

    fun handleDigit(digit: String) {
        if (isLockedOut || pin.length >= 4) return
        val next = pin + digit
        pin = next
        if (errorMessage != null || infoMessage != null) onClearMessages()
        if (next.length == 4) {
            if (!onUnlockPin(next)) {
                pin = ""
            }
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("app_lock_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 380.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Spacer(Modifier.height(12.dp))
                DrDataLogoMark(size = 64.dp)
                Text(
                    text = "Dr Data Locked",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isLockedOut) {
                        "Too many wrong PIN attempts."
                    } else if (!usePinView && appLockMode == AppLockMode.BIOMETRIC && strongBioReady) {
                        "Welcome back, $userName. Use your fingerprint or face to unlock."
                    } else {
                        "Welcome back, $userName. Enter your 4-digit PIN."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                if (isLockedOut) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Try again in ${formatLockoutCountdown(remainingLockoutMs)}",
                                style = MaterialTheme.typography.titleLarge,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.testTag("app_lock_countdown")
                            )
                            Text(
                                text = "Use Forgot PIN? below to reset your PIN with an email code.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else if (!usePinView && appLockMode == AppLockMode.BIOMETRIC && strongBioReady) {
                    Spacer(Modifier.height(16.dp))
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), CircleShape)
                            .clickable(onClick = ::triggerBiometric)
                            .testTag("app_lock_biometric_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Fingerprint,
                            contentDescription = "Unlock with fingerprint or face",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp)
                        )
                    }
                    bioStatusMsg?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                    }
                    infoMessage?.takeIf { it.isNotBlank() }?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = ::triggerBiometric,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("app_lock_retry_biometric_btn")
                    ) {
                        Icon(Icons.Filled.Fingerprint, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Unlock with Fingerprint / Face", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            bioStatusMsg = null
                            usePinView = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("app_lock_use_pin_btn")
                    ) {
                        Text("Use PIN instead", fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.testTag("app_lock_pin_dots")
                    ) {
                        repeat(4) { index ->
                            val filled = index < pin.length
                            val active = index == pin.length && pin.length < 4
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(
                                        width = if (active) 2.dp else 1.25.dp,
                                        color = if (filled || active) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outline
                                        },
                                        shape = RoundedCornerShape(14.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (filled) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                }
                            }
                        }
                    }

                    errorMessage?.takeIf { it.isNotBlank() }?.let { msg ->
                        Text(
                            text = msg,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("app_lock_error")
                        )
                    } ?: infoMessage?.takeIf { it.isNotBlank() }?.let { msg ->
                        Text(
                            text = msg,
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }

                    if (appLockMode == AppLockMode.BIOMETRIC && strongBioReady) {
                        TextButton(
                            onClick = {
                                usePinView = false
                                triggerBiometric()
                            },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("app_lock_switch_bio_btn")
                        ) {
                            Icon(Icons.Filled.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Use Fingerprint / Face")
                        }
                    }

                    AppLockNumericKeypad(
                        enabled = true,
                        onDigit = ::handleDigit,
                        onBackspace = {
                            if (pin.isNotEmpty()) pin = pin.dropLast(1)
                        }
                    )
                }

                if (openForgotPin != null) {
                    TextButton(
                        onClick = {
                            openForgotPin {
                                pin = ""
                                bioStatusMsg = null
                            }
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("forgot_pin_app_lock_btn")
                    ) {
                        Text("Forgot PIN?", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            TextButton(
                onClick = onLogout,
                modifier = Modifier
                    .navigationBarsPadding()
                    .heightIn(min = 48.dp)
                    .testTag("app_lock_logout_btn")
            ) {
                Text("Switch account / Sign out")
            }
        }
    }
}

@Composable
private fun AppLockNumericKeypad(
    enabled: Boolean,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit
) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9")
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                row.forEach { digit ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = enabled) { onDigit(digit) }
                            .testTag("app_lock_key_$digit")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = digit,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Spacer(modifier = Modifier.weight(1f))
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = enabled) { onDigit("0") }
                    .testTag("app_lock_key_0")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "0",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = enabled, onClick = onBackspace)
                    .testTag("app_lock_key_backspace")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Backspace,
                        contentDescription = "Backspace",
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun AppLockModeSelector(
    currentMode: AppLockMode,
    strongBiometricAvailable: Boolean,
    onSelectMode: (AppLockMode) -> Unit
) {
    val options = listOf(
        Triple(AppLockMode.OFF, "Off", "Never lock the app automatically"),
        Triple(AppLockMode.PIN, "PIN", "Unlock with your 4-digit transaction PIN"),
        Triple(
            AppLockMode.BIOMETRIC,
            "Fingerprint / Face",
            if (strongBiometricAvailable) {
                "Use strong biometrics with PIN backup"
            } else {
                "Set up a fingerprint in your phone settings first"
            }
        )
    )
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(top = 4.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text("App Lock", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Optional lock on launch and after 30 seconds away",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        options.forEach { (mode, title, subtitle) ->
            val enabled = mode != AppLockMode.BIOMETRIC || strongBiometricAvailable
            val selected = currentMode == mode
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                },
                border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .alpha(if (enabled) 1f else 0.55f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = enabled) { onSelectMode(mode) }
                    .testTag("app_lock_option_${mode.storageValue}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = when (mode) {
                            AppLockMode.OFF -> Icons.Filled.Lock
                            AppLockMode.PIN -> Icons.Filled.Pin
                            AppLockMode.BIOMETRIC -> Icons.Filled.Fingerprint
                        },
                        contentDescription = null,
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                        contentDescription = if (selected) "Selected" else "Not selected",
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun VerifyPinForLockChangeDialog(
    targetMode: AppLockMode,
    lockedUntilMs: Long,
    errorMessage: String?,
    onVerifyPin: (String) -> Boolean,
    onSuccess: () -> Unit,
    onDismiss: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(lockedUntilMs) {
        while (lockedUntilMs > System.currentTimeMillis()) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
        nowMs = System.currentTimeMillis()
    }
    val remainingMs = (lockedUntilMs - nowMs).coerceAtLeast(0L)
    val isLockedOut = remainingMs > 0L
    val openForgotPin = LocalForgotPinLauncher.current

    fun submit() {
        if (isLockedOut || pin.length != 4) return
        if (onVerifyPin(pin)) {
            onSuccess()
        } else {
            pin = ""
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (targetMode == AppLockMode.OFF) {
                    "Enter PIN to turn off App Lock"
                } else {
                    "Enter PIN to change App Lock"
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Confirm your 4-digit transaction PIN first.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isLockedOut) {
                    Text(
                        "Too many wrong attempts. Try again in ${formatLockoutCountdown(remainingMs)}.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin = it },
                        label = { Text("4-digit PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.NumberPassword,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            letterSpacing = 6.sp
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("app_lock_change_pin_input")
                    )
                    errorMessage?.takeIf { it.isNotBlank() }?.let { msg ->
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
                if (openForgotPin != null) {
                    TextButton(
                        onClick = { openForgotPin { pin = "" } },
                        modifier = Modifier
                            .align(Alignment.Start)
                            .heightIn(min = 48.dp)
                            .testTag("forgot_pin_lock_change_btn")
                    ) {
                        Text("Forgot PIN?")
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            Button(
                onClick = ::submit,
                enabled = !isLockedOut && pin.length == 4,
                modifier = Modifier.testTag("app_lock_change_pin_confirm_btn")
            ) {
                Text("Confirm")
            }
        }
    )
}

@Composable
fun CreatePinForAppLockDialog(
    onSavePin: (pin: String, confirmPin: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onCreated: () -> Unit,
    onDismiss: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun submit() {
        if (isSaving) return
        error = null
        isSaving = true
        onSavePin(
            pin,
            confirmPin,
            {
                isSaving = false
                onCreated()
            },
            { msg ->
                isSaving = false
                error = msg
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Transaction PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "App Lock uses your 4-digit transaction PIN. Create one first to enable App Lock.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin = it },
                    label = { Text("New 4-digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("app_lock_create_pin_input")
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) confirmPin = it },
                    label = { Text("Confirm 4-digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("app_lock_create_pin_confirm_input")
                )
                error?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) { Text("Cancel") }
        },
        confirmButton = {
            Button(
                onClick = ::submit,
                enabled = !isSaving && pin.length == 4 && confirmPin.length == 4,
                modifier = Modifier.testTag("app_lock_create_pin_save_btn")
            ) {
                Text(if (isSaving) "Saving..." else "Save PIN")
            }
        }
    )
}
