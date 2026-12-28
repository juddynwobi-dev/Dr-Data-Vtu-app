package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.SecurityGuards
import com.example.core.findFragmentActivity

private val SheetBg = Color(0xFF0C2A35)
private val SheetHeaderBadgeBg = Color(0xFF134148)
private val SheetSummaryBg = Color(0xFF173353)
private val SheetEmerald = Color(0xFF10B981)
private val SheetKeypadBarBg = Color(0xFF08202A)
private val SheetKeyBg = Color(0xFF11313D)
private val SheetBoxBorder = Color(0xFF3E5E6B)
private val SheetDisabledBtnBg = Color(0xFF39565E)
private val SheetDisabledBtnFg = Color(0xFF9EB3B8)
private val SheetMutedText = Color(0xFF9FB6BF)

private val DATA_SIZE_REGEX = Regex("""\b\d+(?:\.\d+)?\s*(?:MB|GB|TB)\b""", RegexOption.IGNORE_CASE)

/** Renders the full plan name with any data size token (e.g., 1GB, 500MB) as the largest text. */
fun buildDataPlanTitle(
    planName: String,
    sizeFontSize: TextUnit = 19.sp,
    baseFontSize: TextUnit = 15.sp
): AnnotatedString = buildAnnotatedString {
    val match = DATA_SIZE_REGEX.find(planName)
    if (match == null) {
        pushStyle(SpanStyle(fontSize = sizeFontSize, fontWeight = FontWeight.Bold))
        append(planName)
        pop()
        return@buildAnnotatedString
    }
    val before = planName.substring(0, match.range.first)
    val sizeText = planName.substring(match.range)
    val after = planName.substring(match.range.last + 1)
    if (before.isNotEmpty()) {
        pushStyle(SpanStyle(fontSize = baseFontSize, fontWeight = FontWeight.SemiBold))
        append(before)
        pop()
    }
    pushStyle(SpanStyle(fontSize = sizeFontSize, fontWeight = FontWeight.ExtraBold))
    append(sizeText)
    pop()
    if (after.isNotEmpty()) {
        pushStyle(SpanStyle(fontSize = baseFontSize, fontWeight = FontWeight.SemiBold))
        append(after)
        pop()
    }
}

