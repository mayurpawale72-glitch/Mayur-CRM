package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.AppLanguage
import com.example.core.stringsFor
import com.example.data.*
import com.example.ui.UiState
import com.example.ui.components.*
import com.example.ui.theme.*
import java.util.Calendar

enum class DateFilterOption(val label: String, val days: Int?) {
    TODAY("Today", 1),
    YESTERDAY("Yesterday", 2),
    LAST_7("Last 7 Days", 7),
    LAST_30("Last 30 Days", 30),
    THIS_MONTH("This Month", 31),
    ALL("All Time", null)
}

private fun isWithinFilter(millis: Long?, filter: DateFilterOption): Boolean {
    if (filter == DateFilterOption.ALL || millis == null || millis <= 0L) return true
    val now = System.currentTimeMillis()
    val diffDays = (now - millis) / (1000L * 60L * 60L * 24L)
    return when (filter) {
        DateFilterOption.TODAY -> diffDays < 1L
        DateFilterOption.YESTERDAY -> diffDays in 1L..2L
        DateFilterOption.LAST_7 -> diffDays <= 7L
        DateFilterOption.LAST_30 -> diffDays <= 30L
        DateFilterOption.THIS_MONTH -> {
            val calNow = Calendar.getInstance()
            val calItem = Calendar.getInstance().apply { timeInMillis = millis }
            calNow.get(Calendar.YEAR) == calItem.get(Calendar.YEAR) &&
                calNow.get(Calendar.MONTH) == calItem.get(Calendar.MONTH)
        }
        DateFilterOption.ALL -> true
    }
}

