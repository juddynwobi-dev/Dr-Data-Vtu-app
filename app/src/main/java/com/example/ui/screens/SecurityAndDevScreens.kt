package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.AppLockMode
import com.example.core.PhoneUtils
import com.example.core.ProviderCatalog
import com.example.core.SecurityGuards
import com.example.core.SupportInfo
import com.example.core.findFragmentActivity
import com.example.data.remote.EdgeFunctions
import com.example.data.remote.SupabaseService
import com.example.ui.components.AppLockModeSelector
import com.example.ui.components.ChangePinDialog
import com.example.ui.components.CreatePinForAppLockDialog
import com.example.ui.components.CustomerSupportCard
import com.example.ui.components.VerifyPinForLockChangeDialog
import com.example.ui.components.ForumEditReplyDialog
import com.example.ui.components.ForumEmptyCard
import com.example.ui.components.ForumErrorCard
import com.example.ui.components.ForumHeaderCard
import com.example.ui.components.ForumLoadingCard
import com.example.ui.components.ForumLockDialog
import com.example.ui.components.ForumLockedBanner
import com.example.ui.components.ForumPostEditorDialog
import com.example.ui.components.ForumReportDialog
import com.example.ui.components.ForumReportsReviewDialog
import com.example.ui.components.ForumTopicCard
import com.example.ui.components.NetworkCircleLogo
import com.example.ui.components.UpdateProfilePictureSheet
import com.example.ui.components.avatarInitialsBrush
import com.example.ui.components.copyText
import com.example.ui.components.rememberAvatarPickerActions
import com.example.ui.state.DrDataUiState
import com.example.ui.state.ForumReply
import com.example.ui.state.ForumTopic
import com.example.ui.theme.AvatarEmerald
import com.example.ui.theme.StatusSuccess

