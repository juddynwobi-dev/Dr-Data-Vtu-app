package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.CablePlan
import com.example.core.DataPlan
import com.example.core.ExamProduct
import com.example.core.NetworkUtils
import com.example.core.PhoneUtils
import com.example.core.ProviderCatalog
import com.example.ui.components.NetworkDetectedPill
import com.example.ui.components.PinConfirmDialog
import com.example.ui.components.ProviderBadge
import com.example.ui.state.DrDataUiState
import com.example.ui.theme.StatusSuccess

@Composable
fun SubScreenHeader(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("subscreen_back_btn")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Navigate back")
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing?.invoke()
    }
}

@Composable
private fun PriceLoadingCard(label: String = "Loading live prices...") {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(12.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun isOfflineErrorText(message: String?): Boolean {
    if (message.isNullOrBlank()) return false
    val m = message.lowercase()
    return m.contains("internet") || m.contains("network") || m.contains("offline") || m.contains("connection")
}

@Composable
private fun PriceErrorRetryCard(
    message: String,
    onRetry: () -> Unit,
    isOffline: Boolean = isOfflineErrorText(message)
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(if (isOffline) "network_error_card" else "price_error_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (isOffline) {
                Icon(
                    imageVector = Icons.Filled.WifiOff,
                    contentDescription = "No network connection",
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onRetry,
                modifier = Modifier.testTag("retry_prices_btn")
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Retry")
            }
        }
    }
}

@Composable
private fun PriceEmptyCard(
    message: String,
    onRetry: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = onRetry,
                modifier = Modifier.testTag("retry_empty_prices_btn")
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Refresh Prices")
            }
        }
    }
}