@Composable
fun PinConfirmDialog(
    title: String,
    subtitle: String,
    biometricEnabled: Boolean,
    verifyPin: (String) -> Boolean,
    onConfirmed: () -> Unit,
    onDismiss: () -> Unit,
    providerCode: String? = null,
    summaryLabel: String? = null,
    summaryAmount: String? = null,
    summaryRecipient: String? = null,
    summaryBadge: String? = null,
    summaryValidity: String? = null
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() }
    val biometricAvailability = remember(activity, context) {
        SecurityGuards.getBiometricAvailability(activity ?: context)
    }
    val deviceReadyForBiometrics =
        activity != null && biometricAvailability == SecurityGuards.BiometricAvailability.READY
    val canUseBiometrics = biometricEnabled && deviceReadyForBiometrics
    val biometricHint = remember(biometricEnabled, deviceReadyForBiometrics, biometricAvailability) {
        when {
            biometricEnabled && !deviceReadyForBiometrics -> when (biometricAvailability) {
                SecurityGuards.BiometricAvailability.NONE_ENROLLED ->
                    "No fingerprint enrolled. Add one in phone Settings to pay with biometrics."
                SecurityGuards.BiometricAvailability.TEMPORARILY_UNAVAILABLE ->
                    "Fingerprint sensor is temporarily unavailable."
                else -> null
            }
            !biometricEnabled && deviceReadyForBiometrics ->
                "Fingerprint is off. Turn on Biometric Authentication in Profile & Security."
            else -> null
        }
    }
    var userChosePin by remember { mutableStateOf(false) }
    var autoPrompted by remember { mutableStateOf(false) }
    var useFingerprintMode by remember { mutableStateOf(canUseBiometrics) }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var infoMsg by remember { mutableStateOf<String?>(null) }
    var keypadVisible by remember { mutableStateOf(true) }

    LaunchedEffect(canUseBiometrics) {
        if (canUseBiometrics && !userChosePin) {
            useFingerprintMode = true
        } else if (!canUseBiometrics) {
            useFingerprintMode = false
        }
    }

    fun submitPin() {
        if (pin.length != 4) {
            error = "Enter your 4-digit Transaction PIN."
            return
        }
        if (verifyPin(pin)) {
            onConfirmed()
        } else {
            error = "Incorrect Transaction PIN."
            pin = ""
        }
    }

    fun launchBiometricPrompt() {
        val hostActivity = activity ?: return
        error = null
        SecurityGuards.promptBiometric(
            activity = hostActivity,
            title = "Confirm Dr Data Payment",
            subtitle = summaryLabel?.let { lbl ->
                listOfNotNull(lbl, summaryAmount, summaryRecipient).joinToString(" • ")
            } ?: subtitle,
            onSuccess = onConfirmed,
            onError = { msg -> error = msg },
            onUsePin = {
                error = null
                userChosePin = true
                useFingerprintMode = false
                keypadVisible = true
            }
        )
    }

    LaunchedEffect(canUseBiometrics, useFingerprintMode) {
        if (canUseBiometrics && useFingerprintMode && !autoPrompted) {
            autoPrompted = true
            launchBiometricPrompt()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.58f))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = false) {},
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = SheetBg,
                tonalElevation = 8.dp
            ) {
                AnimatedContent(
                    targetState = useFingerprintMode,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "payment_auth_mode"
                ) { isFingerprint ->
                    if (isFingerprint) {
                        FingerprintPaymentContent(
                            subtitle = subtitle,
                            summaryLabel = summaryLabel,
                            summaryAmount = summaryAmount,
                            summaryRecipient = summaryRecipient,
                            summaryBadge = summaryBadge,
                            summaryValidity = summaryValidity,
                            errorMessage = error,
                            onDismiss = onDismiss,
                            onUsePin = {
                                error = null
                                userChosePin = true
                                useFingerprintMode = false
                                keypadVisible = true
                            },
                            onVerifyFingerprint = { launchBiometricPrompt() }
                        )
                    } else {
                        PinPaymentContent(
                            subtitle = subtitle,
                            summaryLabel = summaryLabel,
                            summaryAmount = summaryAmount,
                            summaryRecipient = summaryRecipient,
                            summaryBadge = summaryBadge,
                            summaryValidity = summaryValidity,
                            pin = pin,
                            errorMessage = error,
                            infoMessage = infoMsg,
                            canUseBiometrics = canUseBiometrics,
                            biometricHint = biometricHint,
                            keypadVisible = keypadVisible,
                            onToggleKeypad = { keypadVisible = it },
                            onDigit = { digit ->
                                if (pin.length < 4) {
                                    pin += digit
                                    error = null
                                    infoMsg = null
                                }
                            },
                            onBackspace = {
                                if (pin.isNotEmpty()) {
                                    pin = pin.dropLast(1)
                                    error = null
                                }
                            },
                            onSubmit = { submitPin() },
                            onUseFingerprint = {
                                error = null
                                infoMsg = null
                                userChosePin = false
                                useFingerprintMode = true
                                launchBiometricPrompt()
                            },
                            onDismiss = onDismiss,
                            onResetPinSuccess = {
                                error = null
                                pin = ""
                                infoMsg = "PIN reset successfully"
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaymentSummaryCard(
    subtitle: String,
    summaryLabel: String?,
    summaryAmount: String?,
    summaryRecipient: String?,
    summaryBadge: String? = null,
    summaryValidity: String? = null
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = SheetSummaryBg
    ) {
        if (!summaryBadge.isNullOrBlank() || !summaryValidity.isNullOrBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!summaryLabel.isNullOrBlank()) {
                    Text(
                        text = buildDataPlanTitle(summaryLabel, sizeFontSize = 19.sp, baseFontSize = 15.sp),
                        color = Color.White,
                        lineHeight = 23.sp,
                        maxLines = 2
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    if (!summaryBadge.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = summaryBadge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.92f),
                                fontSize = 10.sp,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (!summaryValidity.isNullOrBlank()) {
                        Text(
                            text = "Validity: $summaryValidity",
                            style = MaterialTheme.typography.bodySmall,
                            color = SheetMutedText,
                            maxLines = 1
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!summaryAmount.isNullOrBlank()) {
                        Text(
                            text = summaryAmount,
                            color = SheetEmerald,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                    }
                    if (!summaryRecipient.isNullOrBlank()) {
                        Text(
                            text = summaryRecipient,
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End
                        )
                    }
                }
            }
        } else if (!summaryLabel.isNullOrBlank() || !summaryAmount.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!summaryLabel.isNullOrBlank()) {
                        Text(
                            text = summaryLabel,
                            color = Color.White.copy(alpha = 0.92f),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2
                        )
                    }
                    if (!summaryAmount.isNullOrBlank()) {
                        Text(
                            text = summaryAmount,
                            color = SheetEmerald,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                    }
                }
                if (!summaryRecipient.isNullOrBlank()) {
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = summaryRecipient,
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End
                    )
                }
            }
        } else {
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.92f),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)
            )
        }
    }
}

