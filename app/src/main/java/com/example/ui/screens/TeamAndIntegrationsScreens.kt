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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.NoBusinessBanner
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamManagementScreen(
    activeBusiness: Business?,
    teamState: UiState<List<TeamMember>>,
    leadsState: UiState<List<Lead>>,
    tasksState: UiState<List<CrmTask>>,
    onSaveMember: (String?, String, String, String?, String, String?, Boolean) -> Unit,
    onDeleteMember: (String) -> Unit,
    onNavigate: (AppRoute) -> Unit
) {
    val team = (teamState as? UiState.Success)?.data.orEmpty()
    val leads = (leadsState as? UiState.Success)?.data.orEmpty()
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()

    var showDialog by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<TeamMember?>(null) }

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
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Team & Role Management", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("${team.size} team members in ${activeBusiness.name}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(
                        onClick = {
                            editingMember = null
                            showDialog = true
                        },
                        modifier = Modifier.testTag("add_team_member_button")
                    ) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Member")
                    }
                }
            }

            if (teamState is UiState.Loading) {
                item { CircularProgressIndicator() }
            } else if (teamState is UiState.Error) {
                item { ErrorBanner(teamState.message) }
            } else if (team.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Groups,
                        title = "No Team Members Yet",
                        description = "Add sales executives, managers, or marketing staff to assign leads, WhatsApp chats, and tasks.",
                        actionLabel = "Invite Employee",
                        onAction = {
                            editingMember = null
                            showDialog = true
                        }
                    )
                }
            } else {
                items(team, key = { it.id }) { member ->
                    val assignedLeads = leads.count { it.assignedMemberName.equals(member.name, true) }
                    val openTasks = tasks.count { it.assignedMemberName.equals(member.name, true) && it.status != "COMPLETED" }
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(member.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${member.email}${if (!member.phone.isNullOrBlank()) " • ${member.phone}" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusBadge(member.role, if (member.active) BrandBluePrimary else BrandRose)
                            }
                            if (!member.permissions.isNullOrBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text("Permissions: ${member.permissions}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "$assignedLeads Leads • $openTasks Open Tasks • ${if (member.active) "Active" else "Inactive"}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily)
                                )
                                Row {
                                    IconButton(onClick = {
                                        editingMember = member
                                        showDialog = true
                                    }) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit team member")
                                    }
                                    IconButton(onClick = { onDeleteMember(member.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Remove team member", tint = BrandRose)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        val roles = listOf("OWNER", "ADMIN", "MANAGER", "SALES", "MARKETING")
        var name by remember { mutableStateOf(editingMember?.name ?: "") }
        var email by remember { mutableStateOf(editingMember?.email ?: "") }
        var phone by remember { mutableStateOf(editingMember?.phone ?: "") }
        var role by remember { mutableStateOf(editingMember?.role ?: "SALES") }
        var permissions by remember { mutableStateOf(editingMember?.permissions ?: "CRM Leads, WhatsApp Inbox, Tasks") }
        var active by remember { mutableStateOf(editingMember?.active ?: true) }
        var roleExpanded by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(if (editingMember == null) "Add Team Member" else "Edit Team Member") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(androidx.compose.foundation.rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("team_name_input"))
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Work Email *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("team_email_input"))
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    ExposedDropdownMenuBox(expanded = roleExpanded, onExpandedChange = { roleExpanded = it }) {
                        OutlinedTextField(
                            value = role,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Role") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(roleExpanded) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = roleExpanded, onDismissRequest = { roleExpanded = false }) {
                            roles.forEach { r ->
                                DropdownMenuItem(text = { Text(r) }, onClick = { role = r; roleExpanded = false })
                            }
                        }
                    }
                    OutlinedTextField(value = permissions, onValueChange = { permissions = it }, label = { Text("Role Permissions") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Member Active", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = active, onCheckedChange = { active = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveMember(editingMember?.id, name, email, phone, role, permissions, active)
                        showDialog = false
                    },
                    enabled = name.isNotBlank() && email.trim().length >= 3,
                    modifier = Modifier.testTag("save_team_member_button")
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun IntegrationsCenterScreen(
    activeBusiness: Business?,
    integrationsState: UiState<List<IntegrationConfig>>,
    whatsAppPhoneId: String,
    whatsAppToken: String,
    metaAccountId: String,
    metaToken: String,
    onUpdateIntegration: (IntegrationConfig, String, String, Boolean) -> Unit,
    onSetWhatsAppCreds: (String, String) -> Unit,
    onSetMetaCreds: (String, String) -> Unit,
    onNavigate: (AppRoute) -> Unit
) {
    val integrations = (integrationsState as? UiState.Success)?.data.orEmpty()
    var selectedIntegration by remember { mutableStateOf<IntegrationConfig?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (activeBusiness == null) {
            item { NoBusinessBanner("Create a business first", "Create Business") { onNavigate(AppRoute.BUSINESSES) } }
        } else {
            item {
                Column {
                    Text("API & Integration Center", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "Connect official APIs per business workspace (${activeBusiness.name}). Session tokens stay in memory only.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (integrationsState is UiState.Loading) {
                item { CircularProgressIndicator() }
            } else if (integrationsState is UiState.Error) {
                item { ErrorBanner(integrationsState.message) }
            } else {
                items(integrations, key = { it.id }) { cfg ->
                    val statusColor = when (cfg.status) {
                        "CONNECTED" -> BrandEmerald
                        "NEEDS_BACKEND_CONFIG" -> BrandAmber
                        else -> BrandRose
                    }
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cfg.provider, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    if (!cfg.accountName.isNullOrBlank() || !cfg.accountId.isNullOrBlank()) {
                                        Text(
                                            listOfNotNull(cfg.accountName, cfg.accountId).joinToString(" • "),
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                            color = BrandBluePrimary
                                        )
                                    }
                                }
                                StatusBadge(cfg.status, statusColor)
                            }
                            if (!cfg.lastSyncNote.isNullOrBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(cfg.lastSyncNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                if (cfg.provider != "Firebase" && cfg.provider != "Google Gemini API") {
                                    if (cfg.status == "CONNECTED") {
                                        OutlinedButton(onClick = { onUpdateIntegration(cfg, "", "", false) }) {
                                            Text("Disconnect")
                                        }
                                        Spacer(Modifier.width(8.dp))
                                    }
                                    Button(onClick = { selectedIntegration = cfg }) {
                                        Text(if (cfg.status == "CONNECTED") "Configure" else "Connect")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedIntegration?.let { cfg ->
        val isWa = cfg.provider == "WhatsApp Cloud API"
        val isMeta = cfg.provider.contains("Meta") || cfg.provider.contains("Instagram")
        var accountName by remember { mutableStateOf(cfg.accountName ?: "") }
        var accountId by remember {
            mutableStateOf(
                cfg.accountId ?: when {
                    isWa -> whatsAppPhoneId
                    isMeta -> metaAccountId
                    else -> ""
                }
            )
        }
        var runtimeToken by remember {
            mutableStateOf(
                when {
                    isWa -> whatsAppToken
                    isMeta -> metaToken
                    else -> ""
                }
            )
        }

        AlertDialog(
            onDismissRequest = { selectedIntegration = null },
            title = { Text("Configure ${cfg.provider}") },
            text = {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        when {
                            isWa -> "Enter your Meta WhatsApp Business Phone Number ID and temporary/system Graph API token to send real Cloud API messages from this session."
                            isMeta -> "Enter your Meta Page ID / Ad Account ID (e.g. act_12345) and Graph API User/Page Token for live campaign & post publishing."
                            cfg.provider == "Google Ads API" -> "Link your Google Ads Customer ID. Full OAuth refresh token exchange is handled via Cloud Functions."
                            cfg.provider == "Razorpay" -> "Link your Razorpay Merchant Key ID. Subscription webhook signature verification runs server-side."
                            else -> "Enter account identifier for ${cfg.provider}."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = accountName,
                        onValueChange = { accountName = it },
                        label = { Text("Display / Account Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = accountId,
                        onValueChange = { accountId = it },
                        label = { Text(if (isWa) "Phone Number ID *" else "Account / Page / Customer ID *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (isWa || isMeta) {
                        OutlinedTextField(
                            value = runtimeToken,
                            onValueChange = { runtimeToken = it },
                            label = { Text("Session Graph API Access Token (In-Memory)") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (isWa && runtimeToken.isNotBlank()) {
                            onSetWhatsAppCreds(accountId.trim(), runtimeToken.trim())
                        } else if (isMeta && runtimeToken.isNotBlank()) {
                            onSetMetaCreds(accountId.trim(), runtimeToken.trim())
                        }
                        onUpdateIntegration(cfg, accountName.trim(), accountId.trim(), true)
                        selectedIntegration = null
                    },
                    enabled = accountId.isNotBlank()
                ) { Text("Save Connection") }
            },
            dismissButton = { TextButton(onClick = { selectedIntegration = null }) { Text("Cancel") } }
        )
    }
}
