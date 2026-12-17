package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NoBusinessBanner
import com.example.ui.components.StatusBadge
import com.example.ui.theme.BrandBluePrimary
import com.example.ui.theme.BrandEmerald

@Composable
fun WhatsAppInboxScreen(
    activeBusiness: Business?,
    conversationsState: UiState<List<WhatsAppConversation>>,
    messagesState: UiState<List<WhatsAppMessage>>,
    phoneNumberId: String,
    accessToken: String,
    onSetCredentials: (String, String) -> Unit,
    onCreateThread: (String, String, String) -> Unit,
    onSendReply: (WhatsAppConversation, String, String?) -> Unit,
    onNavigate: (AppRoute) -> Unit
) {
    val conversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val allMessages = (messagesState as? UiState.Success)?.data.orEmpty()

    var selectedConv by remember { mutableStateOf<WhatsAppConversation?>(null) }
    var showNewThreadDialog by remember { mutableStateOf(false) }
    var showApiConfigDialog by remember { mutableStateOf(false) }
    var replyText by remember { mutableStateOf("") }

    if (activeBusiness == null) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            NoBusinessBanner("Create a business for WhatsApp Inbox", "Create Business") {
                onNavigate(AppRoute.BUSINESSES)
            }
        }
        return
    }

    val currentConv = selectedConv?.let { sel -> conversations.firstOrNull { it.id == sel.id } ?: sel }

    if (currentConv != null) {
        val threadMessages = allMessages.filter { it.conversationId == currentConv.id }
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { selectedConv = null }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to inbox")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(currentConv.customerName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(currentConv.customerPhone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = {
                        onSendReply(currentConv, "Hello ${currentConv.customerName}, welcome to ${activeBusiness.name}!", "hello_world")
                    }) {
                        Text("Send Template")
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(threadMessages, key = { it.id }) { msg ->
                    val isOut = msg.direction == "OUTBOUND"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isOut) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            color = if (isOut) BrandBluePrimary else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.widthIn(max = 300.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = msg.body,
                                    color = if (isOut) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = msg.deliveryStatus,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isOut) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Surface(tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = replyText,
                        onValueChange = { replyText = it },
                        placeholder = { Text("Type WhatsApp reply...") },
                        modifier = Modifier.weight(1f),
                        maxLines = 3
                    )
                    Spacer(Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            if (replyText.isNotBlank()) {
                                onSendReply(currentConv, replyText, null)
                                replyText = ""
                            }
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send WhatsApp message", tint = BrandBluePrimary)
                    }
                }
            }
        }
    } else {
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
                        Text("WhatsApp Cloud Inbox", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            if (phoneNumberId.isNotBlank() && accessToken.isNotBlank())
                                "Live Cloud API Connected (ID: $phoneNumberId)"
                            else "Official Meta Cloud API • Configure Token to send live",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { showApiConfigDialog = true }) {
                            Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("API")
                        }
                        Button(onClick = { showNewThreadDialog = true }) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Chat")
                        }
                    }
                }
            }

            if (conversations.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Chat,
                        title = "Shared Team Inbox Empty",
                        description = "Log an incoming WhatsApp inquiry (auto-creates a CRM Lead & triggers workflows) or configure your Meta Cloud API webhook.",
                        actionLabel = "Log Customer Inquiry",
                        onAction = { showNewThreadDialog = true }
                    )
                }
            } else {
                items(conversations, key = { it.id }) { conv ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth().clickable { selectedConv = conv }
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(color = Color(0xFF16A34A).copy(alpha = 0.14f), shape = CircleShape, modifier = Modifier.size(44.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Chat, contentDescription = null, tint = Color(0xFF16A34A))
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(conv.customerName, fontWeight = FontWeight.Bold)
                                Text(conv.customerPhone, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(conv.lastMessage.orEmpty(), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                            }
                            StatusBadge(conv.status, BrandEmerald)
                        }
                    }
                }
            }
        }
    }

    if (showNewThreadDialog) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("+91") }
        var msg by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewThreadDialog = false },
            title = { Text("New WhatsApp Inquiry") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Automatically creates a CRM Lead and triggers matching WhatsApp workflows.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Customer Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("WhatsApp Phone *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = msg, onValueChange = { msg = it }, label = { Text("Message *") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    onCreateThread(name, phone, msg)
                    showNewThreadDialog = false
                }, enabled = name.isNotBlank() && phone.isNotBlank() && msg.isNotBlank()) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showNewThreadDialog = false }) { Text("Cancel") } }
        )
    }

    if (showApiConfigDialog) {
        var pid by remember { mutableStateOf(phoneNumberId) }
        var tok by remember { mutableStateOf(accessToken) }
        AlertDialog(
            onDismissRequest = { showApiConfigDialog = false },
            title = { Text("WhatsApp Business Cloud API") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter your Meta Graph API Phone Number ID and temporary/system-user Bearer token for live session dispatch (never persisted unencrypted to Firestore).",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(value = pid, onValueChange = { pid = it }, label = { Text("Phone Number ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = tok, onValueChange = { tok = it }, label = { Text("Meta Access Token") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSetCredentials(pid, tok)
                    showApiConfigDialog = false
                }) { Text("Apply Session") }
            },
            dismissButton = { TextButton(onClick = { showApiConfigDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun WhatsAppCampaignsScreen(
    activeBusiness: Business?,
    campaignsState: UiState<List<WhatsAppCampaign>>,
    labelsState: UiState<List<LabelTag>>,
    onSaveCampaign: (String, String, String, String?) -> Unit,
    onNavigate: (AppRoute) -> Unit
) {
    val campaigns = (campaignsState as? UiState.Success)?.data.orEmpty()
    val labels = (labelsState as? UiState.Success)?.data.orEmpty()
    var showCreate by remember { mutableStateOf(false) }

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
                        Text("WhatsApp Campaigns", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("Approved Meta templates & label-segmented broadcasts", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(onClick = { showCreate = true }) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Campaign")
                    }
                }
            }

            if (campaigns.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Campaign,
                        title = "No Broadcast Campaigns",
                        description = "Create an opt-in WhatsApp template campaign targeting a specific CRM label.",
                        actionLabel = "Create Campaign",
                        onAction = { showCreate = true }
                    )
                }
            } else {
                items(campaigns, key = { it.id }) { c ->
                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(c.name, fontWeight = FontWeight.Bold)
                                StatusBadge(c.status, BrandBluePrimary)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text("Template: ${c.templateName} (${c.languageCode ?: "en"})", style = MaterialTheme.typography.bodySmall)
                            if (!c.targetLabel.isNullOrBlank()) {
                                Text("Target Segment: ${c.targetLabel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("Sent: ${c.sentCount} • Delivered: ${c.deliveredCount} • Read: ${c.readCount}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        var template by remember { mutableStateOf("festive_offer_template") }
        var lang by remember { mutableStateOf("en") }
        var labelName by remember { mutableStateOf(labels.firstOrNull()?.name ?: "") }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("New WhatsApp Campaign") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Campaign Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = template, onValueChange = { template = it }, label = { Text("Meta Approved Template Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = lang, onValueChange = { lang = it }, label = { Text("Language Code (en / mr / hi)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = labelName, onValueChange = { labelName = it }, label = { Text("Target Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveCampaign(name, template, lang, labelName.ifBlank { null })
                    showCreate = false
                }, enabled = name.isNotBlank() && template.isNotBlank()) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } }
        )
    }
}