@Composable
fun SecurityProfileScreen(
    state: DrDataUiState,
    onBack: () -> Unit,
    onCreatePermanentAccount: (String?) -> Unit,
    onUpdatePreference: (biometric: Boolean?, appLock: Boolean?, notifications: Boolean?) -> Unit,
    onToggleDarkMode: (Boolean?) -> Unit,
    onLockAppNow: () -> Unit,
    onSetAppLockMode: (AppLockMode) -> Unit,
    onCreatePinForAppLock: (pin: String, confirmPin: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onVerifyPinWithLockout: (String) -> Boolean,
    onBiometricPromptActive: (Boolean) -> Unit,
    onClearAppLockMessages: () -> Unit,
    onUpdateAvatarUri: (Uri) -> Unit,
    onUpdateAvatarCameraUri: (Uri) -> Unit,
    onCameraError: (String) -> Unit,
    onRemoveAvatar: () -> Unit,
    onVerifyNin: (String) -> Unit,
    onChangePin: (String, String, String, () -> Unit) -> Unit,
    onChangePassword: (String, String, () -> Unit) -> Unit,
    onStartEmailChange: (String) -> Unit,
    onSetEmailChangeBoth: (Boolean) -> Unit,
    onVerifyEmailChangeOtp: (newCode: String, oldCode: String) -> Unit,
    onResendEmailChangeOtp: () -> Unit,
    onDismissEmailChangeOtp: () -> Unit,
    onDeleteAccount: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val profile = state.profile
    val emerald = AvatarEmerald
    var showAvatarModal by remember { mutableStateOf(false) }
    var showChangePin by remember { mutableStateOf(false) }
    var showChangePassword by remember { mutableStateOf(false) }
    var showChangeEmail by remember { mutableStateOf(false) }
    var showNinDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var inlineNinInput by remember { mutableStateOf("") }
    var pendingLockModeForPinCheck by remember { mutableStateOf<AppLockMode?>(null) }
    var pendingLockModeForPinCreate by remember { mutableStateOf<AppLockMode?>(null) }
    var appLockChangeNotice by remember { mutableStateOf<String?>(null) }
    var strongBioAvailable by remember(activity, context) {
        mutableStateOf(activity != null && SecurityGuards.canAuthenticateStrongBiometric(activity))
    }

    androidx.compose.runtime.DisposableEffect(lifecycleOwner, activity, context) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                strongBioAvailable = activity != null && SecurityGuards.canAuthenticateStrongBiometric(activity)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun applyTargetLockModeAfterAuth(target: AppLockMode) {
        appLockChangeNotice = null
        if (target == AppLockMode.BIOMETRIC) {
            val host = activity
            if (host == null || !SecurityGuards.canAuthenticateStrongBiometric(host)) {
                appLockChangeNotice = "Set up a fingerprint in your phone settings first"
                return
            }
            onBiometricPromptActive(true)
            SecurityGuards.promptStrongBiometric(
                activity = host,
                title = "Enable Fingerprint / Face Lock",
                subtitle = "Confirm once to use biometrics for App Lock",
                negativeButtonText = "Cancel",
                onSuccess = {
                    onSetAppLockMode(AppLockMode.BIOMETRIC)
                },
                onError = { msg ->
                    appLockChangeNotice = msg
                },
                onUsePin = {
                    appLockChangeNotice = "Biometric verification cancelled. App Lock setting was not changed."
                },
                onCancel = {
                    appLockChangeNotice = "Biometric verification cancelled. App Lock setting was not changed."
                },
                onFinished = {
                    onBiometricPromptActive(false)
                }
            )
        } else {
            onSetAppLockMode(target)
        }
    }

    fun handleSelectAppLockMode(target: AppLockMode) {
        if (target == state.appLockMode) return
        appLockChangeNotice = null
        if (target == AppLockMode.BIOMETRIC && !strongBioAvailable) {
            appLockChangeNotice = "Set up a fingerprint in your phone settings first"
            return
        }
        // Turning App Lock Off or changing the active method always requires the PIN first.
        if (state.appLockMode != AppLockMode.OFF) {
            onClearAppLockMessages()
            pendingLockModeForPinCheck = target
            return
        }
        if (target != AppLockMode.OFF && !state.hasTransactionPin) {
            pendingLockModeForPinCreate = target
            return
        }
        applyTargetLockModeAfterAuth(target)
    }

    val hasAvatar = !profile?.avatarUrl.isNullOrBlank()
    var avatarLoadFailed by remember(profile?.avatarUrl) { mutableStateOf(false) }
    val initials = (profile?.fullName?.trim()?.split(Regex("\\s+"))?.take(2)
        ?.mapNotNull { it.firstOrNull()?.uppercaseChar() }?.joinToString("")?.ifBlank { "DD" } ?: "DD")
    val phoneText = profile?.phone.orEmpty().trim()
    val detectedNet = remember(phoneText) { PhoneUtils.detectNetworkFromPhone(phoneText) }
    val hasPermAccount = state.hasActivePermanentAccount
    val permAcctNum = state.permAccountNumber.orEmpty()
    val permBankName = state.permBankName?.takeIf { it.isNotBlank() } ?: "Dedicated Virtual Account"
    val permAcctName = state.permAccountName.orEmpty()
    val permStatusLabel = state.vaStatus?.trim()?.takeIf { it.isNotBlank() }
        ?.replaceFirstChar { it.uppercase() } ?: "Active"

    val avatarPicker = rememberAvatarPickerActions(
        onImageFromGallery = onUpdateAvatarUri,
        onImageFromCamera = onUpdateAvatarCameraUri,
        onCameraError = onCameraError
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top App Bar matching screenshot
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("security_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Profile & Security",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Centered Profile Avatar, Name, Email, Phone + Network Pill
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier.size(116.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(104.dp)
                                .clip(CircleShape)
                                .background(avatarInitialsBrush())
                                .border(2.5.dp, Color.White, CircleShape)
                                .clickable(enabled = !state.isLoading) { showAvatarModal = true }
                                .testTag("avatar_edit_trigger"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (hasAvatar && !avatarLoadFailed) {
                                AsyncImage(
                                    model = profile?.avatarUrl,
                                    contentDescription = "Profile photo",
                                    contentScale = ContentScale.Crop,
                                    onError = { avatarLoadFailed = true },
                                    onSuccess = { avatarLoadFailed = false },
                                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                                )
                            } else {
                                Text(
                                    text = initials,
                                    style = MaterialTheme.typography.headlineLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }

                        // Emerald circular camera badge overlapping bottom-right with 48dp touch target
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(enabled = !state.isLoading) { showAvatarModal = true }
                                .testTag("avatar_camera_badge_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(emerald)
                                    .border(2.dp, MaterialTheme.colorScheme.background, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (state.isLoading) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.CameraAlt,
                                        contentDescription = if (hasAvatar) "Change profile picture" else "Add profile picture",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Text(
                        text = profile?.fullName?.takeIf { it.isNotBlank() } ?: "Dr Data User",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )

                    if (!profile?.email.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = profile?.email.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }

                    if (phoneText.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            if (detectedNet != null) {
                                NetworkCircleLogo(code = detectedNet, size = 24.dp)
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(
                                text = phoneText,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            if (detectedNet != null) {
                                Spacer(Modifier.width(10.dp))
                                val badgeColor = ProviderCatalog.networkAccentColor(detectedNet)
                                val pillFg = if (detectedNet.equals("MTN", true)) Color(0xFF1A1A1A) else Color.White
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(badgeColor)
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    NetworkCircleLogo(code = detectedNet, size = 18.dp)
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = detectedNet,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = pillFg,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Dedicated Virtual Account Card (matching screenshot)
            if (hasPermAccount) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { copyText(context, "Account Number", permAcctNum) }
                            .testTag("dedicated_virtual_account_card"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                        ),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Dedicated Virtual Account",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Medium
                                )
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = "Copy account number",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = "$permAcctNum ($permBankName)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (permAcctName.isNotBlank()) {
                                Text(
                                    text = "Acct Name: $permAcctName",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = emerald,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "Status: $permStatusLabel",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Permanent Funding Account (NIN) Section (matching screenshot)
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Permanent Funding Account (NIN)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Verify your 11-digit National Identity Number (NIN) to create or manage your permanent dedicated funding account.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(2.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        if (hasPermAccount) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 18.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(emerald.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Active",
                                        tint = emerald,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Permanent Dedicated Account",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Dedicated Virtual Account • $permStatusLabel",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = emerald,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        } else if (!state.permanentAccountLoaded) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = emerald
                                )
                                Text(
                                    text = "Checking account status...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = inlineNinInput,
                                    onValueChange = { inlineNinInput = it.filter(Char::isDigit).take(11) },
                                    label = { Text("11-digit NIN") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.fillMaxWidth().testTag("security_nin_input"),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                Button(
                                    onClick = {
                                        val clean = inlineNinInput.takeIf { it.length == 11 }
                                        onCreatePermanentAccount(clean)
                                    },
                                    enabled = !state.isCreatingPermanentAccount && inlineNinInput.length == 11,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = emerald,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("security_create_perm_btn")
                                ) {
                                    if (state.isCreatingPermanentAccount) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = Color.White
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("Creating Account...")
                                    } else {
                                        Text("Create Permanent Account", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                state.permanentAccountError?.let { err ->
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }

        // Security Toggles
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Security Controls", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    ToggleRow(
                        icon = Icons.Filled.Fingerprint,
                        title = "Biometric Authentication",
                        subtitle = "Use fingerprint/face to confirm purchases",
                        checked = profile?.biometricEnabled == true,
                        onCheckedChange = { onUpdatePreference(it, null, null) }
                    )
                    HorizontalDivider()
                    AppLockModeSelector(
                        currentMode = state.appLockMode,
                        strongBiometricAvailable = strongBioAvailable,
                        onSelectMode = ::handleSelectAppLockMode
                    )
                    appLockChangeNotice?.let { notice ->
                        Text(
                            text = notice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    HorizontalDivider()
                    ToggleRow(
                        icon = Icons.Filled.Notifications,
                        title = "Transaction Notifications",
                        subtitle = "Alerts for orders and wallet funding",
                        checked = profile?.notificationsEnabled != false,
                        onCheckedChange = { onUpdatePreference(null, null, it) }
                    )
                    HorizontalDivider()
                    ToggleRow(
                        icon = Icons.Filled.DarkMode,
                        title = "Navy Dark Theme",
                        subtitle = "Toggle Dr Data dark mode",
                        checked = state.darkModeOverride == true,
                        onCheckedChange = { onToggleDarkMode(it) }
                    )
                    Spacer(Modifier.height(4.dp))
                    val lockNowEnabled = state.appLockMode != AppLockMode.OFF && state.hasTransactionPin
                    OutlinedButton(
                        onClick = onLockAppNow,
                        enabled = lockNowEnabled,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("lock_app_now_btn")
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Lock App Now")
                    }
                    if (state.appLockMode == AppLockMode.OFF) {
                        Text(
                            text = "Turn on App Lock first",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.CenterHorizontally).testTag("lock_app_now_hint")
                        )
                    }
                }
            }
        }

        // Account Actions
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    ActionTile(Icons.Filled.LockReset, "Change Transaction PIN") { showChangePin = true }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    ActionTile(Icons.Filled.Key, "Change Account Password") { showChangePassword = true }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    ActionTile(Icons.Filled.Email, "Change Email Address") { showChangeEmail = true }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    ActionTile(Icons.Filled.DeleteForever, "Delete Account", isDestructive = true) { showDeleteConfirm = true }
                }
            }
        }

        item {
            Button(
                onClick = onLogout,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("logout_btn"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Sign Out")
            }
        }

        item { CustomerSupportCard() }

            item {
                Text(
                    SupportInfo.APP_VERSION,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                )
            }
        }
    }

    if (showAvatarModal) {
        UpdateProfilePictureSheet(
            hasAvatar = hasAvatar,
            initials = initials,
            isBusy = state.isLoading,
            onDismiss = { showAvatarModal = false },
            onPickGallery = avatarPicker.launchGallery,
            onSnapCamera = avatarPicker.launchCamera,
            onRemovePhoto = onRemoveAvatar
        )
    }

    if (showChangePin) {
        ChangePinDialog(
            onSubmit = { old, new, confirm -> onChangePin(old, new, confirm) { showChangePin = false } },
            onDismiss = { showChangePin = false }
        )
    }

    if (showChangePassword) {
        var newPass by remember { mutableStateOf("") }
        var confirmPass by remember { mutableStateOf("") }
        var localErr by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showChangePassword = false },
            title = { Text("Change Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newPass,
                        onValueChange = { newPass = it; localErr = null },
                        label = { Text("New Password (min 6 chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmPass,
                        onValueChange = { confirmPass = it; localErr = null },
                        label = { Text("Confirm New Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    localErr?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            dismissButton = { TextButton(onClick = { showChangePassword = false }) { Text("Cancel") } },
            confirmButton = {
                Button(
                    enabled = !state.isLoading,
                    onClick = {
                        if (newPass.length < 6) {
                            localErr = "Password must be at least 6 characters."
                        } else if (newPass != confirmPass) {
                            localErr = "Passwords do not match."
                        } else {
                            onChangePassword(newPass, confirmPass) { showChangePassword = false }
                        }
                    }
                ) { Text("Update") }
            }
        )
    }

    pendingLockModeForPinCheck?.let { target ->
        VerifyPinForLockChangeDialog(
            targetMode = target,
            lockedUntilMs = state.appLockLockedUntilMs,
            errorMessage = state.appLockError,
            onVerifyPin = onVerifyPinWithLockout,
            onSuccess = {
                pendingLockModeForPinCheck = null
                if (target != AppLockMode.OFF && !state.hasTransactionPin) {
                    pendingLockModeForPinCreate = target
                } else {
                    applyTargetLockModeAfterAuth(target)
                }
            },
            onDismiss = {
                pendingLockModeForPinCheck = null
                onClearAppLockMessages()
            }
        )
    }

    pendingLockModeForPinCreate?.let { target ->
        CreatePinForAppLockDialog(
            onSavePin = onCreatePinForAppLock,
            onCreated = {
                pendingLockModeForPinCreate = null
                applyTargetLockModeAfterAuth(target)
            },
            onDismiss = {
                pendingLockModeForPinCreate = null
            }
        )
    }

    if (showChangeEmail && !state.emailChangeModalOpen) {
        var newEmail by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showChangeEmail = false },
            title = { Text("Change Email") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Current email: ${profile?.email.orEmpty()}. We will keep showing this until the new address is confirmed with a code.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = newEmail,
                        onValueChange = { newEmail = it },
                        label = { Text("New Email Address") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth()
                    )
                    state.emailChangeError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            dismissButton = { TextButton(onClick = { showChangeEmail = false }) { Text("Cancel") } },
            confirmButton = {
                Button(
                    enabled = !state.isLoading && newEmail.contains("@"),
                    onClick = {
                        showChangeEmail = false
                        onStartEmailChange(newEmail)
                    }
                ) { Text("Send Code") }
            }
        )
    }

    if (state.emailChangeModalOpen) {
        var newCode by remember { mutableStateOf("") }
        var oldCode by remember { mutableStateOf("") }
        var resendSeconds by remember { mutableIntStateOf(0) }

        LaunchedEffect(state.emailChangeCountdownNonce) {
            if (state.emailChangeCountdownNonce > 0) {
                resendSeconds = 60
                while (resendSeconds > 0) {
                    delay(1000L)
                    resendSeconds -= 1
                }
            }
        }

        val canSubmit = if (state.emailChangeRequiresBoth) {
            (state.emailChangeOldVerified || oldCode.length in 6..10) &&
                (state.emailChangeNewVerified || newCode.length in 6..10)
        } else {
            newCode.length in 6..10
        }

        AlertDialog(
            onDismissRequest = onDismissEmailChangeOtp,
            title = { Text("Confirm Email Change") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Current email stays ${profile?.email.orEmpty()} until verified.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = state.emailChangeRequiresBoth,
                            onCheckedChange = onSetEmailChangeBoth
                        )
                        Text(
                            "I received two codes (old & new email)",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (state.emailChangeRequiresBoth && !state.emailChangeOldVerified) {
                        OutlinedTextField(
                            value = oldCode,
                            onValueChange = { oldCode = it.filter(Char::isDigit).take(10) },
                            label = { Text("Code sent to ${profile?.email.orEmpty()}") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth().testTag("email_change_old_otp_input")
                        )
                    } else if (state.emailChangeRequiresBoth && state.emailChangeOldVerified) {
                        Text(
                            "Old email verified.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusSuccess,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (!state.emailChangeNewVerified) {
                        OutlinedTextField(
                            value = newCode,
                            onValueChange = { newCode = it.filter(Char::isDigit).take(10) },
                            label = { Text("Code sent to ${state.pendingNewEmail}") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth().testTag("email_change_new_otp_input")
                        )
                    }
                    state.emailChangeError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    state.emailChangeInfo?.let {
                        Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(
                        enabled = resendSeconds == 0 && !state.isLoading,
                        onClick = onResendEmailChangeOtp,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text(if (resendSeconds > 0) "Resend code (${resendSeconds}s)" else "Resend code")
                    }
                }
            },
            dismissButton = { TextButton(onClick = onDismissEmailChangeOtp) { Text("Cancel") } },
            confirmButton = {
                Button(
                    enabled = canSubmit && !state.isLoading,
                    onClick = { onVerifyEmailChangeOtp(newCode, oldCode) }
                ) { Text("Verify") }
            }
        )
    }

    if (showNinDialog) {
        var nin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNinDialog = false },
            title = { Text("Verify NIN") },
            text = {
                OutlinedTextField(
                    value = nin,
                    onValueChange = { nin = it.filter(Char::isDigit).take(11) },
                    label = { Text("11-digit NIN") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            dismissButton = { TextButton(onClick = { showNinDialog = false }) { Text("Cancel") } },
            confirmButton = {
                Button(onClick = { onVerifyNin(nin); showNinDialog = false }) { Text("Save") }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Dr Data Account?") },
            text = { Text("This removes your account and wipes all local database records permanently.") },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } },
            confirmButton = {
                TextButton(onClick = { showDeleteConfirm = false; onDeleteAccount() }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }
}

@Composable
private fun ToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ActionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    val tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint)
        Spacer(Modifier.width(12.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, color = tint, fontWeight = FontWeight.Medium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevForumScreen(
    state: DrDataUiState,
    onFetchApiKeyInfo: suspend () -> Result<SupabaseService.ApiKeyInfo?>,
    onRevealApiKey: suspend () -> Result<SupabaseService.RevealApiKeyResult>,
    onGenerateApiKey: (onCompleted: () -> Unit) -> Unit,
    onShowMessage: (String) -> Unit,
    onSaveWebhook: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
    onLoadForum: () -> Unit,
    onToggleLike: (String) -> Unit,
    onCreateTopic: (title: String, category: String, body: String) -> Unit,
    onUpdateTopic: (postId: String, title: String, category: String, body: String) -> Unit,
    onDeleteTopic: (postId: String) -> Unit,
    onTogglePin: (postId: String, pinned: Boolean) -> Unit,
    onAddReply: (topicId: String, text: String) -> Unit,
    onUpdateReply: (replyId: String, text: String) -> Unit,
    onDeleteReply: (replyId: String) -> Unit,
    onReportContent: (targetType: String, postId: String, replyId: String?, reason: String) -> Unit,
    onLoadReports: () -> Unit,
    onUpdateReportStatus: (reportId: String, status: String) -> Unit,
    onSetForumLocked: (isLocked: Boolean, lockedMessage: String, onDone: (Boolean) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var webhookInput by remember(state.webhookUrl) { mutableStateOf(state.webhookUrl) }
    var confirmRegen by remember { mutableStateOf(false) }
    // Keep the full API key strictly in screen-scoped memory and wipe on leave.
    var revealedFullKey by remember { mutableStateOf<String?>(null) }
    var revealUnavailableMsg by remember { mutableStateOf<String?>(null) }
    var revealStatusNone by remember { mutableStateOf(false) }
    var isRevealingKey by remember { mutableStateOf(false) }
    var localKeyError by remember { mutableStateOf<String?>(null) }
    var showNewTopic by remember { mutableStateOf(false) }
    var editingTopic by remember { mutableStateOf<ForumTopic?>(null) }
    var editingReply by remember { mutableStateOf<ForumReply?>(null) }
    var pendingDeleteTopic by remember { mutableStateOf<ForumTopic?>(null) }
    var pendingDeleteReply by remember { mutableStateOf<ForumReply?>(null) }
    var pendingReport by remember { mutableStateOf<Triple<String, String, String?>?>(null) }
    var showReportsDialog by remember { mutableStateOf(false) }
    var showLockForumDialog by remember { mutableStateOf(false) }
    val canWriteForum = !state.isForumLocked || state.isForumAdmin
    val currentUserId = state.profile?.id.orEmpty()
    val categories = listOf("All", "Announcements", "Integrations", "Troubleshooting", "General")
    val filteredTopics = remember(state.forumTopics, state.activeForumCategory) {
        if (state.activeForumCategory == "All") state.forumTopics
        else state.forumTopics.filter { it.category == state.activeForumCategory }
    }
    val openReportsCount = remember(state.forumReports) {
        state.forumReports.count { it.status == "open" }
    }

    suspend fun loadApiKeyCard() {
        isRevealingKey = true
        localKeyError = null
        revealUnavailableMsg = null
        revealStatusNone = false
        val infoRes = onFetchApiKeyInfo()
        if (infoRes.isFailure) {
            revealedFullKey = null
            isRevealingKey = false
            localKeyError = infoRes.exceptionOrNull()?.message ?: "Could not load API key status."
            return
        }
        val info = infoRes.getOrNull()
        if (info == null) {
            revealedFullKey = null
            revealStatusNone = true
            isRevealingKey = false
            return
        }
        val revealRes = onRevealApiKey()
        isRevealingKey = false
        revealRes.onSuccess { res ->
            when (res) {
                is SupabaseService.RevealApiKeyResult.Success -> {
                    revealedFullKey = res.apiKey
                    revealUnavailableMsg = null
                    revealStatusNone = false
                }
                is SupabaseService.RevealApiKeyResult.Unavailable -> {
                    revealedFullKey = null
                    revealUnavailableMsg = "Tap Regenerate Key once to enable viewing your full key."
                    revealStatusNone = false
                }
                SupabaseService.RevealApiKeyResult.None -> {
                    revealedFullKey = null
                    revealUnavailableMsg = null
                    revealStatusNone = true
                }
            }
        }.onFailure { err ->
            revealedFullKey = null
            localKeyError = err.message ?: "Could not load API key."
        }
    }

    LaunchedEffect(Unit) {
        onLoadForum()
        loadApiKeyCard()
    }

    DisposableEffect(Unit) {
        onDispose {
            revealedFullKey = null
        }
    }

    LaunchedEffect(canWriteForum) {
        if (!canWriteForum) {
            showNewTopic = false
            editingTopic = null
            editingReply = null
        }
    }

    val isImeVisible = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    PullToRefreshBox(
        isRefreshing = state.isLoadingForum,
        onRefresh = onLoadForum,
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
    ) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = if (isImeVisible) 24.dp else 118.dp + navBottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Developers Hub", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("API keys, webhooks & community forum", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (canWriteForum) {
                    Button(onClick = { showNewTopic = true }, modifier = Modifier.testTag("new_topic_btn")) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Post")
                    }
                }
            }
        }

        if (state.isForumLocked) {
            item {
                ForumLockedBanner(lockedMessage = state.forumLockedMessage)
            }
        }

        // API Stats Row
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatChipCard("Daily Calls", "${state.dailyApiCalls}", Modifier.weight(1f))
                StatChipCard("Rate Limit", "${state.rateLimitPerMin}/min", Modifier.weight(1f))
                StatChipCard("Gateway", if (state.isLiveBackend) "Live" else "Sandbox", Modifier.weight(1f))
            }
        }

        // API Key Card
        item {
            val info = state.apiKeyInfo
            val hasKey = info != null && !revealStatusNone
            val fullKey = revealedFullKey
            val displayValue = when {
                !hasKey -> "No API key generated yet"
                !fullKey.isNullOrBlank() -> fullKey
                else -> info!!.keyPrefix.take(8) + "••••••••••••" + info.last4
            }
            val combinedError = localKeyError ?: state.apiKeyError
            val isCardBusy = state.isLoadingApiKeyInfo || isRevealingKey
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Developer API Key", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        if (isCardBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        }
                    }

                    if (!combinedError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    combinedError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                TextButton(
                                    onClick = { scope.launch { loadApiKeyCard() } },
                                    enabled = !isCardBusy,
                                    modifier = Modifier.testTag("retry_api_key_info_btn")
                                ) {
                                    Text("Retry")
                                }
                            }
                        }
                    }

                    if (isCardBusy && info == null && fullKey == null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Text(
                                    "Loading API key...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    displayValue,
                                    fontFamily = FontFamily.Monospace,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f).testTag("developer_api_key_value")
                                )
                                if (hasKey && !fullKey.isNullOrBlank()) {
                                    IconButton(
                                        onClick = {
                                            copyText(context, "API Key", fullKey)
                                            onShowMessage("Copied")
                                        },
                                        modifier = Modifier.testTag("copy_api_key_btn")
                                    ) {
                                        Icon(
                                            Icons.Filled.ContentCopy,
                                            contentDescription = "Copy API key",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                        if (hasKey && info != null && !info.isActive) {
                            Text(
                                "Key disabled",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.testTag("api_key_disabled_label")
                            )
                        }
                        if (hasKey && fullKey.isNullOrBlank() && !revealUnavailableMsg.isNullOrBlank()) {
                            Text(
                                revealUnavailableMsg.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (hasKey && info != null && (!info.lastUsedAt.isNullOrBlank() || !info.lastRotatedAt.isNullOrBlank())) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                info.lastUsedAt?.takeIf { it.isNotBlank() }?.let {
                                    Text(
                                        "Last used: $it",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                info.lastRotatedAt?.takeIf { it.isNotBlank() }?.let {
                                    Text(
                                        "Last rotated: $it",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (!hasKey) {
                                    onGenerateApiKey { scope.launch { loadApiKeyCard() } }
                                } else {
                                    confirmRegen = true
                                }
                            },
                            enabled = !state.isGeneratingApiKey && !isCardBusy,
                            modifier = Modifier.testTag("generate_api_key_btn")
                        ) {
                            if (state.isGeneratingApiKey) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Generating...")
                            } else {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (!hasKey) "Generate Key" else "Regenerate Key")
                            }
                        }
                    }
                    OutlinedTextField(
                        value = webhookInput,
                        onValueChange = { webhookInput = it },
                        label = { Text("Webhook URL (https://...)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onSaveWebhook(webhookInput) }),
                        trailingIcon = {
                            TextButton(onClick = { onSaveWebhook(webhookInput) }) { Text("Save") }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("webhook_url_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }
        }

        // VTU API Endpoint Card
        item {
            val endpointUrl = EdgeFunctions.VTU_API_URL
            val purchaseCurl = buildString {
                appendLine("curl -X POST https://ogqvphevsfqquevqzvga.supabase.co/functions/v1/vtu-api \\")
                appendLine("  -H \"Authorization: Bearer YOUR_API_KEY\" \\")
                appendLine("  -H \"Content-Type: application/json\" \\")
                append("  -d '{\"reference\":\"DRD-1001\",\"service\":\"data\",\"network\":\"mtn\",\"plan_id\":\"PLAN_CODE\",\"phone\":\"08031234567\"}'")
            }
            val checkCurl = buildString {
                appendLine("curl \"https://ogqvphevsfqquevqzvga.supabase.co/functions/v1/vtu-api?reference=DRD-1001\" \\")
                append("  -H \"Authorization: Bearer YOUR_API_KEY\"")
            }
            val fields = listOf(
                "reference: required, 6 to 64 characters (letters, numbers, - _ .), new for every purchase",
                "service: airtime | data | cable | cable_verify | electricity | electricity_verify | exam_pin",
                "network: mtn | airtel | glo | 9mobile",
                "phone: for airtime and data",
                "amount: for airtime and electricity only",
                "plan_id: for data, cable and exam_pin",
                "quantity: 1 to 10, for exam_pin only"
            )
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text("VTU API Endpoint", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "Use your generated API key as a Bearer token to call Dr Data VTU services from your server.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                endpointUrl,
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { copyText(context, "VTU API Endpoint", endpointUrl) },
                                modifier = Modifier.testTag("copy_vtu_api_url_btn")
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy VTU API endpoint", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ) {
                        Text(
                            purchaseCurl,
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.fillMaxWidth().padding(12.dp)
                        )
                    }
                    OutlinedButton(
                        onClick = { copyText(context, "VTU API cURL", purchaseCurl) },
                        modifier = Modifier.testTag("copy_vtu_api_curl_btn")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy cURL")
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Fields", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        fields.forEach { line ->
                            Text(
                                "• $line",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    HorizontalDivider()
                    Text("Check a purchase", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ) {
                        Text(
                            checkCurl,
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.fillMaxWidth().padding(12.dp)
                        )
                    }
                    OutlinedButton(
                        onClick = { copyText(context, "Check Purchase cURL", checkCurl) },
                        modifier = Modifier.testTag("copy_vtu_api_check_curl_btn")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy Check cURL")
                    }
                    Text(
                        "Keep your key on your server only. Purchases are charged to your wallet. Reusing a reference never buys twice.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Community Forum Header & Filter Chips
        item {
            ForumHeaderCard(
                categories = categories,
                selectedCategory = state.activeForumCategory,
                isAdmin = state.isForumAdmin,
                isLocked = state.isForumLocked,
                isUpdatingLock = state.isUpdatingForumLock,
                isLoading = state.isLoadingForum,
                openReportsCount = openReportsCount,
                onSelectCategory = onSelectCategory,
                onRefresh = onLoadForum,
                onNewPost = { showNewTopic = true },
                onOpenReports = {
                    showReportsDialog = true
                    onLoadReports()
                },
                onRequestLockForum = { showLockForumDialog = true },
                onUnlockForum = { onSetForumLocked(false, "") {} }
            )
        }

        when {
            state.isLoadingForum && state.forumTopics.isEmpty() -> {
                item { ForumLoadingCard() }
            }
            !state.forumError.isNullOrBlank() && state.forumTopics.isEmpty() -> {
                item {
                    ForumErrorCard(
                        message = state.forumError,
                        onRetry = onLoadForum
                    )
                }
            }
            filteredTopics.isEmpty() -> {
                item {
                    ForumEmptyCard(
                        category = state.activeForumCategory,
                        canPost = canWriteForum && (state.activeForumCategory != "Announcements" || state.isForumAdmin),
                        onNewPost = { showNewTopic = true }
                    )
                }
            }
            else -> {
                if (!state.forumError.isNullOrBlank()) {
                    item {
                        ForumErrorCard(
                            message = state.forumError,
                            onRetry = onLoadForum
                        )
                    }
                }
                items(filteredTopics, key = { it.id }) { topic ->
                    ForumTopicCard(
                        topic = topic,
                        currentUserId = currentUserId,
                        currentUserAvatarUrl = state.profile?.avatarUrl,
                        currentUserName = state.profile?.fullName?.takeIf { it.isNotBlank() } ?: "Member",
                        isAdmin = state.isForumAdmin,
                        canWrite = canWriteForum,
                        isSubmitting = state.isSubmittingForum,
                        onLike = { onToggleLike(topic.id) },
                        onReply = { text -> onAddReply(topic.id, text) },
                        onEditPost = { editingTopic = topic },
                        onDeletePost = { pendingDeleteTopic = topic },
                        onTogglePin = { onTogglePin(topic.id, !topic.isPinned) },
                        onReportPost = { pendingReport = Triple("post", topic.id, null) },
                        onEditReply = { reply -> editingReply = reply },
                        onDeleteReply = { reply -> pendingDeleteReply = reply },
                        onReportReply = { reply -> pendingReport = Triple("reply", topic.id, reply.id) }
                    )
                }
            }
        }
    }
    }

    if (confirmRegen) {
        AlertDialog(
            onDismissRequest = { confirmRegen = false },
            title = { Text("Regenerate API Key?") },
            text = { Text("This will immediately stop your old key working.") },
            dismissButton = { TextButton(onClick = { confirmRegen = false }) { Text("Cancel") } },
            confirmButton = {
                Button(
                    onClick = {
                        confirmRegen = false
                        onGenerateApiKey { scope.launch { loadApiKeyCard() } }
                    }
                ) {
                    Text("Regenerate Key")
                }
            }
        )
    }

    if (showNewTopic) {
        ForumPostEditorDialog(
            isEditing = false,
            initialCategory = if (state.activeForumCategory == "All") "Integrations" else state.activeForumCategory,
            isAdmin = state.isForumAdmin,
            isSubmitting = state.isSubmittingForum,
            onDismiss = { showNewTopic = false },
            onSubmit = { title, category, body ->
                onCreateTopic(title, category, body)
                showNewTopic = false
            }
        )
    }

    editingTopic?.let { topic ->
        ForumPostEditorDialog(
            isEditing = true,
            initialTitle = topic.title,
            initialCategory = topic.category,
            initialBody = topic.body,
            isAdmin = state.isForumAdmin,
            isSubmitting = state.isSubmittingForum,
            onDismiss = { editingTopic = null },
            onSubmit = { title, category, body ->
                onUpdateTopic(topic.id, title, category, body)
                editingTopic = null
            }
        )
    }

    editingReply?.let { reply ->
        ForumEditReplyDialog(
            initialBody = reply.body,
            isSubmitting = state.isSubmittingForum,
            onDismiss = { editingReply = null },
            onSave = { updatedBody ->
                onUpdateReply(reply.id, updatedBody)
                editingReply = null
            }
        )
    }

    pendingDeleteTopic?.let { topic ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTopic = null },
            title = { Text("Delete this post?") },
            text = { Text("This will remove the post and all of its replies. This action cannot be undone.") },
            dismissButton = { TextButton(onClick = { pendingDeleteTopic = null }) { Text("Cancel") } },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onDeleteTopic(topic.id)
                        pendingDeleteTopic = null
                    }
                ) { Text("Delete") }
            }
        )
    }

    pendingDeleteReply?.let { reply ->
        AlertDialog(
            onDismissRequest = { pendingDeleteReply = null },
            title = { Text("Delete this reply?") },
            text = { Text("This action cannot be undone.") },
            dismissButton = { TextButton(onClick = { pendingDeleteReply = null }) { Text("Cancel") } },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onDeleteReply(reply.id)
                        pendingDeleteReply = null
                    }
                ) { Text("Delete") }
            }
        )
    }

    pendingReport?.let { (targetType, postId, replyId) ->
        ForumReportDialog(
            targetLabel = if (targetType == "reply") "Reply" else "Post",
            isSubmitting = state.isSubmittingForum,
            onDismiss = { pendingReport = null },
            onSubmit = { reason ->
                onReportContent(targetType, postId, replyId, reason)
                pendingReport = null
            }
        )
    }

    if (showReportsDialog && state.isForumAdmin) {
        ForumReportsReviewDialog(
            reports = state.forumReports,
            isLoading = state.isLoadingForumReports,
            error = state.forumReportsError,
            onRetry = onLoadReports,
            onUpdateStatus = onUpdateReportStatus,
            onDismiss = { showReportsDialog = false }
        )
    }

    if (showLockForumDialog && state.isForumAdmin) {
        ForumLockDialog(
            isSubmitting = state.isUpdatingForumLock,
            onDismiss = { showLockForumDialog = false },
            onConfirmLock = { message ->
                onSetForumLocked(true, message) { ok ->
                    if (ok) showLockForumDialog = false
                }
            }
        )
    }
}

@Composable
private fun StatChipCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
    }
}
