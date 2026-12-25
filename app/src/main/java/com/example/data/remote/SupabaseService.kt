package com.example.data.remote

import android.util.Log
import com.example.BuildConfig
import com.example.data.local.TransactionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

@Serializable
data class RemoteVtuPrice(
    val id: String = "",
    @SerialName("service_type") val serviceType: String = "",
    @SerialName("service_id") val serviceId: String = "",
    val plan: String? = null,
    val name: String? = null,
    val network: String = "",
    val category: String = "",
    @SerialName("size_label") val sizeLabel: String = "",
    val validity: String = "",
    val description: String = "",
    val price: Double? = null,
    @SerialName("cashback_percent") val cashbackPercent: Double? = null,
    @SerialName("min_amount") val minAmount: Double? = null,
    val active: Boolean = true
)

@Serializable
data class RemoteTransaction(
    val id: String = "",
    @SerialName("user_id") val userId: String = "",
    val reference: String = "",
    @SerialName("service_type") val serviceType: String = "",
    val provider: String = "",
    val recipient: String = "",
    val amount: Double = 0.0,
    @SerialName("discount_or_cashback") val discountOrCashback: Double = 0.0,
    val status: String = "SUCCESS",
    @SerialName("token_or_details") val tokenOrDetails: String? = null,
    @SerialName("customer_name") val customerName: String? = null,
    val title: String = "",
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
data class RemoteProfile(
    val id: String = "",
    val email: String = "",
    @SerialName("full_name") val fullName: String? = null,
    val phone: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    val nin: String? = null,
    @SerialName("nin_verified") val ninVerified: Boolean = false,
    @SerialName("wallet_balance") val walletBalance: Double = 0.0,
    @SerialName("cashback_balance") val cashbackBalance: Double = 0.0,
    @kotlinx.serialization.Transient val permanentAccountBank: String? = null,
    @kotlinx.serialization.Transient val permanentAccountName: String? = null
)

@Serializable
data class RemoteUserRow(
    val id: String = "",
    val email: String = "",
    @SerialName("full_name") val fullName: String? = null,
    val phone: String? = null,
    @SerialName("wallet_balance") val walletBalance: Double = 0.0,
    @SerialName("cashback_balance") val cashbackBalance: Double = 0.0,
    @SerialName("transaction_pin") val transactionPin: String? = null,
    @SerialName("permanent_account_number") val permanentAccountNumber: String? = null,
    @SerialName("permanent_account_bank") val permanentAccountBank: String? = null,
    @SerialName("permanent_account_name") val permanentAccountName: String? = null,
    @SerialName("va_status") val vaStatus: String? = null,
    @SerialName("nin_verified") val ninVerified: Boolean = false,
    @SerialName("va_started_at") val vaStartedAt: String? = null,
    @kotlinx.serialization.Transient val transactionHistory: List<TransactionEntity> = emptyList()
)

@Serializable
data class RemoteVirtualAccount(
    @SerialName("user_id") val userId: String = "",
    @SerialName("bank_name") val bankName: String = "",
    @SerialName("account_number") val accountNumber: String = "",
    @SerialName("account_name") val accountName: String = "",
    @SerialName("account_type") val accountType: String = "permanent",
    @SerialName("expires_at") val expiresAt: String? = null
)

data class VirtualAccountResult(
    val bankName: String,
    val accountNumber: String,
    val accountName: String,
    val hasExplicitAccountName: Boolean = false,
    val expiresAt: String? = null,
    val reference: String? = null,
    val errorMessage: String? = null
)

data class GatewayResponse(
    val code: Int,
    val body: String
) {
    val isSuccessful: Boolean get() = code in 200..299
}

data class AuthUserPayload(
    val id: String,
    val email: String,
    val fullName: String,
    val phone: String,
    val newEmailPending: String? = null,
    val emailChangeMessage: String? = null
)

data class AuthSessionPayload(
    val accessToken: String?,
    val refreshToken: String?,
    val user: AuthUserPayload?
)

class GatewayException(
    val statusCode: Int,
    override val message: String
) : IOException(message)

interface TokenStore {
    fun getAccessToken(): String?
    fun getRefreshToken(): String?
    fun saveTokens(accessToken: String, refreshToken: String?)
    fun clearTokens()
}

object EdgeFunctions {
    private const val BASE = "https://ogqvphevsfqquevqzvga.supabase.co/functions/v1"

    // Gateway target paths (passed in x-target-path header to swift-processor)
    const val CREATE_DYNAMIC_ACCOUNT = "/functions/v1/Create-Dynamic-Account"
    const val CREATE_PERMANENT_ACCOUNT = "/functions/v1/Create-Permanent-Account"
    const val DELETE_USER_ACCOUNT = "/functions/v1/delete-user-account"
    const val FLUTTERWAVE_WEBHOOK = "/functions/v1/Flutterwave--webhook"
    const val GENERATE_API_KEY = "/functions/v1/Generate-api-key"
    const val GSUBZ_VTU_SERVICES = "/functions/v1/Gsubz-VTU-Services"
    const val VTU_API = "/functions/v1/vtu-api"

    // Full endpoint URLs (Flutterwave--webhook is configured server-to-server in Flutterwave)
    const val CREATE_DYNAMIC_ACCOUNT_URL = "$BASE/Create-Dynamic-Account"
    const val CREATE_PERMANENT_ACCOUNT_URL = "$BASE/Create-Permanent-Account"
    const val DELETE_USER_ACCOUNT_URL = "$BASE/delete-user-account"
    const val FLUTTERWAVE_WEBHOOK_URL = "$BASE/Flutterwave--webhook"
    const val GENERATE_API_KEY_URL = "$BASE/Generate-api-key"
    const val GSUBZ_VTU_SERVICES_URL = "$BASE/Gsubz-VTU-Services"
    const val VTU_API_URL = "$BASE/vtu-api"
}

/**
 * Single gateway client for all Dr Data backend requests.
 * Routes every request exclusively through the Edge Function gateway (`x-target-path`),
 * sends NO `apikey` header, and attaches `Authorization: Bearer` only when authenticated.
 */
object SupabaseService {
    private const val TAG = "GatewayClient"
    const val GATEWAY_URL = "https://ogqvphevsfqquevqzvga.supabase.co/functions/v1/swift-processor"
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val refreshMutex = Mutex()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(35, TimeUnit.SECONDS)
            .build()
    }

    @Volatile
    private var tokenStore: TokenStore? = null

    fun attachTokenStore(store: TokenStore) {
        tokenStore = store
    }

    val isLiveConfigured: Boolean = true

    /**
     * Core gateway helper matching `gw(path, { method, body, query })`.
     */
    suspend fun gw(
        path: String,
        method: String = "GET",
        body: JsonElement? = null,
        query: Map<String, String> = emptyMap(),
        prefer: String? = null,
        bearerTokenOverride: String? = null,
        rawBytes: ByteArray? = null,
        contentType: String? = null,
        extraHeaders: Map<String, String> = emptyMap(),
        allowRefresh: Boolean = true,
        isRetry: Boolean = false
    ): GatewayResponse = withContext(Dispatchers.IO) {
        val normalizedPath = if (path.startsWith("/")) path else "/$path"
        val urlBuilder = GATEWAY_URL.toHttpUrl().newBuilder()
        query.forEach { (k, v) ->
            urlBuilder.addQueryParameter(k, v)
        }
        val targetUrl = urlBuilder.build()

        val requestBuilder = Request.Builder()
            .url(targetUrl)
            .header("x-target-path", normalizedPath)

        // Attach Authorization only when logged in or when an explicit override token is provided.
        // Never send an apikey header.
        val token = bearerTokenOverride ?: tokenStore?.getAccessToken()?.takeIf { it.isNotBlank() }
        if (!token.isNullOrBlank()) {
            requestBuilder.header("Authorization", "Bearer $token")
        }

        if (!prefer.isNullOrBlank()) {
            requestBuilder.header("Prefer", prefer)
        }
        extraHeaders.forEach { (k, v) ->
            if (k.isNotBlank() && v.isNotBlank()) {
                requestBuilder.header(k, v)
            }
        }

        val upperMethod = method.uppercase()
        val requestBody = when {
            rawBytes != null -> rawBytes.toRequestBody((contentType ?: "application/octet-stream").toMediaType())
            body != null -> body.toString().toRequestBody(JSON_MEDIA_TYPE)
            upperMethod == "POST" || upperMethod == "PUT" || upperMethod == "PATCH" -> {
                "{}".toRequestBody(JSON_MEDIA_TYPE)
            }
            else -> null
        }

        if (rawBytes == null && body != null) {
            requestBuilder.header("Content-Type", "application/json")
        } else if (rawBytes != null && !contentType.isNullOrBlank()) {
            requestBuilder.header("Content-Type", contentType)
        }

        requestBuilder.method(upperMethod, requestBody)

        val response = httpClient.newCall(requestBuilder.build()).execute().use { resp ->
            GatewayResponse(resp.code, resp.body?.string().orEmpty())
        }

        val isAuthTokenCall = normalizedPath.startsWith("/auth/v1/token")
        if (
            response.code == 401 &&
            allowRefresh &&
            !isRetry &&
            bearerTokenOverride == null &&
            !isAuthTokenCall &&
            !tokenStore?.getRefreshToken().isNullOrBlank()
        ) {
            val refreshed = refreshSessionInternal()
            if (refreshed) {
                return@withContext gw(
                    path = normalizedPath,
                    method = upperMethod,
                    body = body,
                    query = query,
                    prefer = prefer,
                    bearerTokenOverride = null,
                    rawBytes = rawBytes,
                    contentType = contentType,
                    extraHeaders = extraHeaders,
                    allowRefresh = false,
                    isRetry = true
                )
            }
        }

        response
    }

    private suspend fun refreshSessionInternal(): Boolean = refreshMutex.withLock {
        val store = tokenStore ?: return false
        val currentRefresh = store.getRefreshToken()?.takeIf { it.isNotBlank() } ?: return false
        return try {
            val resp = gw(
                path = "/auth/v1/token",
                method = "POST",
                query = mapOf("grant_type" to "refresh_token"),
                body = buildJsonObject { put("refresh_token", currentRefresh) },
                allowRefresh = false,
                isRetry = true
            )
            if (!resp.isSuccessful) {
                false
            } else {
                val obj = parseJsonObject(resp.body) ?: return false
                val newAccess = obj["access_token"]?.jsonPrimitive?.contentOrNull
                val newRefresh = obj["refresh_token"]?.jsonPrimitive?.contentOrNull ?: currentRefresh
                if (!newAccess.isNullOrBlank()) {
                    store.saveTokens(newAccess, newRefresh)
                    true
                } else {
                    false
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Session refresh failed")
            false
        }
    }

    // ---- Auth helpers ----

    const val EMAIL_ALREADY_REGISTERED_MSG = "Email address is already registered"
    const val EMAIL_NOT_REGISTERED_MSG = "Email address is not registered"

    /**
     * Checks whether an email already exists via optional public.check_email_registered RPC.
     * Returns true/false when the RPC is available, or null if unavailable.
     */
    suspend fun checkEmailRegistered(email: String): Boolean? {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank()) return null
        return try {
            val resp = gw(
                path = "/rest/v1/rpc/check_email_registered",
                method = "POST",
                body = buildJsonObject { put("email_input", cleanEmail) },
                bearerTokenOverride = "",
                allowRefresh = false
            )
            if (!resp.isSuccessful) {
                null
            } else {
                val el = json.parseToJsonElement(resp.body)
                (el as? JsonPrimitive)?.booleanOrNull
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun isAlreadyRegisteredError(rawBody: String): Boolean {
        val lower = rawBody.lowercase()
        return lower.contains("already registered") ||
            lower.contains("already been registered") ||
            lower.contains("already exists") ||
            lower.contains("email_exists") ||
            lower.contains("user_already_exists") ||
            lower.contains("duplicate")
    }

    private fun isNotRegisteredError(rawBody: String): Boolean {
        val lower = rawBody.lowercase()
        return lower.contains("not registered") ||
            lower.contains("user not found") ||
            lower.contains("user_not_found") ||
            lower.contains("does not exist") ||
            lower.contains("no user") ||
            lower.contains("email not found")
    }

    suspend fun signUp(
        fullName: String,
        phone: String,
        email: String,
        password: String
    ): Result<AuthSessionPayload> = runCatching {
        val cleanEmail = email.trim().lowercase()
        if (checkEmailRegistered(cleanEmail) == true) {
            throw GatewayException(409, EMAIL_ALREADY_REGISTERED_MSG)
        }
        val payload = buildJsonObject {
            put("email", cleanEmail)
            put("password", password)
            put(
                "data",
                buildJsonObject {
                    put("fullname", fullName.trim())
                    put("full_name", fullName.trim())
                    put("phone", phone.trim())
                }
            )
        }
        val resp = gw(
            path = "/auth/v1/signup",
            method = "POST",
            body = payload,
            bearerTokenOverride = "",
            allowRefresh = false
        )
        if (!resp.isSuccessful) {
            val msg = if (isAlreadyRegisteredError(resp.body)) {
                EMAIL_ALREADY_REGISTERED_MSG
            } else {
                friendlyError(resp.body, resp.code, "Sign up failed. Please try again.")
            }
            throw GatewayException(resp.code, msg)
        }
        // When email confirmation is enabled, Supabase returns 200 OK with empty identities[] for existing emails.
        val root = parseJsonObject(resp.body)
        val userObj = root?.get("user") as? JsonObject ?: root
        val identities = (userObj?.get("identities") ?: root?.get("identities")) as? JsonArray
        if (identities != null && identities.isEmpty()) {
            throw GatewayException(409, EMAIL_ALREADY_REGISTERED_MSG)
        }
        parseAuthSession(resp.body)
    }

    suspend fun signIn(email: String, password: String): Result<AuthSessionPayload> = runCatching {
        val resp = gw(
            path = "/auth/v1/token",
            method = "POST",
            query = mapOf("grant_type" to "password"),
            body = buildJsonObject {
                put("email", email.trim())
                put("password", password)
            },
            bearerTokenOverride = "",
            allowRefresh = false
        )
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, friendlyError(resp.body, resp.code, "Invalid email or password."))
        }
        val parsed = parseAuthSession(resp.body)
        if (parsed.accessToken.isNullOrBlank()) {
            throw GatewayException(resp.code, "Sign-in did not return a session token.")
        }
        parsed
    }

    suspend fun getCurrentUser(bearerTokenOverride: String? = null): Result<AuthUserPayload> = runCatching {
        val resp = gw(
            path = "/auth/v1/user",
            method = "GET",
            bearerTokenOverride = bearerTokenOverride,
            allowRefresh = bearerTokenOverride == null
        )
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, friendlyError(resp.body, resp.code, "Unable to load your account."))
        }
        parseAuthUser(parseJsonObject(resp.body) ?: error("Invalid user response."))
    }

    suspend fun requestPasswordResetOtp(email: String): Result<Unit> = runCatching {
        val cleanEmail = email.trim().lowercase()
        if (checkEmailRegistered(cleanEmail) == false) {
            throw GatewayException(404, EMAIL_NOT_REGISTERED_MSG)
        }
        val resp = gw(
            path = "/auth/v1/recover",
            method = "POST",
            body = buildJsonObject { put("email", cleanEmail) },
            bearerTokenOverride = "",
            allowRefresh = false
        )
        if (!resp.isSuccessful) {
            Log.w(TAG, "Password reset /auth/v1/recover failed (HTTP ${resp.code}): ${resp.body.take(240)}")
            val msg = if (isNotRegisteredError(resp.body)) {
                EMAIL_NOT_REGISTERED_MSG
            } else {
                friendlyError(resp.body, resp.code, "Could not send password reset code. Please try again.")
            }
            throw GatewayException(resp.code, msg)
        }
    }

    suspend fun sendEmailOtp(email: String): Result<Unit> = runCatching {
        val resp = gw(
            path = "/auth/v1/otp",
            method = "POST",
            body = buildJsonObject {
                put("email", email.trim())
                put("create_user", false)
            },
            bearerTokenOverride = "",
            allowRefresh = false
        )
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, friendlyError(resp.body, resp.code, "Could not send verification code. Please try again."))
        }
    }

    suspend fun verifyOtp(type: String, email: String, token: String): Result<AuthSessionPayload> = runCatching {
        val cleanToken = token.filter(Char::isDigit)
        val resp = gw(
            path = "/auth/v1/verify",
            method = "POST",
            body = buildJsonObject {
                put("type", type)
                put("email", email.trim())
                put("token", cleanToken)
            },
            bearerTokenOverride = "",
            allowRefresh = false
        )
        if (!resp.isSuccessful) {
            throw GatewayException(
                resp.code,
                friendlyOtpError(resp.body, resp.code)
            )
        }
        parseAuthSession(resp.body)
    }

    suspend fun resendOtp(type: String, email: String): Result<Unit> = runCatching {
        val resp = gw(
            path = "/auth/v1/resend",
            method = "POST",
            body = buildJsonObject {
                put("type", type)
                put("email", email.trim())
            },
            bearerTokenOverride = "",
            allowRefresh = false
        )
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, friendlyError(resp.body, resp.code, "Could not resend code. Please wait and try again."))
        }
    }

    suspend fun updatePassword(
        newPassword: String,
        bearerTokenOverride: String? = null
    ): Result<AuthUserPayload?> = runCatching {
        val resp = gw(
            path = "/auth/v1/user",
            method = "PUT",
            body = buildJsonObject { put("password", newPassword) },
            bearerTokenOverride = bearerTokenOverride,
            allowRefresh = bearerTokenOverride == null
        )
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, friendlyError(resp.body, resp.code, "Could not update password."))
        }
        parseJsonObject(resp.body)?.let { parseAuthUser(it) }
    }

    suspend fun requestEmailChange(
        newEmail: String,
        bearerTokenOverride: String? = null
    ): Result<AuthUserPayload?> = runCatching {
        val resp = gw(
            path = "/auth/v1/user",
            method = "PUT",
            body = buildJsonObject { put("email", newEmail.trim()) },
            bearerTokenOverride = bearerTokenOverride,
            allowRefresh = bearerTokenOverride == null
        )
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, friendlyError(resp.body, resp.code, "Could not start email change."))
        }
        parseJsonObject(resp.body)?.let { parseAuthUser(it) }
    }

    suspend fun signOut(): Result<Unit> = runCatching {
        val token = tokenStore?.getAccessToken()
        if (!token.isNullOrBlank()) {
            gw(path = "/auth/v1/logout", method = "POST", allowRefresh = false)
        }
        Unit
    }

    suspend fun signOutLocal(bearerToken: String): Result<Unit> = runCatching {
        val cleanToken = bearerToken.trim()
        if (cleanToken.isNotBlank()) {
            gw(
                path = "/auth/v1/logout",
                method = "POST",
                query = mapOf("scope" to "local"),
                bearerTokenOverride = cleanToken,
                allowRefresh = false
            )
        }
        Unit
    }

    // ---- Database / RPC helpers ----

    suspend fun fetchLiveVtuPrices(): Result<List<RemoteVtuPrice>> = runCatching {
        // RLS allows reading only active rows (real column name: vtu_prices.active).
        val resp = gw(
            path = "/rest/v1/vtu_prices",
            method = "GET",
            query = mapOf("select" to "*", "active" to "eq.true")
        )
        if (!resp.isSuccessful) {
            logIfRlsError("vtu_prices SELECT (active=true)", resp.code, resp.body)
            throw GatewayException(resp.code, friendlyError(resp.body, resp.code, "Failed to load live VTU prices."))
        }
        val array = json.parseToJsonElement(resp.body) as? JsonArray
            ?: throw GatewayException(resp.code, "Invalid pricing response from server.")
        array.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            fun str(vararg keys: String): String {
                for (k in keys) {
                    val v = obj[k]?.jsonPrimitive?.contentOrNull?.trim()
                    if (!v.isNullOrBlank() && !v.equals("null", ignoreCase = true)) return v
                }
                return ""
            }
            fun dblOrNull(vararg keys: String): Double? {
                for (k in keys) {
                    val v = obj[k]?.jsonPrimitive?.contentOrNull?.trim()
                    if (!v.isNullOrBlank() && !v.equals("null", ignoreCase = true)) {
                        v.toDoubleOrNull()?.let { return it }
                    }
                }
                return null
            }
            val isActive = obj["active"]?.jsonPrimitive?.booleanOrNull ?: true
            if (!isActive) return@mapNotNull null
            val serviceId = str("service_id", "serviceId", "provider")
            val plan = str("plan", "api_code", "plan_code").ifBlank { null }
            val serviceType = str("service_type", "serviceType")
            val id = str("id").ifBlank { "${serviceId}:${plan.orEmpty()}:$serviceType" }
            val label = str("size_label", "label", "plan_name", "name", "title")
            RemoteVtuPrice(
                id = id,
                serviceType = serviceType,
                serviceId = serviceId,
                plan = plan,
                name = str("name", "label", "plan_name", "title").ifBlank { null },
                network = str("network", "provider"),
                category = str("category", "plan_type", "type"),
                sizeLabel = label.ifBlank { plan.orEmpty() },
                validity = str("validity", "duration"),
                description = str("description", "details"),
                price = dblOrNull("price"),
                cashbackPercent = dblOrNull("cashback_percent", "cashbackPercent"),
                minAmount = dblOrNull("min_amount", "minAmount"),
                active = true
            )
        }
    }

    suspend fun fetchMyUserRow(userId: String): Result<RemoteUserRow?> = runCatching {
        // Read-only SELECT of the authenticated user's own row in public.users.
        // Use select=* so optional columns (e.g. bank/account name) never cause PostgREST 400 errors.
        val resp = gw(
            path = "/rest/v1/users",
            method = "GET",
            query = mapOf(
                "select" to "*",
                "id" to "eq.$userId"
            )
        )
        if (!resp.isSuccessful) {
            logIfRlsError("users SELECT (own row)", resp.code, resp.body)
            throw GatewayException(resp.code, friendlyError(resp.body, resp.code, "Failed to load account details."))
        }
        val arr = json.parseToJsonElement(resp.body).jsonArray
        val obj = arr.firstOrNull()?.jsonObject ?: return@runCatching null
        fun str(vararg keys: String): String? = keys.firstNotNullOfOrNull { k ->
            val el = obj[k]
            if (el == null || el is JsonNull) null
            else el.jsonPrimitive.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
        }
        fun dbl(vararg keys: String): Double = keys.firstNotNullOfOrNull { k ->
            val el = obj[k]
            if (el == null || el is JsonNull) null
            else el.jsonPrimitive.doubleOrNull ?: el.jsonPrimitive.contentOrNull?.toDoubleOrNull()
        } ?: 0.0
        fun bool(vararg keys: String): Boolean = keys.firstNotNullOfOrNull { k ->
            val el = obj[k]
            if (el == null || el is JsonNull) null
            else el.jsonPrimitive.booleanOrNull
                ?: el.jsonPrimitive.contentOrNull?.trim()?.equals("true", ignoreCase = true)
        } ?: false
        val historyList = parseTransactionHistoryArray(obj["transaction_history"], userId)
        val resolvedBank = extractNestedVaField(obj, VA_BANK_NAME_KEYS)
        val resolvedAcctName = extractNestedVaField(obj, VA_ACCOUNT_NAME_KEYS)
        if (BuildConfig.DEBUG && !str("permanent_account_number").isNullOrBlank() && resolvedAcctName.isNullOrBlank()) {
            android.util.Log.d("DrDataVA", "users row keys missing account name: ${obj.keys.sorted()}")
        }
        RemoteUserRow(
            id = str("id").orEmpty(),
            email = str("email").orEmpty(),
            fullName = str("full_name", "fullname", "name"),
            phone = str("phone"),
            walletBalance = dbl("wallet_balance", "balance"),
            cashbackBalance = dbl("cashback_balance", "cashback"),
            transactionPin = str("transaction_pin"),
            permanentAccountNumber = str("permanent_account_number"),
            permanentAccountBank = resolvedBank,
            permanentAccountName = resolvedAcctName,
            vaStatus = str("va_status"),
            ninVerified = bool("nin_verified"),
            vaStartedAt = str("va_started_at"),
            transactionHistory = historyList
        )
    }

    data class RemotePermanentAccountDetails(
        val bankName: String? = null,
        val accountName: String? = null,
        val accountNumber: String? = null
    )

    private val VA_BANK_NAME_KEYS = listOf(
        "permanent_account_bank", "permanentAccountBank",
        "permanent_bank_name", "permanentBankName",
        "va_bank_name", "vaBankName",
        "virtual_account_bank", "virtualAccountBank",
        "bank_name", "bankName",
        "account_bank_name", "accountBankName",
        "account_bank", "accountBank",
        "flw_bank_name", "flwBankName",
        "bank"
    )

    private val VA_ACCOUNT_NAME_KEYS = listOf(
        "permanent_account_name", "permanentAccountName",
        "permanent_bank_account_name", "permanentBankAccountName",
        "va_account_name", "vaAccountName",
        "virtual_account_name", "virtualAccountName",
        "bank_account_name", "bankAccountName",
        "account_name", "accountName",
        "account_holder_name", "accountHolderName",
        "permanent_account_holder", "permanentAccountHolder",
        "va_account_holder", "vaAccountHolder",
        "va_holder_name", "vaHolderName",
        "holder_name", "holderName",
        "account_title", "accountTitle",
        "beneficiary_name", "beneficiaryName",
        "flw_account_name", "flwAccountName",
        "acct_name", "acctName",
        "nuban_name", "nubanName",
        "account_owner", "accountOwner",
        "owner_name", "ownerName",
        "customer_name", "customerName",
        "va_name", "vaName"
    )

    private val VA_NESTED_CONTAINER_KEYS = listOf(
        "data", "account", "virtual_account", "virtualAccount",
        "permanent_account", "permanentAccount", "va_details", "vaDetails",
        "va_data", "vaData", "va_meta", "vaMeta", "account_meta", "accountMeta",
        "meta", "metadata", "raw_response", "rawResponse",
        "provider_response", "providerResponse", "flw_response", "flwResponse",
        "flw_data", "flwData", "payload", "result", "response"
    )

    private fun extractNestedVaField(
        root: JsonObject,
        keys: List<String>,
        depth: Int = 0
    ): String? {
        if (depth > 3) return null
        val lowerEntries = root.entries.associateBy { it.key.lowercase() }
        for (k in keys) {
            val el = root[k] ?: lowerEntries[k.lowercase()]?.value ?: continue
            if (el is JsonNull) continue
            val value = runCatching { el.jsonPrimitive.contentOrNull }.getOrNull()
                ?.trim()
                ?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) && !it.startsWith("{") && !it.startsWith("[") }
            if (value != null) return value
        }
        for (containerKey in VA_NESTED_CONTAINER_KEYS) {
            val el = root[containerKey] ?: lowerEntries[containerKey.lowercase()]?.value ?: continue
            val nestedObj = when {
                el is JsonObject -> el
                el !is JsonNull -> {
                    val rawStr = runCatching { el.jsonPrimitive.contentOrNull }.getOrNull()?.trim().orEmpty()
                    if (rawStr.startsWith("{")) parseJsonObject(rawStr) else null
                }
                else -> null
            } ?: continue
            val found = extractNestedVaField(nestedObj, keys, depth + 1)
            if (found != null) return found
        }
        return null
    }

    suspend fun fetchMyPermanentVirtualAccount(
        userId: String,
        expectedAccountNumber: String? = null
    ): RemotePermanentAccountDetails? {
        suspend fun queryVirtualAccounts(query: Map<String, String>): List<JsonObject> {
            return runCatching {
                val resp = gw(
                    path = "/rest/v1/virtual_accounts",
                    method = "GET",
                    query = query
                )
                if (!resp.isSuccessful) {
                    if (BuildConfig.DEBUG) {
                        android.util.Log.d("DrDataVA", "virtual_accounts query failed: HTTP ${resp.code}")
                    }
                    return@runCatching emptyList()
                }
                json.parseToJsonElement(resp.body).jsonArray.mapNotNull { it as? JsonObject }
            }.getOrDefault(emptyList())
        }

        val cleanExpected = expectedAccountNumber?.trim().orEmpty()
        var objects = queryVirtualAccounts(mapOf("select" to "*", "user_id" to "eq.$userId"))
        if (objects.isEmpty() && cleanExpected.isNotBlank()) {
            objects = queryVirtualAccounts(mapOf("select" to "*", "account_number" to "eq.$cleanExpected"))
        }
        if (objects.isEmpty()) return null

        val acctNumKeys = listOf(
            "account_number", "accountNumber", "permanent_account_number",
            "permanentAccountNumber", "virtual_account_number", "virtualAccountNumber", "nuban"
        )
        val matched = objects.firstOrNull {
            val acct = extractNestedVaField(it, acctNumKeys)
            cleanExpected.isNotBlank() && acct == cleanExpected
        } ?: objects.firstOrNull {
            extractNestedVaField(it, listOf("account_type", "accountType", "type"))
                ?.equals("permanent", ignoreCase = true) == true
        } ?: objects.firstOrNull {
            !extractNestedVaField(it, VA_ACCOUNT_NAME_KEYS).isNullOrBlank()
        } ?: objects.first()

        val foundName = extractNestedVaField(matched, VA_ACCOUNT_NAME_KEYS)
        if (BuildConfig.DEBUG && foundName.isNullOrBlank()) {
            android.util.Log.d("DrDataVA", "virtual_accounts row keys missing account name: ${matched.keys.sorted()}")
        }
        return RemotePermanentAccountDetails(
            bankName = extractNestedVaField(matched, VA_BANK_NAME_KEYS),
            accountName = foundName,
            accountNumber = extractNestedVaField(matched, acctNumKeys)
        )
    }

    suspend fun fetchMyTransactionHistory(userId: String): Result<List<TransactionEntity>> = runCatching {
        val resp = gw(
            path = "/rest/v1/users",
            method = "GET",
            query = mapOf(
                "select" to "transaction_history",
                "id" to "eq.$userId"
            )
        )
        if (!resp.isSuccessful) {
            logIfRlsError("users.transaction_history SELECT", resp.code, resp.body)
            throw GatewayException(resp.code, friendlyError(resp.body, resp.code, "Could not load transaction history."))
        }
        val arr = json.parseToJsonElement(resp.body).jsonArray
        val obj = arr.firstOrNull()?.jsonObject ?: return@runCatching emptyList()
        parseTransactionHistoryArray(obj["transaction_history"], userId)
    }

    suspend fun saveTransactionPinHash(userId: String, hashedPin: String): Result<String> = runCatching {
        val resp = gw(
            path = "/rest/v1/users",
            method = "PATCH",
            query = mapOf("id" to "eq.$userId"),
            body = buildJsonObject { put("transaction_pin", hashedPin) },
            prefer = "return=representation"
        )
        if (!resp.isSuccessful) {
            logIfRlsError("users.transaction_pin UPDATE", resp.code, resp.body)
            throw GatewayException(resp.code, friendlyError(resp.body, resp.code, "Could not save transaction PIN."))
        }
        val updatedRows = runCatching { json.parseToJsonElement(resp.body).jsonArray }.getOrNull()
        val persisted = updatedRows?.firstOrNull()?.jsonObject?.get("transaction_pin")
            ?.takeUnless { it is JsonNull }?.jsonPrimitive?.contentOrNull?.trim()
        if (persisted.isNullOrBlank()) {
            throw GatewayException(resp.code, "Could not verify saved transaction PIN on your account.")
        }
        persisted
    }

    /**
     * Parses public.users.transaction_history (jsonb array, newest first, max 200 entries)
     * defensively so missing or varied fields from Gsubz-VTU-Services never crash the app.
     */
    private fun parseTransactionHistoryArray(rawEl: JsonElement?, userId: String): List<TransactionEntity> {
        val arr = when (rawEl) {
            is JsonArray -> rawEl
            is JsonPrimitive -> {
                val txt = rawEl.contentOrNull?.trim()
                if (txt.isNullOrBlank() || !txt.startsWith("[")) return emptyList()
                runCatching { json.parseToJsonElement(txt).jsonArray }.getOrNull() ?: return emptyList()
            }
            else -> return emptyList()
        }
        return arr.take(200).mapIndexedNotNull { idx, item ->
            val obj = item as? JsonObject ?: return@mapIndexedNotNull null
            fun s(vararg keys: String): String? = keys.firstNotNullOfOrNull { k ->
                val el = obj[k]
                when (el) {
                    null, is JsonNull -> null
                    is JsonPrimitive -> el.contentOrNull?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", true) }
                    is JsonArray -> el.joinToString(", ") { e ->
                        (e as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                    }.takeIf { it.isNotBlank() }
                    else -> el.toString().takeIf { it.isNotBlank() }
                }
            }
            fun d(vararg keys: String): Double = keys.firstNotNullOfOrNull { k ->
                val el = obj[k] as? JsonPrimitive ?: return@firstNotNullOfOrNull null
                el.doubleOrNull ?: el.contentOrNull?.replace(",", "")?.toDoubleOrNull()
            } ?: 0.0

            val orderId = s("order_id", "orderId", "transaction_id").orEmpty()
            val reference = s("reference", "ref", "request_id", "requestId").orEmpty()
            val stableKey = orderId.ifBlank { reference }.ifBlank { "entry_$idx" }

            val rawService = s("service_type", "serviceType", "type", "category", "service").orEmpty()
            val normalizedService = when {
                rawService.contains("airtime", true) -> "AIRTIME"
                rawService.contains("data", true) -> "DATA"
                rawService.contains("electr", true) || rawService.contains("power", true) -> "ELECTRICITY"
                rawService.contains("cable", true) || rawService.contains("tv", true) -> "CABLE_TV"
                rawService.contains("edu", true) || rawService.contains("exam", true) || rawService.contains("pin", true) -> "EDUCATION"
                rawService.contains("fund", true) || rawService.contains("deposit", true) || rawService.contains("credit", true) || rawService.contains("topup", true) -> "WALLET_FUNDING"
                rawService.isNotBlank() -> rawService.uppercase()
                else -> "VTU"
            }

            val provider = s("provider", "network", "service_id", "serviceId", "biller", "disco").orEmpty()
            val recipient = s("recipient", "phone", "phone_number", "phoneNumber", "meter", "meter_number", "smartcard", "iuc", "customer_id", "destination").orEmpty()
            val amount = d("amount", "price", "amount_paid", "total")
            val cashback = d("discount_or_cashback", "cashback", "discount", "commission")
            val rawStatus = s("status", "state", "result").orEmpty().uppercase()
            val status = when {
                rawStatus.contains("SUCC") || rawStatus.contains("COMPLET") || rawStatus == "OK" || rawStatus == "PAID" || rawStatus == "DELIVERED" -> "SUCCESS"
                rawStatus.contains("PEND") || rawStatus.contains("PROC") -> "PENDING"
                rawStatus.contains("FAIL") || rawStatus.contains("ERR") || rawStatus.contains("CANCEL") || rawStatus.contains("REJ") -> "FAILED"
                rawStatus.isNotBlank() -> rawStatus
                else -> "SUCCESS"
            }
            val tokenOrDetails = s("token_or_details", "token", "pin", "pins", "details", "description", "message", "plan_name", "plan")
            val customerName = s("customer_name", "customerName", "name")
            val title = s("title", "label", "summary", "plan_name", "service_name")
                ?: listOfNotNull(provider.takeIf { it.isNotBlank() }, rawService.takeIf { it.isNotBlank() }).joinToString(" ").ifBlank { "Transaction" }
            val createdAt = s("created_at", "createdAt", "date", "timestamp", "time").orEmpty()

            val knownKeys = setOf(
                "order_id", "orderId", "transaction_id", "reference", "ref", "request_id", "requestId",
                "service_type", "serviceType", "type", "category", "service",
                "provider", "network", "service_id", "serviceId", "biller", "disco",
                "recipient", "phone", "phone_number", "phoneNumber", "meter", "meter_number", "smartcard", "iuc", "customer_id", "destination",
                "amount", "price", "amount_paid", "total",
                "discount_or_cashback", "cashback", "discount", "commission",
                "status", "state", "result",
                "token_or_details", "token", "pin", "pins", "details", "description", "message",
                "customer_name", "customerName", "name",
                "title", "label", "summary", "service_name",
                "created_at", "createdAt", "date", "timestamp", "time"
            )
            val extraFields = obj.entries
                .filter { (k, v) -> k !in knownKeys && v !is JsonNull }
                .mapNotNull { (k, v) ->
                    val valueStr = when (v) {
                        is JsonPrimitive -> v.contentOrNull?.trim()
                        else -> v.toString()
                    }
                    if (valueStr.isNullOrBlank() || valueStr.equals("null", true)) null
                    else k.replace('_', ' ').replaceFirstChar { it.uppercase() } to valueStr
                }

            TransactionEntity(
                id = stableKey,
                userId = userId,
                orderId = orderId,
                reference = reference.ifBlank { orderId },
                serviceType = normalizedService,
                provider = provider,
                recipient = recipient,
                amount = amount,
                discountOrCashback = cashback,
                status = status,
                timestamp = idx.toLong(),
                tokenOrDetails = tokenOrDetails,
                customerName = customerName,
                title = title,
                createdAt = createdAt,
                extraFields = extraFields
            )
        }
    }

    suspend fun fetchMyProfile(userId: String): Result<RemoteProfile?> = runCatching {
        val resp = gw(
            path = "/rest/v1/profiles",
            method = "GET",
            query = mapOf("select" to "*", "id" to "eq.$userId")
        )
        if (!resp.isSuccessful) {
            logIfRlsError("profiles SELECT (own row)", resp.code, resp.body)
            throw GatewayException(resp.code, friendlyError(resp.body, resp.code, "Failed to load profile."))
        }
        val arr = json.parseToJsonElement(resp.body).jsonArray
        val obj = arr.firstOrNull()?.jsonObject ?: return@runCatching null
        val base = json.decodeFromString<RemoteProfile>(obj.toString())
        base.copy(
            permanentAccountBank = extractNestedVaField(obj, VA_BANK_NAME_KEYS),
            permanentAccountName = extractNestedVaField(obj, VA_ACCOUNT_NAME_KEYS)
        )
    }

    suspend fun fetchVirtualAccounts(userId: String): Result<List<RemoteVirtualAccount>> = runCatching {
        val resp = gw(
            path = "/rest/v1/virtual_accounts",
            method = "GET",
            query = mapOf("select" to "*", "user_id" to "eq.$userId")
        )
        if (!resp.isSuccessful) {
            logIfRlsError("virtual_accounts SELECT (own rows)", resp.code, resp.body)
            throw GatewayException(resp.code, friendlyError(resp.body, resp.code, "Failed to load virtual accounts."))
        }
        json.decodeFromString<List<RemoteVirtualAccount>>(resp.body)
    }

    suspend fun fetchMyTransactions(userId: String? = null): Result<List<RemoteTransaction>> = runCatching {
        val rpcResp = gw(path = "/rest/v1/rpc/get_my_transactions", method = "POST", body = buildJsonObject {})
        if (rpcResp.isSuccessful) {
            return@runCatching json.decodeFromString<List<RemoteTransaction>>(rpcResp.body)
        }
        logIfRlsError("rpc/get_my_transactions", rpcResp.code, rpcResp.body)
        // Read-only fallback permitted by RLS: SELECT own rows from public.transactions.
        if (!userId.isNullOrBlank()) {
            val tableResp = gw(
                path = "/rest/v1/transactions",
                method = "GET",
                query = mapOf(
                    "select" to "*",
                    "user_id" to "eq.$userId",
                    "order" to "created_at.desc"
                )
            )
            if (tableResp.isSuccessful) {
                return@runCatching json.decodeFromString<List<RemoteTransaction>>(tableResp.body)
            }
            logIfRlsError("transactions SELECT (own rows)", tableResp.code, tableResp.body)
            throw GatewayException(tableResp.code, friendlyError(tableResp.body, tableResp.code, "Failed to load transactions."))
        }
        throw GatewayException(rpcResp.code, friendlyError(rpcResp.body, rpcResp.code, "Failed to load transactions."))
    }

    suspend fun hasTransactionPin(): Result<Boolean> = runCatching {
        val resp = gw(path = "/rest/v1/rpc/has_transaction_pin", method = "POST", body = buildJsonObject {})
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, friendlyError(resp.body, resp.code, "PIN check failed."))
        }
        resp.body.trim().equals("true", ignoreCase = true)
    }

    suspend fun setTransactionPin(pin: String): Result<Unit> = runCatching {
        val resp = gw(
            path = "/rest/v1/rpc/set_transaction_pin",
            method = "POST",
            body = buildJsonObject { put("new_pin", pin) }
        )
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, friendlyError(resp.body, resp.code, "Could not save PIN."))
        }
    }

    suspend fun verifyTransactionPin(pin: String): Result<Boolean> = runCatching {
        val resp = gw(
            path = "/rest/v1/rpc/verify_transaction_pin",
            method = "POST",
            body = buildJsonObject { put("pin", pin) }
        )
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, friendlyError(resp.body, resp.code, "PIN verification failed."))
        }
        json.parseToJsonElement(resp.body).jsonPrimitive.booleanOrNull ?: false
    }

    suspend fun changeTransactionPin(oldPin: String, newPin: String): Result<Unit> = runCatching {
        val resp = gw(
            path = "/rest/v1/rpc/change_transaction_pin",
            method = "POST",
            body = buildJsonObject {
                put("old_pin", oldPin)
                put("new_pin", newPin)
            }
        )
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, friendlyError(resp.body, resp.code, "Could not update PIN."))
        }
    }

    // ---- Storage helpers ----

    const val AVATARS_BUCKET = "avatars"
    const val AVATAR_MAX_BYTES = 20 * 1024 * 1024 // 20 MB (20,971,520 bytes)
    private const val PUBLIC_STORAGE_BASE = "https://ogqvphevsfqquevqzvga.supabase.co/storage/v1/object/public"

    data class AvatarUploadSpec(
        val ext: String,
        val contentType: String
    )

    /** Validates JPG, PNG, or WEBP strictly by MIME type and magic bytes. */
    fun resolveAvatarSpec(mimeType: String?, bytes: ByteArray?): AvatarUploadSpec? {
        val fromMagic = bytes?.let { detectImageTypeFromMagic(it) }
        val normalizedMime = mimeType?.trim()?.lowercase()?.substringBefore(";")
        val fromMime = when (normalizedMime) {
            "image/jpeg", "image/jpg" -> AvatarUploadSpec("jpg", "image/jpeg")
            "image/png" -> AvatarUploadSpec("png", "image/png")
            "image/webp" -> AvatarUploadSpec("webp", "image/webp")
            else -> null
        }
        // Prefer magic-byte verification when bytes are present so spoofed extensions are rejected.
        return when {
            bytes != null && bytes.isNotEmpty() -> fromMagic
            else -> fromMime
        }
    }

    private fun detectImageTypeFromMagic(bytes: ByteArray): AvatarUploadSpec? {
        if (bytes.size >= 3 &&
            (bytes[0].toInt() and 0xFF) == 0xFF &&
            (bytes[1].toInt() and 0xFF) == 0xD8 &&
            (bytes[2].toInt() and 0xFF) == 0xFF
        ) {
            return AvatarUploadSpec("jpg", "image/jpeg")
        }
        if (bytes.size >= 8 &&
            (bytes[0].toInt() and 0xFF) == 0x89 &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte() &&
            bytes[4] == 0x0D.toByte() &&
            bytes[5] == 0x0A.toByte() &&
            bytes[6] == 0x1A.toByte() &&
            bytes[7] == 0x0A.toByte()
        ) {
            return AvatarUploadSpec("png", "image/png")
        }
        if (bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()
        ) {
            return AvatarUploadSpec("webp", "image/webp")
        }
        return null
    }

    suspend fun uploadAvatar(
        userId: String,
        bytes: ByteArray,
        spec: AvatarUploadSpec
    ): Result<String> = runCatching {
        if (userId.isBlank()) throw GatewayException(401, "Please sign in to upload a profile picture.")
        if (bytes.isEmpty()) throw GatewayException(400, "Could not read the selected image. Please try another file.")
        if (bytes.size > AVATAR_MAX_BYTES) {
            throw GatewayException(400, "Please choose a photo under 20 MB.")
        }
        val objectPath = "$userId/avatar.${spec.ext}"
        val uploadResp = gw(
            path = "/storage/v1/object/$AVATARS_BUCKET/$objectPath",
            method = "POST",
            rawBytes = bytes,
            contentType = spec.contentType,
            extraHeaders = mapOf("x-upsert" to "true")
        )
        if (!uploadResp.isSuccessful) {
            logIfRlsError("storage avatars upload", uploadResp.code, uploadResp.body)
            throw GatewayException(
                uploadResp.code,
                friendlyError(uploadResp.body, uploadResp.code, "Could not upload your profile picture. Please try again.")
            )
        }
        val versionedUrl = "$PUBLIC_STORAGE_BASE/$AVATARS_BUCKET/$objectPath?v=${System.currentTimeMillis()}"
        setAvatarUrl(userId, versionedUrl).getOrThrow()
        versionedUrl
    }

    suspend fun setAvatarUrl(userId: String, url: String): Result<Unit> = runCatching {
        if (userId.isBlank()) throw GatewayException(401, "Please sign in to update your profile picture.")
        val resp = gw(
            path = "/rest/v1/profiles",
            method = "PATCH",
            query = mapOf("id" to "eq.$userId"),
            prefer = "return=representation",
            body = buildJsonObject { put("avatar_url", url) }
        )
        if (!resp.isSuccessful) {
            logIfRlsError("profiles UPDATE avatar_url", resp.code, resp.body)
            throw GatewayException(resp.code, friendlyError(resp.body, resp.code, "Could not save profile picture."))
        }
        val updatedRows = runCatching { json.parseToJsonElement(resp.body) as? JsonArray }.getOrNull()
        if (updatedRows != null && updatedRows.isEmpty()) {
            throw GatewayException(404, "Profile record could not be updated. Please contact support.")
        }
    }

    suspend fun removeAvatar(userId: String): Result<Unit> = runCatching {
        if (userId.isBlank()) throw GatewayException(401, "Please sign in to remove your profile picture.")
        val resp = gw(
            path = "/rest/v1/profiles",
            method = "PATCH",
            query = mapOf("id" to "eq.$userId"),
            prefer = "return=representation",
            body = buildJsonObject { put("avatar_url", kotlinx.serialization.json.JsonNull) }
        )
        if (!resp.isSuccessful) {
            logIfRlsError("profiles UPDATE avatar_url=null", resp.code, resp.body)
            throw GatewayException(resp.code, friendlyError(resp.body, resp.code, "Could not remove profile picture."))
        }
        // Best-effort cleanup of stored avatar files; do not fail removal if old extension doesn't exist.
        listOf("jpg", "png", "webp").forEach { ext ->
            runCatching {
                gw(
                    path = "/storage/v1/object/$AVATARS_BUCKET/$userId/avatar.$ext",
                    method = "DELETE"
                )
            }
        }
    }

    suspend fun deleteUserAccount(): Result<Unit> = runCatching {
        val resp = gw(
            path = EdgeFunctions.DELETE_USER_ACCOUNT,
            method = "POST",
            body = buildJsonObject {}
        )
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, friendlyError(resp.body, resp.code, "Could not delete account."))
        }
    }

    // ---- Edge Function helpers ----

    suspend fun invokeVtuEdgeFunction(payload: JsonObject): Result<String> = runCatching {
        val serviceField = (payload["service"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
        if (serviceField.isBlank()) {
            throw GatewayException(400, "Something went wrong, please try again")
        }
        val resp = gw(
            path = EdgeFunctions.GSUBZ_VTU_SERVICES,
            method = "POST",
            body = payload
        )
        val failureMessage = detectVtuPurchaseFailure(resp.body, resp.code, resp.isSuccessful)
        if (failureMessage != null) {
            throw GatewayException(resp.code, failureMessage)
        }
        resp.body
    }

    suspend fun verifyVtuCustomer(
        service: String,
        serviceId: String,
        customerId: String
    ): Result<String> = runCatching {
        val cleanService = service.trim()
        if (cleanService.isBlank()) {
            throw GatewayException(400, "Something went wrong, please try again")
        }
        val payload = buildJsonObject {
            put("service", cleanService)
            put("service_id", serviceId.trim().lowercase())
            put("customer_id", customerId.trim())
        }
        val resp = gw(
            path = EdgeFunctions.GSUBZ_VTU_SERVICES,
            method = "POST",
            body = payload
        )
        val root = parseJsonObject(resp.body)
        val isSuccess = resp.isSuccessful &&
            root != null &&
            (root["success"] as? JsonPrimitive)?.booleanOrNull == true
        if (!isSuccess) {
            val rawErr = extractCleanErrorFromJson(root, resp.body)
            val cleaned = rawErr?.replace(Regex("\\bundefined\\b", RegexOption.IGNORE_CASE), "")?.trim().orEmpty()
            val msg = if (cleaned.isNotBlank()) "Purchase failed: $cleaned" else "Purchase failed. Please try again later."
            throw GatewayException(resp.code, msg)
        }
        fun pickName(obj: JsonObject?): String? {
            if (obj == null) return null
            val keys = listOf(
                "customer_name", "customerName", "Customer_Name",
                "name", "account_name", "accountName", "subscriber_name"
            )
            for (k in keys) {
                val prim = obj[k] as? JsonPrimitive ?: continue
                val v = prim.contentOrNull?.trim().orEmpty()
                if (v.isNotBlank() && !v.equals("null", true) && !v.equals("undefined", true)) {
                    return v
                }
            }
            return null
        }
        pickName(root)
            ?: pickName(root["data"] as? JsonObject)
            ?: pickName(root["response"] as? JsonObject)
            ?: "Verified Customer"
    }

    private fun extractCleanErrorFromJson(root: JsonObject?, rawBody: String): String? {
        fun cleanCandidate(v: String?): String? {
            val s = v?.replace(Regex("\\bundefined\\b", RegexOption.IGNORE_CASE), "")?.trim().orEmpty()
            if (s.isBlank() || s.equals("null", true) || s.equals("false", true)) return null
            return s
        }
        if (root != null) {
            val errorEl = root["error"]
            when (errorEl) {
                is JsonPrimitive -> cleanCandidate(errorEl.contentOrNull)?.let { return it }
                is JsonObject -> cleanCandidate(extractErrorMessage(errorEl.toString()))?.let { return it }
                else -> Unit
            }
            for (k in listOf("message", "msg", "description", "response_description", "reason", "detail", "details")) {
                val prim = root[k] as? JsonPrimitive ?: continue
                cleanCandidate(prim.contentOrNull)?.let { return it }
            }
            for (k in listOf("data", "response", "result")) {
                val nested = root[k] as? JsonObject ?: continue
                extractCleanErrorFromJson(nested, "")?.let { return it }
            }
        }
        return cleanCandidate(extractErrorMessage(rawBody))
    }

    private fun detectVtuPurchaseFailure(rawBody: String, statusCode: Int, isHttpOk: Boolean): String? {
        val lowerRaw = rawBody.lowercase()
        val providerBalanceKeywords = listOf(
            "insufficient",
            "low balance",
            "balance too low",
            "not enough",
            "empty balance",
            "merchant balance",
            "provider balance",
            "api balance",
            "vendor balance",
            "reseller balance",
            "admin wallet",
            "wallet balance",
            "gsubz",
            "fund your",
            "please fund",
            "top up",
            "top-up",
            "no fund",
            "out of fund"
        )
        val failureStatusTokens = setOf(
            "failed", "fail", "error", "declined", "rejected", "cancelled", "canceled",
            "reversed", "refunded", "unsuccessful", "insufficient", "transaction_failed",
            "order_failed", "low_balance", "api_error"
        )

        fun formatPurchaseFailure(rawReason: String?): String {
            val cleaned = sanitizeServerMessage(rawReason)
                ?.replace(Regex("\\bundefined\\b", RegexOption.IGNORE_CASE), "")
                ?.trim()
                .orEmpty()
            val lower = cleaned.lowercase()
            if (cleaned.isBlank() ||
                cleaned.equals("null", true) ||
                providerBalanceKeywords.any { lower.contains(it) } ||
                lower.contains("gsubz") ||
                lower.contains("provider") ||
                lower.contains("upstream") ||
                lower.contains("insufficient")
            ) {
                return "Purchase failed. Please try again later."
            }
            return if (lower.startsWith("purchase failed")) cleaned else "Purchase failed: $cleaned"
        }

        fun inspectObject(obj: JsonObject, depth: Int): String? {
            if (depth > 4) return null

            val successFlag = obj["success"] as? JsonPrimitive
            if (successFlag != null && successFlag.booleanOrNull == false) {
                return extractCleanErrorFromJson(obj, obj.toString()) ?: "failed"
            }
            val okFlag = obj["ok"] as? JsonPrimitive
            if (okFlag != null && okFlag.booleanOrNull == false) {
                return extractCleanErrorFromJson(obj, obj.toString()) ?: "failed"
            }

            val statusEl = obj["status"]
            if (statusEl is JsonPrimitive) {
                val statusStr = statusEl.contentOrNull?.trim()?.lowercase().orEmpty()
                if (statusStr in failureStatusTokens ||
                    statusStr.contains("failed") ||
                    statusStr.contains("insufficient") ||
                    statusStr.contains("unsuccessful") ||
                    statusStr.contains("error")
                ) {
                    return extractCleanErrorFromJson(obj, obj.toString()) ?: statusStr
                }
            }

            val codeEl = obj["code"]
            if (codeEl is JsonPrimitive) {
                val numCode = codeEl.contentOrNull?.trim()?.toIntOrNull()
                val codeStr = codeEl.contentOrNull?.trim()?.lowercase().orEmpty()
                if ((numCode != null && numCode >= 400) || codeStr in failureStatusTokens) {
                    return extractCleanErrorFromJson(obj, obj.toString()) ?: codeStr
                }
            }

            val errorEl = obj["error"]
            when (errorEl) {
                is JsonPrimitive -> {
                    val content = errorEl.contentOrNull?.trim().orEmpty()
                    val lower = content.lowercase()
                    if (errorEl.booleanOrNull == true ||
                        (content.isNotBlank() && lower != "null" && lower != "false" && lower != "none" && lower != "0" && lower != "undefined")
                    ) {
                        return content
                    }
                }
                is JsonObject -> if (errorEl.isNotEmpty()) {
                    return extractCleanErrorFromJson(errorEl, errorEl.toString()) ?: "error"
                }
                else -> Unit
            }

            val textKeys = listOf(
                "description", "response_description", "message", "msg",
                "reason", "detail", "details", "error_description",
                "error_message", "api_response"
            )
            for (k in textKeys) {
                val prim = obj[k] as? JsonPrimitive ?: continue
                val text = prim.contentOrNull?.trim().orEmpty()
                if (text.isBlank()) continue
                val lower = text.lowercase()
                if (providerBalanceKeywords.any { lower.contains(it) } ||
                    lower.contains("purchase failed") ||
                    lower.contains("transaction failed") ||
                    lower.contains("order failed") ||
                    lower.contains("unable to process") ||
                    lower.contains("unable to complete")
                ) {
                    return text
                }
            }

            val nestedKeys = listOf("data", "response", "result", "gsubz", "provider_response", "upstream")
            for (k in nestedKeys) {
                val nested = obj[k] as? JsonObject ?: continue
                val nestedFail = inspectObject(nested, depth + 1)
                if (nestedFail != null) return nestedFail
            }
            return null
        }

        if (!isHttpOk) {
            if (isRlsErrorText(rawBody, statusCode)) {
                Log.w(TAG, "RLS/permission error on Gsubz-VTU-Services (HTTP $statusCode): ${extractErrorMessage(rawBody) ?: rawBody.take(200)}")
                return "Purchase failed. Please try again later."
            }
            val parsedReason = extractCleanErrorFromJson(parseJsonObject(rawBody), rawBody)
                ?: parseJsonObject(rawBody)?.let { inspectObject(it, 0) }
                ?: if (providerBalanceKeywords.any { lowerRaw.contains(it) }) "insufficient" else null
            return formatPurchaseFailure(parsedReason)
        }

        val root = parseJsonObject(rawBody)
        if (root == null) {
            return "Purchase failed. Please try again later."
        }
        val detected = inspectObject(root, 0)
        if (detected != null) {
            return formatPurchaseFailure(detected)
        }
        val topSuccess = (root["success"] as? JsonPrimitive)?.booleanOrNull
        if (topSuccess != true) {
            val errReason = extractCleanErrorFromJson(root, rawBody)
            return formatPurchaseFailure(errReason)
        }
        return null
    }

    suspend fun invokeCreatePermanentAccount(
        email: String? = null,
        fullName: String? = null,
        phone: String? = null,
        nin: String? = null
    ): Result<String> = runCatching {
        val cleanName = fullName?.trim().orEmpty()
        val nameParts = cleanName.split(Regex("\\s+")).filter { it.isNotBlank() }
        val firstName = nameParts.firstOrNull().orEmpty()
        val lastName = nameParts.drop(1).joinToString(" ").ifBlank { firstName }
        val resp = gw(
            path = EdgeFunctions.CREATE_PERMANENT_ACCOUNT,
            method = "POST",
            body = buildJsonObject {
                if (!email.isNullOrBlank()) put("email", email.trim())
                if (cleanName.isNotBlank()) {
                    put("full_name", cleanName)
                    put("name", cleanName)
                    put("first_name", firstName)
                    put("last_name", lastName)
                }
                if (!phone.isNullOrBlank()) put("phone", phone.trim())
                if (!nin.isNullOrBlank()) put("nin", nin.filter(Char::isDigit))
            }
        )
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, friendlyError(resp.body, resp.code, "Could not create permanent account."))
        }
        resp.body
    }

    suspend fun invokeCreateDynamicAccount(
        email: String,
        amount: Double,
        name: String? = null,
        phone: String? = null
    ): Result<String> = runCatching {
        val resp = gw(
            path = EdgeFunctions.CREATE_DYNAMIC_ACCOUNT,
            method = "POST",
            body = buildJsonObject {
                put("email", email.trim())
                put("amount", amount)
                if (!name.isNullOrBlank()) put("name", name.trim())
                if (!phone.isNullOrBlank()) put("phone", phone.trim())
            }
        )
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, friendlyError(resp.body, resp.code, "Could not create dynamic account."))
        }
        resp.body
    }

    fun parseVirtualAccountResponse(
        raw: String,
        fallbackName: String,
        isDynamic: Boolean
    ): VirtualAccountResult {
        val root = parseJsonObject(raw)
        if (root == null) {
            return VirtualAccountResult(
                bankName = "",
                accountNumber = "",
                accountName = fallbackName,
                errorMessage = "Empty or invalid response from server."
            )
        }

        val statusVal = root["status"]?.jsonPrimitive?.contentOrNull?.lowercase()
        val successVal = root["success"]?.jsonPrimitive?.booleanOrNull
        val explicitErr = root["error"]?.jsonPrimitive?.contentOrNull
            ?: if (statusVal == "error" || statusVal == "failed" || successVal == false) {
                root["message"]?.jsonPrimitive?.contentOrNull ?: "Account creation failed."
            } else {
                null
            }
        if (!explicitErr.isNullOrBlank()) {
            return VirtualAccountResult(
                bankName = "",
                accountNumber = "",
                accountName = fallbackName,
                errorMessage = explicitErr
            )
        }

        val candidates = buildList {
            add(root)
            (root["data"] as? JsonObject)?.let { d ->
                add(d)
                (d["account"] as? JsonObject)?.let(::add)
                (d["virtual_account"] as? JsonObject)?.let(::add)
                (d["meta"] as? JsonObject)?.let(::add)
            }
            (root["account"] as? JsonObject)?.let(::add)
            (root["virtual_account"] as? JsonObject)?.let(::add)
            (root["result"] as? JsonObject)?.let(::add)
        }

        fun pick(vararg keys: String): String? {
            for (obj in candidates) {
                for (k in keys) {
                    val v = obj[k]?.jsonPrimitive?.contentOrNull?.trim()
                    if (!v.isNullOrBlank() && !v.equals("null", ignoreCase = true)) {
                        return v
                    }
                }
            }
            return null
        }

        val acctNumber = pick(
            "account_number",
            "accountNumber",
            "nuban",
            "virtual_account_number",
            "virtualAccountNumber"
        ).orEmpty()
        val bankName = if (isDynamic) {
            "Flutterwave MFB"
        } else {
            extractNestedVaField(root, VA_BANK_NAME_KEYS)
                ?: pick("bank_name", "bankName", "account_bank_name", "bank")
                ?: "Dedicated Virtual Account"
        }
        val explicitAcctName = if (isDynamic) {
            null
        } else {
            extractNestedVaField(root, VA_ACCOUNT_NAME_KEYS)
                ?: pick("account_name", "accountName", "account_holder_name", "customer_name")
        }
        val acctName = if (isDynamic) {
            "Wallet topup"
        } else {
            explicitAcctName ?: fallbackName
        }
        val expiresAt = pick(
            "expires_at",
            "expiresAt",
            "account_expiration_datetime",
            "expiry_date",
            "expiryDate",
            "expiration"
        )
        val reference = pick("tx_ref", "reference", "order_ref", "flw_ref")
        val serverMsg = if (acctNumber.isBlank()) {
            pick("message", "msg", "detail", "response_message")
                ?: "The server did not return an account number."
        } else {
            null
        }
        return VirtualAccountResult(
            bankName = bankName,
            accountNumber = acctNumber,
            accountName = acctName,
            hasExplicitAccountName = !explicitAcctName.isNullOrBlank(),
            expiresAt = expiresAt,
            reference = reference,
            errorMessage = serverMsg
        )
    }

    data class ApiKeyInfo(
        val keyPrefix: String,
        val last4: String,
        val isActive: Boolean,
        val lastUsedAt: String? = null,
        val lastRotatedAt: String? = null
    )

    sealed class RevealApiKeyResult {
        data class Success(val apiKey: String) : RevealApiKeyResult()
        data class Unavailable(val message: String) : RevealApiKeyResult()
        data object None : RevealApiKeyResult()
    }

    suspend fun getMyApiKeyInfo(): Result<ApiKeyInfo?> = runCatching {
        val resp = gw(
            path = "/rest/v1/rpc/get_my_api_key_info",
            method = "POST",
            body = buildJsonObject {}
        )
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, friendlyError(resp.body, resp.code, "Could not load API key status."))
        }
        val trimmed = resp.body.trim()
        if (trimmed.isBlank() || trimmed.equals("null", ignoreCase = true) || trimmed == "[]") {
            return@runCatching null
        }
        val obj = parseJsonObject(trimmed) ?: return@runCatching null
        val prefix = obj["key_prefix"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val last4 = obj["last4"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (prefix.isBlank() && last4.isBlank()) return@runCatching null
        val isActive = obj["is_active"]?.jsonPrimitive?.booleanOrNull ?: true
        val lastUsed = listOf("last_used_at", "last_used")
            .firstNotNullOfOrNull { k -> obj[k]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", true) } }
        val lastRotated = listOf("last_rotated_at", "rotated_at", "updated_at", "created_at")
            .firstNotNullOfOrNull { k -> obj[k]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", true) } }
        ApiKeyInfo(
            keyPrefix = prefix,
            last4 = last4,
            isActive = isActive,
            lastUsedAt = lastUsed,
            lastRotatedAt = lastRotated
        )
    }

    suspend fun revealApiKey(): Result<RevealApiKeyResult> = runCatching {
        val resp = gw(
            path = EdgeFunctions.GENERATE_API_KEY,
            method = "POST",
            body = buildJsonObject {
                put("action", "reveal")
            }
        )
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, friendlyError(resp.body, resp.code, "Could not load API key."))
        }
        val obj = parseJsonObject(resp.body)
        val status = obj?.get("status")?.jsonPrimitive?.contentOrNull?.trim()?.lowercase().orEmpty()
        when (status) {
            "success" -> {
                val key = obj?.get("api_key")?.jsonPrimitive?.contentOrNull?.trim()
                    ?: parseApiKeyResponse(resp.body)
                if (key.isNullOrBlank()) {
                    throw GatewayException(resp.code, "Server did not return an API key. Please try again.")
                }
                RevealApiKeyResult.Success(key)
            }
            "unavailable" -> {
                val msg = obj?.get("message")?.jsonPrimitive?.contentOrNull?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: "Tap Regenerate Key once to enable viewing your full key."
                RevealApiKeyResult.Unavailable(msg)
            }
            "none" -> RevealApiKeyResult.None
            else -> {
                val fallbackKey = parseApiKeyResponse(resp.body)
                if (!fallbackKey.isNullOrBlank()) {
                    RevealApiKeyResult.Success(fallbackKey)
                } else {
                    RevealApiKeyResult.Unavailable("Tap Regenerate Key once to enable viewing your full key.")
                }
            }
        }
    }

    suspend fun invokeGenerateApiKey(): Result<String> = runCatching {
        val resp = gw(
            path = EdgeFunctions.GENERATE_API_KEY,
            method = "POST",
            body = buildJsonObject {}
        )
        if (!resp.isSuccessful) {
            throw GatewayException(resp.code, friendlyError(resp.body, resp.code, "Could not generate API key."))
        }
        resp.body
    }

    fun parseApiKeyResponse(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null
        val root = parseJsonObject(trimmed)
        if (root != null) {
            val candidates = buildList {
                add(root)
                (root["data"] as? JsonObject)?.let(::add)
                (root["result"] as? JsonObject)?.let(::add)
            }
            val keys = listOf("api_key", "apiKey", "key", "token", "secret", "value")
            for (obj in candidates) {
                for (k in keys) {
                    val v = obj[k]?.jsonPrimitive?.contentOrNull?.trim()
                    if (!v.isNullOrBlank() && !v.equals("null", ignoreCase = true)) {
                        return v
                    }
                }
            }
        }
        val prefixed = Regex("(DrData|drd|sk|pk)_[a-zA-Z0-9_\\-]{8,}").find(trimmed)?.value
        if (!prefixed.isNullOrBlank()) return prefixed
        return null
    }

    // ---- JSON parsers ----

    private fun parseJsonObject(raw: String): JsonObject? {
        if (raw.isBlank()) return null
        return try {
            val el = json.parseToJsonElement(raw)
            if (el is JsonObject) el else if (el is JsonArray) el.firstOrNull()?.jsonObject else null
        } catch (_: Throwable) {
            null
        }
    }

    private fun parseAuthSession(raw: String): AuthSessionPayload {
        val obj = parseJsonObject(raw) ?: return AuthSessionPayload(null, null, null)
        val access = obj["access_token"]?.jsonPrimitive?.contentOrNull
        val refresh = obj["refresh_token"]?.jsonPrimitive?.contentOrNull
        val userObj = (obj["user"] as? JsonObject)
            ?: if (obj.containsKey("id") && obj.containsKey("email")) obj else null
        return AuthSessionPayload(
            accessToken = access,
            refreshToken = refresh,
            user = userObj?.let { parseAuthUser(it, obj) }
        )
    }

    private fun parseAuthUser(obj: JsonObject, rootObj: JsonObject? = null): AuthUserPayload {
        val meta = obj["user_metadata"] as? JsonObject
        val fullName = meta?.get("full_name")?.jsonPrimitive?.contentOrNull
            ?: meta?.get("fullname")?.jsonPrimitive?.contentOrNull
            ?: ""
        val phone = meta?.get("phone")?.jsonPrimitive?.contentOrNull.orEmpty()
        val msg = rootObj?.get("msg")?.jsonPrimitive?.contentOrNull
            ?: obj["msg"]?.jsonPrimitive?.contentOrNull
            ?: rootObj?.get("message")?.jsonPrimitive?.contentOrNull
            ?: obj["message"]?.jsonPrimitive?.contentOrNull
        return AuthUserPayload(
            id = obj["id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            email = obj["email"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            fullName = fullName,
            phone = phone,
            newEmailPending = obj["new_email"]?.jsonPrimitive?.contentOrNull,
            emailChangeMessage = msg
        )
    }

    private fun sanitizeServerMessage(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return raw.replace(Regex("supabase", RegexOption.IGNORE_CASE), "server")
    }

    private fun friendlyOtpError(rawBody: String, statusCode: Int): String {
        val msg = sanitizeServerMessage(extractErrorMessage(rawBody))
        val lower = msg.orEmpty().lowercase()
        return when {
            lower.contains("expired") || lower.contains("otp_expired") ->
                "That code has expired. Tap Resend code to get a new one."
            lower.contains("invalid") || lower.contains("token") || statusCode in listOf(400, 401, 403, 422) ->
                "That code is incorrect or expired. Please check it and try again."
            statusCode == 429 || lower.contains("rate") ->
                "Too many attempts. Please wait a moment and try again."
            !msg.isNullOrBlank() -> msg
            else -> "Could not verify that code. Please try again."
        }
    }

    private fun isRlsErrorText(rawBody: String, statusCode: Int): Boolean {
        val lower = rawBody.lowercase()
        return statusCode == 403 ||
            lower.contains("row-level security") ||
            lower.contains("permission denied") ||
            lower.contains("42501")
    }

    private fun logIfRlsError(operation: String, statusCode: Int, rawBody: String) {
        if (isRlsErrorText(rawBody, statusCode)) {
            Log.w(TAG, "RLS/permission error on $operation (HTTP $statusCode): ${extractErrorMessage(rawBody) ?: rawBody.take(200)}")
        }
    }

    private fun friendlyError(rawBody: String, statusCode: Int, fallback: String): String {
        val msg = sanitizeServerMessage(extractErrorMessage(rawBody))
        if (isRlsErrorText(rawBody, statusCode)) {
            return "Access denied by security policy. Please verify your session or contact support."
        }
        if (!msg.isNullOrBlank()) return msg
        return when (statusCode) {
            401 -> "Your session has expired. Please sign in again."
            403 -> "You don't have permission to perform this action."
            429 -> "Too many requests. Please wait a moment and try again."
            in 500..599 -> "Server is temporarily unavailable. Please try again shortly."
            else -> fallback
        }
    }

    private fun extractErrorMessage(rawBody: String): String? {
        if (rawBody.isBlank()) return null
        val obj = parseJsonObject(rawBody) ?: return null
        val keys = listOf("error_description", "msg", "message", "error")
        for (k in keys) {
            val v = obj[k]
            if (v is JsonPrimitive && v.isString && v.content.isNotBlank()) {
                return v.content
            }
        }
        return null
    }
}
