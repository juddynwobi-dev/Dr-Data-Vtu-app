package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.PhoneUtils
import com.example.core.SecurityGuards
import com.example.core.SupportInfo
import com.example.core.findFragmentActivity
import com.example.ui.components.DrDataLogoMark
import com.example.ui.components.NetworkDetectedPill
import com.example.ui.state.AuthMode
import com.example.ui.state.DrDataUiState
import com.example.ui.theme.AccentGold
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun SplashScreen(onSplashShown: () -> Unit = {}) {
    var popped by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (popped) 1f else 0.72f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 220f),
        label = "logo_scale"
    )
    LaunchedEffect(Unit) {
        popped = true
        withFrameNanos { }
        onSplashShown()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(R.drawable.wallet_hero_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.6f))
                    )
                )
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .safeDrawingPadding()
                .padding(32.dp)
        ) {
            Box(modifier = Modifier.scale(scale)) {
                DrDataLogoMark(
                    size = 94.dp,
                    containerColor = Color.White.copy(alpha = 0.16f)
                )
            }
            Spacer(Modifier.height(22.dp))
            Text(
                text = "Dr Data",
                style = MaterialTheme.typography.displayLarge,
                color = Color.White,
                letterSpacing = (-0.5).sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Nigeria's sleek VTU & bill payment hub",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(30.dp))
            CircularProgressIndicator(
                color = AccentGold,
                trackColor = Color.White.copy(alpha = 0.22f),
                strokeWidth = 3.dp,
                strokeCap = StrokeCap.Round,
                modifier = Modifier.size(34.dp)
            )
        }
        Text(
            text = "Dr Data Virtual top up services",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.72f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .safeDrawingPadding()
                .padding(bottom = 24.dp)
        )
    }
}

