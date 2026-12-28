package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.state.ForumLimits
import com.example.ui.state.ForumReply
import com.example.ui.state.ForumReport
import com.example.ui.state.ForumTopic
import kotlin.math.abs

private data class ForumReplyTarget(
    val author: String,
    val snippet: String
)

private data class ParsedQuotedReply(
    val quoteAuthor: String?,
    val quoteSnippet: String?,
    val messageBody: String
)

private val FORUM_QUOTE_REGEX = Regex("""^> ([^:\n]{1,80}): ([^\n]{1,120})\n([\s\S]*)$""")

private fun buildQuoteSnippet(text: String): String =
    text.replace(Regex("\\s+"), " ").trim().take(70)

private fun formatQuotedReply(target: ForumReplyTarget, message: String): String {
    val cleanAuthor = target.author.replace(Regex("[:\\r\\n]+"), " ").trim().take(80).ifBlank { "Member" }
    val cleanSnippet = buildQuoteSnippet(target.snippet)
    val prefix = "> $cleanAuthor: $cleanSnippet\n"
    val maxMessage = ForumLimits.REPLY_MAX - prefix.length
    return if (cleanSnippet.isNotBlank() && maxMessage >= ForumLimits.REPLY_MIN && message.length <= maxMessage) {
        prefix + message
    } else {
        message
    }
}

private fun parseQuotedReply(body: String): ParsedQuotedReply {
    val match = FORUM_QUOTE_REGEX.matchEntire(body) ?: return ParsedQuotedReply(null, null, body)
    return ParsedQuotedReply(
        quoteAuthor = match.groupValues[1].trim(),
        quoteSnippet = match.groupValues[2].trim(),
        messageBody = match.groupValues[3]
    )
}

private val FORUM_URL_REGEX = Regex("""(?i)\b(?:https?://|www\.)[^\s<>"']+""")

private fun safeHttpUri(raw: String?): Uri? {
    val clean = raw?.trim().orEmpty()
    if (clean.isBlank()) return null
    val candidate = if (clean.startsWith("www.", ignoreCase = true)) "https://$clean" else clean
    val uri = runCatching { Uri.parse(candidate) }.getOrNull() ?: return null
    val scheme = uri.scheme?.lowercase() ?: return null
    if (scheme != "http" && scheme != "https") return null
    if (uri.host.isNullOrBlank()) return null
    return uri
}

private fun authorInitials(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        parts.isEmpty() -> "M"
        parts.size == 1 -> parts[0].take(1).uppercase()
        else -> (parts[0].take(1) + parts[1].take(1)).uppercase()
    }
}

@Composable
fun ForumAvatar(
    name: String,
    avatarUrl: String?,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val validUrl = remember(avatarUrl) { safeHttpUri(avatarUrl)?.toString() }
    var loadFailed by remember(validUrl) { mutableStateOf(false) }

    val colorScheme = MaterialTheme.colorScheme
    val (containerColor, contentColor) = remember(name, colorScheme) {
        val options = listOf(
            colorScheme.primaryContainer to colorScheme.onPrimaryContainer,
            colorScheme.secondaryContainer to colorScheme.onSecondaryContainer,
            colorScheme.tertiaryContainer to colorScheme.onTertiaryContainer
        )
        options[abs(name.trim().lowercase().hashCode()) % options.size]
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        if (!validUrl.isNullOrBlank() && !loadFailed) {
            AsyncImage(
                model = validUrl,
                contentDescription = "$name profile picture",
                contentScale = ContentScale.Crop,
                onError = { loadFailed = true },
                modifier = Modifier.fillMaxSize().clip(CircleShape)
            )
        } else {
            Text(
                text = authorInitials(name),
                style = if (size >= 34.dp) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
        }
    }
}

@Composable
fun LinkifiedText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val linkColor = MaterialTheme.colorScheme.primary
    val annotated = remember(text, linkColor, context) {
        buildAnnotatedString {
            var lastIndex = 0
            for (match in FORUM_URL_REGEX.findAll(text)) {
                val start = match.range.first
                val raw = match.value
                val trimmed = raw.trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '}', '"', '\'')
                val uri = safeHttpUri(trimmed)
                if (start > lastIndex) {
                    append(text.substring(lastIndex, start))
                }
                if (uri != null && trimmed.isNotEmpty()) {
                    pushLink(
                        LinkAnnotation.Url(
                            url = uri.toString(),
                            styles = TextLinkStyles(
                                style = SpanStyle(
                                    color = linkColor,
                                    textDecoration = TextDecoration.Underline,
                                    fontWeight = FontWeight.Medium
                                )
                            ),
                            linkInteractionListener = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, uri).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                }
                            }
                        )
                    )
                    append(trimmed)
                    pop()
                    val trailing = raw.substring(trimmed.length)
                    if (trailing.isNotEmpty()) append(trailing)
                } else {
                    append(raw)
                }
                lastIndex = match.range.last + 1
            }
            if (lastIndex < text.length) {
                append(text.substring(lastIndex))
            }
        }
    }
    Text(
        text = annotated,
        style = style.copy(color = color),
        modifier = modifier
    )
}

