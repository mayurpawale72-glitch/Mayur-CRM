package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.*
import com.example.ui.AiTaskState
import com.example.ui.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NoBusinessBanner
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdsManagerScreen(
    platform: String, // "META" or "GOOGLE"
    activeBusiness: Business?,
    campaignsState: UiState<List<AdCampaign>>,
    isGeneratingCopy: Boolean,
    onGenerateAiCopy: (String, String, String, (GeneratedAdCopy) -> Unit) -> Unit,
    onSaveCampaign: (String?, String, String, String, String, Double, String?, String?, String?, String?, String?, String?, String?, Boolean) -> Unit,
    onToggleStatus: (AdCampaign) -> Unit,
    onNavigate: (AppRoute) -> Unit
) {
    val campaigns = (campaignsState as? UiState.Success)?.data.orEmpty().filter { it.platform == platform }
    var showCreate by remember { mutableStateOf(false) }

    val totalSpend = campaigns.sumOf { it.spend }
    val totalImpr = campaigns.sumOf { it.impressions }
    val totalClicks = campaigns.sumOf { it.clicks }
    val totalLeads = campaigns.sumOf { it.leadsCount }
    val ctr = if (totalImpr > 0) (totalClicks * 100.0 / totalImpr) else 0.0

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
                        Text(
                            if (platform == "META") "Meta (FB & IG) Ads Manager" else "Google Ads Manager",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (platform == "META") "Official Meta Marketing API" else "Google Ads API Campaigns & Conversions",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(onClick = { showCreate = true }) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Create Ad")
                    }
                }
            }

            item {
                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Total Spend", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("₹${totalSpend.toLong()}", style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily), fontWeight = FontWeight.Bold)
                        }
                        Column {
                            Text("Impressions", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("$totalImpr", style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily), fontWeight = FontWeight.Bold)
                        }
                        Column {
                            Text("CTR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${"%.2f".format(ctr)}%", style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily), fontWeight = FontWeight.Bold)
                        }
                        Column {
                            Text("Leads", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("$totalLeads", style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily), color = BrandEmerald, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (campaigns.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Campaign,
                        title = "No ${if (platform == "META") "Meta" else "Google"} Campaigns Yet",
                        description = "Draft a campaign with Gemini AI ad copy and confirm before publishing via official APIs.",
                        actionLabel = "Create Campaign",
                        onAction = { showCreate = true }
                    )
                }
            } else {
                items(campaigns, key = { it.id }) { camp ->
                    val statusColor = when (camp.status) {
                        "ACTIVE" -> BrandEmerald
                        "PAUSED" -> BrandAmber
                        "NEEDS_BACKEND_CONFIG" -> BrandRose
                        else -> BrandBluePrimary
                    }
                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(camp.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("${camp.objective} • ₹${camp.budgetAmount.toLong()}/${camp.budgetType ?: "DAILY"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusBadge(camp.status, statusColor)
                            }
                            if (!camp.headline.isNullOrBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text(camp.headline, fontWeight = FontWeight.SemiBold)
                                if (!camp.primaryText.isNullOrBlank()) {
                                    Text(camp.primaryText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Clicks: ${camp.clicks} • Leads: ${camp.leadsCount} • Spend: ₹${camp.spend.toLong()}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily)
                                )
                                TextButton(onClick = { onToggleStatus(camp) }) {
                                    Text(if (camp.status == "ACTIVE") "Pause" else "Activate")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        val objectives = if (platform == "META") {
            listOf("Leads", "Brand Awareness", "Traffic", "Engagement", "Sales", "WhatsApp Conversations")
        } else {
            listOf("Search", "Display", "Video", "Performance Max")
        }
        var name by remember { mutableStateOf("") }
        var objective by remember { mutableStateOf(objectives.first()) }
        var budget by remember { mutableStateOf("500") }
        var location by remember { mutableStateOf("India") }
        var audience by remember { mutableStateOf("Small Business Owners, 24-50") }
        var headline by remember { mutableStateOf("") }
        var primaryText by remember { mutableStateOf("") }
        var cta by remember { mutableStateOf("Learn More") }
        var landingUrl by remember { mutableStateOf("") }
        var keywords by remember { mutableStateOf("") }
        var confirmPublishDialog by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text(if (platform == "META") "Create Meta Ad Campaign" else "Create Google Ad Campaign") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Campaign Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = objective, onValueChange = { objective = it }, label = { Text("Objective (${objectives.joinToString("/")})") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = budget, onValueChange = { budget = it }, label = { Text("Daily Budget ₹") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Location") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = audience, onValueChange = { audience = it }, label = { Text("Audience Targeting") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (platform == "GOOGLE") {
                        OutlinedTextField(value = keywords, onValueChange = { keywords = it }, label = { Text("Target Keywords") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = landingUrl, onValueChange = { landingUrl = it }, label = { Text("Landing Page URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    FilledTonalButton(
                        onClick = {
                            onGenerateAiCopy(platform, objective, "$name $audience $keywords") { copy ->
                                headline = copy.headline
                                primaryText = copy.primaryText
                                cta = copy.cta
                            }
                        },
                        enabled = !isGeneratingCopy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isGeneratingCopy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Generating AI Copy...")
                        } else {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Generate AI Ad Copy (Gemini)")
                        }
                    }
                    OutlinedTextField(value = headline, onValueChange = { headline = it }, label = { Text("Ad Headline") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = primaryText, onValueChange = { primaryText = it }, label = { Text("Ad Primary Copy") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        onSaveCampaign(
                            null, platform, name, objective, "DAILY", budget.toDoubleOrNull() ?: 500.0,
                            location, audience, headline, primaryText, cta, landingUrl, keywords, false
                        )
                        showCreate = false
                    }, enabled = name.isNotBlank()) { Text("Save Draft") }
                    Button(onClick = { confirmPublishDialog = true }, enabled = name.isNotBlank()) { Text("Publish") }
                }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } }
        )

        if (confirmPublishDialog) {
            AlertDialog(
                onDismissRequest = { confirmPublishDialog = false },
                title = { Text("Confirm Ad Publish") },
                text = { Text("Publish \"$name\" with ₹$budget/day budget via official ${if (platform == "META") "Meta Marketing API" else "Google Ads API"}? Ad spend is billed directly by the ad network.") },
                confirmButton = {
                    Button(onClick = {
                        confirmPublishDialog = false
                        onSaveCampaign(
                            null, platform, name, objective, "DAILY", budget.toDoubleOrNull() ?: 500.0,
                            location, audience, headline, primaryText, cta, landingUrl, keywords, true
                        )
                        showCreate = false
                    }) { Text("Confirm Publish") }
                },
                dismissButton = { TextButton(onClick = { confirmPublishDialog = false }) { Text("Cancel") } }
            )
        }
    }
}

@Composable
fun SocialMediaScreen(
    activeBusiness: Business?,
    postsState: UiState<List<SocialPost>>,
    aiContentState: AiTaskState,
    onGenerateCaption: (String, String, String) -> Unit,
    onSavePost: (String?, String, String, String?, String?, Long, Boolean) -> Unit,
    onNavigate: (AppRoute) -> Unit
) {
    val posts = (postsState as? UiState.Success)?.data.orEmpty()
    var showCreate by remember { mutableStateOf(false) }
    var filterTab by remember { mutableStateOf("ALL") }
    var calendarMode by remember { mutableStateOf("Monthly") }
    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    val filtered = posts.filter { filterTab == "ALL" || it.status == filterTab }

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
                        Text("Social Media Manager", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("Facebook Pages & Instagram Scheduler • $calendarMode View", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(onClick = { showCreate = true }) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Post")
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Daily", "Weekly", "Monthly").forEach { mode ->
                        AssistChip(onClick = { calendarMode = mode }, label = { Text(mode) })
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ALL", "SCHEDULED", "PUBLISHED", "FAILED").forEach { st ->
                        FilterChip(selected = filterTab == st, onClick = { filterTab = st }, label = { Text(st) })
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Share,
                        title = "No Social Posts Yet",
                        description = "Create a Facebook or Instagram post with Gemini AI captions and hashtags.",
                        actionLabel = "Create Post",
                        onAction = { showCreate = true }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { post ->
                    val statusColor = when (post.status) {
                        "PUBLISHED" -> BrandEmerald
                        "SCHEDULED" -> BrandBluePrimary
                        "FAILED" -> BrandRose
                        else -> BrandAmber
                    }
                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                StatusBadge(post.platform, BrandViolet)
                                StatusBadge(post.status, statusColor)
                            }
                            Spacer(Modifier.height(8.dp))
                            if (!post.mediaUri.isNullOrBlank()) {
                                AsyncImage(
                                    model = post.mediaUri,
                                    contentDescription = "Post Media",
                                    modifier = Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(12.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(Modifier.height(8.dp))
                            }
                            Text(post.caption, style = MaterialTheme.typography.bodyMedium)
                            if (!post.hashtags.isNullOrBlank()) {
                                Text(post.hashtags, style = MaterialTheme.typography.bodySmall, color = BrandBluePrimary)
                            }
                            if (!post.errorMessage.isNullOrBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text("Error: ${post.errorMessage}", style = MaterialTheme.typography.bodySmall, color = BrandRose)
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (post.scheduledAtMillis > 0) dateFmt.format(Date(post.scheduledAtMillis)) else "Draft",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (post.status == "FAILED" || post.status == "DRAFT") {
                                    TextButton(onClick = {
                                        onSavePost(post.id, post.platform, post.caption, post.hashtags, post.mediaUri, post.scheduledAtMillis, true)
                                    }) { Text("Retry Publish") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        var platform by remember { mutableStateOf("BOTH") }
        var caption by remember { mutableStateOf("") }
        var hashtags by remember { mutableStateOf("#BizGrow #SmallBusiness") }
        var mediaUri by remember { mutableStateOf<String?>(null) }
        var waitingForCaption by remember { mutableStateOf(false) }
        val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
            if (uri != null) mediaUri = uri.toString()
        }

        LaunchedEffect(aiContentState, waitingForCaption) {
            if (waitingForCaption && aiContentState is AiTaskState.TextSuccess) {
                caption = aiContentState.text
                waitingForCaption = false
            } else if (waitingForCaption && aiContentState is AiTaskState.Error) {
                waitingForCaption = false
            }
        }

        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Create Social Post") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("FACEBOOK", "INSTAGRAM", "BOTH").forEach { p ->
                            FilterChip(selected = platform == p, onClick = { platform = p }, label = { Text(p) })
                        }
                    }
                    OutlinedButton(
                        onClick = { mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (mediaUri == null) "Attach Photo (Photo Picker)" else "Media Attached")
                    }
                    FilledTonalButton(
                        onClick = {
                            waitingForCaption = true
                            onGenerateCaption("Instagram & Facebook Caption with Hashtags", "English", caption.ifBlank { "Promotional business post" })
                        },
                        enabled = !waitingForCaption,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (waitingForCaption) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Generating AI Caption...")
                        } else {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Generate AI Caption (Gemini)")
                        }
                    }
                    if (aiContentState is AiTaskState.Error) {
                        Text(
                            text = aiContentState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    OutlinedTextField(value = caption, onValueChange = { caption = it }, label = { Text("Post Caption *") }, maxLines = 4, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = hashtags, onValueChange = { hashtags = it }, label = { Text("Hashtags") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        onSavePost(null, platform, caption, hashtags, mediaUri, System.currentTimeMillis() + 86_400_000L, false)
                        showCreate = false
                    }, enabled = caption.isNotBlank()) { Text("Schedule +1d") }
                    Button(onClick = {
                        onSavePost(null, platform, caption, hashtags, mediaUri, System.currentTimeMillis(), true)
                        showCreate = false
                    }, enabled = caption.isNotBlank()) { Text("Publish") }
                }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } }
        )
    }
}
