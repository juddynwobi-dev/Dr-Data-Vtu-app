package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.SupportInfo
import com.example.ui.components.ChangePinDialog
import com.example.ui.components.CustomerSupportCard
import com.example.ui.components.copyText
import com.example.ui.state.DrDataUiState
import com.example.ui.state.ForumTopic
import com.example.ui.theme.StatusSuccess

@Composable
fun SecurityProfileScreen(
    state: DrDataUiState,
    onUpdatePreference: (biometric: Boolean?, appLock: Boolean?, notifications: Boolean?) -> Unit,
    onToggleDarkMode: (Boolean?) -> Unit,
    onLockAppNow: () -> Unit,
    onUpdateAvatarUri: (Uri) -> Unit,
    onUpdateAvatarUrl: (String) -> Unit,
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
    val profile = state.profile
    var showAvatarModal by remember { mutableStateOf(false) }
    var showChangePin by remember { mutableStateOf(false) }
    var showChangePassword by remember { mutableStateOf(false) }
    var showChangeEmail by remember { mutableStateOf(false) }
    var showNinDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUpdateAvatarUri(uri)
            showAvatarModal = false
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Profile & Security", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }

        // Avatar & Profile Header
        item {
            val hasAvatar = !profile?.avatarUrl.isNullOrBlank()
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clickable { showAvatarModal = true }
                                .testTag("avatar_edit_trigger")
                        ) {
                            if (hasAvatar) {
                                AsyncImage(
                                    model = profile?.avatarUrl,
                                    contentDescription = "Profile photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(34.dp), tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .align(Alignment.BottomEnd)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.CameraAlt, contentDescription = if (hasAvatar) "Change profile picture" else "Add profile picture", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp))
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(profile?.fullName ?: "Dr Data User", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(profile?.email.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (!profile?.phone.isNullOrBlank()) {
                                Text(profile?.phone.orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showAvatarModal = true },
                            modifier = Modifier.weight(1f).testTag("avatar_manage_btn")
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (hasAvatar) "Change Photo" else "Add Photo")
                        }
                        if (hasAvatar) {
                            OutlinedButton(
                                onClick = { onRemoveAvatar() },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.testTag("avatar_remove_btn")
                            ) {
                                Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Remove")
                            }
                        }
                    }
                }
            }
        }

        // NIN Verification Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        tint = if (profile?.ninVerified == true) StatusSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("NIN Verification", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (profile?.ninVerified == true) "Verified (${profile.nin})" else "Unverified • Required for higher limits",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { showNinDialog = true }) {
                        Text(if (profile?.ninVerified == true) "Update" else "Verify")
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
                        subtitle = "Use fingerprint/face for purchases & unlock",
                        checked = profile?.biometricEnabled == true,
                        onCheckedChange = { onUpdatePreference(it, null, null) }
                    )
                    HorizontalDivider()
                    ToggleRow(
                        icon = Icons.Filled.Lock,
                        title = "App Lock",
                        subtitle = "Require 4-digit PIN on launch",
                        checked = profile?.appLockEnabled == true,
                        onCheckedChange = { onUpdatePreference(null, it, null) }
                    )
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
                    OutlinedButton(
                        onClick = onLockAppNow,
                        modifier = Modifier.fillMaxWidth().testTag("lock_app_now_btn")
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Lock App Now")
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

    if (showAvatarModal) {
        val hasAvatar = !profile?.avatarUrl.isNullOrBlank()
        var urlInput by remember {
            mutableStateOf(
                profile?.avatarUrl?.takeIf { it.startsWith("https://") }.orEmpty()
            )
        }
        AlertDialog(
            onDismissRequest = { showAvatarModal = false },
            title = { Text(if (hasAvatar) "Update Profile Picture" else "Add Profile Picture") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        if (hasAvatar) {
                            AsyncImage(
                                model = profile?.avatarUrl,
                                contentDescription = "Current profile photo preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(CircleShape)
                            )
                        } else {
                            Icon(
                                Icons.Filled.Person,
                                contentDescription = null,
                                modifier = Modifier.size(42.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Button(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("pick_avatar_photo_btn")
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (hasAvatar) "Change Photo from Gallery" else "Choose Photo from Gallery")
                    }
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("Or HTTPS Image URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("avatar_url_input")
                    )
                    if (hasAvatar) {
                        TextButton(
                            onClick = { onRemoveAvatar(); showAvatarModal = false },
                            modifier = Modifier.testTag("dialog_remove_avatar_btn")
                        ) {
                            Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Remove Picture", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            dismissButton = { TextButton(onClick = { showAvatarModal = false }) { Text("Cancel") } },
            confirmButton = {
                Button(
                    enabled = urlInput.trim().startsWith("https://"),
                    onClick = { onUpdateAvatarUrl(urlInput); showAvatarModal = false }
                ) { Text("Save URL") }
            }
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

@Composable
fun DevForumScreen(
    state: DrDataUiState,
    onGenerateApiKey: () -> Unit,
    onSaveWebhook: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
    onToggleLike: (String) -> Unit,
    onCreateTopic: (title: String, category: String, body: String) -> Unit,
    onAddReply: (topicId: String, text: String) -> Unit
) {
    val context = LocalContext.current
    var webhookInput by remember(state.webhookUrl) { mutableStateOf(state.webhookUrl) }
    var confirmRegen by remember { mutableStateOf(false) }
    var showNewTopic by remember { mutableStateOf(false) }
    val categories = listOf("All", "Announcements", "Integrations", "Troubleshooting", "General")
    val filteredTopics = remember(state.forumTopics, state.activeForumCategory) {
        if (state.activeForumCategory == "All") state.forumTopics
        else state.forumTopics.filter { it.category == state.activeForumCategory }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Developers Hub", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("API keys, webhooks & community forum", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(onClick = { showNewTopic = true }, modifier = Modifier.testTag("new_topic_btn")) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Post")
                }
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
            val masked = if (state.developerApiKey.isBlank()) {
                "No API key generated yet"
            } else {
                state.developerApiKey.take(10) + "••••••••••••" + state.developerApiKey.takeLast(4)
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Developer API Key", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                masked,
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            if (state.developerApiKey.isNotBlank()) {
                                IconButton(
                                    onClick = { copyText(context, "API Key", state.developerApiKey) },
                                    modifier = Modifier.testTag("copy_api_key_btn")
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy API key", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (state.developerApiKey.isBlank()) onGenerateApiKey() else confirmRegen = true
                            },
                            enabled = !state.isLoading,
                            modifier = Modifier.testTag("generate_api_key_btn")
                        ) {
                            if (state.isLoading) {
                                androidx.compose.material3.CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Generating...")
                            } else {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (state.developerApiKey.isBlank()) "Generate Key" else "Regenerate Key")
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

        // Forum Category Chips
        item {
            Text("Community Forum", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories) { cat ->
                    FilterChip(
                        selected = state.activeForumCategory == cat,
                        onClick = { onSelectCategory(cat) },
                        label = { Text(cat) }
                    )
                }
            }
        }

        items(filteredTopics, key = { it.id }) { topic ->
            ForumTopicCard(
                topic = topic,
                onLike = { onToggleLike(topic.id) },
                onReply = { text -> onAddReply(topic.id, text) }
            )
        }
    }

    if (confirmRegen) {
        AlertDialog(
            onDismissRequest = { confirmRegen = false },
            title = { Text("Regenerate API Key?") },
            text = { Text("Your existing API key will stop working immediately. Continue?") },
            dismissButton = { TextButton(onClick = { confirmRegen = false }) { Text("Cancel") } },
            confirmButton = {
                Button(onClick = { confirmRegen = false; onGenerateApiKey() }) { Text("Regenerate") }
            }
        )
    }

    if (showNewTopic) {
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Integrations") }
        AlertDialog(
            onDismissRequest = { showNewTopic = false },
            title = { Text("New Forum Topic") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Integrations", "Troubleshooting", "General")) { c ->
                            FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                        }
                    }
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Message") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                }
            },
            dismissButton = { TextButton(onClick = { showNewTopic = false }) { Text("Cancel") } },
            confirmButton = {
                Button(onClick = { onCreateTopic(title, category, body); showNewTopic = false }) { Text("Publish") }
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

@Composable
private fun ForumTopicCard(
    topic: ForumTopic,
    onLike: () -> Unit,
    onReply: (String) -> Unit
) {
    var replyText by remember { mutableStateOf("") }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (topic.isPinned) {
                    Icon(Icons.Filled.PushPin, contentDescription = "Pinned", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                }
                Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Text(
                        topic.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(topic.createdAt, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(topic.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(topic.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("by ${topic.author}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                IconButton(onClick = onLike) {
                    Icon(
                        imageVector = if (topic.likedByMe) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = "Like topic",
                        tint = if (topic.likedByMe) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text("${topic.likes}", style = MaterialTheme.typography.labelMedium)
            }
            topic.replies.forEach { r ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                        Text("${r.author} • ${r.createdAt}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                        Text(r.body, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            OutlinedTextField(
                value = replyText,
                onValueChange = { replyText = it },
                placeholder = { Text("Write a reply...") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = {
                    if (replyText.isNotBlank()) {
                        onReply(replyText)
                        replyText = ""
                    }
                }),
                trailingIcon = {
                    IconButton(onClick = {
                        if (replyText.isNotBlank()) {
                            onReply(replyText)
                            replyText = ""
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send reply", modifier = Modifier.size(18.dp))
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
        }
    }
}