private fun formatPercent(pct: Double): String {
    return if (pct % 1.0 == 0.0) "${pct.toInt()}%" else "$pct%"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AirtimeScreen(
    state: DrDataUiState,
    onBack: () -> Unit,
    onRefreshPrices: () -> Unit,
    verifyPin: (String) -> Boolean,
    onPurchase: (provider: String, serviceId: String?, phone: String, amount: Double, cashbackRate: Double) -> Unit
) {
    LaunchedEffect(Unit) {
        onRefreshPrices()
    }

    val defaultNetwork = remember(state.profile?.phone) {
        PhoneUtils.detectNetworkFromPhone(state.profile?.phone.orEmpty()) ?: "MTN"
    }
    var selectedNetwork by remember { mutableStateOf(defaultNetwork) }
    var phone by remember { mutableStateOf(state.profile?.phone.orEmpty()) }
    var amountText by remember { mutableStateOf("500") }
    var showPin by remember { mutableStateOf(false) }

    val detected = remember(phone) { PhoneUtils.detectNetworkFromPhone(phone) }
    LaunchedEffect(detected) {
        if (detected != null) selectedNetwork = detected
    }
    val liveRate = state.airtimeRateFor(selectedNetwork)
    val cashbackPercent = if (state.priceSyncError == null) liveRate?.cashbackPercent else null
    val hasCashbackRow = cashbackPercent != null
    val cashbackRate = (cashbackPercent ?: 0.0) / 100.0
    val minAmount = liveRate?.minAmount
    val amount = amountText.toDoubleOrNull() ?: 0.0
    val belowMinAmount = minAmount != null && amount > 0.0 && amount < minAmount
    val amountValid = if (minAmount != null) amount >= minAmount else amount >= 50.0
    val cashback = if (cashbackPercent != null) {
        ProviderCatalog.calculateCashbackFloor(amount, cashbackPercent)
    } else 0.0
    val subtitle = when {
        state.isSyncingPrices && liveRate == null -> "Loading live cashback rate..."
        state.priceSyncError != null -> "Instant airtime recharge"
        cashbackPercent != null && cashbackPercent > 0.0 -> "Instant ${formatPercent(cashbackPercent)} live cashback"
        else -> "Instant airtime recharge"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SubScreenHeader(
                title = "Buy Airtime",
                subtitle = subtitle,
                onBack = onBack,
                trailing = {
                    IconButton(onClick = onRefreshPrices, modifier = Modifier.testTag("airtime_refresh_prices_btn")) {
                        if (state.isSyncingPrices) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh live cashback")
                        }
                    }
                }
            )
        }

        if (state.priceSyncError != null) {
            item { PriceErrorRetryCard(state.priceSyncError, onRefreshPrices) }
        }

        item {
            Text("Select Network", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ProviderCatalog.telecoms.forEach { tel ->
                    val active = selectedNetwork.equals(tel.code, true)
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedNetwork = tel.code }
                            .then(
                                if (active) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp))
                                else Modifier
                            )
                            .testTag("airtime_net_${tel.code.lowercase()}"),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ProviderBadge(tel.code, size = 36.dp, selected = active)
                            Text(tel.code, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        if (state.phoneBeneficiaries.isNotEmpty()) {
            item {
                Text("Recent Contacts", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.phoneBeneficiaries) { b ->
                        FilterChip(
                            selected = phone == b.identifier,
                            onClick = {
                                phone = b.identifier
                                selectedNetwork = b.provider
                            },
                            label = { Text("${b.label} (${b.identifier.takeLast(4)})") }
                        )
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = phone,
                onValueChange = { if (it.length <= 18) phone = it },
                label = { Text("Phone Number") },
                placeholder = { Text("0803 123 4567 or +234...") },
                leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                trailingIcon = {
                    if (detected != null) {
                        Box(Modifier.padding(end = 8.dp)) { NetworkDetectedPill(detected) }
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("airtime_phone_input"),
                shape = RoundedCornerShape(14.dp)
            )
        }

        item {
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter(Char::isDigit) },
                label = { Text("Amount (₦)") },
                isError = belowMinAmount,
                supportingText = when {
                    belowMinAmount && minAmount != null -> {
                        { Text("Minimum amount for $selectedNetwork is ${PhoneUtils.formatNaira(minAmount)}.") }
                    }
                    minAmount != null -> {
                        { Text("Minimum: ${PhoneUtils.formatNaira(minAmount)}") }
                    }
                    else -> null
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("airtime_amount_input"),
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(100, 200, 500, 1000, 2000, 5000).forEach { preset ->
                    FilterChip(
                        selected = amountText == preset.toString(),
                        onClick = { amountText = preset.toString() },
                        label = { Text(PhoneUtils.formatNairaInt(preset)) }
                    )
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Order Breakdown", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    SummaryPair("Network", selectedNetwork)
                    SummaryPair("Normalized Phone", PhoneUtils.normalizeNigerianPhone(phone).ifBlank { "—" })
                    SummaryPair("Amount", PhoneUtils.formatNaira(amount))
                    if (hasCashbackRow && cashbackPercent != null) {
                        SummaryPair(
                            "Cashback (${formatPercent(cashbackPercent)})",
                            "+${PhoneUtils.formatNaira(cashback)}",
                            StatusSuccess
                        )
                    }
                }
            }
        }

        item {
            Button(
                onClick = { showPin = true },
                enabled = PhoneUtils.isValidNigerianPhone(phone) && amountValid && !state.isLoading,
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("airtime_pay_btn"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Pay ${PhoneUtils.formatNaira(amount)}")
            }
        }
    }

    if (showPin) {
        PinConfirmDialog(
            title = "Confirm Airtime Purchase",
            subtitle = "$selectedNetwork ${PhoneUtils.formatNaira(amount)} to ${PhoneUtils.normalizeNigerianPhone(phone)}",
            providerCode = selectedNetwork,
            biometricEnabled = state.profile?.biometricEnabled == true,
            verifyPin = verifyPin,
            onConfirmed = {
                showPin = false
                onPurchase(
                    selectedNetwork,
                    liveRate?.serviceId?.takeIf { it.isNotBlank() } ?: ProviderCatalog.airtimeServiceId(selectedNetwork),
                    PhoneUtils.normalizeNigerianPhone(phone),
                    amount,
                    cashbackRate
                )
            },
            onDismiss = { showPin = false }
        )
    }
}

@Composable
fun DataBundlesScreen(
    state: DrDataUiState,
    onBack: () -> Unit,
    onRefreshPrices: () -> Unit,
    verifyPin: (String) -> Boolean,
    onPurchase: (DataPlan, String) -> Unit
) {
    val context = LocalContext.current
    var offlineTapError by remember { mutableStateOf<String?>(null) }

    val refreshAndClearError = {
        offlineTapError = null
        onRefreshPrices()
    }

    LaunchedEffect(Unit) {
        refreshAndClearError()
    }

    val defaultNetwork = remember(state.profile?.phone) {
        PhoneUtils.detectNetworkFromPhone(state.profile?.phone.orEmpty()) ?: "MTN"
    }
    var selectedNetwork by remember { mutableStateOf(defaultNetwork) }
    var selectedCategory by remember { mutableStateOf("All") }
    var phone by remember { mutableStateOf(state.profile?.phone.orEmpty()) }
    var selectedPlan by remember { mutableStateOf<DataPlan?>(null) }

    val detected = remember(phone) { PhoneUtils.detectNetworkFromPhone(phone) }
    LaunchedEffect(detected) {
        if (detected != null) selectedNetwork = detected
    }

    val deviceOnline = NetworkUtils.isOnline(context)
    val isOfflineState = !deviceOnline || isOfflineErrorText(state.priceSyncError)
    val isOnlineWithLiveData = deviceOnline && state.priceSyncError == null && state.pricesLoadedOnce

    val plansForNet = remember(state.dataPlans, selectedNetwork) {
        state.dataPlans.filter { it.network.equals(selectedNetwork, true) }
    }
    val categories = remember(plansForNet, selectedNetwork, isOnlineWithLiveData) {
        if (!isOnlineWithLiveData) {
            emptyList()
        } else {
            val base = plansForNet.map { it.category }.distinct().toMutableList()
            // Only 9mobile includes a Daily category when online even if vtu_prices has no Daily rows.
            if (selectedNetwork.equals("9mobile", ignoreCase = true) &&
                base.none { it.equals("Daily", ignoreCase = true) }
            ) {
                base.add(0, "Daily")
            }
            listOf("All") + base
        }
    }
    val filteredPlans = remember(plansForNet, selectedCategory) {
        if (selectedCategory == "All") plansForNet
        else plansForNet.filter { it.category.equals(selectedCategory, ignoreCase = true) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SubScreenHeader(
                title = "Data Bundles",
                subtitle = state.lastPriceSyncLabel,
                onBack = onBack,
                trailing = {
                    IconButton(
                        onClick = refreshAndClearError,
                        modifier = Modifier.testTag("data_refresh_prices_btn")
                    ) {
                        if (state.isSyncingPrices) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh live prices")
                        }
                    }
                }
            )
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ProviderCatalog.telecoms.forEach { tel ->
                    val active = selectedNetwork.equals(tel.code, true)
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                selectedNetwork = tel.code
                                selectedCategory = "All"
                            }
                            .then(
                                if (active) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp))
                                else Modifier
                            ),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ProviderBadge(tel.code, size = 34.dp, selected = active)
                            Text(tel.code, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = phone,
                onValueChange = { if (it.length <= 18) phone = it },
                label = { Text("Recipient Phone") },
                trailingIcon = {
                    if (detected != null) {
                        Box(Modifier.padding(end = 8.dp)) { NetworkDetectedPill(detected) }
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("data_phone_input"),
                shape = RoundedCornerShape(14.dp)
            )
        }

        if (state.phoneBeneficiaries.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.phoneBeneficiaries) { b ->
                        FilterChip(
                            selected = phone == b.identifier,
                            onClick = {
                                phone = b.identifier
                                selectedNetwork = b.provider
                            },
                            label = { Text(b.label) }
                        )
                    }
                }
            }
        }

        if (categories.size > 1) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) },
                            modifier = Modifier.testTag("data_cat_${cat.lowercase()}")
                        )
                    }
                }
            }
        }

        if (offlineTapError != null && state.priceSyncError == null) {
            item {
                PriceErrorRetryCard(
                    message = offlineTapError!!,
                    onRetry = refreshAndClearError,
                    isOffline = true
                )
            }
        }

        when {
            state.isSyncingPrices && state.dataPlans.isEmpty() -> {
                item { PriceLoadingCard("Loading live $selectedNetwork data plans...") }
            }
            state.priceSyncError != null -> {
                item {
                    PriceErrorRetryCard(
                        message = state.priceSyncError,
                        onRetry = refreshAndClearError,
                        isOffline = isOfflineState
                    )
                }
            }
            !deviceOnline -> {
                item {
                    PriceErrorRetryCard(
                        message = NetworkUtils.OFFLINE_MESSAGE,
                        onRetry = refreshAndClearError,
                        isOffline = true
                    )
                }
            }
            filteredPlans.isEmpty() -> {
                val emptyText = if (
                    selectedNetwork.equals("9mobile", ignoreCase = true) &&
                    selectedCategory.equals("Daily", ignoreCase = true)
                ) {
                    "No data plans available"
                } else {
                    "No data plans available for $selectedNetwork."
                }
                item { PriceEmptyCard(emptyText, refreshAndClearError) }
            }
            else -> {
                items(filteredPlans, key = { it.id }) { plan ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (!NetworkUtils.isOnline(context)) {
                                    offlineTapError = NetworkUtils.OFFLINE_MESSAGE
                                } else if (PhoneUtils.isValidNigerianPhone(phone)) {
                                    offlineTapError = null
                                    selectedPlan = plan
                                }
                            }
                            .testTag("data_plan_${plan.id}"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProviderBadge(plan.network, size = 40.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${plan.network} ${plan.sizeLabel}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "${plan.category} • ${plan.validity}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                PhoneUtils.formatNaira(plan.price),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    selectedPlan?.let { plan ->
        PinConfirmDialog(
            title = "Confirm Data Bundle",
            subtitle = "${plan.network} ${plan.sizeLabel} (${plan.category}) • ${PhoneUtils.formatNaira(plan.price)} to ${PhoneUtils.normalizeNigerianPhone(phone)}",
            providerCode = plan.network,
            biometricEnabled = state.profile?.biometricEnabled == true,
            verifyPin = verifyPin,
            onConfirmed = {
                selectedPlan = null
                if (!NetworkUtils.isOnline(context)) {
                    offlineTapError = NetworkUtils.OFFLINE_MESSAGE
                } else {
                    onPurchase(plan, PhoneUtils.normalizeNigerianPhone(phone))
                }
            },
            onDismiss = { selectedPlan = null }
        )
    }
}

@Composable
fun BillsScreen(
    initialTab: Int,
    state: DrDataUiState,
    onBack: () -> Unit,
    onRefreshPrices: () -> Unit,
    verifyPin: (String) -> Boolean,
    onPayElectricity: (disco: String, serviceId: String?, meter: String, meterType: String, amount: Double, customerName: String, cashbackRate: Double) -> Unit,
    onPayCable: (CablePlan, smartcard: String, customerName: String) -> Unit,
    onPayEducation: (ExamProduct, qty: Int, profileCode: String) -> Unit
) {
    var activeTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    val tabs = listOf("Electricity", "Cable TV", "Education")

    LaunchedEffect(activeTab) {
        onRefreshPrices()
    }

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
    ) {
        Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            SubScreenHeader(
                title = "Bill Payments",
                subtitle = state.lastPriceSyncLabel,
                onBack = onBack,
                trailing = {
                    IconButton(onClick = onRefreshPrices, modifier = Modifier.testTag("bills_refresh_btn")) {
                        if (state.isSyncingPrices) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh prices")
                        }
                    }
                }
            )
        }
        TabRow(selectedTabIndex = activeTab) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = activeTab == idx,
                    onClick = { activeTab = idx },
                    text = { Text(label) },
                    modifier = Modifier.testTag("bills_tab_$idx")
                )
            }
        }
        when (activeTab) {
            0 -> ElectricityTabContent(state, onRefreshPrices, verifyPin, onPayElectricity)
            1 -> CableTvTabContent(state, onRefreshPrices, verifyPin, onPayCable)
            else -> EducationTabContent(state, onRefreshPrices, verifyPin, onPayEducation)
        }
    }
}