@Composable
private fun SheetHeaderRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(SheetHeaderBadgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = SheetEmerald,
                    modifier = Modifier.size(21.dp)
                )
            }
            Text(
                text = title,
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("payment_auth_close_btn")
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Close",
                tint = Color.White.copy(alpha = 0.9f)
            )
        }
    }
}

@Composable
private fun FingerprintPaymentContent(
    subtitle: String,
    summaryLabel: String?,
    summaryAmount: String?,
    summaryRecipient: String?,
    summaryBadge: String? = null,
    summaryValidity: String? = null,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onUsePin: () -> Unit,
    onVerifyFingerprint: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SheetHeaderRow(
            icon = Icons.Filled.Fingerprint,
            title = "Fingerprint Payment",
            onDismiss = onDismiss
        )
        Spacer(Modifier.height(18.dp))
        PaymentSummaryCard(
            subtitle = subtitle,
            summaryLabel = summaryLabel,
            summaryAmount = summaryAmount,
            summaryRecipient = summaryRecipient,
            summaryBadge = summaryBadge,
            summaryValidity = summaryValidity
        )
        Spacer(Modifier.height(30.dp))
        Box(
            modifier = Modifier
                .size(86.dp)
                .clip(CircleShape)
                .background(SheetEmerald.copy(alpha = 0.14f))
                .border(1.5.dp, SheetEmerald.copy(alpha = 0.52f), CircleShape)
                .clickable(onClick = onVerifyFingerprint)
                .testTag("fingerprint_sensor_circle_btn"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Fingerprint,
                contentDescription = "Touch to verify fingerprint",
                tint = SheetEmerald,
                modifier = Modifier.size(44.dp)
            )
        }
        Spacer(Modifier.height(22.dp))
        Text(
            text = "Touch Fingerprint Sensor to Pay",
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Verify your fingerprint or use your 4-digit Transaction PIN",
            color = SheetMutedText,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
        if (!errorMessage.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = errorMessage,
                color = Color(0xFFFF8A80),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(28.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onUsePin,
                shape = RoundedCornerShape(14.dp),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, SheetEmerald.copy(alpha = 0.72f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = SheetEmerald),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("use_pin_instead_btn")
            ) {
                Text("Use PIN", fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = onVerifyFingerprint,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SheetEmerald,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .weight(1.35f)
                    .height(52.dp)
                    .testTag("pin_biometric_btn")
            ) {
                Icon(
                    imageVector = Icons.Filled.Fingerprint,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Verify Fingerprint", fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun PinPaymentContent(
    subtitle: String,
    summaryLabel: String?,
    summaryAmount: String?,
    summaryRecipient: String?,
    summaryBadge: String? = null,
    summaryValidity: String? = null,
    pin: String,
    errorMessage: String?,
    infoMessage: String? = null,
    canUseBiometrics: Boolean,
    biometricHint: String? = null,
    keypadVisible: Boolean,
    onToggleKeypad: (Boolean) -> Unit,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onSubmit: () -> Unit,
    onUseFingerprint: () -> Unit,
    onDismiss: () -> Unit,
    onResetPinSuccess: () -> Unit = {}
) {
    val openForgotPin = LocalForgotPinLauncher.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (!keypadVisible) Modifier.navigationBarsPadding() else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SheetHeaderRow(
                icon = Icons.Filled.Shield,
                title = "Transaction PIN",
                onDismiss = onDismiss
            )
            Spacer(Modifier.height(16.dp))
            PaymentSummaryCard(
                subtitle = subtitle,
                summaryLabel = summaryLabel,
                summaryAmount = summaryAmount,
                summaryRecipient = summaryRecipient,
                summaryBadge = summaryBadge,
                summaryValidity = summaryValidity
            )
            Spacer(Modifier.height(22.dp))
            Text(
                text = "Enter 4-Digit Transaction PIN",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Verify your identity to authorize this transaction",
                color = SheetMutedText,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clickable { onToggleKeypad(true) }
                    .testTag("pin_confirm_input")
            ) {
                repeat(4) { index ->
                    val isFilled = index < pin.length
                    val isActive = index == pin.length && pin.length < 4
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.03f))
                            .border(
                                width = if (isActive) 2.dp else 1.25.dp,
                                color = when {
                                    isActive -> SheetEmerald
                                    isFilled -> SheetEmerald.copy(alpha = 0.72f)
                                    else -> SheetBoxBorder
                                },
                                shape = RoundedCornerShape(14.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            isFilled -> Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                            isActive -> Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .height(24.dp)
                                    .background(SheetEmerald)
                            )
                        }
                    }
                }
            }
            if (!errorMessage.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = errorMessage,
                    color = Color(0xFFFF8A80),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
            } else if (!infoMessage.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = infoMessage,
                    color = SheetEmerald,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(22.dp))
            Button(
                onClick = onSubmit,
                enabled = pin.length == 4,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SheetEmerald,
                    contentColor = Color.White,
                    disabledContainerColor = SheetDisabledBtnBg,
                    disabledContentColor = SheetDisabledBtnFg
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("pin_confirm_submit_btn")
            ) {
                Text("Verify PIN", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            if (openForgotPin != null) {
                TextButton(
                    onClick = { openForgotPin(onResetPinSuccess) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("forgot_pin_payment_btn")
                ) {
                    Text(
                        text = "Forgot PIN?",
                        color = SheetEmerald,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            if (canUseBiometrics) {
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = onUseFingerprint,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("use_fingerprint_instead_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Fingerprint,
                        contentDescription = null,
                        tint = SheetEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Use Fingerprint Instead",
                        color = SheetEmerald,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else if (!biometricHint.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Fingerprint,
                        contentDescription = null,
                        tint = SheetMutedText,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = biometricHint,
                        color = SheetMutedText,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        AnimatedVisibility(visible = keypadVisible) {
            SecureNumericKeypad(
                onDigit = onDigit,
                onBackspace = onBackspace,
                onDone = {
                    if (pin.length == 4) onSubmit() else onToggleKeypad(false)
                }
            )
        }
    }
}

@Composable
private fun SecureNumericKeypad(
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onDone: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SheetKeypadBarBg)
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.VerifiedUser,
                    contentDescription = null,
                    tint = SheetEmerald,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Secure Numeric Keypad",
                    color = Color.White.copy(alpha = 0.88f),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
            TextButton(
                onClick = onDone,
                modifier = Modifier.testTag("keypad_done_btn")
            ) {
                Text(
                    text = "Done",
                    color = SheetEmerald,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 10.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9")
            )
            rows.forEach { rowDigits ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowDigits.forEach { digit ->
                        KeypadKey(
                            label = digit,
                            onClick = { onDigit(digit) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pin_key_$digit")
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KeypadKey(
                    label = "0",
                    onClick = { onDigit("0") },
                    modifier = Modifier
                        .weight(2f)
                        .testTag("pin_key_0")
                )
                Surface(
                    color = SheetKeyBg,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onBackspace)
                        .testTag("pin_key_backspace")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                            contentDescription = "Backspace",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KeypadKey(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SheetKeyBg,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun ChangePinDialog(
    onSubmit: (oldPin: String, newPin: String, confirmPin: String) -> Unit,
    onDismiss: () -> Unit
) {
    var oldPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    val openForgotPin = LocalForgotPinLauncher.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Change Transaction PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = oldPin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) oldPin = it },
                    label = { Text("Current PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("old_pin_input")
                )
                if (openForgotPin != null) {
                    TextButton(
                        onClick = { openForgotPin(onDismiss) },
                        modifier = Modifier
                            .align(Alignment.Start)
                            .heightIn(min = 48.dp)
                            .testTag("forgot_pin_change_dialog_btn")
                    ) {
                        Text("Forgot PIN?")
                    }
                }
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) newPin = it },
                    label = { Text("New 4-digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_pin_input")
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) confirmPin = it },
                    label = { Text("Confirm New PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSubmit(oldPin, newPin, confirmPin) }),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("confirm_new_pin_input")
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            Button(
                onClick = { onSubmit(oldPin, newPin, confirmPin) },
                modifier = Modifier.testTag("change_pin_save_btn")
            ) {
                Text("Update PIN")
            }
        }
    )
}
