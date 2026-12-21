package com.example.core

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentGold
import com.example.ui.theme.AccentPurple
import com.example.ui.theme.BrandPrimary
import com.example.ui.theme.BrandSecondary
import com.example.ui.theme.Telecom9Mobile
import com.example.ui.theme.TelecomAirtel
import com.example.ui.theme.TelecomGlo
import com.example.ui.theme.TelecomMtn

data class ProviderBadgeInfo(
    val code: String,
    val name: String,
    val shortLabel: String,
    val bgColor: Color,
    val fgColor: Color,
    @DrawableRes val logoRes: Int? = null
)

data class DataPlan(
    val id: String,
    val network: String,
    val category: String,
    val sizeLabel: String,
    val validity: String,
    val price: Double,
    val apiCode: String
)

data class CablePlan(
    val id: String,
    val provider: String,
    val name: String,
    val price: Double
)

data class ExamProduct(
    val code: String,
    val name: String,
    val description: String,
    val price: Double
)

data class BankAppInfo(
    val name: String,
    val packageName: String,
    val shortCode: String,
    val brandColor: Color,
    val playStoreFallback: String,
    @DrawableRes val logoRes: Int? = null
)

object ProviderCatalog {
    val telecoms = listOf(
        ProviderBadgeInfo("MTN", "MTN Nigeria", "MTN", TelecomMtn, Color(0xFF1A1A1A), R.drawable.ic_provider_mtn),
        ProviderBadgeInfo("Airtel", "Airtel Nigeria", "airtel", TelecomAirtel, Color.White, R.drawable.ic_provider_airtel),
        ProviderBadgeInfo("GLO", "Globacom", "GLO", TelecomGlo, Color.White, R.drawable.ic_provider_glo),
        ProviderBadgeInfo("9mobile", "9mobile", "9mob", Telecom9Mobile, Color.White, R.drawable.ic_provider_9mobile)
    )

    val discos = listOf(
        ProviderBadgeInfo("AEDC", "Abuja Electric (AEDC)", "AEDC", Color(0xFF005B96), Color.White, R.drawable.ic_provider_aedc),
        ProviderBadgeInfo("BEDC", "Benin Electric (BEDC)", "BEDC", Color(0xFF1D4ED8), Color.White, R.drawable.ic_provider_bedc),
        ProviderBadgeInfo("EEDC", "Enugu Electric (EEDC)", "EEDC", Color(0xFF0D9488), Color.White, R.drawable.ic_provider_eedc),
        ProviderBadgeInfo("EKEDC", "Eko Electric (EKEDC)", "EKEDC", Color(0xFFE11D48), Color.White, R.drawable.ic_provider_ekedc),
        ProviderBadgeInfo("IBEDC", "Ibadan Electric (IBEDC)", "IBEDC", Color(0xFF7C3AED), Color.White, R.drawable.ic_provider_ibedc),
        ProviderBadgeInfo("IKEDC", "Ikeja Electric (IKEDC)", "IKEDC", Color(0xFFEA580C), Color.White, R.drawable.ic_provider_ikedc),
        ProviderBadgeInfo("JED", "Jos Electric (JED)", "JED", Color(0xFF047857), Color.White, R.drawable.ic_provider_jed),
        ProviderBadgeInfo("KAEDCO", "Kaduna Electric (KAEDCO)", "KAED", Color(0xFFB45309), Color.White, R.drawable.ic_provider_kaedco),
        ProviderBadgeInfo("KEDCO", "Kano Electric (KEDCO)", "KEDCO", Color(0xFF4338CA), Color.White, R.drawable.ic_provider_kedco),
        ProviderBadgeInfo("PHED", "Port Harcourt Electric (PHED)", "PHED", Color(0xFF0F766E), Color.White, R.drawable.ic_provider_phed)
    )

    val cableProviders = listOf(
        ProviderBadgeInfo("DStv", "DStv", "DStv", Color(0xFF0066B3), Color.White, R.drawable.ic_provider_dstv),
        ProviderBadgeInfo("GOtv", "GOtv", "GOtv", Color(0xFF00A859), Color.White, R.drawable.ic_provider_gotv),
        ProviderBadgeInfo("Showmax", "Showmax", "SHOW", Color(0xFFE50914), Color.White, R.drawable.ic_provider_showmax),
        ProviderBadgeInfo("StarTimes", "StarTimes", "STAR", Color(0xFFFF6600), Color.White, R.drawable.ic_provider_startimes)
    )

