package com.example.data.remote

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class RemoteForumReply(
    val id: String,
    val postId: String,
    val userId: String,
    val authorName: String,
    val body: String,
    val createdAtIso: String,
    val updatedAtIso: String?
)

data class RemoteForumPost(
    val id: String,
    val userId: String,
    val authorName: String,
    val title: String,
    val category: String,
    val body: String,
    val isPinned: Boolean,
    val createdAtIso: String,
    val updatedAtIso: String?
)

data class RemoteForumLike(
    val postId: String,
    val userId: String
)

data class RemoteForumReport(
    val id: String,
    val targetType: String,
    val postId: String,
    val replyId: String?,
    val reason: String,
    val status: String,
    val createdAtIso: String
)

data class RemoteForumSettings(
    val isLocked: Boolean,
    val lockedMessage: String
)

/**
 * Supabase REST gateway client for the Community Forum.
 * Does not send user_id or author_name on inserts: database triggers set them from auth.uid().
 */
object ForumService {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    const val TABLE_NOT_READY_MESSAGE =
        "Forum database tables are not set up yet. Run the forum SQL script in Supabase to enable posts, replies, likes, and reports."

    const val DEFAULT_FORUM_LOCKED_MESSAGE = "The forum is locked. Only admins can post."
    const val LOCKED_MESSAGE_MAX_LENGTH = 200

    fun isForumLockedError(message: String?): Boolean =
        message?.contains("the forum is locked", ignoreCase = true) == true

    private fun isMissingTableError(code: Int, rawBody: String): Boolean {
        val lower = rawBody.lowercase()
        return code == 404 ||
            lower.contains("42p01") ||
            lower.contains("pgrst205") ||
            lower.contains("could not find the table") ||
            (lower.contains("relation") && lower.contains("does not exist"))
    }

