package com.example.ui.state

import com.example.core.CablePlan
import com.example.core.DataPlan
import com.example.core.ExamProduct
import com.example.core.ProviderCatalog
import com.example.core.VariableServiceRate
import com.example.data.local.BeneficiaryEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UserProfileEntity

data class AppNotification(
    val id: String,
    val title: String,
    val body: String,
    val timestamp: Long = System.currentTimeMillis(),
    val category: String = "SYSTEM",
    val isRead: Boolean = false
)

data class ForumReply(
    val id: String,
    val author: String,
    val body: String,
    val createdAt: String
)

data class ForumTopic(
    val id: String,
    val title: String,
    val category: String,
    val author: String,
    val body: String,
    val likes: Int,
    val likedByMe: Boolean = false,
    val isPinned: Boolean = false,
    val createdAt: String,
    val replies: List<ForumReply> = emptyList()
)

enum class AppStage {
    SPLASH,
    AUTH,
    CREATE_PIN,
    ENTER_PIN,
    READY
}

enum class AuthMode {
    LOGIN,
    SIGN_IN_OTP,
    SIGN_UP,
    SIGN_UP_OTP,
    FORGOT_PASSWORD,
    FORGOT_OTP,
    RESET_NEW_PASSWORD,
    CHANGE_EMAIL,
    CHANGE_EMAIL_OTP
}

enum class TxFilter(val key: String, val label: String) {
    ALL("ALL", "All"),
    AIRTIME("AIRTIME", "Airtime"),
    DATA("DATA", "Data"),
    ELECTRICITY("ELECTRICITY", "Electricity"),
    CABLE_TV("CABLE_TV", "Cable TV"),
    EDUCATION("EDUCATION", "Education"),
    WALLET_FUNDING("WALLET_FUNDING", "Funding")
}