    val examProviders = listOf(
        ProviderBadgeInfo("WAEC", "WAEC Result Checker", "WAEC", Color(0xFF1E3A8A), Color.White, R.drawable.ic_provider_waec),
        ProviderBadgeInfo("NECO", "NECO Token", "NECO", Color(0xFF065F46), Color.White, R.drawable.ic_provider_neco),
        ProviderBadgeInfo("JAMB", "JAMB e-PIN", "JAMB", Color(0xFF991B1B), Color.White, R.drawable.ic_provider_jamb),
        ProviderBadgeInfo("NABTEB", "NABTEB PIN", "NAB", Color(0xFF5B21B6), Color.White, R.drawable.ic_provider_nabteb)
    )

    val nigerianBanks = listOf(
        BankAppInfo("OPay", "team.opay.pay", "OP", Color(0xFF00B875), "https://play.google.com/store/apps/details?id=team.opay.pay", R.drawable.ic_bank_opay),
        BankAppInfo("PalmPay", "com.transsnet.palmpay", "PP", Color(0xFF6B21A8), "https://play.google.com/store/apps/details?id=com.transsnet.palmpay", R.drawable.ic_bank_palmpay),
        BankAppInfo("Kuda", "com.kudabank.app", "KD", Color(0xFF40196D), "https://play.google.com/store/apps/details?id=com.kudabank.app", R.drawable.ic_bank_kuda),
        BankAppInfo("Moniepoint", "com.moniepoint.personal", "MP", Color(0xFF0369A1), "https://play.google.com/store/apps/details?id=com.moniepoint.personal", R.drawable.ic_bank_moniepoint),
        BankAppInfo("Moniepoint Biz", "com.teamapt.moniepoint.business", "MB", Color(0xFF0284C7), "https://play.google.com/store/apps/details?id=com.teamapt.moniepoint.business", R.drawable.ic_bank_moniepoint),
        BankAppInfo("GTWorld", "com.gtbank.gtworldv1", "GT", Color(0xFFD9480F), "https://play.google.com/store/apps/details?id=com.gtbank.gtworldv1", R.drawable.ic_bank_gtworld),
        BankAppInfo("Zenith", "com.zenithbank.eazymoney", "ZB", Color(0xFFC92A2A), "https://play.google.com/store/apps/details?id=com.zenithbank.eazymoney", R.drawable.ic_bank_zenith),
        BankAppInfo("Access", "com.accessbank.nextgen", "AC", Color(0xFFF59E0B), "https://play.google.com/store/apps/details?id=com.accessbank.nextgen", R.drawable.ic_bank_access),
        BankAppInfo("FirstMobile", "com.firstbank.firstmobile", "FB", Color(0xFF003366), "https://play.google.com/store/apps/details?id=com.firstbank.firstmobile", R.drawable.ic_bank_firstbank),
        BankAppInfo("UBA", "com.uba.vericash", "UB", Color(0xFFB91C1C), "https://play.google.com/store/apps/details?id=com.uba.vericash", R.drawable.ic_bank_uba),
        BankAppInfo("Stanbic IBTC", "com.stanbicibtc.mobilebanking", "SB", Color(0xFF0033A1), "https://play.google.com/store/apps/details?id=com.stanbicibtc.mobilebanking", R.drawable.ic_bank_stanbic)
    )

