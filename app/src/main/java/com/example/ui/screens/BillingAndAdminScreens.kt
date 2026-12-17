package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.stringsFor
import com.example.data.*
import com.example.ui.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*

@Composable
fun BillingScreen(
    userProfile: UserProfile?,
    plansState: UiState<List<SubscriptionPlan>>,
    paymentsState: UiState<List<PaymentRecord>>,
    onRequestCheckout: (SubscriptionPlan, String, String?) -> Unit
) {
    val dbPlans = (plansState as? UiState.Success)?.data.orEmpty().filter { it.active }
    val plans = dbPlans.ifEmpty {
        listOf(
            SubscriptionPlan("free_trial", "Free Trial", 0L, 7L, 1L, 100L, 1L, "7 Days • 1 Business • 100 Contacts • Basic CRM", true),
            SubscriptionPlan("starter", "Starter", 499L, 30L, 1L, 1000L, 3L, "1 Business • 1,000 Contacts • 3 Team • WhatsApp Cloud", true),
            SubscriptionPlan("professional", "Professional", 999L, 30L, 3L, 10000L, 10L, "3 Businesses • 10,000 Contacts • Meta & Google Ads • AI Studio", true),
            SubscriptionPlan("enterprise", "Enterprise", 2499L, 30L, 15L, 50000L, 30L, "10+ Businesses • 50,000 Contacts • 25+ Team • Full Automation", true)
        )
    }
    val payments = (paymentsState as? UiState.Success)?.data.orEmpty()

    var billingCycle by remember { mutableStateOf("MONTHLY") }
    var couponCode by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Subscription & Razorpay Billing", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "Current Plan: ${userProfile?.subscriptionPlanId ?: "free_trial"} • Status: ${userProfile?.subscriptionStatus ?: "TRIAL"}",
                style = MaterialTheme.typography.bodySmall,
                color = BrandBluePrimary
            )
        }

        item {
            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Billing Cycle & Promo Code", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("MONTHLY" to "Monthly", "SIX_MONTH" to "6 Months (1 Free)", "YEARLY" to "Yearly (2 Free)").forEach { (key, label) ->
                            FilterChip(selected = billingCycle == key, onClick = { billingCycle = key }, label = { Text(label) })
                        }
                    }
                    OutlinedTextField(
                        value = couponCode,
                        onValueChange = { couponCode = it },
                        label = { Text("Coupon Code (e.g. BIZGROW20 for 20% off)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        items(plans, key = { it.id }) { plan ->
            val mult = when (billingCycle) {
                "SIX_MONTH" -> 5L
                "YEARLY" -> 10L
                else -> 1L
            }
            var finalAmt = plan.priceInr * mult
            if (couponCode.equals("BIZGROW20", ignoreCase = true)) {
                finalAmt = (finalAmt * 80) / 100
            }
            val isCurrent = userProfile?.subscriptionPlanId == plan.id
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text(plan.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Up to ${plan.maxBusinesses} Businesses • ${plan.maxContacts} Contacts • ${plan.maxTeamMembers} Team", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("₹$finalAmt", style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFontFamily), color = BrandBluePrimary, fontWeight = FontWeight.Bold)
                    }
                    if (!plan.features.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(plan.features, style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { onRequestCheckout(plan, billingCycle, couponCode.ifBlank { null }) },
                        enabled = plan.priceInr > 0L,
                        modifier = Modifier.fillMaxWidth().testTag("checkout_plan_${plan.id}")
                    ) {
                        Text(
                            when {
                                isCurrent -> "Current Plan (${userProfile?.subscriptionStatus ?: "ACTIVE"})"
                                plan.priceInr == 0L -> "Default 7-Day Trial"
                                else -> "Request Razorpay Checkout (₹$finalAmt)"
                            }
                        )
                    }
                }
            }
        }

        item {
            Text("Payment History & Orders", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        if (payments.isEmpty()) {
            item {
                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Text(
                        "No payment orders yet. Plan upgrades create a Razorpay order verified via backend webhook.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(payments, key = { it.id }) { pay ->
                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${pay.planName} (${pay.billingCycle})", fontWeight = FontWeight.SemiBold)
                            Text(
                                "Order: ${pay.gatewayOrderId ?: pay.id} • ₹${pay.amountInr}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusBadge(
                            pay.status,
                            if (pay.status == "PAID") BrandEmerald else BrandAmber
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    language: AppLanguage,
    darkMode: Boolean,
    userEmail: String,
    userDisplayName: String,
    onToggleLanguage: () -> Unit,
    onSetDarkMode: (Boolean) -> Unit,
    onOpenAppInstall: () -> Unit,
    onSignOut: () -> Unit
) {
    val s = stringsFor(language)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(s.navSettings, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Account", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(userDisplayName.ifBlank { "BizGrow Account" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(userEmail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.languageSetting, fontWeight = FontWeight.SemiBold)
                            Text(language.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = onToggleLanguage, modifier = Modifier.testTag("settings_language_button")) {
                            Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.switchLanguage)
                        }
                    }
                    HorizontalDivider()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.darkMode, fontWeight = FontWeight.SemiBold)
                            Text(if (darkMode) "Slate Navy Dark Theme" else "Crisp Daylight Theme", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = darkMode,
                            onCheckedChange = onSetDarkMode,
                            modifier = Modifier.testTag("settings_dark_mode_switch")
                        )
                    }
                    HorizontalDivider()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.navAppInstall, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (language == AppLanguage.MARATHI) "होम स्क्रीन शॉर्टकट आणि अॅप शेअर करा" else "Pin home screen shortcut & share app",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = onOpenAppInstall,
                            modifier = Modifier.testTag("settings_app_install_button")
                        ) {
                            Icon(Icons.Filled.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.navAppInstall)
                        }
                    }
                }
            }
        }

        item {
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(containerColor = BrandRose),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_button")
            ) {
                Icon(Icons.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(s.signOut)
            }
        }
    }
}