    private fun extractMessage(rawBody: String, code: Int, fallback: String): String {
        if (isMissingTableError(code, rawBody)) return TABLE_NOT_READY_MESSAGE
        val obj = runCatching { json.parseToJsonElement(rawBody) as? JsonObject }.getOrNull()
        val msg = obj?.let { o ->
            listOf("message", "msg", "error_description", "details", "error")
                .firstNotNullOfOrNull { key ->
                    (o[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }
                }
        }
        val lower = msg.orEmpty().lowercase()
        return when {
            code == 401 -> "Please sign in to access the Community Forum."
            code == 403 || lower.contains("42501") || lower.contains("row-level security") || lower.contains("permission denied") ->
                msg ?: "You do not have permission to perform this action."
            code == 409 || lower.contains("23505") || lower.contains("duplicate") ->
                "You have already performed this action."
            lower.contains("23514") || lower.contains("check constraint") ->
                "Please check your message length and category."
            !msg.isNullOrBlank() -> msg
            code in 500..599 -> "Server is temporarily unavailable. Please try again."
            else -> fallback
        }
    }

    private fun parseArray(raw: String): JsonArray? =
        runCatching { json.parseToJsonElement(raw) as? JsonArray }.getOrNull()

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()

    private fun safeAuthorName(raw: String): String {
        val clean = raw.trim()
        if (clean.isBlank() || clean.contains("@")) return "Member"
        val digits = clean.filter(Char::isDigit)
        if (clean.all { it.isDigit() || it in "+-() " } && digits.length >= 7) return "Member"
        return clean.take(80)
    }

    suspend fun checkIsAdmin(userId: String): Boolean {
        val cleanId = userId.trim()
        if (cleanId.isBlank()) return false
        val resp = runCatching {
            SupabaseService.gw(
                path = "/rest/v1/forum_admins",
                method = "GET",
                query = mapOf(
                    "select" to "user_id",
                    "user_id" to "eq.$cleanId",
                    "limit" to "1"
                )
            )
        }.getOrNull()
        if (resp != null && resp.isSuccessful) {
            val arr = parseArray(resp.body)
            if (arr != null) return arr.isNotEmpty()
        }
        val rpcResp = runCatching {
            SupabaseService.gw(
                path = "/rest/v1/rpc/is_forum_admin",
                method = "POST",
                body = buildJsonObject {}
            )
        }.getOrNull() ?: return false
        if (!rpcResp.isSuccessful) return false
        return runCatching {
            (json.parseToJsonElement(rpcResp.body) as? JsonPrimitive)?.booleanOrNull == true
        }.getOrDefault(false)
    }

    suspend fun fetchPosts(): Result<List<RemoteForumPost>> = runCatching {
        val resp = SupabaseService.gw(
            path = "/rest/v1/forum_posts",
            method = "GET",
            query = mapOf(
                "select" to "id,user_id,author_name,title,category,body,is_pinned,created_at,updated_at",
                "order" to "is_pinned.desc,created_at.desc",
                "limit" to "200"
            )
        )
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, extractMessage(resp.body, resp.code, "Could not load forum posts."))
        }
        val arr = parseArray(resp.body) ?: return@runCatching emptyList()
        arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val id = obj.str("id")
            if (id.isBlank()) return@mapNotNull null
            RemoteForumPost(
                id = id,
                userId = obj.str("user_id"),
                authorName = safeAuthorName(obj.str("author_name")),
                title = obj.str("title"),
                category = obj.str("category").ifBlank { "General" },
                body = obj.str("body"),
                isPinned = (obj["is_pinned"] as? JsonPrimitive)?.booleanOrNull ?: false,
                createdAtIso = obj.str("created_at"),
                updatedAtIso = obj.str("updated_at").ifBlank { null }
            )
        }
    }

    suspend fun fetchReplies(): Result<List<RemoteForumReply>> = runCatching {
        val resp = SupabaseService.gw(
            path = "/rest/v1/forum_replies",
            method = "GET",
            query = mapOf(
                "select" to "id,post_id,user_id,author_name,body,created_at,updated_at",
                "order" to "created_at.asc",
                "limit" to "1000"
            )
        )
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, extractMessage(resp.body, resp.code, "Could not load replies."))
        }
        val arr = parseArray(resp.body) ?: return@runCatching emptyList()
        arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val id = obj.str("id")
            if (id.isBlank()) return@mapNotNull null
            RemoteForumReply(
                id = id,
                postId = obj.str("post_id"),
                userId = obj.str("user_id"),
                authorName = safeAuthorName(obj.str("author_name")),
                body = obj.str("body"),
                createdAtIso = obj.str("created_at"),
                updatedAtIso = obj.str("updated_at").ifBlank { null }
            )
        }
    }

    suspend fun fetchLikes(): Result<List<RemoteForumLike>> = runCatching {
        val resp = SupabaseService.gw(
            path = "/rest/v1/forum_likes",
            method = "GET",
            query = mapOf(
                "select" to "post_id,user_id",
                "limit" to "5000"
            )
        )
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, extractMessage(resp.body, resp.code, "Could not load likes."))
        }
        val arr = parseArray(resp.body) ?: return@runCatching emptyList()
        arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val postId = obj.str("post_id")
            val userId = obj.str("user_id")
            if (postId.isBlank() || userId.isBlank()) return@mapNotNull null
            RemoteForumLike(postId = postId, userId = userId)
        }
    }

    suspend fun createPost(title: String, category: String, body: String): Result<Unit> = runCatching {
        // user_id and author_name are intentionally omitted; DB trigger sets them from auth.uid().
        val resp = SupabaseService.gw(
            path = "/rest/v1/forum_posts",
            method = "POST",
            prefer = "return=representation",
            body = buildJsonObject {
                put("title", title.trim())
                put("category", category)
                put("body", body.trim())
            }
        )
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, extractMessage(resp.body, resp.code, "Could not publish post."))
        }
    }

    suspend fun updatePost(postId: String, title: String, category: String, body: String): Result<Unit> = runCatching {
        val resp = SupabaseService.gw(
            path = "/rest/v1/forum_posts",
            method = "PATCH",
            query = mapOf("id" to "eq.$postId"),
            prefer = "return=representation",
            body = buildJsonObject {
                put("title", title.trim())
                put("category", category)
                put("body", body.trim())
            }
        )
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, extractMessage(resp.body, resp.code, "Could not update post."))
        }
        val rows = parseArray(resp.body)
        if (rows != null && rows.isEmpty()) {
            throw GatewayException(403, "You can only edit your own posts.")
        }
    }

    suspend fun deletePost(postId: String): Result<Unit> = runCatching {
        val resp = SupabaseService.gw(
            path = "/rest/v1/forum_posts",
            method = "DELETE",
            query = mapOf("id" to "eq.$postId"),
            prefer = "return=representation"
        )
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, extractMessage(resp.body, resp.code, "Could not delete post."))
        }
        val rows = parseArray(resp.body)
        if (rows != null && rows.isEmpty()) {
            throw GatewayException(403, "You do not have permission to delete this post.")
        }
    }

    suspend fun setPostPinned(postId: String, pinned: Boolean): Result<Unit> = runCatching {
        val resp = SupabaseService.gw(
            path = "/rest/v1/forum_posts",
            method = "PATCH",
            query = mapOf("id" to "eq.$postId"),
            prefer = "return=representation",
            body = buildJsonObject { put("is_pinned", pinned) }
        )
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, extractMessage(resp.body, resp.code, "Only an admin can pin or unpin posts."))
        }
        val rows = parseArray(resp.body)
        if (rows != null && rows.isEmpty()) {
            throw GatewayException(403, "Only an admin can pin or unpin posts.")
        }
    }

    suspend fun createReply(postId: String, body: String): Result<Unit> = runCatching {
        // user_id and author_name are intentionally omitted; DB trigger sets them from auth.uid().
        val resp = SupabaseService.gw(
            path = "/rest/v1/forum_replies",
            method = "POST",
            prefer = "return=representation",
            body = buildJsonObject {
                put("post_id", postId)
                put("body", body.trim())
            }
        )
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, extractMessage(resp.body, resp.code, "Could not post reply."))
        }
    }

    suspend fun updateReply(replyId: String, body: String): Result<Unit> = runCatching {
        val resp = SupabaseService.gw(
            path = "/rest/v1/forum_replies",
            method = "PATCH",
            query = mapOf("id" to "eq.$replyId"),
            prefer = "return=representation",
            body = buildJsonObject { put("body", body.trim()) }
        )
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, extractMessage(resp.body, resp.code, "Could not update reply."))
        }
        val rows = parseArray(resp.body)
        if (rows != null && rows.isEmpty()) {
            throw GatewayException(403, "You can only edit your own replies.")
        }
    }

    suspend fun deleteReply(replyId: String): Result<Unit> = runCatching {
        val resp = SupabaseService.gw(
            path = "/rest/v1/forum_replies",
            method = "DELETE",
            query = mapOf("id" to "eq.$replyId"),
            prefer = "return=representation"
        )
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, extractMessage(resp.body, resp.code, "Could not delete reply."))
        }
        val rows = parseArray(resp.body)
        if (rows != null && rows.isEmpty()) {
            throw GatewayException(403, "You do not have permission to delete this reply.")
        }
    }

    suspend fun addLike(postId: String): Result<Unit> = runCatching {
        val resp = SupabaseService.gw(
            path = "/rest/v1/forum_likes",
            method = "POST",
            prefer = "return=minimal",
            body = buildJsonObject { put("post_id", postId) }
        )
        // 409/23505 means already liked by this user — treat as idempotent success.
        if (!resp.isSuccessful && resp.code != 409 && !resp.body.contains("23505")) {
            throw GatewayException(resp.code, extractMessage(resp.body, resp.code, "Could not like post."))
        }
    }

    suspend fun removeLike(postId: String, userId: String): Result<Unit> = runCatching {
        val resp = SupabaseService.gw(
            path = "/rest/v1/forum_likes",
            method = "DELETE",
            query = mapOf(
                "post_id" to "eq.$postId",
                "user_id" to "eq.$userId"
            )
        )
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, extractMessage(resp.body, resp.code, "Could not remove like."))
        }
    }

    suspend fun submitReport(
        targetType: String,
        postId: String,
        replyId: String?,
        reason: String
    ): Result<Unit> = runCatching {
        val resp = SupabaseService.gw(
            path = "/rest/v1/forum_reports",
            method = "POST",
            prefer = "return=minimal",
            body = buildJsonObject {
                put("target_type", targetType)
                put("post_id", postId)
                if (!replyId.isNullOrBlank()) {
                    put("reply_id", replyId)
                }
                put("reason", reason.trim())
            }
        )
        if (!resp.isSuccessful) {
            if (resp.code == 409 || resp.body.contains("23505")) {
                throw GatewayException(409, "You already reported this item.")
            }
            throw GatewayException(resp.code, extractMessage(resp.body, resp.code, "Could not submit report."))
        }
    }

    suspend fun fetchReports(): Result<List<RemoteForumReport>> = runCatching {
        val resp = SupabaseService.gw(
            path = "/rest/v1/forum_reports",
            method = "GET",
            query = mapOf(
                "select" to "id,target_type,post_id,reply_id,reason,status,created_at",
                "order" to "created_at.desc",
                "limit" to "200"
            )
        )
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, extractMessage(resp.body, resp.code, "Could not load reports."))
        }
        val arr = parseArray(resp.body) ?: return@runCatching emptyList()
        arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val id = obj.str("id")
            if (id.isBlank()) return@mapNotNull null
            RemoteForumReport(
                id = id,
                targetType = obj.str("target_type"),
                postId = obj.str("post_id"),
                replyId = obj.str("reply_id").ifBlank { null },
                reason = obj.str("reason"),
                status = obj.str("status").ifBlank { "open" },
                createdAtIso = obj.str("created_at")
            )
        }
    }

    suspend fun updateReportStatus(reportId: String, status: String): Result<Unit> = runCatching {
        val resp = SupabaseService.gw(
            path = "/rest/v1/forum_reports",
            method = "PATCH",
            query = mapOf("id" to "eq.$reportId"),
            prefer = "return=representation",
            body = buildJsonObject { put("status", status) }
        )
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, extractMessage(resp.body, resp.code, "Could not update report status."))
        }
        val rows = parseArray(resp.body)
        if (rows != null && rows.isEmpty()) {
            throw GatewayException(403, "Only an admin can update report status.")
        }
    }

    suspend fun fetchForumSettings(): Result<RemoteForumSettings> = runCatching {
        val resp = SupabaseService.gw(
            path = "/rest/v1/forum_settings",
            method = "GET",
            query = mapOf(
                "id" to "eq.true",
                "select" to "is_locked,locked_message"
            )
        )
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, extractMessage(resp.body, resp.code, "Could not load forum lock status."))
        }
        val rows = parseArray(resp.body)
        val obj = rows?.firstOrNull() as? JsonObject
        val isLocked = (obj?.get("is_locked") as? JsonPrimitive)?.booleanOrNull ?: false
        val lockedMessage = (obj?.get("locked_message") as? JsonPrimitive)
            ?.contentOrNull
            ?.trim()
            .orEmpty()
            .take(LOCKED_MESSAGE_MAX_LENGTH)
        RemoteForumSettings(isLocked = isLocked, lockedMessage = lockedMessage)
    }

    suspend fun updateForumSettings(isLocked: Boolean, lockedMessage: String): Result<RemoteForumSettings> = runCatching {
        val cleanMessage = if (isLocked) lockedMessage.trim().take(LOCKED_MESSAGE_MAX_LENGTH) else ""
        val payload = buildJsonObject {
            put("is_locked", isLocked)
            if (cleanMessage.isBlank()) {
                put("locked_message", JsonNull)
            } else {
                put("locked_message", cleanMessage)
            }
        }
        val resp = SupabaseService.gw(
            path = "/rest/v1/forum_settings",
            method = "PATCH",
            query = mapOf("id" to "eq.true"),
            prefer = "return=representation",
            body = payload
        )
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, extractMessage(resp.body, resp.code, "Only an admin can change the forum lock."))
        }
        val rows = parseArray(resp.body)
        if (rows != null && rows.isEmpty()) {
            throw GatewayException(403, "Only an admin can change the forum lock.")
        }
        val updated = rows?.firstOrNull() as? JsonObject
        RemoteForumSettings(
            isLocked = (updated?.get("is_locked") as? JsonPrimitive)?.booleanOrNull ?: isLocked,
            lockedMessage = (updated?.get("locked_message") as? JsonPrimitive)
                ?.contentOrNull
                ?.trim()
                .orEmpty()
                .take(LOCKED_MESSAGE_MAX_LENGTH)
        )
    }

    fun formatTimestamp(iso: String): String {
        if (iso.isBlank()) return ""
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSSSSXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'"
        )
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.parse(iso)
            }.getOrNull()
            if (parsed != null) {
                val diffMs = System.currentTimeMillis() - parsed.time
                val mins = diffMs / 60_000L
                return when {
                    mins < 1 -> "Just now"
                    mins < 60 -> "${mins}m ago"
                    mins < 1440 -> "${mins / 60}h ago"
                    mins < 10_080 -> "${mins / 1440}d ago"
                    else -> SimpleDateFormat("MMM d, yyyy", Locale.US).format(parsed)
                }
            }
        }
        return iso.take(10)
    }
}
