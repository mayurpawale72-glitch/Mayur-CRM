package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.stringsFor
import com.example.data.*
import com.example.ui.UiState
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun CrmOverviewScreen(
    activeBusiness: Business?,
    customersState: UiState<List<Customer>>,
    leadsState: UiState<List<Lead>>,
    labelsState: UiState<List<LabelTag>>,
    activitiesState: UiState<List<ActivityLog>>,
    onNavigate: (AppRoute) -> Unit
) {
    val customers = (customersState as? UiState.Success)?.data.orEmpty()
    val leads = (leadsState as? UiState.Success)?.data.orEmpty()
    val labels = (labelsState as? UiState.Success)?.data.orEmpty()
    val activities = (activitiesState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (activeBusiness == null) {
            item {
                NoBusinessBanner("Create a business to use CRM", "Create Business") {
                    onNavigate(AppRoute.BUSINESSES)
                }
            }
        } else {
            item {
                Text("CRM Command Center", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("${activeBusiness.name} • Isolated Multi-Tenant CRM", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiMetricCard(
                        title = "Customers",
                        value = customers.size.toString(),
                        subtitle = "₹${customers.sumOf { it.totalPurchases }.toLong()} LTV",
                        icon = Icons.Filled.People,
                        accentColor = BrandBluePrimary,
                        modifier = Modifier.weight(1f).clickable { onNavigate(AppRoute.CUSTOMERS) }
                    )
                    KpiMetricCard(
                        title = "Active Leads",
                        value = leads.count { it.status == "OPEN" }.toString(),
                        subtitle = "${leads.count { it.status == "WON" }} Won",
                        icon = Icons.Filled.Leaderboard,
                        accentColor = BrandEmerald,
                        modifier = Modifier.weight(1f).clickable { onNavigate(AppRoute.LEADS) }
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { onNavigate(AppRoute.CUSTOMERS) }, modifier = Modifier.weight(1f)) {
                        Text("Customers (${customers.size})")
                    }
                    FilledTonalButton(onClick = { onNavigate(AppRoute.LEADS) }, modifier = Modifier.weight(1f)) {
                        Text("Leads (${leads.size})")
                    }
                    FilledTonalButton(onClick = { onNavigate(AppRoute.LABELS) }, modifier = Modifier.weight(1f)) {
                        Text("Tags (${labels.size})")
                    }
                }
            }
            item {
                Text("Customer & Lead Activity Timeline", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            if (activities.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.History,
                        title = "No CRM Timeline Events Yet",
                        description = "Add leads, convert customers, or move pipeline stages to populate the activity feed."
                    )
                }
            } else {
                items(activities.take(15), key = { it.id }) { act ->
                    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            StatusBadge(act.entityType, BrandBluePrimary)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(act.title, fontWeight = FontWeight.SemiBold)
                                if (!act.details.isNullOrBlank()) {
                                    Text(act.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
fun CustomersScreen(
    language: AppLanguage,
    activeBusiness: Business?,
    customersState: UiState<List<Customer>>,
    labelsState: UiState<List<LabelTag>>,
    onSaveCustomer: (String?, String, String, String?, String?, String?, List<String>, Double, Long) -> Unit,
    onDeleteCustomer: (String) -> Unit,
    onImportCsv: (String) -> Unit,
    onExportCsvText: () -> String,
    onNotify: (String) -> Unit,
    onNavigate: (AppRoute) -> Unit
) {
    val s = stringsFor(language)
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedLabelFilter by remember { mutableStateOf<String?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<Customer?>(null) }
    var detailCustomer by remember { mutableStateOf<Customer?>(null) }

    val csvImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                onImportCsv(content)
            } catch (e: Exception) {
                onNotify("CSV read failed: ${e.localizedMessage}")
            }
        }
    }

    val csvExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(onExportCsvText()) }
                onNotify("Customers exported to CSV")
            } catch (e: Exception) {
                onNotify("CSV export failed: ${e.localizedMessage}")
            }
        }
    }

    val labels = (labelsState as? UiState.Success)?.data.orEmpty()
    val customers = (customersState as? UiState.Success)?.data.orEmpty().filter { c ->
        val matchesQuery = searchQuery.isBlank() ||
            c.name.contains(searchQuery, true) ||
            c.phone.contains(searchQuery, true) ||
            c.email.orEmpty().contains(searchQuery, true)
        val matchesLabel = selectedLabelFilter == null || c.labelIds.contains(selectedLabelFilter)
        matchesQuery && matchesLabel
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (activeBusiness == null) {
            item {
                NoBusinessBanner("Create a business first", "Create Business") { onNavigate(AppRoute.BUSINESSES) }
            }
        } else {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.navCustomers, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Button(
                        onClick = { editingCustomer = null; showForm = true },
                        modifier = Modifier.testTag("add_customer_button")
                    ) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.add)
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { csvImportLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.importCsv)
                    }
                    OutlinedButton(
                        onClick = { csvExportLauncher.launch("${activeBusiness.name.replace(" ", "_")}_customers.csv") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.exportCsv)
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(s.search) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (labels.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedLabelFilter == null,
                            onClick = { selectedLabelFilter = null },
                            label = { Text("All") }
                        )
                        labels.forEach { lbl ->
                            FilterChip(
                                selected = selectedLabelFilter == lbl.id,
                                onClick = { selectedLabelFilter = if (selectedLabelFilter == lbl.id) null else lbl.id },
                                label = { Text(lbl.name) }
                            )
                        }
                    }
                }
            }

            when (customersState) {
                is UiState.Loading -> item { CircularProgressIndicator() }
                is UiState.Error -> item { ErrorBanner(customersState.message) }
                is UiState.Success -> {
                    if (customers.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.People,
                                title = "No Customers Found",
                                description = "Add customers manually or import them from a CSV file.",
                                actionLabel = "Add Customer",
                                onAction = { editingCustomer = null; showForm = true }
                            )
                        }
                    } else {
                        items(customers, key = { it.id }) { cust ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { detailCustomer = cust }
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            color = BrandBluePrimary.copy(alpha = 0.14f),
                                            shape = CircleShape,
                                            modifier = Modifier.size(42.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(cust.name.take(2).uppercase(), color = BrandBluePrimary, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(cust.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                            Text("${cust.phone}${if (!cust.email.isNullOrBlank()) " • ${cust.email}" else ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("₹${cust.totalPurchases.toLong()}", style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily), color = BrandEmerald, fontWeight = FontWeight.Bold)
                                            Text("${cust.purchaseCount} orders", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    if (cust.labelIds.isNotEmpty()) {
                                        Spacer(Modifier.height(8.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            cust.labelIds.mapNotNull { lid -> labels.firstOrNull { it.id == lid } }.forEach { lbl ->
                                                StatusBadge(lbl.name, parseColorSafe(lbl.colorHex))
                                            }
                                        }
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        IconButton(onClick = { editingCustomer = cust; showForm = true }) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Edit customer")
                                        }
                                        IconButton(onClick = { onDeleteCustomer(cust.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete customer", tint = BrandRose)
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

    if (showForm) {
        CustomerFormDialog(
            initial = editingCustomer,
            labels = labels,
            onDismiss = { showForm = false },
            onSave = { name, phone, email, company, notes, labelIds, purchases, count ->
                onSaveCustomer(editingCustomer?.id, name, phone, email, company, notes, labelIds, purchases, count)
                showForm = false
            }
        )
    }

    detailCustomer?.let { cust ->
        AlertDialog(
            onDismissRequest = { detailCustomer = null },
            title = { Text(cust.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Phone: ${cust.phone}")
                    if (!cust.email.isNullOrBlank()) Text("Email: ${cust.email}")
                    if (!cust.company.isNullOrBlank()) Text("Company: ${cust.company}")
                    Text("Total Purchases: ₹${cust.totalPurchases.toLong()} (${cust.purchaseCount} orders)")
                    if (!cust.notes.isNullOrBlank()) Text("Notes: ${cust.notes}")
                    if (!cust.lastActivity.isNullOrBlank()) Text("Last Activity: ${cust.lastActivity}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(onClick = { detailCustomer = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun CustomerFormDialog(
    initial: Customer?,
    labels: List<LabelTag>,
    onDismiss: () -> Unit,
    onSave: (String, String, String?, String?, String?, List<String>, Double, Long) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var email by remember { mutableStateOf(initial?.email ?: "") }
    var company by remember { mutableStateOf(initial?.company ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var purchases by remember { mutableStateOf((initial?.totalPurchases ?: 0.0).toLong().toString()) }
    var purchaseCount by remember { mutableStateOf((initial?.purchaseCount ?: 0L).toString()) }
    var selectedLabels by remember { mutableStateOf(initial?.labelIds?.toSet() ?: emptySet()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Customer" else "Edit Customer") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(androidx.compose.foundation.rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Customer Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("customer_name_input"))
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("customer_phone_input"))
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text("Company") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = purchases, onValueChange = { purchases = it }, label = { Text("Purchases ₹") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = purchaseCount, onValueChange = { purchaseCount = it }, label = { Text("Orders") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes & History") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                if (labels.isNotEmpty()) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        labels.forEach { lbl ->
                            val checked = selectedLabels.contains(lbl.id)
                            FilterChip(
                                selected = checked,
                                onClick = {
                                    selectedLabels = if (checked) selectedLabels - lbl.id else selectedLabels + lbl.id
                                },
                                label = { Text(lbl.name) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name, phone, email, company, notes,
                        selectedLabels.toList(),
                        purchases.toDoubleOrNull() ?: 0.0,
                        purchaseCount.toLongOrNull() ?: 0L
                    )
                },
                enabled = name.isNotBlank() && phone.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun LeadsScreen(
    language: AppLanguage,
    activeBusiness: Business?,
    leadsState: UiState<List<Lead>>,
    pipelinesState: UiState<List<Pipeline>>,
    labelsState: UiState<List<LabelTag>>,
    teamState: UiState<List<TeamMember>>,
    onSaveLead: (String?, String, String, String?, String, String, Double, String?, String, String, String?, String?, String?, String?, String?, List<String>) -> Unit,
    onConvertLead: (Lead) -> Unit,
    onDeleteLead: (String) -> Unit,
    onNavigate: (AppRoute) -> Unit
) {
    val s = stringsFor(language)
    var search by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var showForm by remember { mutableStateOf(false) }
    var editingLead by remember { mutableStateOf<Lead?>(null) }

    val pipelines = (pipelinesState as? UiState.Success)?.data.orEmpty()
    val labels = (labelsState as? UiState.Success)?.data.orEmpty()
    val team = (teamState as? UiState.Success)?.data.orEmpty()
    val leads = (leadsState as? UiState.Success)?.data.orEmpty().filter { l ->
        val matchesQ = search.isBlank() || l.name.contains(search, true) || l.phone.contains(search, true) || l.source.contains(search, true)
        val matchesStatus = statusFilter == "ALL" || l.status == statusFilter
        matchesQ && matchesStatus
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (activeBusiness == null) {
            item { NoBusinessBanner("Create a business first", "Create Business") { onNavigate(AppRoute.BUSINESSES) } }
        } else {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.navLeads, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Button(onClick = { editingLead = null; showForm = true }, modifier = Modifier.testTag("add_lead_button")) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New Lead")
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text(s.search) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ALL", "OPEN", "WON", "LOST").forEach { st ->
                        FilterChip(selected = statusFilter == st, onClick = { statusFilter = st }, label = { Text(st) })
                    }
                }
            }
            when (leadsState) {
                is UiState.Loading -> item { CircularProgressIndicator() }
                is UiState.Error -> item { ErrorBanner(leadsState.message) }
                is UiState.Success -> {
                    if (leads.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.Leaderboard,
                                title = "No Leads Yet",
                                description = "Capture leads manually or from WhatsApp, Meta Lead Ads, and Google Ads.",
                                actionLabel = "Add Lead",
                                onAction = { editingLead = null; showForm = true }
                            )
                        }
                    } else {
                        items(leads, key = { it.id }) { lead ->
                            val priorityColor = when (lead.priority) {
                                "HIGH" -> BrandRose
                                "MEDIUM" -> BrandAmber
                                else -> BrandCyanAccent
                            }
                            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(lead.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text("${lead.phone} • ${lead.source}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        StatusBadge(lead.priority, priorityColor)
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        StatusBadge(lead.stageName, BrandBluePrimary)
                                        if (lead.estimatedValue > 0) {
                                            Text("₹${lead.estimatedValue.toLong()}", style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily), color = BrandEmerald)
                                        }
                                        if (!lead.assignedMemberName.isNullOrBlank()) {
                                            Text("→ ${lead.assignedMemberName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    if (!lead.nextAction.isNullOrBlank() || !lead.followUpDate.isNullOrBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            "Next: ${lead.nextAction.orEmpty()} ${if (!lead.followUpDate.isNullOrBlank()) "(${lead.followUpDate})" else ""}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        if (lead.status != "WON") {
                                            TextButton(onClick = { onConvertLead(lead) }) {
                                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Convert")
                                            }
                                        }
                                        IconButton(onClick = { editingLead = lead; showForm = true }) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Edit lead")
                                        }
                                        IconButton(onClick = { onDeleteLead(lead.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete lead", tint = BrandRose)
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

    if (showForm) {
        LeadFormDialog(
            initial = editingLead,
            pipelines = pipelines,
            labels = labels,
            team = team,
            onDismiss = { showForm = false },
            onSave = { name, phone, email, source, priority, value, pipeId, stage, status, followUp, nextAct, notes, lostReason, assignee, lblIds ->
                onSaveLead(
                    editingLead?.id, name, phone, email, source, priority, value, pipeId,
                    stage, status, followUp, nextAct, notes, lostReason, assignee, lblIds
                )
                showForm = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LeadFormDialog(
    initial: Lead?,
    pipelines: List<Pipeline>,
    labels: List<LabelTag>,
    team: List<TeamMember>,
    onDismiss: () -> Unit,
    onSave: (String, String, String?, String, String, Double, String?, String, String, String?, String?, String?, String?, String?, List<String>) -> Unit
) {
    val activePipeline = pipelines.firstOrNull()
    val stages = activePipeline?.stages ?: DefaultPipelineStages.names
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var email by remember { mutableStateOf(initial?.email ?: "") }
    var source by remember { mutableStateOf(initial?.source ?: "WhatsApp") }
    var priority by remember { mutableStateOf(initial?.priority ?: "HIGH") }
    var valueText by remember { mutableStateOf((initial?.estimatedValue ?: 0.0).toLong().toString()) }
    var stageName by remember { mutableStateOf(initial?.stageName ?: stages.first()) }
    var status by remember { mutableStateOf(initial?.status ?: "OPEN") }
    var followUpDate by remember { mutableStateOf(initial?.followUpDate ?: "") }
    var nextAction by remember { mutableStateOf(initial?.nextAction ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var lostReason by remember { mutableStateOf(initial?.lostReason ?: "") }
    var assignee by remember { mutableStateOf(initial?.assignedMemberName ?: "") }
    var selectedLabels by remember { mutableStateOf(initial?.labelIds?.toSet() ?: emptySet()) }
    var stageExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Create Lead" else "Edit Lead") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(androidx.compose.foundation.rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Lead Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = source, onValueChange = { source = it }, label = { Text("Source") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = valueText, onValueChange = { valueText = it }, label = { Text("Value ₹") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("HIGH", "MEDIUM", "LOW").forEach { p ->
                        FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p) })
                    }
                }
                ExposedDropdownMenuBox(expanded = stageExpanded, onExpandedChange = { stageExpanded = it }) {
                    OutlinedTextField(
                        value = stageName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Pipeline Stage") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(stageExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = stageExpanded, onDismissRequest = { stageExpanded = false }) {
                        stages.forEach { st ->
                            DropdownMenuItem(text = { Text(st) }, onClick = {
                                stageName = st
                                status = when (st) {
                                    "Won" -> "WON"
                                    "Lost" -> "LOST"
                                    else -> "OPEN"
                                }
                                stageExpanded = false
                            })
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = followUpDate, onValueChange = { followUpDate = it }, label = { Text("Follow-up Date") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = assignee, onValueChange = { assignee = it }, label = { Text("Assign Employee") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                if (team.isNotEmpty()) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        team.forEach { m ->
                            AssistChip(onClick = { assignee = m.name }, label = { Text(m.name) })
                        }
                    }
                }
                OutlinedTextField(value = nextAction, onValueChange = { nextAction = it }, label = { Text("Next Action") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (status == "LOST") {
                    OutlinedTextField(value = lostReason, onValueChange = { lostReason = it }, label = { Text("Lost Lead Reason") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                if (labels.isNotEmpty()) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        labels.forEach { lbl ->
                            val sel = selectedLabels.contains(lbl.id)
                            FilterChip(selected = sel, onClick = {
                                selectedLabels = if (sel) selectedLabels - lbl.id else selectedLabels + lbl.id
                            }, label = { Text(lbl.name) })
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name, phone, email.ifBlank { null }, source, priority,
                        valueText.toDoubleOrNull() ?: 0.0, activePipeline?.id,
                        stageName, status, followUpDate.ifBlank { null }, nextAction.ifBlank { null },
                        notes.ifBlank { null }, lostReason.ifBlank { null }, assignee.ifBlank { null },
                        selectedLabels.toList()
                    )
                },
                enabled = name.isNotBlank() && phone.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun LabelsScreen(
    activeBusiness: Business?,
    labelsState: UiState<List<LabelTag>>,
    onSaveLabel: (String?, String, String) -> Unit,
    onDeleteLabel: (String) -> Unit,
    onNavigate: (AppRoute) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    var editingLabel by remember { mutableStateOf<LabelTag?>(null) }
    val labels = (labelsState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (activeBusiness == null) {
            item { NoBusinessBanner("Create a business first", "Create Business") { onNavigate(AppRoute.BUSINESSES) } }
        } else {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Labels & Smart Tags", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Button(onClick = { editingLabel = null; showDialog = true }) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Create Label")
                    }
                }
            }
            items(labels, key = { it.id }) { lbl ->
                val c = parseColorSafe(lbl.colorHex)
                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(c))
                            Spacer(Modifier.width(12.dp))
                            Text(lbl.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Row {
                            IconButton(onClick = { editingLabel = lbl; showDialog = true }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit label")
                            }
                            IconButton(onClick = { onDeleteLabel(lbl.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete label", tint = BrandRose)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        var name by remember { mutableStateOf(editingLabel?.name ?: "") }
        var colorHex by remember { mutableStateOf(editingLabel?.colorHex ?: "#2563EB") }
        val colors = listOf("#EF4444", "#F59E0B", "#10B981", "#2563EB", "#8B5CF6", "#EC4899", "#64748B")
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(if (editingLabel == null) "New Label" else "Edit Label") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Label Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        colors.forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(parseColorSafe(hex))
                                    .border(if (colorHex == hex) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    .clickable { colorHex = hex }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveLabel(editingLabel?.id, name, colorHex)
                    showDialog = false
                }, enabled = name.isNotBlank()) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text("Cancel") } }
        )
    }
}
