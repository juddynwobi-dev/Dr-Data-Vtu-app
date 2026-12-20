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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.DataPlan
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AirtimeScreen(
    state: DrDataUiState,
    onBack: () -> Unit,
    verifyPin: (String) -> Boolean,
    onPurchase: (provider: String, phone: String, amount: Double) -> Unit
) {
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
    val amount = amountText.toDoubleOrNull() ?: 0.0
    val cashback = amount * 0.02

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { SubScreenHeader("Buy Airtime", "Instant 2% cashback on every recharge", onBack) }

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
                    SummaryPair("Cashback Earned (2%)", "+${PhoneUtils.formatNaira(cashback)}", StatusSuccess)
                }
            }
        }

        item {
            Button(
                onClick = { showPin = true },
                enabled = PhoneUtils.isValidNigerianPhone(phone) && amount >= 50.0 && !state.isLoading,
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
                onPurchase(selectedNetwork, PhoneUtils.normalizeNigerianPhone(phone), amount)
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

    val plansForNet = remember(state.dataPlans, selectedNetwork) {
        state.dataPlans.filter { it.network.equals(selectedNetwork, true) }
    }
    val categories = remember(plansForNet) {
        listOf("All") + plansForNet.map { it.category }.distinct()
    }
    val filteredPlans = remember(plansForNet, selectedCategory) {
        if (selectedCategory == "All") plansForNet else plansForNet.filter { it.category == selectedCategory }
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
                        onClick = onRefreshPrices,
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

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) }
                    )
                }
            }
        }

        items(filteredPlans, key = { it.id }) { plan ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (PhoneUtils.isValidNigerianPhone(phone)) selectedPlan = plan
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
                            "${plan.category} • Valid ${plan.validity}",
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

    selectedPlan?.let { plan ->
        PinConfirmDialog(
            title = "Confirm Data Bundle",
            subtitle = "${plan.network} ${plan.sizeLabel} (${plan.category}) • ${PhoneUtils.formatNaira(plan.price)} to ${PhoneUtils.normalizeNigerianPhone(phone)}",
            providerCode = plan.network,
            biometricEnabled = state.profile?.biometricEnabled == true,
            verifyPin = verifyPin,
            onConfirmed = {
                selectedPlan = null
                onPurchase(plan, PhoneUtils.normalizeNigerianPhone(phone))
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
    onPayElectricity: (disco: String, meter: String, meterType: String, amount: Double, customerName: String) -> Unit,
    onPayCable: (provider: String, smartcard: String, planName: String, amount: Double, customerName: String) -> Unit,
    onPayEducation: (examCode: String, qty: Int, amount: Double, profileCode: String) -> Unit
) {
    var activeTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    val tabs = listOf("Electricity", "Cable TV", "Education")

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
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh prices")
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
            0 -> ElectricityTabContent(state, verifyPin, onPayElectricity)
            1 -> CableTvTabContent(state, verifyPin, onPayCable)
            else -> EducationTabContent(state, verifyPin, onPayEducation)
        }
    }
}

@Composable
private fun ElectricityTabContent(
    state: DrDataUiState,
    verifyPin: (String) -> Boolean,
    onPay: (String, String, String, Double, String) -> Unit
) {
    var selectedDisco by remember { mutableStateOf("IKEDC") }
    var meterType by remember { mutableStateOf("Prepaid") }
    var meterNumber by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("2000") }
    var verifiedName by remember { mutableStateOf<String?>(null) }
    var showPin by remember { mutableStateOf(false) }

    val amount = amountText.toDoubleOrNull() ?: 0.0

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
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
                onPay(selectedDisco, meterNumber, meterType, amount, verifiedName ?: "Meter Customer")
            },
            onDismiss = { showPin = false }
        )
    }
}

@Composable
private fun CableTvTabContent(
    state: DrDataUiState,
    verifyPin: (String) -> Boolean,
    onPay: (String, String, String, Double, String) -> Unit
) {
    var selectedProvider by remember { mutableStateOf("DStv") }
    var smartcard by remember { mutableStateOf("") }
    var verifiedName by remember { mutableStateOf<String?>(null) }
    var pendingPlan by remember { mutableStateOf<Pair<String, Double>?>(null) }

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

        items(plans, key = { it.id }) { plan ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (smartcard.length >= 6) pendingPlan = plan.name to plan.price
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

    pendingPlan?.let { (planName, price) ->
        PinConfirmDialog(
            title = "Confirm Cable TV Renewal",
            subtitle = "$planName for $smartcard • ${PhoneUtils.formatNaira(price)}",
            providerCode = selectedProvider,
            biometricEnabled = state.profile?.biometricEnabled == true,
            verifyPin = verifyPin,
            onConfirmed = {
                pendingPlan = null
                onPay(selectedProvider, smartcard, planName, price, verifiedName ?: "Cable Subscriber")
            },
            onDismiss = { pendingPlan = null }
        )
    }
}

@Composable
private fun EducationTabContent(
    state: DrDataUiState,
    verifyPin: (String) -> Boolean,
    onPay: (String, Int, Double, String) -> Unit
) {
    var selectedCode by remember { mutableStateOf("WAEC") }
    var quantity by remember { mutableIntStateOf(1) }
    var profileCode by remember { mutableStateOf("") }
    var showPin by remember { mutableStateOf(false) }

    val selected = state.examProducts.firstOrNull { it.code == selectedCode } ?: state.examProducts.first()
    val total = selected.price * quantity

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(state.examProducts, key = { it.code }) { exam ->
            val active = exam.code == selectedCode
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { selectedCode = exam.code }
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

        if (selectedCode == "JAMB") {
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

        item {
            Button(
                onClick = { showPin = true },
                enabled = !state.isLoading && (selectedCode != "JAMB" || profileCode.isNotBlank()),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("education_pay_btn"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Buy ${selected.code} (x$quantity) • ${PhoneUtils.formatNaira(total)}")
            }
        }
    }

    if (showPin) {
        PinConfirmDialog(
            title = "Confirm Exam PIN Order",
            subtitle = "${selected.name} x$quantity • ${PhoneUtils.formatNaira(total)}",
            providerCode = selected.code,
            biometricEnabled = state.profile?.biometricEnabled == true,
            verifyPin = verifyPin,
            onConfirmed = {
                showPin = false
                onPay(selected.code, quantity, total, profileCode.ifBlank { selected.code })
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
