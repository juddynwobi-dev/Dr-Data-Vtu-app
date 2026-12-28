package com.example.ui.state

import com.example.core.AppLockMode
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

object ForumLimits {
    const val TITLE_MIN = 3
    const val TITLE_MAX = 120
    const val BODY_MIN = 5
    const val BODY_MAX = 3000
    const val REPLY_MIN = 1
    const val REPLY_MAX = 3000
    const val REPORT_MIN = 5
    const val REPORT_MAX = 500
    const val LOCKED_MESSAGE_MAX = 200
}

data class ForumReply(
    val id: String,
    val postId: String = "",
    val userId: String = "",
    val author: String,
    val body: String,
    val createdAt: String,
    val isEdited: Boolean = false
)

data class ForumTopic(
    val id: String,
    val userId: String = "",
    val title: String,
    val category: String,
    val author: String,
    val body: String,
    val likes: Int,
    val likedByMe: Boolean = false,
    val isPinned: Boolean = false,
    val createdAt: String,
    val isEdited: Boolean = false,
    val replies: List<ForumReply> = emptyList()
)

data class ForumReport(
    val id: String,
    val targetType: String,
    val postId: String,
    val replyId: String?,
    val reason: String,
    val status: String,
    val createdAt: String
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
    val appLockMode: AppLockMode = AppLockMode.OFF,
    val appLockFailedAttempts: Int = 0,
    val appLockLockedUntilMs: Long = 0L,
    val appLockError: String? = null,
    val appLockInfo: String? = null,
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
    val forumTopics: List<ForumTopic> = emptyList(),
    val forumReports: List<ForumReport> = emptyList(),
    val isLoadingForum: Boolean = false,
    val isSubmittingForum: Boolean = false,
    val isForumAdmin: Boolean = false,
    val isForumLocked: Boolean = false,
    val forumLockedMessage: String = "",
    val isUpdatingForumLock: Boolean = false,
    val forumError: String? = null,
    val forumReportsError: String? = null,
    val isLoadingForumReports: Boolean = false,
    val forumLoadedOnce: Boolean = false,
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
