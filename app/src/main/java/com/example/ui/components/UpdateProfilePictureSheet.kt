package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.ui.theme.AvatarEmerald
import com.example.ui.theme.AvatarGradientBottom
import com.example.ui.theme.AvatarGradientTop
import com.example.ui.theme.AvatarSheetDangerDarkBg
import com.example.ui.theme.AvatarSheetDangerIconDarkBg
import com.example.ui.theme.AvatarSheetDangerIconLightBg
import com.example.ui.theme.AvatarSheetDangerLightBg
import com.example.ui.theme.AvatarSheetDangerLightText
import com.example.ui.theme.AvatarSheetDangerText
import com.example.ui.theme.AvatarSheetDarkBg
import com.example.ui.theme.AvatarSheetDarkCard
import java.io.File

/**
 * Shared teal-emerald gradient brush used for default initials avatars.
 */
fun avatarInitialsBrush(): Brush = Brush.verticalGradient(
    colors = listOf(AvatarGradientTop, AvatarGradientBottom)
)

/**
 * Reusable launcher holder for picking a profile picture from the system photo picker
 * or capturing a new photo with the device camera (with runtime CAMERA permission).
 */
class AvatarPickerActions(
    val launchGallery: () -> Unit,
    val launchCamera: () -> Unit
)

@Composable
fun rememberAvatarPickerActions(
    onImageFromGallery: (Uri) -> Unit,
    onImageFromCamera: (Uri) -> Unit,
    onCameraError: (String) -> Unit
): AvatarPickerActions {
    val context = LocalContext.current
    var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImageFromGallery(uri)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uriString = pendingCameraUriString
        pendingCameraUriString = null
        if (success && !uriString.isNullOrBlank()) {
            onImageFromCamera(Uri.parse(uriString))
        } else if (!uriString.isNullOrBlank()) {
            deleteTempAvatarCapture(context, Uri.parse(uriString))
        }
    }

    fun startCameraCapture() {
        try {
            val uri = createTempAvatarCaptureUri(context)
            pendingCameraUriString = uri.toString()
            cameraLauncher.launch(uri)
        } catch (_: Throwable) {
            pendingCameraUriString = null
            onCameraError("Could not open the camera on this device. Please choose a photo from Gallery instead.")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startCameraCapture()
        } else {
            onCameraError("Camera permission is required to snap a profile picture. You can allow it in Settings or choose from Gallery.")
        }
    }

    return remember(context) {
        AvatarPickerActions(
            launchGallery = {
                galleryLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            launchCamera = {
                val hasPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                if (hasPermission) {
                    startCameraCapture()
                } else {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
            }
        )
    }
}

private fun createTempAvatarCaptureUri(context: Context): Uri {
    val dir = File(context.cacheDir, "avatars").apply { mkdirs() }
    val file = File(dir, "avatar_capture_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

private fun deleteTempAvatarCapture(context: Context, uri: Uri) {
    runCatching {
        val name = uri.lastPathSegment ?: return@runCatching
        val file = File(File(context.cacheDir, "avatars"), name)
        if (file.exists()) file.delete()
    }
}

/**
 * Bottom sheet for updating or removing the user's profile picture:
 * - Choose from Gallery (system Photo Picker, zero storage permissions)
 * - Snap a Picture (camera with runtime CAMERA permission)
 * - Remove Photo (shown only when a profile picture is already set)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateProfilePictureSheet(
    hasAvatar: Boolean,
    initials: String,
    isBusy: Boolean = false,
    onDismiss: () -> Unit,
    onPickGallery: () -> Unit,
    onSnapCamera: () -> Unit,
    onRemovePhoto: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f || isSystemInDarkTheme()
    val sheetBg = if (isDark) AvatarSheetDarkBg else MaterialTheme.colorScheme.surface
    val cardBg = if (isDark) AvatarSheetDarkCard else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    val dangerBg = if (isDark) AvatarSheetDangerDarkBg else AvatarSheetDangerLightBg
    val dangerIconBg = if (isDark) AvatarSheetDangerIconDarkBg else AvatarSheetDangerIconLightBg
    val dangerText = if (isDark) AvatarSheetDangerText else AvatarSheetDangerLightText
    val iconBadgeBg = AvatarEmerald.copy(alpha = if (isDark) 0.16f else 0.14f)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBg,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 14.dp, bottom = 10.dp)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(top = 8.dp, bottom = 18.dp)
        ) {
            Text(
                text = "Update Profile Picture",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Choose a picture from your phone gallery or snap a new photo with your camera.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(22.dp))

            AvatarOptionCard(
                icon = Icons.Filled.Collections,
                title = "Choose from Gallery",
                subtitle = "Select an existing photo from your device",
                cardColor = cardBg,
                iconContainerColor = iconBadgeBg,
                iconTint = AvatarEmerald,
                titleColor = MaterialTheme.colorScheme.onSurface,
                subtitleColor = MaterialTheme.colorScheme.onSurfaceVariant,
                enabled = !isBusy,
                testTag = "update_avatar_sheet_gallery_btn",
                onClick = {
                    onDismiss()
                    onPickGallery()
                }
            )

            Spacer(Modifier.height(14.dp))

            AvatarOptionCard(
                icon = Icons.Filled.PhotoCamera,
                title = "Snap a Picture",
                subtitle = "Take a new photo using your camera",
                cardColor = cardBg,
                iconContainerColor = iconBadgeBg,
                iconTint = AvatarEmerald,
                titleColor = MaterialTheme.colorScheme.onSurface,
                subtitleColor = MaterialTheme.colorScheme.onSurfaceVariant,
                enabled = !isBusy,
                testTag = "update_avatar_sheet_camera_btn",
                onClick = {
                    onDismiss()
                    onSnapCamera()
                }
            )

            if (hasAvatar) {
                Spacer(Modifier.height(14.dp))
                AvatarOptionCard(
                    icon = Icons.Filled.DeleteOutline,
                    title = "Remove Photo",
                    subtitle = "Revert to default initials avatar ($initials)",
                    cardColor = dangerBg,
                    iconContainerColor = dangerIconBg,
                    iconTint = dangerText,
                    titleColor = dangerText,
                    subtitleColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    enabled = !isBusy,
                    testTag = "update_avatar_sheet_remove_btn",
                    onClick = {
                        onDismiss()
                        onRemovePhoto()
                    }
                )
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("update_avatar_sheet_cancel_btn")
                ) {
                    Text(
                        text = "Cancel",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = AvatarEmerald
                    )
                }
            }
        }
    }
}

@Composable
private fun AvatarOptionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    cardColor: Color,
    iconContainerColor: Color,
    iconTint: Color,
    titleColor: Color,
    subtitleColor: Color,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        color = cardColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(iconContainerColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = titleColor
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = subtitleColor
                )
            }
        }
    }
}