@Composable
fun ForumLockedBanner(
    lockedMessage: String,
    modifier: Modifier = Modifier
) {
    val displayText = lockedMessage.trim().ifBlank { "The forum is locked. Only admins can post." }
    Surface(
        modifier = modifier.fillMaxWidth().testTag("forum_locked_banner"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = "Forum locked",
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.padding(top = 2.dp).size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Forum locked",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Text(
                    text = displayText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
        }
    }
}

@Composable
fun ForumLockDialog(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirmLock: (String) -> Unit
) {
    var message by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = { Text("Lock forum") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "While locked, members can still read, like, report, and delete their own messages. Admins keep every option.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = message,
                    onValueChange = { if (it.length <= ForumLimits.LOCKED_MESSAGE_MAX) message = it },
                    label = { Text("Message (optional)") },
                    placeholder = { Text("The forum is paused while we remove off-topic posts.") },
                    supportingText = {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            Text("${message.length}/${ForumLimits.LOCKED_MESSAGE_MAX}")
                        }
                    },
                    minLines = 2,
                    maxLines = 4,
                    enabled = !isSubmitting,
                    modifier = Modifier.fillMaxWidth().testTag("forum_lock_message_input")
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text("Cancel")
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmLock(message.trim()) },
                enabled = !isSubmitting,
                modifier = Modifier.testTag("forum_confirm_lock_btn")
            ) {
                Text(if (isSubmitting) "Locking..." else "Lock forum")
            }
        }
    )
}

@Composable
fun ForumHeaderCard(
    categories: List<String>,
    selectedCategory: String,
    isAdmin: Boolean,
    isLocked: Boolean,
    isUpdatingLock: Boolean,
    isLoading: Boolean,
    openReportsCount: Int,
    onSelectCategory: (String) -> Unit,
    onRefresh: () -> Unit,
    onNewPost: () -> Unit,
    onOpenReports: () -> Unit,
    onRequestLockForum: () -> Unit,
    onUnlockForum: () -> Unit
) {
    var showAdminMenu by remember { mutableStateOf(false) }
    val canStartTopic = (!isLocked || isAdmin) && (selectedCategory != "Announcements" || isAdmin)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Community Forum",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (isAdmin) {
                OutlinedButton(
                    onClick = onOpenReports,
                    modifier = Modifier.testTag("forum_admin_reports_btn")
                ) {
                    Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (openReportsCount > 0) "Reports ($openReportsCount)" else "Reports")
                }
            }
            IconButton(
                onClick = onRefresh,
                enabled = !isLoading,
                modifier = Modifier.testTag("forum_refresh_btn")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh forum")
                }
            }
            if (isAdmin) {
                Box {
                    IconButton(
                        onClick = { showAdminMenu = true },
                        enabled = !isUpdatingLock,
                        modifier = Modifier.testTag("forum_admin_menu_btn")
                    ) {
                        if (isUpdatingLock) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Forum options")
                        }
                    }
                    DropdownMenu(
                        expanded = showAdminMenu,
                        onDismissRequest = { showAdminMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(if (isLocked) "Unlock forum" else "Lock forum")
                                    Switch(
                                        checked = isLocked,
                                        onCheckedChange = null
                                    )
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isLocked) Icons.Filled.LockOpen else Icons.Filled.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                showAdminMenu = false
                                if (isLocked) onUnlockForum() else onRequestLockForum()
                            },
                            modifier = Modifier.testTag("forum_lock_toggle_menu_item")
                        )
                    }
                }
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(categories) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { onSelectCategory(cat) },
                    label = { Text(cat) },
                    modifier = Modifier.testTag("forum_cat_${cat.lowercase()}")
                )
            }
        }
        if (canStartTopic) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(
                    onClick = onNewPost,
                    modifier = Modifier.testTag("forum_new_post_inline_btn")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Start a topic", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun ForumLoadingCard() {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("forum_loading_state"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
            Text(
                "Loading community discussions...",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ForumErrorCard(
    message: String,
    onRetry: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("forum_error_state"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                textAlign = TextAlign.Center
            )
            OutlinedButton(
                onClick = onRetry,
                modifier = Modifier.testTag("forum_retry_btn")
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Retry")
            }
        }
    }
}