@Composable
fun AuthScreen(
    state: DrDataUiState,
    onModeChange: (AuthMode) -> Unit,
    onLogin: (String, String) -> Unit,
    onVerifySignInOtp: (String) -> Unit,
    onResendSignInOtp: () -> Unit,
    onSignUp: (String, String, String, String) -> Unit,
    onVerifySignUpOtp: (String) -> Unit,
    onResendSignUpOtp: () -> Unit,
    onForgotPassword: (String) -> Unit,
    onVerifyRecoveryOtp: (String) -> Unit,
    onResendRecoveryOtp: () -> Unit,
    onCompletePasswordReset: (String, String) -> Unit,
    onStartAuthEmailChange: (currentEmail: String, password: String, newEmail: String) -> Unit = { _, _, _ -> },
    onVerifyAuthEmailChangeOtp: (newCode: String, oldCode: String) -> Unit = { _, _ -> },
    onResendAuthEmailChangeOtp: () -> Unit = {},
    onEmailEdited: () -> Unit = {}
) {
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var newEmail by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var oldEmailOtpCode by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmNewPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }
    var confirmError by remember { mutableStateOf<String?>(null) }
    var resendSeconds by remember { mutableIntStateOf(0) }

    val isOtpMode = state.authMode == AuthMode.SIGN_IN_OTP ||
        state.authMode == AuthMode.SIGN_UP_OTP ||
        state.authMode == AuthMode.FORGOT_OTP ||
        state.authMode == AuthMode.CHANGE_EMAIL_OTP

    BackHandler(enabled = state.authMode == AuthMode.CHANGE_EMAIL || state.authMode == AuthMode.CHANGE_EMAIL_OTP) {
        onModeChange(AuthMode.LOGIN)
    }

    LaunchedEffect(state.authMode, state.pendingOtpEmail) {
        if (state.authMode != AuthMode.CHANGE_EMAIL_OTP) {
            oldEmailOtpCode = ""
        }
        if (state.authMode == AuthMode.LOGIN &&
            state.infoMessage?.startsWith("Email updated to ") == true &&
            state.pendingOtpEmail.contains("@")
        ) {
            email = state.pendingOtpEmail
            password = ""
            newEmail = ""
            otpCode = ""
            oldEmailOtpCode = ""
        }
    }

    LaunchedEffect(state.otpCountdownNonce) {
        if (state.otpCountdownNonce > 0) {
            otpCode = ""
            oldEmailOtpCode = ""
            resendSeconds = 60
            while (resendSeconds > 0) {
                delay(1000L)
                resendSeconds -= 1
            }
        }
    }

    val detectedNetwork = remember(phone) { PhoneUtils.detectNetworkFromPhone(phone) }

    fun submit() {
        when (state.authMode) {
            AuthMode.LOGIN -> onLogin(email, password)
            AuthMode.SIGN_IN_OTP -> onVerifySignInOtp(otpCode)
            AuthMode.SIGN_UP -> {
                if (confirmPassword.isEmpty() || password != confirmPassword) {
                    confirmError = "Passwords do not match."
                    return
                }
                confirmError = null
                onSignUp(fullName, email, phone, password)
            }
            AuthMode.SIGN_UP_OTP -> onVerifySignUpOtp(otpCode)
            AuthMode.FORGOT_PASSWORD -> onForgotPassword(email)
            AuthMode.FORGOT_OTP -> onVerifyRecoveryOtp(otpCode)
            AuthMode.RESET_NEW_PASSWORD -> {
                if (confirmNewPassword.isEmpty() || newPassword != confirmNewPassword) {
                    confirmError = "Passwords do not match."
                    return
                }
                confirmError = null
                onCompletePasswordReset(newPassword, confirmNewPassword)
            }
            AuthMode.CHANGE_EMAIL -> onStartAuthEmailChange(email, password, newEmail)
            AuthMode.CHANGE_EMAIL_OTP -> onVerifyAuthEmailChangeOtp(otpCode, oldEmailOtpCode)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Atmospheric Midnight Blue-Violet Header Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(235.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.wallet_hero_bg),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.22f), Color.Black.copy(alpha = 0.55f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DrDataLogoMark(
                            size = 48.dp,
                            containerColor = Color.White.copy(alpha = 0.16f)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                "Dr Data",
                                style = MaterialTheme.typography.headlineLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Instant VTU & Bill Payments",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.82f)
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = when (state.authMode) {
                            AuthMode.LOGIN -> "Welcome back. Top up in seconds."
                            AuthMode.SIGN_IN_OTP -> "Enter the code sent to your email to sign in."
                            AuthMode.SIGN_UP -> "Open your free wallet in under a minute."
                            AuthMode.SIGN_UP_OTP -> "Enter the code sent to your email."
                            AuthMode.FORGOT_PASSWORD -> "We'll send a verification code."
                            AuthMode.FORGOT_OTP -> "Enter your recovery code to continue."
                            AuthMode.RESET_NEW_PASSWORD -> "Set a strong new password."
                            AuthMode.CHANGE_EMAIL -> "Verify your account to update your email."
                            AuthMode.CHANGE_EMAIL_OTP -> "Enter the code sent to confirm your new email."
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White.copy(alpha = 0.94f),
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Overlapping Floating Form Card
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .offset(y = (-28).dp)
                    .padding(horizontal = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = when (state.authMode) {
                                AuthMode.LOGIN -> "Sign In"
                                AuthMode.SIGN_IN_OTP -> "Verify Sign In"
                                AuthMode.SIGN_UP -> "Create Account"
                                AuthMode.SIGN_UP_OTP -> "Verify Your Email"
                                AuthMode.FORGOT_PASSWORD -> "Reset Password"
                                AuthMode.FORGOT_OTP -> "Enter Reset Code"
                                AuthMode.RESET_NEW_PASSWORD -> "Choose a New Password"
                                AuthMode.CHANGE_EMAIL -> "Change Email"
                                AuthMode.CHANGE_EMAIL_OTP -> "Verify Email Change"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        if (isOtpMode) {
                            Text(
                                text = when (state.authMode) {
                                    AuthMode.SIGN_IN_OTP -> "Enter the 6 to 10 digit code sent to ${state.pendingOtpEmail} to finish signing in."
                                    AuthMode.SIGN_UP_OTP -> "Enter the 6 to 10 digit code sent to ${state.pendingOtpEmail}."
                                    AuthMode.CHANGE_EMAIL_OTP ->
                                        "Enter the verification codes sent to both ${state.pendingOtpEmail} and ${state.pendingNewEmail}."
                                    else -> "If ${state.pendingOtpEmail} exists, enter the 6 to 10 digit code sent to your inbox."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (state.authMode == AuthMode.CHANGE_EMAIL_OTP) {
                                if (state.emailChangeOldVerified) {
                                    Text(
                                        text = "Verified: ${state.pendingOtpEmail}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                } else {
                                    OutlinedTextField(
                                        value = oldEmailOtpCode,
                                        onValueChange = { oldEmailOtpCode = it.filter(Char::isDigit).take(10) },
                                        label = { Text("Code for ${state.pendingOtpEmail.ifBlank { "current email" }}") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Number,
                                            imeAction = ImeAction.Next
                                        ),
                                        textStyle = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            letterSpacing = 4.sp
                                        ),
                                        modifier = Modifier.fillMaxWidth().testTag("auth_old_email_otp_input"),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                }
                            }
                            if (state.authMode == AuthMode.CHANGE_EMAIL_OTP && state.emailChangeNewVerified) {
                                Text(
                                    text = "Verified: ${state.pendingNewEmail}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                OutlinedTextField(
                                    value = otpCode,
                                    onValueChange = { otpCode = it.filter(Char::isDigit).take(10) },
                                    label = {
                                        Text(
                                            if (state.authMode == AuthMode.CHANGE_EMAIL_OTP) {
                                                "Code for ${state.pendingNewEmail.ifBlank { "new email" }}"
                                            } else {
                                                "Verification Code (6–10 digits)"
                                            }
                                        )
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            val canSubmit = if (state.authMode == AuthMode.CHANGE_EMAIL_OTP) {
                                                (state.emailChangeOldVerified || oldEmailOtpCode.length in 6..10) &&
                                                    otpCode.length in 6..10
                                            } else {
                                                otpCode.length in 6..10
                                            }
                                            if (canSubmit) submit()
                                        }
                                    ),
                                    textStyle = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        letterSpacing = 4.sp
                                    ),
                                    modifier = Modifier.fillMaxWidth().testTag("auth_otp_input"),
                                    shape = RoundedCornerShape(14.dp)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    enabled = resendSeconds == 0 && !state.isLoading,
                                    onClick = {
                                        when (state.authMode) {
                                            AuthMode.SIGN_IN_OTP -> onResendSignInOtp()
                                            AuthMode.SIGN_UP_OTP -> onResendSignUpOtp()
                                            AuthMode.CHANGE_EMAIL_OTP -> onResendAuthEmailChangeOtp()
                                            else -> onResendRecoveryOtp()
                                        }
                                    },
                                    modifier = Modifier.testTag("auth_resend_otp_btn")
                                ) {
                                    Text(
                                        when {
                                            state.authMode == AuthMode.CHANGE_EMAIL_OTP && resendSeconds > 0 ->
                                                "Resend codes (${resendSeconds}s)"
                                            state.authMode == AuthMode.CHANGE_EMAIL_OTP -> "Resend codes"
                                            resendSeconds > 0 -> "Resend code (${resendSeconds}s)"
                                            else -> "Resend code"
                                        },
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        } else if (state.authMode == AuthMode.RESET_NEW_PASSWORD) {
                            OutlinedTextField(
                                value = newPassword,
                                onValueChange = {
                                    newPassword = it
                                    confirmError = null
                                },
                                label = { Text("New Password") },
                                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                        Icon(
                                            imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = "Toggle password"
                                        )
                                    }
                                },
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Next
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("reset_new_password_input"),
                                shape = RoundedCornerShape(14.dp)
                            )
                            val mismatch = confirmNewPassword.isNotEmpty() && newPassword != confirmNewPassword
                            OutlinedTextField(
                                value = confirmNewPassword,
                                onValueChange = {
                                    confirmNewPassword = it
                                    confirmError = null
                                },
                                label = { Text("Confirm New Password") },
                                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                                        Icon(
                                            imageVector = if (confirmPasswordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = "Toggle confirm password"
                                        )
                                    }
                                },
                                isError = mismatch || confirmError != null,
                                supportingText = if (mismatch || confirmError != null) {
                                    { Text(confirmError ?: "Passwords do not match.") }
                                } else null,
                                visualTransformation = if (confirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(onDone = { submit() }),
                                modifier = Modifier.fillMaxWidth().testTag("reset_confirm_password_input"),
                                shape = RoundedCornerShape(14.dp)
                            )
                        } else {
                            if (state.authMode == AuthMode.SIGN_UP) {
                                OutlinedTextField(
                                    value = fullName,
                                    onValueChange = { fullName = it },
                                    label = { Text("Full Name") },
                                    leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                    modifier = Modifier.fillMaxWidth().testTag("signup_name_input"),
                                    shape = RoundedCornerShape(14.dp)
                                )
                            }

                            val showEmailError = !state.authEmailError.isNullOrBlank() &&
                                (state.authMode == AuthMode.SIGN_UP ||
                                    state.authMode == AuthMode.FORGOT_PASSWORD ||
                                    state.authMode == AuthMode.CHANGE_EMAIL)
                            OutlinedTextField(
                                value = email,
                                onValueChange = {
                                    email = it
                                    if (showEmailError) onEmailEdited()
                                },
                                label = {
                                    Text(
                                        if (state.authMode == AuthMode.CHANGE_EMAIL) "Current Email Address"
                                        else "Email Address"
                                    )
                                },
                                leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                                isError = showEmailError,
                                supportingText = if (showEmailError) {
                                    {
                                        Text(
                                            text = state.authEmailError.orEmpty(),
                                            color = MaterialTheme.colorScheme.error,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                } else null,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = if (state.authMode == AuthMode.FORGOT_PASSWORD) ImeAction.Done else ImeAction.Next
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { if (state.authMode == AuthMode.FORGOT_PASSWORD) submit() }
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("auth_email_input"),
                                shape = RoundedCornerShape(14.dp)
                            )

                            if (state.authMode == AuthMode.LOGIN) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = { onModeChange(AuthMode.CHANGE_EMAIL) },
                                        modifier = Modifier.testTag("change_email_btn")
                                    ) {
                                        Text(
                                            "Change email?",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }

                        if (state.authMode == AuthMode.SIGN_UP) {
                            OutlinedTextField(
                                value = phone,
                                onValueChange = { if (it.length <= 11) phone = it },
                                label = { Text("Nigerian Phone (up to 11 chars)") },
                                leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                                trailingIcon = {
                                    if (detectedNetwork != null) {
                                        Box(Modifier.padding(end = 8.dp)) {
                                            NetworkDetectedPill(detectedNetwork)
                                        }
                                    }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Phone,
                                    imeAction = ImeAction.Next
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("signup_phone_input"),
                                shape = RoundedCornerShape(14.dp)
                            )
                        }

                        if (state.authMode != AuthMode.FORGOT_PASSWORD) {
                            OutlinedTextField(
                                value = password,
                                onValueChange = {
                                    password = it
                                    confirmError = null
                                },
                                label = { Text("Password") },
                                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                        Icon(
                                            imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = "Toggle password"
                                        )
                                    }
                                },
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = if (state.authMode == AuthMode.SIGN_UP || state.authMode == AuthMode.CHANGE_EMAIL) ImeAction.Next else ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { if (state.authMode != AuthMode.SIGN_UP && state.authMode != AuthMode.CHANGE_EMAIL) submit() }
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("auth_password_input"),
                                shape = RoundedCornerShape(14.dp)
                            )
                            if (state.authMode == AuthMode.CHANGE_EMAIL) {
                                OutlinedTextField(
                                    value = newEmail,
                                    onValueChange = { newEmail = it },
                                    label = { Text("New Email Address") },
                                    leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Email,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(onDone = { submit() }),
                                    modifier = Modifier.fillMaxWidth().testTag("change_email_new_input"),
                                    shape = RoundedCornerShape(14.dp)
                                )
                            }
                            if (state.authMode == AuthMode.SIGN_UP) {
                                val mismatch = confirmPassword.isNotEmpty() && password != confirmPassword
                                OutlinedTextField(
                                    value = confirmPassword,
                                    onValueChange = {
                                        confirmPassword = it
                                        confirmError = null
                                    },
                                    label = { Text("Confirm Password") },
                                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                    trailingIcon = {
                                        IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                                            Icon(
                                                imageVector = if (confirmPasswordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                contentDescription = "Toggle confirm password"
                                            )
                                        }
                                    },
                                    isError = mismatch || confirmError != null,
                                    supportingText = if (mismatch || confirmError != null) {
                                        { Text(confirmError ?: "Passwords do not match.") }
                                    } else null,
                                    visualTransformation = if (confirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(onDone = { submit() }),
                                    modifier = Modifier.fillMaxWidth().testTag("signup_confirm_password_input"),
                                    shape = RoundedCornerShape(14.dp)
                                )
                            }
                            if (state.authMode == AuthMode.LOGIN) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = { onModeChange(AuthMode.FORGOT_PASSWORD) },
                                        modifier = Modifier.testTag("forgot_password_btn")
                                    ) {
                                        Text(
                                            "Reset password?",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                        } // close else (non-OTP/non-reset form branch)

                        state.errorMessage?.takeIf { it != state.authEmailError }?.let {
                            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                        state.infoMessage?.let {
                            Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                        }

                        Button(
                            onClick = { submit() },
                            enabled = !state.isLoading && (
                                !isOtpMode || if (state.authMode == AuthMode.CHANGE_EMAIL_OTP) {
                                    (state.emailChangeOldVerified || oldEmailOtpCode.length in 6..10) &&
                                        (state.emailChangeNewVerified || otpCode.length in 6..10)
                                } else {
                                    otpCode.length in 6..10
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("auth_submit_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (state.isLoading) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                            } else {
                                Text(
                                    when (state.authMode) {
                                        AuthMode.LOGIN -> "Sign In"
                                        AuthMode.SIGN_IN_OTP -> "Verify & Sign In"
                                        AuthMode.SIGN_UP -> "Create Account"
                                        AuthMode.SIGN_UP_OTP -> "Verify Code"
                                        AuthMode.FORGOT_PASSWORD -> "Send Reset Code"
                                        AuthMode.FORGOT_OTP -> "Verify Code"
                                        AuthMode.RESET_NEW_PASSWORD -> "Save New Password"
                                        AuthMode.CHANGE_EMAIL -> "Send Verification Code"
                                        AuthMode.CHANGE_EMAIL_OTP -> "Verify & Update Email"
                                    },
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                    }
                }

                Spacer(Modifier.height(14.dp))
                when (state.authMode) {
                    AuthMode.LOGIN -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                "Don't have an account?",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = { onModeChange(AuthMode.SIGN_UP) },
                                modifier = Modifier.testTag("go_to_signup_btn")
                            ) {
                                Text(
                                    "Create account",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    AuthMode.SIGN_UP -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                "Already have an account?",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = { onModeChange(AuthMode.LOGIN) },
                                modifier = Modifier.testTag("go_to_login_btn")
                            ) {
                                Text(
                                    "Sign in",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    AuthMode.SIGN_IN_OTP,
                    AuthMode.FORGOT_PASSWORD,
                    AuthMode.FORGOT_OTP,
                    AuthMode.SIGN_UP_OTP,
                    AuthMode.RESET_NEW_PASSWORD,
                    AuthMode.CHANGE_EMAIL,
                    AuthMode.CHANGE_EMAIL_OTP -> {
                        TextButton(
                            onClick = { onModeChange(AuthMode.LOGIN) },
                            modifier = Modifier.testTag("back_to_signin_btn")
                        ) {
                            Text(
                                "Back to Sign In",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (state.authMode == AuthMode.LOGIN || state.authMode == AuthMode.SIGN_UP) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = SupportInfo.APP_VERSION,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun CreatePinScreen(
    isLoading: Boolean = false,
    errorMessage: String?,
    onCreatePin: (String, String) -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
        ) {
            Column(
                modifier = Modifier.padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                DrDataLogoMark(size = 58.dp)
                Text("Create Transaction PIN", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Set a 4-digit PIN required before every airtime, data, electricity, cable TV, or exam purchase.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin = it },
                    label = { Text("Enter 4-digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Next),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily, letterSpacing = 6.sp),
                    modifier = Modifier.fillMaxWidth().testTag("create_pin_input"),
                    shape = RoundedCornerShape(14.dp)
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) confirmPin = it },
                    label = { Text("Confirm 4-digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (!isLoading) onCreatePin(pin, confirmPin) }),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily, letterSpacing = 6.sp),
                    modifier = Modifier.fillMaxWidth().testTag("create_pin_confirm_input"),
                    shape = RoundedCornerShape(14.dp)
                )
                errorMessage?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Button(
                    onClick = { onCreatePin(pin, confirmPin) },
                    enabled = !isLoading,
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("create_pin_submit_btn"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Text("Save PIN & Continue", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun EnterPinScreen(
    userName: String,
    errorMessage: String?,
    onEnterPin: (String) -> Boolean,
    onLogout: () -> Unit
) {
    var pin by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
        ) {
            Column(
                modifier = Modifier.padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                DrDataLogoMark(size = 58.dp)
                Text("Enter Transaction PIN", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Welcome back, $userName. Enter your existing 4-digit PIN to continue.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = {
                        if (it.length <= 4 && it.all(Char::isDigit)) {
                            pin = it
                            if (it.length == 4) {
                                if (!onEnterPin(it)) pin = ""
                            }
                        }
                    },
                    label = { Text("4-digit Transaction PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (!onEnterPin(pin)) pin = "" }),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily, letterSpacing = 6.sp),
                    modifier = Modifier.fillMaxWidth().testTag("enter_pin_input"),
                    shape = RoundedCornerShape(14.dp)
                )
                errorMessage?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Button(
                    onClick = { if (!onEnterPin(pin)) pin = "" },
                    enabled = pin.length == 4,
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("enter_pin_submit_btn"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Continue", fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = onLogout) {
                    Text("Switch account / Sign out")
                }
            }
        }
    }
}

@Composable
fun AppLockOverlay(
    userName: String,
    biometricEnabled: Boolean,
    errorMessage: String?,
    onUnlockPin: (String) -> Boolean,
    onUnlockBiometric: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() }
    var pin by remember { mutableStateOf("") }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .clickable(enabled = true) {},
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.widthIn(max = 380.dp).padding(24.dp)
                ) {
                    DrDataLogoMark(size = 64.dp)
                    Text("Dr Data Locked", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Welcome back, $userName. Unlock to access your wallet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    OutlinedTextField(
                        value = pin,
                        onValueChange = {
                            if (it.length <= 4 && it.all(Char::isDigit)) {
                                pin = it
                                if (it.length == 4) {
                                    if (!onUnlockPin(it)) pin = ""
                                }
                            }
                        },
                        label = { Text("Enter 4-digit PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { if (!onUnlockPin(pin)) pin = "" }),
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily, letterSpacing = 6.sp),
                        modifier = Modifier.fillMaxWidth().testTag("app_lock_pin_input"),
                        shape = RoundedCornerShape(14.dp)
                    )
                    errorMessage?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = { if (!onUnlockPin(pin)) pin = "" },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("app_lock_unlock_btn"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Unlock", fontWeight = FontWeight.Bold)
                    }
                    if (biometricEnabled && activity != null && SecurityGuards.canAuthenticateBiometric(activity)) {
                        OutlinedButton(
                            onClick = {
                                SecurityGuards.promptBiometric(
                                    activity = activity,
                                    title = "Unlock Dr Data",
                                    subtitle = "Verify your identity",
                                    onSuccess = onUnlockBiometric,
                                    onError = {}
                                )
                            },
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("app_lock_biometric_btn")
                        ) {
                            Icon(Icons.Filled.Fingerprint, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Unlock with Biometrics")
                        }
                    }
                    TextButton(onClick = onLogout) {
                        Text("Switch account / Sign out")
                    }
                }
            }
        }
    }
}