    val defaultDataPlans = listOf(
        // MTN
        DataPlan("mtn_sme_500", "MTN", "SME", "500MB", "30 days", 155.0, "mtn_sme_500mb"),
        DataPlan("mtn_sme_1", "MTN", "SME", "1GB", "30 days", 285.0, "mtn_sme_1gb"),
        DataPlan("mtn_sme_2", "MTN", "SME", "2GB", "30 days", 560.0, "mtn_sme_2gb"),
        DataPlan("mtn_sme_5", "MTN", "SME", "5GB", "30 days", 1380.0, "mtn_sme_5gb"),
        DataPlan("mtn_cg_1", "MTN", "Corporate", "1GB", "30 days", 310.0, "mtn_cg_1gb"),
        DataPlan("mtn_cg_3", "MTN", "Corporate", "3GB", "30 days", 900.0, "mtn_cg_3gb"),
        DataPlan("mtn_cg_10", "MTN", "Corporate", "10GB", "30 days", 2950.0, "mtn_cg_10gb"),
        DataPlan("mtn_gift_2_5", "MTN", "Gifting", "2.5GB", "2 days", 650.0, "mtn_gift_2500mb"),
        // Airtel
        DataPlan("air_cg_500", "Airtel", "Corporate", "500MB", "30 days", 160.0, "airtel_cg_500mb"),
        DataPlan("air_cg_1", "Airtel", "Corporate", "1GB", "30 days", 295.0, "airtel_cg_1gb"),
        DataPlan("air_cg_2", "Airtel", "Corporate", "2GB", "30 days", 585.0, "airtel_cg_2gb"),
        DataPlan("air_cg_5", "Airtel", "Corporate", "5GB", "30 days", 1450.0, "airtel_cg_5gb"),
        DataPlan("air_gift_3", "Airtel", "Gifting", "3GB", "30 days", 1200.0, "airtel_gift_3gb"),
        DataPlan("air_gift_10", "Airtel", "Gifting", "10GB", "30 days", 3100.0, "airtel_gift_10gb"),
        // GLO
        DataPlan("glo_cg_500", "GLO", "Corporate", "500MB", "30 days", 145.0, "glo_cg_500mb"),
        DataPlan("glo_cg_1", "GLO", "Corporate", "1GB", "30 days", 270.0, "glo_cg_1gb"),
        DataPlan("glo_cg_2", "GLO", "Corporate", "2GB", "30 days", 540.0, "glo_cg_2gb"),
        DataPlan("glo_cg_5", "GLO", "Corporate", "5GB", "30 days", 1320.0, "glo_cg_5gb"),
        DataPlan("glo_gift_7_5", "GLO", "Gifting", "7.5GB", "30 days", 2100.0, "glo_gift_7500mb"),
        // 9mobile
        DataPlan("9m_cg_500", "9mobile", "Corporate", "500MB", "30 days", 140.0, "9mobile_cg_500mb"),
        DataPlan("9m_cg_1", "9mobile", "Corporate", "1GB", "30 days", 260.0, "9mobile_cg_1gb"),
        DataPlan("9m_cg_2", "9mobile", "Corporate", "2GB", "30 days", 510.0, "9mobile_cg_2gb"),
        DataPlan("9m_cg_5", "9mobile", "Corporate", "5GB", "30 days", 1260.0, "9mobile_cg_5gb")
    )

    val defaultCablePlans = listOf(
        CablePlan("dstv_padi", "DStv", "DStv Padi", 3600.0),
        CablePlan("dstv_yanga", "DStv", "DStv Yanga", 5100.0),
        CablePlan("dstv_confam", "DStv", "DStv Confam", 9300.0),
        CablePlan("dstv_compact", "DStv", "DStv Compact", 15700.0),
        CablePlan("gotv_smallie", "GOtv", "GOtv Smallie", 1575.0),
        CablePlan("gotv_jinja", "GOtv", "GOtv Jinja", 3300.0),
        CablePlan("gotv_jolli", "GOtv", "GOtv Jolli", 4850.0),
        CablePlan("gotv_max", "GOtv", "GOtv Max", 7200.0),
        CablePlan("show_mobile", "Showmax", "Showmax Mobile", 1600.0),
        CablePlan("show_ent", "Showmax", "Showmax Entertainment", 3500.0),
        CablePlan("star_nova", "StarTimes", "Nova Bouquet", 1900.0),
        CablePlan("star_basic", "StarTimes", "Basic Bouquet", 3300.0),
        CablePlan("star_classic", "StarTimes", "Classic Bouquet", 5000.0)
    )

    val defaultExamProducts = listOf(
        ExamProduct("WAEC", "WAEC Result Checker", "Instant scratch card PIN & Serial", 3450.0),
        ExamProduct("NECO", "NECO Result Token", "Instant 12-digit verification token", 1250.0),
        ExamProduct("JAMB", "JAMB e-PIN (UTME)", "Profile code e-PIN without mock", 7700.0),
        ExamProduct("NABTEB", "NABTEB Result PIN", "Result checker PIN & Serial", 1100.0)
    )

    fun badgeFor(code: String): ProviderBadgeInfo {
        val all = telecoms + discos + cableProviders + examProviders
        return all.firstOrNull { it.code.equals(code, ignoreCase = true) }
            ?: ProviderBadgeInfo(code, code, code.take(4).uppercase(), BrandPrimary, Color.White)
    }

    fun accentForService(serviceType: String): Color = when (serviceType.uppercase()) {
        "AIRTIME" -> BrandPrimary
        "DATA" -> AccentCyan
        "ELECTRICITY" -> AccentGold
        "CABLE_TV" -> AccentPurple
        "EDUCATION" -> Color(0xFF1E3A8A)
        "WALLET_FUNDING" -> BrandSecondary
        else -> BrandPrimary
    }
}