@Composable
fun DashboardScreen(
    language: AppLanguage,
    activeBusiness: Business?,
    customersState: UiState<List<Customer>>,
    leadsState: UiState<List<Lead>>,
    tasksState: UiState<List<CrmTask>>,
    adCampaignsState: UiState<List<AdCampaign>>,
    messagesState: UiState<List<WhatsAppMessage>>,
    activitiesState: UiState<List<ActivityLog>>,
    onNavigate: (AppRoute) -> Unit
) {
    val s = stringsFor(language)
    var selectedFilter by remember { mutableStateOf(DateFilterOption.LAST_30) }

    val customers = (customersState as? UiState.Success)?.data.orEmpty()
        .filter { isWithinFilter(it.createdAt?.toDate()?.time, selectedFilter) }
    val leads = (leadsState as? UiState.Success)?.data.orEmpty()
        .filter { isWithinFilter(it.createdAt?.toDate()?.time, selectedFilter) }
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val campaigns = (adCampaignsState as? UiState.Success)?.data.orEmpty()
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val activities = (activitiesState as? UiState.Success)?.data.orEmpty()

    val todayLeadsCount = leads.count { isWithinFilter(it.createdAt?.toDate()?.time, DateFilterOption.TODAY) }
    val convertedLeads = leads.count { it.status == "WON" }
    val lostLeads = leads.count { it.status == "LOST" }
    val pendingTasks = tasks.count { it.status != "COMPLETED" }
    val totalRevenue = customers.sumOf { it.totalPurchases } +
        leads.filter { it.status == "WON" && it.convertedCustomerId.isNullOrBlank() }.sumOf { it.estimatedValue }
    val totalAdSpend = campaigns.sumOf { it.spend }
    val activeAdsCount = campaigns.count { it.status == "ACTIVE" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (activeBusiness == null) {
            item {
                NoBusinessBanner(
                    title = s.noBusinessSelected,
                    buttonText = s.createFirstBusiness,
                    onCreateBusiness = { onNavigate(AppRoute.BUSINESSES) }
                )
            }
        } else {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DateFilterOption.entries.forEach { opt ->
                        FilterChip(
                            selected = selectedFilter == opt,
                            onClick = { selectedFilter = opt },
                            label = { Text(opt.label) }
                        )
                    }
                }
            }

            // 10 Real-Time Dashboard KPI Cards (2-column grid rows)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiMetricCard(
                            title = s.totalCustomers,
                            value = customers.size.toString(),
                            subtitle = "${activeBusiness.name}",
                            icon = Icons.Filled.People,
                            accentColor = BrandBluePrimary,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = s.totalLeads,
                            value = leads.size.toString(),
                            subtitle = "$todayLeadsCount ${s.newLeadsToday}",
                            icon = Icons.Filled.Leaderboard,
                            accentColor = BrandCyanAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiMetricCard(
                            title = s.convertedLeads,
                            value = convertedLeads.toString(),
                            subtitle = "${lostLeads} ${s.lostLeads}",
                            icon = Icons.Filled.CheckCircle,
                            accentColor = BrandEmerald,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = s.pendingFollowUps,
                            value = pendingTasks.toString(),
                            subtitle = "${tasks.size} total tasks",
                            icon = Icons.Filled.Schedule,
                            accentColor = BrandAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiMetricCard(
                            title = s.totalRevenue,
                            value = "₹${totalRevenue.toLong()}",
                            subtitle = "Closed & purchase value",
                            icon = Icons.Filled.CurrencyRupee,
                            accentColor = BrandEmerald,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = s.totalAdSpend,
                            value = "₹${totalAdSpend.toLong()}",
                            subtitle = "$activeAdsCount ${s.activeCampaigns}",
                            icon = Icons.Filled.Campaign,
                            accentColor = BrandViolet,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiMetricCard(
                            title = s.whatsAppMessages,
                            value = messages.size.toString(),
                            subtitle = "Cloud API inbox",
                            icon = Icons.Filled.Chat,
                            accentColor = Color(0xFF16A34A),
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = s.newLeadsToday,
                            value = todayLeadsCount.toString(),
                            subtitle = "${leads.count { it.priority == "HIGH" }} High Priority",
                            icon = Icons.AutoMirrored.Filled.TrendingUp,
                            accentColor = BrandRose,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Quick Actions
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Quick Actions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(onClick = { onNavigate(AppRoute.LEADS) }) {
                                Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add Lead")
                            }
                            FilledTonalButton(onClick = { onNavigate(AppRoute.PIPELINE) }) {
                                Icon(Icons.Filled.ViewKanban, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Kanban")
                            }
                            FilledTonalButton(onClick = { onNavigate(AppRoute.AI_IMAGE_STUDIO) }) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("AI Poster")
                            }
                            FilledTonalButton(onClick = { onNavigate(AppRoute.WHATSAPP_INBOX) }) {
                                Icon(Icons.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("WhatsApp")
                            }
                            FilledTonalButton(
                                onClick = { onNavigate(AppRoute.APP_INSTALL) },
                                modifier = Modifier.testTag("dashboard_app_install_button")
                            ) {
                                Icon(Icons.Filled.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(s.navAppInstall)
                            }
                        }
                    }
                }
            }

            // Pipeline Stage Distribution Chart from Real Firestore Leads
            item {
                val stageCounts = DefaultPipelineStages.names.mapIndexed { idx, stage ->
                    val count = leads.count { it.stageName.equals(stage, ignoreCase = true) }.toFloat()
                    val color = parseColorSafe(DefaultPipelineStages.colors.getOrNull(idx))
                    Triple(stage.take(7), count, color)
                }
                SaasBarChartCard(
                    title = "Pipeline Performance",
                    subtitle = "Live lead distribution across stages",
                    bars = stageCounts
                )
            }

            // Recent Activities
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Recent CRM Activity", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(10.dp))
                        if (activities.isEmpty()) {
                            Text(
                                "Activities will appear here as leads, customers, and automations run.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            activities.take(6).forEach { act ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(BrandBluePrimary, CircleShape)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(act.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                        if (!act.details.isNullOrBlank()) {
                                            Text(
                                                act.details,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    StatusBadge(act.entityType, BrandCyanAccent)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AnalyticsScreen(
    activeBusiness: Business?,
    customersState: UiState<List<Customer>>,
    leadsState: UiState<List<Lead>>,
    adCampaignsState: UiState<List<AdCampaign>>,
    messagesState: UiState<List<WhatsAppMessage>>,
    tasksState: UiState<List<CrmTask>>,
    teamState: UiState<List<TeamMember>>,
    onNavigate: (AppRoute) -> Unit
) {
    val customers = (customersState as? UiState.Success)?.data.orEmpty()
    val leads = (leadsState as? UiState.Success)?.data.orEmpty()
    val campaigns = (adCampaignsState as? UiState.Success)?.data.orEmpty()
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val team = (teamState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (activeBusiness == null) {
            item {
                NoBusinessBanner(
                    title = "Select or create a business to view Analytics",
                    buttonText = "Create Business",
                    onCreateBusiness = { onNavigate(AppRoute.BUSINESSES) }
                )
            }
        } else {
            item {
                val sources = leads.groupBy { it.source }.entries.take(5).mapIndexed { idx, e ->
                    val palette = listOf(BrandBluePrimary, BrandEmerald, BrandViolet, BrandAmber, BrandCyanAccent)
                    Triple(e.key.take(9), e.value.size.toFloat(), palette[idx % palette.size])
                }
                SaasBarChartCard(
                    title = "Lead Sources & Conversion",
                    subtitle = "Leads grouped by acquisition channel",
                    bars = sources
                )
            }

            item {
                val metaAds = campaigns.filter { it.platform == "META" }
                val googleAds = campaigns.filter { it.platform == "GOOGLE" }
                val adsBars = listOf(
                    Triple("Meta Spend", metaAds.sumOf { it.spend }.toFloat(), BrandBluePrimary),
                    Triple("Meta Leads", metaAds.sumOf { it.leadsCount }.toFloat(), BrandCyanAccent),
                    Triple("G-Ads Spend", googleAds.sumOf { it.spend }.toFloat(), BrandAmber),
                    Triple("G-Ads Conv", googleAds.sumOf { it.conversions }.toFloat(), BrandEmerald)
                )
                SaasBarChartCard(
                    title = "Facebook & Google Ads Performance",
                    subtitle = "Aggregated from active Firestore ad campaigns",
                    bars = adsBars
                )
            }

            item {
                val revenueByBucket = listOf(
                    "Customers" to customers.sumOf { it.totalPurchases }.toFloat(),
                    "Pipeline" to leads.filter { it.status == "OPEN" }.sumOf { it.estimatedValue }.toFloat(),
                    "Won Deals" to leads.filter { it.status == "WON" }.sumOf { it.estimatedValue }.toFloat()
                )
                SaasTrendLineCard(
                    title = "Revenue & Deal Pipeline Value (₹)",
                    subtitle = "Customer purchases vs open & won deal value",
                    points = revenueByBucket,
                    lineColor = BrandEmerald
                )
            }

            item {
                val inbound = messages.count { it.direction == "INBOUND" }.toFloat()
                val outbound = messages.count { it.direction == "OUTBOUND" }.toFloat()
                val sent = messages.count { it.deliveryStatus.contains("SENT") }.toFloat()
                SaasBarChartCard(
                    title = "WhatsApp Analytics",
                    subtitle = "Inbound vs Outbound Cloud API messages",
                    bars = listOf(
                        Triple("Inbound", inbound, BrandBluePrimary),
                        Triple("Outbound", outbound, Color(0xFF16A34A)),
                        Triple("Delivered", sent, BrandEmerald)
                    )
                )
            }

            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Employee Performance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(10.dp))
                        if (team.isEmpty()) {
                            Text("Add team members in Team Management to track per-employee assignments.", style = MaterialTheme.typography.bodySmall)
                        } else {
                            team.forEach { member ->
                                val memberLeads = leads.count { it.assignedMemberName.equals(member.name, true) }
                                val memberDoneTasks = tasks.count { it.assignedMemberName.equals(member.name, true) && it.status == "COMPLETED" }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(member.name, fontWeight = FontWeight.SemiBold)
                                        Text("${member.role} • ${member.email}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(
                                        "$memberLeads Leads • $memberDoneTasks Done",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                        color = BrandBluePrimary
                                    )
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BusinessManagementScreen(
    businessesState: UiState<List<Business>>,
    activeBusiness: Business?,
    onSelectBusiness: (String) -> Unit,
    onSaveBusiness: (String?, String, String, String?, String?, String?, String?, String?) -> Unit,
    onDeleteBusiness: (String) -> Unit
) {
    var showFormDialog by remember { mutableStateOf(false) }
    var editingBusiness by remember { mutableStateOf<Business?>(null) }

    val businesses = (businessesState as? UiState.Success)?.data.orEmpty()

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Multi-Business Workspaces", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "Every business isolates CRM, WhatsApp, Ads & Team via businessId.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = {
                            editingBusiness = null
                            showFormDialog = true
                        },
                        modifier = Modifier.testTag("add_business_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New Business")
                    }
                }
            }

            if (businessesState is UiState.Loading) {
                item { CircularProgressIndicator() }
            } else if (businessesState is UiState.Error) {
                item { ErrorBanner(businessesState.message) }
            } else if (businesses.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Business,
                        title = "No Businesses Yet",
                        description = "Create your first business (e.g., Tours & Travels, Real Estate, Retail) to initialize your CRM pipeline, labels, and integrations.",
                        actionLabel = "Create First Business",
                        onAction = {
                            editingBusiness = null
                            showFormDialog = true
                        }
                    )
                }
            } else {
                items(businesses, key = { it.id }) { biz ->
                    val isActive = biz.id == activeBusiness?.id
                    val brandColor = parseColorSafe(biz.brandColorHex)
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = if (isActive) 2.dp else 1.dp,
                                color = if (isActive) brandColor else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(18.dp)
                            )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (!biz.logoUri.isNullOrBlank()) {
                                    AsyncImage(
                                        model = biz.logoUri,
                                        contentDescription = "${biz.name} Logo",
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(12.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Surface(
                                        color = brandColor,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = biz.name.take(2).uppercase(),
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(biz.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        if (isActive) {
                                            Spacer(Modifier.width(8.dp))
                                            StatusBadge("ACTIVE", BrandEmerald)
                                        }
                                    }
                                    Text(biz.category, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (!biz.phone.isNullOrBlank() || !biz.email.isNullOrBlank()) {
                                        Text(
                                            listOfNotNull(biz.phone, biz.email).joinToString(" • "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            if (!biz.address.isNullOrBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text(biz.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (!isActive) {
                                    Button(
                                        onClick = { onSelectBusiness(biz.id) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Switch Workspace")
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = {},
                                        enabled = false,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Selected")
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        editingBusiness = biz
                                        showFormDialog = true
                                    }
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit business")
                                }
                                IconButton(onClick = { onDeleteBusiness(biz.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete business", tint = BrandRose)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFormDialog) {
        BusinessFormDialog(
            initial = editingBusiness,
            onDismiss = { showFormDialog = false },
            onSave = { name, cat, phone, email, address, colorHex, logo ->
                onSaveBusiness(editingBusiness?.id, name, cat, phone, email, address, colorHex, logo)
                showFormDialog = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BusinessFormDialog(
    initial: Business?,
    onDismiss: () -> Unit,
    onSave: (String, String, String?, String?, String?, String?, String?) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: BusinessCategories.all.first()) }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var email by remember { mutableStateOf(initial?.email ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var brandColor by remember { mutableStateOf(initial?.brandColorHex ?: "#2563EB") }
    var logoUri by remember { mutableStateOf(initial?.logoUri ?: "") }
    var categoryExpanded by remember { mutableStateOf(false) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) logoUri = uri.toString()
    }

    val colorChoices = listOf("#2563EB", "#0EA5E9", "#10B981", "#8B5CF6", "#F59E0B", "#EF4444", "#0B1F3A")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Create Business" else "Edit Business") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(androidx.compose.foundation.rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Business Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("business_name_input")
                )
                ExposedDropdownMenuBox(
                    expanded = categoryExpanded,
                    onExpandedChange = { categoryExpanded = it }
                ) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Business Category") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(categoryExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = categoryExpanded,
                        onDismissRequest = { categoryExpanded = false }
                    ) {
                        BusinessCategories.all.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat) },
                                onClick = {
                                    category = cat
                                    categoryExpanded = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Contact Phone") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Business Email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Address") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Brand Color", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    colorChoices.forEach { hex ->
                        val c = parseColorSafe(hex)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (brandColor == hex) 3.dp else 1.dp,
                                    color = if (brandColor == hex) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { brandColor = hex }
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (logoUri.isBlank()) "Pick Business Logo (Photo Picker)" else "Logo Selected")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, category, phone, email, address, brandColor, logoUri) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("save_business_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