@Composable
fun SuperAdminScreen(
    isSuperAdmin: Boolean,
    allUsersState: UiState<List<UserProfile>>,
    plansState: UiState<List<SubscriptionPlan>>,
    auditLogsState: UiState<List<AuditLog>>,
    onAdminSavePlan: (String, String, Long, Long, Long, Long, Long, String, Boolean) -> Unit,
    onAdminUpdateUser: (String, String, String, String) -> Unit
) {
    val users = (allUsersState as? UiState.Success)?.data.orEmpty()
    val plans = (plansState as? UiState.Success)?.data.orEmpty()
    val logs = (auditLogsState as? UiState.Success)?.data.orEmpty()

    var editingPlan by remember { mutableStateOf<SubscriptionPlan?>(null) }
    var showNewPlanDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!isSuperAdmin) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.AdminPanelSettings,
                    title = "Restricted Super Admin Panel",
                    description = "Access is strictly protected by verified Google Super Admin claims in Cloud Firestore Security Rules."
                )
            }
        } else {
            item {
                Text("SaaS Super Admin Console", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Platform KPIs, User Controls, Plan Pricing & Audit Trail", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMetricCard(
                        title = "Total Users",
                        value = users.size.toString(),
                        subtitle = "${users.count { it.accountStatus == "ACTIVE" }} Active",
                        icon = Icons.Filled.People,
                        accentColor = BrandBluePrimary,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        title = "Plans",
                        value = plans.size.toString(),
                        subtitle = "${users.count { it.subscriptionStatus == "ACTIVE" }} Paid",
                        icon = Icons.Filled.CreditCard,
                        accentColor = BrandEmerald,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Subscription Plans", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedButton(onClick = {
                        editingPlan = null
                        showNewPlanDialog = true
                    }) { Text("New Plan") }
                }
            }

            items(plans, key = { it.id }) { plan ->
                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${plan.name} (₹${plan.priceInr})", fontWeight = FontWeight.Bold)
                            Text("${plan.maxBusinesses} Biz • ${plan.maxContacts} Contacts • ${plan.maxTeamMembers} Team", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = {
                            editingPlan = plan
                            showNewPlanDialog = true
                        }) { Text("Edit") }
                    }
                }
            }

            item {
                Text("Registered Platform Users", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            if (allUsersState is UiState.Error) {
                item { ErrorBanner(allUsersState.message) }
            } else {
                items(users, key = { it.id }) { u ->
                    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(u.displayName, fontWeight = FontWeight.Bold)
                                    Text(u.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("Plan: ${u.subscriptionPlanId} (${u.subscriptionStatus})", style = MaterialTheme.typography.labelSmall, color = BrandBluePrimary)
                                }
                                StatusBadge(u.accountStatus, if (u.accountStatus == "ACTIVE") BrandEmerald else BrandRose)
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val nextAccount = if (u.accountStatus == "ACTIVE") "SUSPENDED" else "ACTIVE"
                                OutlinedButton(onClick = {
                                    onAdminUpdateUser(u.id, nextAccount, u.subscriptionPlanId, u.subscriptionStatus)
                                }) {
                                    Text(if (u.accountStatus == "ACTIVE") "Suspend" else "Activate")
                                }
                                FilledTonalButton(onClick = {
                                    onAdminUpdateUser(u.id, "ACTIVE", "professional", "ACTIVE")
                                }) {
                                    Text("Grant Pro")
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text("Security & Audit Logs", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            items(logs.take(12), key = { it.id }) { log ->
                Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(log.action, fontWeight = FontWeight.SemiBold)
                        Text("${log.actorEmail.orEmpty()} • ${log.details.orEmpty()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    if (showNewPlanDialog) {
        var planId by remember { mutableStateOf(editingPlan?.id ?: "custom_plan") }
        var name by remember { mutableStateOf(editingPlan?.name ?: "") }
        var price by remember { mutableStateOf((editingPlan?.priceInr ?: 999L).toString()) }
        var maxBiz by remember { mutableStateOf((editingPlan?.maxBusinesses ?: 3L).toString()) }
        var maxContacts by remember { mutableStateOf((editingPlan?.maxContacts ?: 10000L).toString()) }
        var maxTeam by remember { mutableStateOf((editingPlan?.maxTeamMembers ?: 10L).toString()) }
        var features by remember { mutableStateOf(editingPlan?.features ?: "All CRM + AI Studio features") }

        AlertDialog(
            onDismissRequest = { showNewPlanDialog = false },
            title = { Text(if (editingPlan == null) "Create Plan" else "Edit ${editingPlan?.name}") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(androidx.compose.foundation.rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (editingPlan == null) {
                        OutlinedTextField(value = planId, onValueChange = { planId = it }, label = { Text("Plan ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Plan Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = price, onValueChange = { price = it.filter { c -> c.isDigit() } }, label = { Text("Monthly Price ₹") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = maxBiz, onValueChange = { maxBiz = it.filter { c -> c.isDigit() } }, label = { Text("Max Biz") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = maxContacts, onValueChange = { maxContacts = it.filter { c -> c.isDigit() } }, label = { Text("Contacts") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = maxTeam, onValueChange = { maxTeam = it.filter { c -> c.isDigit() } }, label = { Text("Team") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = features, onValueChange = { features = it }, label = { Text("Features Summary") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAdminSavePlan(
                            planId.trim().lowercase().replace(" ", "_"),
                            name.trim(),
                            price.toLongOrNull() ?: 0L,
                            30L,
                            maxBiz.toLongOrNull() ?: 1L,
                            maxContacts.toLongOrNull() ?: 100L,
                            maxTeam.toLongOrNull() ?: 1L,
                            features,
                            true
                        )
                        showNewPlanDialog = false
                    },
                    enabled = name.isNotBlank() && planId.isNotBlank()
                ) { Text("Save Plan") }
            },
            dismissButton = { TextButton(onClick = { showNewPlanDialog = false }) { Text("Cancel") } }
        )
    }
}