data class DrDataUiState(
    val stage: AppStage = AppStage.SPLASH,
    val authMode: AuthMode = AuthMode.LOGIN,
    val isLoading: Boolean = false,
    val isPurchasingVtu: Boolean = false,
    val isSyncingPrices: Boolean = false,
    val isLiveBackend: Boolean = false,
    val statusBanner: String? = null,
    val errorMessage: String? = null,
    val authEmailError: String? = null,
    val infoMessage: String? = null,
    val isBalanceHidden: Boolean = false,
    val isAppLocked: Boolean = false,
    val darkModeOverride: Boolean? = null,
    val securityWarning: String? = null,
    val profile: UserProfileEntity? = null,
    val transactions: List<TransactionEntity> = emptyList(),
    val phoneBeneficiaries: List<BeneficiaryEntity> = emptyList(),
    val meterBeneficiaries: List<BeneficiaryEntity> = emptyList(),
    val smartcardBeneficiaries: List<BeneficiaryEntity> = emptyList(),
    val examBeneficiaries: List<BeneficiaryEntity> = emptyList(),
    val dataPlans: List<DataPlan> = emptyList(),
    val cablePlans: List<CablePlan> = emptyList(),
    val examProducts: List<ExamProduct> = emptyList(),
    val airtimeRates: List<VariableServiceRate> = emptyList(),
    val electricityRates: List<VariableServiceRate> = emptyList(),
    val priceSyncError: String? = null,
    val pricesLoadedOnce: Boolean = false,
    val selectedTxFilter: TxFilter = TxFilter.ALL,
    val notifications: List<AppNotification> = emptyList(),
    val activeReceipt: TransactionEntity? = null,
    val showSupportDialog: Boolean = false,
    val showFundSheet: Boolean = false,
    val apiKeyInfo: com.example.data.remote.SupabaseService.ApiKeyInfo? = null,
    val isLoadingApiKeyInfo: Boolean = false,
    val isGeneratingApiKey: Boolean = false,
    val apiKeyError: String? = null,
    val webhookUrl: String = "",
    val dailyApiCalls: Int = 0,
    val rateLimitPerMin: Int = 120,
    val forumTopics: List<ForumTopic> = defaultForumTopics(),
    val activeForumCategory: String = "All",
    val lastPriceSyncLabel: String = "Loading live prices...",
    val pendingOtpEmail: String = "",
    val pendingOtpFullName: String = "",
    val pendingOtpPhone: String = "",
    val otpCountdownNonce: Int = 0,
    val emailChangeModalOpen: Boolean = false,
    val pendingNewEmail: String = "",
    val emailChangeRequiresBoth: Boolean = false,
    val emailChangeOldVerified: Boolean = false,
    val emailChangeNewVerified: Boolean = false,
    val emailChangeError: String? = null,
    val emailChangeInfo: String? = null,
    val emailChangeCountdownNonce: Int = 0,
    val isCreatingPermanentAccount: Boolean = false,
    val permanentAccountError: String? = null,
    val permanentAccountLoaded: Boolean = false,
    val permBankName: String? = null,
    val permAccountNumber: String? = null,
    val permAccountName: String? = null,
    val vaStatus: String? = null,
    val ninVerified: Boolean = false,
    val transactionPinHash: String? = null,
    val pinLoaded: Boolean = false,
    val isLoadingHistory: Boolean = false,
    val historyError: String? = null,
    val historyLoaded: Boolean = false,
    val isCreatingDynamicAccount: Boolean = false,
    val dynamicAccountError: String? = null
) {
    val hasTransactionPin: Boolean
        get() = !transactionPinHash.isNullOrBlank()

    // Decide permanent account solely from users.permanent_account_number.
    val hasActivePermanentAccount: Boolean
        get() = !permAccountNumber.isNullOrBlank() &&
            permAccountNumber.trim() != "—"

    val unreadNotificationsCount: Int
        get() = notifications.count { !it.isRead }

    fun airtimeRateFor(network: String): VariableServiceRate? {
        val targetServiceId = ProviderCatalog.airtimeServiceId(network)
        return airtimeRates.firstOrNull {
            it.serviceId.trim().equals(targetServiceId, ignoreCase = true)
        }
    }

    fun electricityRateFor(disco: String): VariableServiceRate? {
        val norm = ProviderCatalog.normalizeDiscoCode(disco)
        return electricityRates.firstOrNull {
            it.provider.equals(norm, true) || it.serviceId.equals(disco, true) ||
                ProviderCatalog.normalizeDiscoCode(it.serviceId).equals(norm, true)
        } ?: electricityRates.firstOrNull {
            it.provider.isBlank() || it.serviceId.equals("electricity", true) || it.serviceId.equals("all", true)
        } ?: electricityRates.firstOrNull()
    }

    val filteredTransactions: List<TransactionEntity>
        get() = if (selectedTxFilter == TxFilter.ALL) {
            transactions
        } else {
            transactions.filter { it.serviceType.equals(selectedTxFilter.key, ignoreCase = true) }
        }
}

fun defaultForumTopics(): List<ForumTopic> = listOf(
    ForumTopic(
        id = "topic_1",
        title = "Welcome to Dr Data Developer Hub & Webhook Best Practices",
        category = "Announcements",
        author = "Dr Data Core",
        body = "Use your Bearer API key from this hub to authenticate server-side calls to Gsubz-VTU-Services and verify HMAC webhook signatures before crediting customers.",
        likes = 24,
        isPinned = true,
        createdAt = "Today",
        replies = listOf(
            ForumReply(
                id = "r_1",
                author = "Tunde A.",
                body = "Thanks! Idempotency keys on reference made retrying electricity orders completely safe.",
                createdAt = "2h ago"
            )
        )
    ),
    ForumTopic(
        id = "topic_2",
        title = "Auto-detecting ported vs 07025 / 07026 MTN lines",
        category = "Integrations",
        author = "Chidinma O.",
        body = "Remember to check 5-digit prefixes (07025, 07026) before 4-digit prefixes when normalizing +2340 and 00234 numbers.",
        likes = 15,
        isPinned = false,
        createdAt = "Yesterday",
        replies = emptyList()
    ),
    ForumTopic(
        id = "topic_3",
        title = "Handling DisCo meter validation timeouts gracefully",
        category = "Troubleshooting",
        author = "Ibrahim M.",
        body = "Cache validated meter names for 5 minutes and show a clear retry CTA whenever a DisCo gateway returns pending.",
        likes = 9,
        isPinned = false,
        createdAt = "2d ago",
        replies = emptyList()
    )
)