@Composable
private fun ElectricityTabContent(
    state: DrDataUiState,
    onRefreshPrices: () -> Unit,
    verifyPin: (String) -> Boolean,
    onPay: (String, String?, String, String, Double, String, Double) -> Unit
) {
    var selectedDisco by remember { mutableStateOf("IKEDC") }
    var meterType by remember { mutableStateOf("Prepaid") }
    var meterNumber by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("2000") }
    var verifiedName by remember { mutableStateOf<String?>(null) }
    var showPin by remember { mutableStateOf(false) }

    val amount = amountText.toDoubleOrNull() ?: 0.0
    val liveRate = state.electricityRateFor(selectedDisco)
    val cashbackPercent = liveRate?.cashbackPercent ?: 0.0
    val cashbackRate = cashbackPercent / 100.0
    val cashback = ProviderCatalog.calculateCashbackFloor(amount, cashbackPercent)

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state.priceSyncError != null) {
            item { PriceErrorRetryCard(state.priceSyncError, onRefreshPrices) }
        }

        item {
            Text("Select DisCo", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(ProviderCatalog.discos) { disco ->
                    val active = selectedDisco == disco.code
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                selectedDisco = disco.code
                                verifiedName = null
                            }
                            .padding(4.dp)
                    ) {
                        ProviderBadge(disco.code, size = 48.dp, selected = active)
                        Spacer(Modifier.height(4.dp))
                        Text(disco.code, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Prepaid", "Postpaid").forEach { t ->
                    FilterChip(selected = meterType == t, onClick = { meterType = t }, label = { Text(t) })
                }
            }
        }

        if (state.meterBeneficiaries.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.meterBeneficiaries) { b ->
                        FilterChip(
                            selected = meterNumber == b.identifier,
                            onClick = {
                                meterNumber = b.identifier
                                selectedDisco = b.provider
                                verifiedName = b.label
                            },
                            label = { Text("${b.provider} ${b.identifier.takeLast(4)}") }
                        )
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = meterNumber,
                onValueChange = {
                    meterNumber = it.filter(Char::isDigit).take(13)
                    verifiedName = null
                },
                label = { Text("Meter Number") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("meter_number_input"),
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = {
                    if (meterNumber.length >= 6) {
                        verifiedName = "$selectedDisco $meterType Customer (${meterNumber.takeLast(4)})"
                    }
                },
                enabled = meterNumber.length >= 6,
                modifier = Modifier.testTag("validate_meter_btn")
            ) {
                Text("Validate Meter")
            }
            verifiedName?.let {
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = StatusSuccess, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        item {
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter(Char::isDigit) },
                label = { Text("Amount (minimum ₦500)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = amountText.isNotEmpty() && amount < 500.0,
                supportingText = {
                    if (amountText.isNotEmpty() && amount < 500.0) Text("Minimum electricity payment is ₦500.")
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("electricity_amount_input"),
                shape = RoundedCornerShape(14.dp)
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SummaryPair("DisCo", "$selectedDisco ($meterType)")
                    SummaryPair("Amount", PhoneUtils.formatNaira(amount))
                    SummaryPair(
                        if (cashbackPercent > 0.0) "Cashback (${formatPercent(cashbackPercent)})" else "Cashback",
                        "+${PhoneUtils.formatNaira(cashback)}",
                        StatusSuccess
                    )
                }
            }
        }

        item {
            Button(
                onClick = { showPin = true },
                enabled = meterNumber.length >= 6 && amount >= 500.0 && !state.isLoading,
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("electricity_pay_btn"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Pay ${PhoneUtils.formatNaira(amount)}")
            }
        }
    }

    if (showPin) {
        PinConfirmDialog(
            title = "Confirm Electricity Payment",
            subtitle = "$selectedDisco $meterType • $meterNumber • ${PhoneUtils.formatNaira(amount)}",
            providerCode = selectedDisco,
            biometricEnabled = state.profile?.biometricEnabled == true,
            verifyPin = verifyPin,
            onConfirmed = {
                showPin = false
                onPay(
                    selectedDisco,
                    liveRate?.serviceId ?: selectedDisco.lowercase(),
                    meterNumber,
                    meterType,
                    amount,
                    verifiedName ?: "Meter Customer",
                    cashbackRate
                )
            },
            onDismiss = { showPin = false }
        )
    }
}

@Composable
private fun CableTvTabContent(
    state: DrDataUiState,
    onRefreshPrices: () -> Unit,
    verifyPin: (String) -> Boolean,
    onPay: (CablePlan, String, String) -> Unit
) {
    var selectedProvider by remember { mutableStateOf("DStv") }
    var smartcard by remember { mutableStateOf("") }
    var verifiedName by remember { mutableStateOf<String?>(null) }
    var pendingPlan by remember { mutableStateOf<CablePlan?>(null) }

    val plans = remember(state.cablePlans, selectedProvider) {
        state.cablePlans.filter { it.provider.equals(selectedProvider, true) }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ProviderCatalog.cableProviders.forEach { cp ->
                    val active = selectedProvider == cp.code
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                selectedProvider = cp.code
                                verifiedName = null
                            }
                            .then(
                                if (active) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp))
                                else Modifier
                            ),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ProviderBadge(cp.code, size = 34.dp, selected = active)
                            Text(cp.code, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        if (state.smartcardBeneficiaries.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.smartcardBeneficiaries) { b ->
                        FilterChip(
                            selected = smartcard == b.identifier,
                            onClick = {
                                smartcard = b.identifier
                                selectedProvider = b.provider
                                verifiedName = b.label
                            },
                            label = { Text("${b.provider} ${b.identifier.takeLast(4)}") }
                        )
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = smartcard,
                onValueChange = { smartcard = it.filter(Char::isDigit).take(12); verifiedName = null },
                label = { Text("Smartcard / IUC Number") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("smartcard_input"),
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = {
                    if (smartcard.length >= 6) {
                        verifiedName = "$selectedProvider Subscriber (${smartcard.takeLast(4)})"
                    }
                },
                enabled = smartcard.length >= 6,
                modifier = Modifier.testTag("validate_smartcard_btn")
            ) {
                Text("Validate Smartcard")
            }
            verifiedName?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = StatusSuccess, fontWeight = FontWeight.SemiBold)
            }
        }

        when {
            state.isSyncingPrices && state.cablePlans.isEmpty() -> {
                item { PriceLoadingCard("Loading live $selectedProvider bouquets...") }
            }
            state.priceSyncError != null -> {
                item { PriceErrorRetryCard(state.priceSyncError, onRefreshPrices) }
            }
            plans.isEmpty() -> {
                item { PriceEmptyCard("No active $selectedProvider plans found.", onRefreshPrices) }
            }
            else -> {
                items(plans, key = { it.id }) { plan ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (smartcard.length >= 6) pendingPlan = plan
                            },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(plan.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                PhoneUtils.formatNaira(plan.price),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    pendingPlan?.let { plan ->
        PinConfirmDialog(
            title = "Confirm Cable TV Renewal",
            subtitle = "${plan.name} for $smartcard • ${PhoneUtils.formatNaira(plan.price)}",
            providerCode = selectedProvider,
            biometricEnabled = state.profile?.biometricEnabled == true,
            verifyPin = verifyPin,
            onConfirmed = {
                pendingPlan = null
                onPay(plan, smartcard, verifiedName ?: "Cable Subscriber")
            },
            onDismiss = { pendingPlan = null }
        )
    }
}

@Composable
private fun EducationTabContent(
    state: DrDataUiState,
    onRefreshPrices: () -> Unit,
    verifyPin: (String) -> Boolean,
    onPay: (ExamProduct, Int, String) -> Unit
) {
    var selectedId by remember { mutableStateOf<String?>(null) }
    var quantity by remember { mutableIntStateOf(1) }
    var profileCode by remember { mutableStateOf("") }
    var showPin by remember { mutableStateOf(false) }

    val selected = remember(state.examProducts, selectedId) {
        state.examProducts.firstOrNull { it.id == selectedId } ?: state.examProducts.firstOrNull()
    }
    val total = (selected?.price ?: 0.0) * quantity

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when {
            state.isSyncingPrices && state.examProducts.isEmpty() -> {
                item { PriceLoadingCard("Loading live exam PIN prices...") }
            }
            state.priceSyncError != null -> {
                item { PriceErrorRetryCard(state.priceSyncError, onRefreshPrices) }
            }
            state.examProducts.isEmpty() -> {
                item { PriceEmptyCard("No active exam PIN products found.", onRefreshPrices) }
            }
            else -> {
                items(state.examProducts, key = { it.id }) { exam ->
                    val active = selected?.id == exam.id
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedId = exam.id }
                            .then(
                                if (active) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
                                else Modifier
                            ),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProviderBadge(exam.code, size = 44.dp, selected = active)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(exam.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(exam.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                PhoneUtils.formatNaira(exam.price),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (selected != null && selected.code.equals("JAMB", true)) {
                    item {
                        OutlinedTextField(
                            value = profileCode,
                            onValueChange = { profileCode = it.take(15) },
                            label = { Text("JAMB Profile Code") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Quantity", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1, 2, 3, 5).forEach { q ->
                                FilterChip(selected = quantity == q, onClick = { quantity = q }, label = { Text("x$q") })
                            }
                        }
                    }
                }

                if (selected != null) {
                    item {
                        Button(
                            onClick = { showPin = true },
                            enabled = !state.isLoading && (!selected.code.equals("JAMB", true) || profileCode.isNotBlank()),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("education_pay_btn"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Buy ${selected.code} (x$quantity) • ${PhoneUtils.formatNaira(total)}")
                        }
                    }
                }
            }
        }
    }

    if (showPin && selected != null) {
        PinConfirmDialog(
            title = "Confirm Exam PIN Order",
            subtitle = "${selected.name} x$quantity • ${PhoneUtils.formatNaira(total)}",
            providerCode = selected.code,
            biometricEnabled = state.profile?.biometricEnabled == true,
            verifyPin = verifyPin,
            onConfirmed = {
                showPin = false
                onPay(selected, quantity, profileCode.ifBlank { selected.code })
            },
            onDismiss = { showPin = false }
        )
    }
}

@Composable
private fun SummaryPair(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = valueColor)
    }
}