@Composable
fun ForumEmptyCard(
    category: String,
    canPost: Boolean,
    onNewPost: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("forum_empty_state"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Forum,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                modifier = Modifier.size(34.dp)
            )
            Text(
                text = if (category == "All") "No forum posts yet" else "No posts in $category yet",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Be the first to share a question, tip, or update with the community.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (canPost) {
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onNewPost,
                    modifier = Modifier.testTag("forum_empty_post_btn")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Create Post")
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ForumTopicCard(
    topic: ForumTopic,
    currentUserId: String,
    currentUserAvatarUrl: String?,
    currentUserName: String,
    isAdmin: Boolean,
    canWrite: Boolean,
    isSubmitting: Boolean,
    onLike: () -> Unit,
    onReply: (String) -> Unit,
    onEditPost: () -> Unit,
    onDeletePost: () -> Unit,
    onTogglePin: () -> Unit,
    onReportPost: () -> Unit,
    onEditReply: (ForumReply) -> Unit,
    onDeleteReply: (ForumReply) -> Unit,
    onReportReply: (ForumReply) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val inputFocusRequester = remember { FocusRequester() }
    val composerBringIntoView = remember { BringIntoViewRequester() }
    val coroutineScope = rememberCoroutineScope()
    val imeBottomPx = WindowInsets.ime.getBottom(LocalDensity.current)
    var isComposerFocused by remember(topic.id) { mutableStateOf(false) }
    var messageText by remember(topic.id) { mutableStateOf("") }
    var showPostReplyMenu by remember(topic.id) { mutableStateOf(false) }
    var activeReplyTarget by remember(topic.id) { mutableStateOf<ForumReplyTarget?>(null) }
    var openReplyMenuId by remember(topic.id) { mutableStateOf<String?>(null) }
    val isOwner = currentUserId.isNotBlank() && topic.userId == currentUserId
    val canDelete = isOwner || isAdmin

    LaunchedEffect(canWrite) {
        if (!canWrite) {
            showPostReplyMenu = false
            openReplyMenuId = null
            activeReplyTarget = null
            isComposerFocused = false
        }
    }

    LaunchedEffect(isComposerFocused, imeBottomPx, messageText.length, activeReplyTarget) {
        if (isComposerFocused && canWrite) {
            delay(80L)
            composerBringIntoView.bringIntoView()
        }
    }

    fun submitComposer() {
        if (!canWrite) return
        val clean = messageText.trim()
        if (clean.length < ForumLimits.REPLY_MIN || isSubmitting) return
        val target = activeReplyTarget
        val payload = if (target != null) formatQuotedReply(target, clean) else clean
        onReply(payload)
        messageText = ""
        activeReplyTarget = null
    }

    Card(
        modifier = Modifier.fillMaxWidth().testTag("forum_post_${topic.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .combinedClickable(
                            onClick = {},
                            onLongClick = if (canWrite) {
                                {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    showPostReplyMenu = true
                                }
                            } else null
                        ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ForumAvatar(
                            name = topic.author,
                            avatarUrl = if (isOwner) currentUserAvatarUrl else null,
                            size = 38.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = topic.author,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (topic.isEdited) "${topic.createdAt} • edited" else topic.createdAt,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (topic.isPinned) {
                            Icon(
                                imageVector = Icons.Filled.PushPin,
                                contentDescription = "Pinned",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                            Text(
                                text = topic.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Text(topic.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    LinkifiedText(
                        text = topic.body,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (canWrite) {
                    DropdownMenu(
                        expanded = showPostReplyMenu,
                        onDismissRequest = { showPostReplyMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Reply") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Reply,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                showPostReplyMenu = false
                                activeReplyTarget = ForumReplyTarget(
                                    author = topic.author,
                                    snippet = buildQuoteSnippet(topic.body.ifBlank { topic.title })
                                )
                                runCatching { inputFocusRequester.requestFocus() }
                                coroutineScope.launch {
                                    delay(120L)
                                    composerBringIntoView.bringIntoView()
                                }
                            },
                            modifier = Modifier.testTag("forum_post_reply_action_${topic.id}")
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${topic.replies.size} ${if (topic.replies.size == 1) "message" else "messages"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                if (isAdmin) {
                    IconButton(
                        onClick = onTogglePin,
                        enabled = !isSubmitting,
                        modifier = Modifier.testTag("forum_pin_btn_${topic.id}")
                    ) {
                        Icon(
                            imageVector = if (topic.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = if (topic.isPinned) "Unpin post" else "Pin post",
                            tint = if (topic.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (isOwner && canWrite) {
                    IconButton(
                        onClick = onEditPost,
                        enabled = !isSubmitting,
                        modifier = Modifier.testTag("forum_edit_post_btn_${topic.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Edit post",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (canDelete) {
                    IconButton(
                        onClick = onDeletePost,
                        enabled = !isSubmitting,
                        modifier = Modifier.testTag("forum_delete_post_btn_${topic.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Delete post",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (!isOwner) {
                    IconButton(
                        onClick = onReportPost,
                        enabled = !isSubmitting,
                        modifier = Modifier.testTag("forum_report_post_btn_${topic.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Flag,
                            contentDescription = "Report post",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onLike,
                    enabled = !isSubmitting,
                    modifier = Modifier.testTag("forum_like_btn_${topic.id}")
                ) {
                    Icon(
                        imageVector = if (topic.likedByMe) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = if (topic.likedByMe) "Unlike post" else "Like post",
                        tint = if (topic.likedByMe) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text("${topic.likes}", style = MaterialTheme.typography.labelMedium)
            }

            topic.replies.forEach { reply ->
                val isReplyOwner = currentUserId.isNotBlank() && reply.userId == currentUserId
                val canDeleteReply = isReplyOwner || isAdmin
                val parsed = remember(reply.body) { parseQuotedReply(reply.body) }
                val bubbleColor = if (isReplyOwner) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                }
                val bubbleShape = if (isReplyOwner) {
                    RoundedCornerShape(topStart = 14.dp, topEnd = 4.dp, bottomStart = 14.dp, bottomEnd = 14.dp)
                } else {
                    RoundedCornerShape(topStart = 4.dp, topEnd = 14.dp, bottomStart = 14.dp, bottomEnd = 14.dp)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!isReplyOwner) {
                        ForumAvatar(name = reply.author, avatarUrl = null, size = 28.dp)
                    } else {
                        Spacer(Modifier.width(12.dp))
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = bubbleShape,
                            color = bubbleColor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(bubbleShape)
                                .combinedClickable(
                                    onClick = {},
                                    onLongClick = if (canWrite) {
                                        {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            openReplyMenuId = reply.id
                                        }
                                    } else null
                                )
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "${reply.author} • ${if (reply.isEdited) "${reply.createdAt} (edited)" else reply.createdAt}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isReplyOwner) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isReplyOwner && canWrite) {
                                        IconButton(onClick = { onEditReply(reply) }, enabled = !isSubmitting) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Edit reply", modifier = Modifier.size(15.dp))
                                        }
                                    }
                                    if (canDeleteReply) {
                                        IconButton(onClick = { onDeleteReply(reply) }, enabled = !isSubmitting) {
                                            Icon(
                                                Icons.Filled.Delete,
                                                contentDescription = "Delete reply",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                    if (!isReplyOwner) {
                                        IconButton(onClick = { onReportReply(reply) }, enabled = !isSubmitting) {
                                            Icon(Icons.Filled.Flag, contentDescription = "Report reply", modifier = Modifier.size(15.dp))
                                        }
                                    }
                                }
                                if (!parsed.quoteAuthor.isNullOrBlank() && !parsed.quoteSnippet.isNullOrBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                                        modifier = Modifier.fillMaxWidth().padding(end = 6.dp)
                                    ) {
                                        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                                            Box(
                                                modifier = Modifier
                                                    .width(3.dp)
                                                    .fillMaxHeight()
                                                    .background(MaterialTheme.colorScheme.primary)
                                            )
                                            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                                                Text(
                                                    text = parsed.quoteAuthor,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = parsed.quoteSnippet,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                                LinkifiedText(
                                    text = parsed.messageBody,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isReplyOwner) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(end = 6.dp)
                                )
                            }
                        }

                        if (canWrite) {
                            DropdownMenu(
                                expanded = openReplyMenuId == reply.id,
                                onDismissRequest = { openReplyMenuId = null }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Reply") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Reply,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        openReplyMenuId = null
                                        activeReplyTarget = ForumReplyTarget(
                                            author = reply.author,
                                            snippet = buildQuoteSnippet(parsed.messageBody)
                                        )
                                        runCatching { inputFocusRequester.requestFocus() }
                                        coroutineScope.launch {
                                            delay(120L)
                                            composerBringIntoView.bringIntoView()
                                        }
                                    }
                                )
                            }
                        }
                    }
                    if (isReplyOwner) {
                        ForumAvatar(name = reply.author, avatarUrl = currentUserAvatarUrl, size = 28.dp)
                    }
                }
            }

            if (canWrite) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(composerBringIntoView),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    activeReplyTarget?.let { target ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            modifier = Modifier.fillMaxWidth().padding(start = 40.dp).testTag("forum_reply_preview_${topic.id}")
                        ) {
                            Row(
                                modifier = Modifier.height(IntrinsicSize.Min),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .fillMaxHeight()
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                Column(modifier = Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 6.dp)) {
                                    Text(
                                        text = "Replying to ${target.author}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = target.snippet,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { activeReplyTarget = null },
                                    modifier = Modifier.testTag("forum_cancel_reply_btn_${topic.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Cancel reply",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ForumAvatar(
                            name = currentUserName,
                            avatarUrl = currentUserAvatarUrl,
                            size = 32.dp,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                        OutlinedTextField(
                            value = messageText,
                            onValueChange = { if (it.length <= ForumLimits.REPLY_MAX) messageText = it },
                            placeholder = {
                                Text(if (activeReplyTarget != null) "Write a reply..." else "Write a message...")
                            },
                            supportingText = {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    Text("${messageText.length}/${ForumLimits.REPLY_MAX}", style = MaterialTheme.typography.labelSmall)
                                }
                            },
                            maxLines = 4,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { submitComposer() }),
                            trailingIcon = {
                                IconButton(
                                    enabled = messageText.trim().length >= ForumLimits.REPLY_MIN && !isSubmitting,
                                    onClick = { submitComposer() },
                                    modifier = Modifier.testTag("forum_send_reply_btn_${topic.id}")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send message", modifier = Modifier.size(18.dp))
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(inputFocusRequester)
                                .onFocusChanged { focusState ->
                                    isComposerFocused = focusState.isFocused
                                }
                                .testTag("forum_reply_input_${topic.id}"),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ForumPostEditorDialog(
    isEditing: Boolean,
    initialTitle: String = "",
    initialCategory: String = "Integrations",
    initialBody: String = "",
    isAdmin: Boolean,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (title: String, category: String, body: String) -> Unit
) {
    val allowedCategories = remember(isAdmin, initialCategory) {
        if (isAdmin) listOf("Announcements", "Integrations", "Troubleshooting", "General")
        else listOf("Integrations", "Troubleshooting", "General")
    }
    var title by remember { mutableStateOf(initialTitle) }
    var body by remember { mutableStateOf(initialBody) }
    var category by remember {
        mutableStateOf(
            if (initialCategory in allowedCategories) initialCategory else "Integrations"
        )
    }
    val valid = title.trim().length in ForumLimits.TITLE_MIN..ForumLimits.TITLE_MAX &&
        body.trim().length in ForumLimits.BODY_MIN..ForumLimits.BODY_MAX

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = { Text(if (isEditing) "Edit Forum Post" else "New Forum Topic") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= ForumLimits.TITLE_MAX) title = it },
                    label = { Text("Title") },
                    supportingText = { Text("${title.length}/${ForumLimits.TITLE_MAX}") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("forum_post_title_input")
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(allowedCategories) { c ->
                        FilterChip(
                            selected = category == c,
                            onClick = { category = c },
                            label = { Text(c) }
                        )
                    }
                }
                OutlinedTextField(
                    value = body,
                    onValueChange = { if (it.length <= ForumLimits.BODY_MAX) body = it },
                    label = { Text("Message") },
                    supportingText = { Text("${body.length}/${ForumLimits.BODY_MAX}") },
                    minLines = 3,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth().testTag("forum_post_body_input")
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Cancel") }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(title.trim(), category, body.trim()) },
                enabled = valid && !isSubmitting,
                modifier = Modifier.testTag("forum_post_submit_btn")
            ) {
                Text(if (isEditing) "Save Changes" else "Publish")
            }
        }
    )
}

@Composable
fun ForumEditReplyDialog(
    initialBody: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var body by remember { mutableStateOf(initialBody) }
    val valid = body.trim().length in ForumLimits.REPLY_MIN..ForumLimits.REPLY_MAX
    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = { Text("Edit Reply") },
        text = {
            OutlinedTextField(
                value = body,
                onValueChange = { if (it.length <= ForumLimits.REPLY_MAX) body = it },
                label = { Text("Reply") },
                supportingText = { Text("${body.length}/${ForumLimits.REPLY_MAX}") },
                minLines = 2,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth().testTag("forum_edit_reply_input")
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Cancel") }
        },
        confirmButton = {
            Button(
                onClick = { onSave(body.trim()) },
                enabled = valid && !isSubmitting,
                modifier = Modifier.testTag("forum_edit_reply_save_btn")
            ) {
                Text("Save")
            }
        }
    )
}

@Composable
fun ForumReportDialog(
    targetLabel: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    val presets = listOf("Spam or scam", "Abusive content", "Misleading info", "Off-topic")
    var reason by remember { mutableStateOf("") }
    val valid = reason.trim().length in ForumLimits.REPORT_MIN..ForumLimits.REPORT_MAX

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = { Text("Report $targetLabel") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Tell the admin why this should be reviewed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(presets) { preset ->
                        FilterChip(
                            selected = reason == preset,
                            onClick = { reason = preset },
                            label = { Text(preset) }
                        )
                    }
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { if (it.length <= ForumLimits.REPORT_MAX) reason = it },
                    label = { Text("Reason") },
                    supportingText = { Text("${reason.length}/${ForumLimits.REPORT_MAX}") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth().testTag("forum_report_reason_input")
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Cancel") }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(reason.trim()) },
                enabled = valid && !isSubmitting,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("forum_report_submit_btn")
            ) {
                Text("Submit Report")
            }
        }
    )
}

@Composable
fun ForumReportsReviewDialog(
    reports: List<ForumReport>,
    isLoading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onUpdateStatus: (reportId: String, status: String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Moderation Reports") },
        text = {
            Box(modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                when {
                    isLoading -> {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalArrangement = Arrangement.Center
                        ) { CircularProgressIndicator(modifier = Modifier.size(24.dp)) }
                    }
                    !error.isNullOrBlank() -> {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(onClick = onRetry) { Text("Retry") }
                        }
                    }
                    reports.isEmpty() -> {
                        Text(
                            "No reports to review.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                    else -> {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(reports, key = { it.id }) { report ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                "${report.targetType.replaceFirstChar { it.uppercase() }} • ${report.status.uppercase()}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(report.createdAt, style = MaterialTheme.typography.labelSmall)
                                        }
                                        Text(report.reason, style = MaterialTheme.typography.bodySmall)
                                        if (report.status == "open") {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                TextButton(onClick = { onUpdateStatus(report.id, "reviewed") }) {
                                                    Text("Mark Reviewed")
                                                }
                                                TextButton(onClick = { onUpdateStatus(report.id, "dismissed") }) {
                                                    Text("Dismiss")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
