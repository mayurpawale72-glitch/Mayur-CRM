package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLanguage
import com.example.data.*
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiTaskState {
    data object Idle : AiTaskState
    data object Loading : AiTaskState
    data class Streaming(val text: String) : AiTaskState
    data class TextSuccess(val text: String) : AiTaskState
    data class ImageSuccess(val bitmap: Bitmap, val localPath: String) : AiTaskState
    data class Error(val message: String) : AiTaskState
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repo: BizGrowRepository,
    private val aiRepo: AiRepository,
    private val externalApi: ExternalApiClient,
    val currentUserId: String,
    val userEmail: String,
    val userDisplayName: String
) : ViewModel() {

    private companion object {
        const val TAG = "MainViewModel"
        const val STOP_TIMEOUT_MS = 5000L
        const val SUPER_ADMIN_EMAIL = "mayurpawale72@gmail.com"
    }

    val isSuperAdmin: Boolean = userEmail.equals(SUPER_ADMIN_EMAIL, ignoreCase = true)

    private val _selectedRoute = MutableStateFlow(AppRoute.DASHBOARD)
    val selectedRoute: StateFlow<AppRoute> = _selectedRoute.asStateFlow()

    private val _routeHistory = MutableStateFlow<List<AppRoute>>(emptyList())
    val canNavigateBack: StateFlow<Boolean> = _routeHistory.map { it.isNotEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    private val _snackMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackMessage: SharedFlow<String> = _snackMessage.asSharedFlow()

    private val _aiContentState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val aiContentState: StateFlow<AiTaskState> = _aiContentState.asStateFlow()

    private val _aiImageState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val aiImageState: StateFlow<AiTaskState> = _aiImageState.asStateFlow()

    private val _adCopyGenerating = MutableStateFlow(false)
    val adCopyGenerating: StateFlow<Boolean> = _adCopyGenerating.asStateFlow()

    // In-memory runtime OAuth token holders (never persisted unencrypted to Firestore)
    private val _whatsAppPhoneId = MutableStateFlow("")
    val whatsAppPhoneId: StateFlow<String> = _whatsAppPhoneId.asStateFlow()
    private val _whatsAppToken = MutableStateFlow("")
    val whatsAppToken: StateFlow<String> = _whatsAppToken.asStateFlow()

    private val _metaAccountId = MutableStateFlow("")
    val metaAccountId: StateFlow<String> = _metaAccountId.asStateFlow()
    private val _metaAccessToken = MutableStateFlow("")
    val metaAccessToken: StateFlow<String> = _metaAccessToken.asStateFlow()

    init {
        viewModelScope.launch {
            repo.ensureUserProfile(userEmail, userDisplayName)
            if (isSuperAdmin) {
                repo.seedDefaultPlansIfEmpty()
            }
        }
    }

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing $label", root)
                emit(UiState.Error(root.message ?: "Failed to load $label"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val userProfile: StateFlow<UserProfile?> = repo.observeUserProfile(currentUserId)
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing profile", error)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val language: StateFlow<AppLanguage> = userProfile
        .map { if (it?.language == "mr") AppLanguage.MARATHI else AppLanguage.ENGLISH }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AppLanguage.ENGLISH)

    val darkMode: StateFlow<Boolean> = userProfile
        .map { it?.darkMode ?: false }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    val businesses: StateFlow<UiState<List<Business>>> =
        repo.observeBusinesses().toUiState("businesses")

    val activeBusiness: StateFlow<Business?> = combine(businesses, userProfile) { bizState, profile ->
        val list = (bizState as? UiState.Success)?.data ?: emptyList()
        val preferred = profile?.activeBusinessId
        list.firstOrNull { it.id == preferred } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val activeBusinessId: Flow<String?> = activeBusiness.map { it?.id }.distinctUntilChanged()

    private fun <T> observeForBusiness(
        label: String,
        flowFactory: (String) -> Flow<List<T>>
    ): StateFlow<UiState<List<T>>> =
        activeBusinessId.flatMapLatest { bizId ->
            if (bizId.isNullOrBlank()) {
                flowOf<UiState<List<T>>>(UiState.Success(emptyList()))
            } else {
                flowFactory(bizId)
                    .map<List<T>, UiState<List<T>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val root = firestoreError ?: error
                        Log.w(TAG, "Error observing $label", root)
                        emit(UiState.Error(root.message ?: "Failed to load $label"))
                    }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val customers = observeForBusiness("customers") { repo.observeCustomers(it) }
    val leads = observeForBusiness("leads") { repo.observeLeads(it) }
    val pipelines = observeForBusiness("pipelines") { repo.observePipelines(it) }
    val labels = observeForBusiness("labels") { repo.observeLabels(it) }
    val tasks = observeForBusiness("tasks") { repo.observeTasks(it) }
    val activities = observeForBusiness("activities") { repo.observeActivities(it) }
    val conversations = observeForBusiness("conversations") { repo.observeWhatsAppConversations(it) }
    val messages = observeForBusiness("messages") { repo.observeWhatsAppMessages(it) }
    val whatsAppCampaigns = observeForBusiness("wa_campaigns") { repo.observeWhatsAppCampaigns(it) }
    val adCampaigns = observeForBusiness("ad_campaigns") { repo.observeAdCampaigns(it) }
    val socialPosts = observeForBusiness("social_posts") { repo.observeSocialPosts(it) }
    val workflows = observeForBusiness("workflows") { repo.observeWorkflows(it) }
    val automationLogs = observeForBusiness("automation_logs") { repo.observeAutomationLogs(it) }
    val teamMembers = observeForBusiness("team_members") { repo.observeTeamMembers(it) }
    val integrations = observeForBusiness("integrations") { repo.observeIntegrations(it) }
    val aiGenerations = observeForBusiness("ai_generations") { repo.observeAiGenerations(it) }

    val subscriptionPlans = repo.observeSubscriptionPlans().toUiState("plans")
    val payments = repo.observePayments().toUiState("payments")
    val auditLogs = repo.observeAuditLogs().toUiState("audit_logs")
    val adminAllUsers: StateFlow<UiState<List<UserProfile>>> =
        if (isSuperAdmin) repo.observeAllUsersForAdmin().toUiState("users")
        else MutableStateFlow(UiState.Success(emptyList()))

    // --- NAVIGATION ---
    fun navigateTo(route: AppRoute) {
        if (_selectedRoute.value != route) {
            _routeHistory.value = (_routeHistory.value + _selectedRoute.value).takeLast(20)
            _selectedRoute.value = route
        }
    }

    fun navigateBack(): Boolean {
        val history = _routeHistory.value
        return if (history.isNotEmpty()) {
            _selectedRoute.value = history.last()
            _routeHistory.value = history.dropLast(1)
            true
        } else if (_selectedRoute.value != AppRoute.DASHBOARD) {
            _selectedRoute.value = AppRoute.DASHBOARD
            true
        } else false
    }

    fun notify(msg: String) {
        _snackMessage.tryEmit(msg)
    }

    // --- USER PREFERENCES ---
    fun toggleLanguage() {
        val next = if (language.value == AppLanguage.ENGLISH) "mr" else "en"
        viewModelScope.launch {
            repo.updateUserPreferences(language = next)
        }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            repo.updateUserPreferences(darkMode = enabled)
        }
    }

    fun switchBusiness(businessId: String) {
        viewModelScope.launch {
            repo.updateUserPreferences(activeBusinessId = businessId)
            notify("Switched workspace")
        }
    }

    // --- BUSINESS MANAGEMENT ---
    fun saveBusiness(
        businessId: String?,
        name: String,
        category: String,
        phone: String?,
        email: String?,
        address: String?,
        brandColorHex: String?,
        logoUri: String?
    ) {
        if (name.isBlank()) {
            notify("Business name is required")
            return
        }
        viewModelScope.launch {
            val res = if (businessId.isNullOrBlank()) {
                repo.createBusiness(name, category, phone, email, address, brandColorHex, logoUri)
            } else {
                repo.updateBusiness(businessId, name, category, phone, email, address, brandColorHex, logoUri)
            }
            res.onSuccess { notify("Business saved") }
                .onFailure { notify(it.message ?: "Failed to save business") }
        }
    }

    fun deleteBusiness(businessId: String) {
        viewModelScope.launch {
            repo.deleteBusiness(businessId)
                .onSuccess { notify("Business deleted") }
                .onFailure { notify(it.message ?: "Failed to delete business") }
        }
    }

    // --- CUSTOMERS ---
    fun saveCustomer(
        customerId: String?,
        name: String,
        phone: String,
        email: String?,
        company: String?,
        notes: String?,
        labelIds: List<String>,
        totalPurchases: Double,
        purchaseCount: Long
    ) {
        val bizId = activeBusiness.value?.id ?: return notify("Select or create a business first")
        if (name.isBlank() || phone.isBlank()) return notify("Name and phone are required")
        viewModelScope.launch {
            repo.saveCustomer(bizId, customerId, name, phone, email, company, notes, labelIds, totalPurchases, purchaseCount)
                .onSuccess { notify("Customer saved") }
                .onFailure { notify(it.message ?: "Failed to save customer") }
        }
    }

    fun deleteCustomer(customerId: String) {
        viewModelScope.launch {
            repo.deleteCustomer(customerId)
                .onSuccess { notify("Customer deleted") }
                .onFailure { notify(it.message ?: "Delete failed") }
        }
    }

    fun importCustomersFromCsv(csvText: String) {
        val bizId = activeBusiness.value?.id ?: return notify("Create a business first")
        viewModelScope.launch {
            val lines = csvText.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) return@launch notify("CSV file is empty")
            var imported = 0
            lines.forEachIndexed { idx, line ->
                if (idx == 0 && line.lowercase().contains("name") && line.lowercase().contains("phone")) return@forEachIndexed
                val cols = line.split(",").map { it.trim().trim('"') }
                val name = cols.getOrNull(0).orEmpty()
                val phone = cols.getOrNull(1).orEmpty()
                if (name.isNotBlank() && phone.isNotBlank()) {
                    val email = cols.getOrNull(2)
                    val company = cols.getOrNull(3)
                    val total = cols.getOrNull(4)?.toDoubleOrNull() ?: 0.0
                    val res = repo.saveCustomer(bizId, null, name, phone, email, company, "Imported via CSV", emptyList(), total, if (total > 0) 1L else 0L)
                    if (res.isSuccess) imported++
                }
            }
            notify("Imported $imported customers")
        }
    }

    fun exportCustomersCsv(): String {
        val list = (customers.value as? UiState.Success)?.data ?: emptyList()
        val sb = StringBuilder("Name,Phone,Email,Company,TotalPurchases,PurchaseCount\n")
        list.forEach { c ->
            sb.append("\"${c.name.replace("\"", "")}\",\"${c.phone}\",\"${c.email.orEmpty()}\",\"${c.company.orEmpty()}\",${c.totalPurchases},${c.purchaseCount}\n")
        }
        return sb.toString()
    }

    // --- LEADS & AUTOMATION TRIGGER EXECUTION ---
    fun saveLead(
        leadId: String?,
        name: String,
        phone: String,
        email: String?,
        source: String,
        priority: String,
        estimatedValue: Double,
        pipelineId: String?,
        stageName: String,
        status: String,
        followUpDate: String?,
        nextAction: String?,
        notes: String?,
        lostReason: String?,
        assignedMemberName: String?,
        labelIds: List<String>
    ) {
        val bizId = activeBusiness.value?.id ?: return notify("Create a business first")
        if (name.isBlank() || phone.isBlank()) return notify("Lead name and phone are required")
        viewModelScope.launch {
            val isNew = leadId.isNullOrBlank()
            repo.saveLead(
                bizId, leadId, name, phone, email, source, priority, estimatedValue,
                pipelineId, stageName, status, followUpDate, nextAction, notes, lostReason,
                assignedMemberName, labelIds
            ).onSuccess { savedLeadId ->
                notify("Lead saved")
                if (isNew) {
                    runMatchingAutomations(bizId, "New Lead", "$name ($priority)", savedLeadId)
                }
            }.onFailure { notify(it.message ?: "Failed to save lead") }
        }
    }

    fun moveLeadStage(lead: Lead, newStage: String) {
        val bizId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            repo.moveLeadStage(bizId, lead.id, newStage)
                .onSuccess {
                    runMatchingAutomations(bizId, "Pipeline Stage Changed", "${lead.name} -> $newStage", lead.id)
                }
                .onFailure { notify(it.message ?: "Failed to update stage") }
        }
    }

    fun convertLeadToCustomer(lead: Lead) {
        val bizId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            repo.convertLeadToCustomer(bizId, lead)
                .onSuccess { notify("${lead.name} converted to Customer!") }
                .onFailure { notify(it.message ?: "Conversion failed") }
        }
    }

    fun deleteLead(leadId: String) {
        viewModelScope.launch {
            repo.deleteLead(leadId).onSuccess { notify("Lead deleted") }
        }
    }

    private suspend fun runMatchingAutomations(
        businessId: String,
        triggerType: String,
        eventLabel: String,
        entityId: String
    ) {
        val list = (workflows.value as? UiState.Success)?.data ?: return
        val activeMatching = list.filter { it.active && it.triggerType.equals(triggerType, ignoreCase = true) }
        activeMatching.forEach { wf ->
            try {
                when (wf.actionType) {
                    "Create Follow-up" -> {
                        repo.saveTask(
                            businessId = businessId,
                            taskId = null,
                            title = "Auto Follow-up: $eventLabel",
                            description = "Triggered by workflow: ${wf.name}",
                            dueDate = "Tomorrow",
                            priority = "HIGH",
                            status = "PENDING",
                            assignedMemberName = wf.actionConfig,
                            relatedLeadId = entityId
                        )
                    }
                    "Send Notification" -> {
                        notify("Workflow '${wf.name}': $eventLabel")
                    }
                }
                repo.recordAutomationExecution(
                    businessId = businessId,
                    workflow = wf,
                    triggerEvent = "$triggerType: $eventLabel",
                    status = "SUCCESS",
                    message = "Executed ${wf.actionType} cleanly"
                )
            } catch (e: Exception) {
                repo.recordAutomationExecution(
                    businessId = businessId,
                    workflow = wf,
                    triggerEvent = triggerType,
                    status = "FAILED",
                    message = e.message ?: "Action error"
                )
            }
        }
    }

    // --- PIPELINES ---
    fun savePipeline(pipelineId: String?, name: String, stages: List<String>, colors: List<String>) {
        val bizId = activeBusiness.value?.id ?: return notify("Create a business first")
        viewModelScope.launch {
            repo.savePipeline(bizId, pipelineId, name, stages, colors)
                .onSuccess { notify("Pipeline updated") }
                .onFailure { notify(it.message ?: "Failed to save pipeline") }
        }
    }

    // --- LABELS ---
    fun saveLabel(labelId: String?, name: String, colorHex: String) {
        val bizId = activeBusiness.value?.id ?: return notify("Create a business first")
        if (name.isBlank()) return notify("Label name required")
        viewModelScope.launch {
            repo.saveLabel(bizId, labelId, name, colorHex)
                .onSuccess { notify("Label saved") }
                .onFailure { notify(it.message ?: "Failed to save label") }
        }
    }

    fun deleteLabel(labelId: String) {
        viewModelScope.launch { repo.deleteLabel(labelId) }
    }

    // --- TASKS ---
    fun saveTask(
        taskId: String?,
        title: String,
        description: String?,
        dueDate: String?,
        priority: String,
        status: String,
        assignedMemberName: String?
    ) {
        val bizId = activeBusiness.value?.id ?: return notify("Create a business first")
        if (title.isBlank()) return notify("Task title required")
        viewModelScope.launch {
            repo.saveTask(bizId, taskId, title, description, dueDate, priority, status, assignedMemberName)
                .onSuccess { notify("Task saved") }
                .onFailure { notify(it.message ?: "Failed to save task") }
        }
    }

    fun toggleTaskStatus(taskId: String, status: String) {
        viewModelScope.launch { repo.toggleTaskStatus(taskId, status) }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch { repo.deleteTask(taskId) }
    }

    // --- WHATSAPP CLOUD API ---
    fun setWhatsAppRuntimeCredentials(phoneId: String, token: String) {
        _whatsAppPhoneId.value = phoneId
        _whatsAppToken.value = token
    }

    fun createWhatsAppThread(customerName: String, customerPhone: String, message: String) {
        val bizId = activeBusiness.value?.id ?: return notify("Create a business first")
        if (customerName.isBlank() || customerPhone.isBlank() || message.isBlank()) return
        viewModelScope.launch {
            repo.createWhatsAppConversation(bizId, customerName, customerPhone, message)
                .onSuccess { convId ->
                    // Auto-create CRM Lead + trigger WhatsApp workflows
                    repo.saveLead(
                        bizId, null, customerName, customerPhone, null,
                        "WhatsApp", "HIGH", 0.0, null, "New Lead", "OPEN",
                        null, "Reply on WhatsApp", message, null, null, emptyList()
                    )
                    runMatchingAutomations(bizId, "New WhatsApp Message", "$customerName: $message", convId)
                    notify("WhatsApp thread & CRM Lead created")
                }
                .onFailure { notify(it.message ?: "Failed") }
        }
    }

    fun sendWhatsAppReply(conversation: WhatsAppConversation, body: String, templateName: String? = null) {
        val bizId = activeBusiness.value?.id ?: return
        if (body.isBlank() && templateName.isNullOrBlank()) return
        viewModelScope.launch {
            val phoneId = _whatsAppPhoneId.value
            val token = _whatsAppToken.value
            if (phoneId.isNotBlank() && token.isNotBlank()) {
                val apiResult = externalApi.sendWhatsAppCloudMessage(
                    phoneNumberId = phoneId,
                    accessToken = token,
                    recipientPhone = conversation.customerPhone,
                    bodyText = body,
                    templateName = templateName
                )
                val status = if (apiResult.success) "SENT_CLOUD_API" else "API_ERROR"
                repo.addWhatsAppMessage(
                    businessId = bizId,
                    conversationId = conversation.id,
                    direction = "OUTBOUND",
                    body = if (apiResult.success) body else "$body\n[Error: ${apiResult.message}]",
                    mediaType = if (templateName != null) "TEMPLATE" else "TEXT",
                    templateName = templateName,
                    deliveryStatus = status
                )
                notify(apiResult.message)
            } else {
                repo.addWhatsAppMessage(
                    businessId = bizId,
                    conversationId = conversation.id,
                    direction = "OUTBOUND",
                    body = body,
                    mediaType = if (templateName != null) "TEMPLATE" else "TEXT",
                    templateName = templateName,
                    deliveryStatus = "QUEUED_NEEDS_TOKEN"
                )
                notify("Saved to CRM thread. Add WhatsApp Phone ID & Token in Integrations to send live via Meta API.")
            }
        }
    }

    fun saveWhatsAppCampaign(name: String, templateName: String, languageCode: String, targetLabel: String?) {
        val bizId = activeBusiness.value?.id ?: return notify("Create a business first")
        if (name.isBlank() || templateName.isBlank()) return notify("Campaign and template name required")
        viewModelScope.launch {
            val status = if (_whatsAppPhoneId.value.isNotBlank() && _whatsAppToken.value.isNotBlank()) "READY" else "NEEDS_API_CONFIG"
            repo.saveWhatsAppCampaign(bizId, name, templateName, languageCode, targetLabel, status)
                .onSuccess { notify("WhatsApp campaign saved") }
                .onFailure { notify(it.message ?: "Failed") }
        }
    }

    // --- META & GOOGLE ADS ---
    fun setMetaRuntimeCredentials(accountId: String, token: String) {
        _metaAccountId.value = accountId
        _metaAccessToken.value = token
    }

    fun saveAdCampaign(
        campaignId: String?,
        platform: String,
        name: String,
        objective: String,
        budgetType: String,
        budgetAmount: Double,
        targetLocation: String?,
        targetAudience: String?,
        headline: String?,
        primaryText: String?,
        cta: String?,
        landingUrl: String?,
        keywords: String?,
        publishLiveNow: Boolean
    ) {
        val bizId = activeBusiness.value?.id ?: return notify("Create a business first")
        if (name.isBlank()) return notify("Campaign name required")
        viewModelScope.launch {
            if (publishLiveNow && platform == "META") {
                val res = externalApi.publishMetaAdCampaign(
                    adAccountId = _metaAccountId.value,
                    accessToken = _metaAccessToken.value,
                    name = name,
                    objective = objective,
                    dailyBudgetInr = budgetAmount
                )
                val status = if (res.success) "ACTIVE" else "NEEDS_BACKEND_CONFIG"
                repo.saveAdCampaign(
                    bizId, campaignId, platform, name, objective, budgetType, budgetAmount,
                    targetLocation, targetAudience, headline, primaryText, cta, landingUrl,
                    keywords, status, res.externalId
                )
                notify(res.message)
            } else {
                val status = if (publishLiveNow) "NEEDS_BACKEND_CONFIG" else "DRAFT"
                repo.saveAdCampaign(
                    bizId, campaignId, platform, name, objective, budgetType, budgetAmount,
                    targetLocation, targetAudience, headline, primaryText, cta, landingUrl,
                    keywords, status, null
                ).onSuccess {
                    notify(if (publishLiveNow) "Saved as Pending Backend OAuth. Connect Google Ads API OAuth in Integrations to publish live." else "Campaign draft saved")
                }
            }
        }
    }

    fun toggleAdCampaignStatus(campaign: AdCampaign) {
        val next = if (campaign.status == "ACTIVE") "PAUSED" else "ACTIVE"
        viewModelScope.launch {
            if (campaign.externalCampaignId.isNullOrBlank()) {
                notify("Connect official ad account credentials in Integrations before activating live ad delivery.")
            } else {
                repo.updateAdCampaignStatus(campaign.id, next)
            }
        }
    }

    // --- SOCIAL MEDIA ---
    fun saveSocialPost(
        postId: String?,
        platform: String,
        caption: String,
        hashtags: String?,
        mediaUri: String?,
        scheduledAtMillis: Long,
        publishNow: Boolean
    ) {
        val bizId = activeBusiness.value?.id ?: return notify("Create a business first")
        if (caption.isBlank()) return notify("Caption is required")
        viewModelScope.launch {
            if (publishNow) {
                val res = externalApi.publishFacebookPagePost(
                    pageId = _metaAccountId.value,
                    pageAccessToken = _metaAccessToken.value,
                    message = "$caption\n\n${hashtags.orEmpty()}".trim()
                )
                val status = if (res.success) "PUBLISHED" else "FAILED"
                repo.saveSocialPost(
                    bizId, postId, platform, caption, hashtags, mediaUri,
                    scheduledAtMillis, status,
                    errorMessage = if (res.success) null else res.message,
                    externalPostId = res.externalId
                )
                notify(res.message)
            } else {
                val status = if (scheduledAtMillis > System.currentTimeMillis()) "SCHEDULED" else "DRAFT"
                repo.saveSocialPost(bizId, postId, platform, caption, hashtags, mediaUri, scheduledAtMillis, status)
                    .onSuccess { notify("Post saved ($status)") }
            }
        }
    }

    // --- GEMINI AI CONTENT WRITER & AD COPY ---
    fun generateAiContent(
        category: String,
        languageLabel: String,
        offerDetails: String
    ) {
        val biz = activeBusiness.value
        val bizName = biz?.name ?: "My Business"
        val bizCat = biz?.category ?: "General"
        val prompt = """
            You are an expert digital marketer for Indian SMBs.
            Generate high-converting marketing copy for:
            Content Type: $category
            Business Name: $bizName
            Business Category: $bizCat
            Details / Offer: $offerDetails
            Output Language: $languageLabel (use authentic, natural phrasing in $languageLabel).
            Include clear CTA and 4-6 relevant hashtags where appropriate.
        """.trimIndent()

        viewModelScope.launch {
            _aiContentState.value = AiTaskState.Loading
            val res = aiRepo.streamMarketingContent(prompt) { partial ->
                _aiContentState.value = AiTaskState.Streaming(partial)
            }
            res.onSuccess { finalText ->
                _aiContentState.value = AiTaskState.TextSuccess(finalText)
            }.onFailure { err ->
                _aiContentState.value = AiTaskState.Error(err.localizedMessage ?: "AI generation failed.")
            }
        }
    }

    fun saveGeneratedContent(category: String, languageLabel: String, prompt: String, text: String) {
        val bizId = activeBusiness.value?.id ?: return notify("Create a business first")
        viewModelScope.launch {
            repo.saveAiGeneration(bizId, "CONTENT", category, languageLabel, prompt, text, null, null)
                .onSuccess { notify("Saved to Business AI Library") }
                .onFailure { notify(it.message ?: "Save failed") }
        }
    }

    fun generateAdCopyForForm(
        platform: String,
        objective: String,
        offerDetails: String,
        onResult: (GeneratedAdCopy) -> Unit
    ) {
        val biz = activeBusiness.value
        viewModelScope.launch {
            _adCopyGenerating.value = true
            val res = aiRepo.generateAdCopyStructured(
                platform = platform,
                businessName = biz?.name ?: "BizGrow Business",
                category = biz?.category ?: "Services",
                objective = objective,
                offerDetails = offerDetails.ifBlank { "Special promotional offer" },
                language = if (language.value == AppLanguage.MARATHI) "Marathi" else "English"
            )
            _adCopyGenerating.value = false
            res.onSuccess(onResult)
                .onFailure { notify(it.localizedMessage ?: "AI Ad Copy failed") }
        }
    }

    // --- GEMINI AI IMAGE STUDIO ---
    fun generateAiPoster(
        context: Context,
        templateType: String,
        offerDetails: String,
        designStyle: String,
        aspectRatio: String,
        posterLanguage: String
    ) {
        val biz = activeBusiness.value
        val bizName = biz?.name ?: "BizGrow Business"
        val bizCat = biz?.category ?: "Business"
        val color = biz?.brandColorHex ?: "#2563EB"
        val phone = biz?.phone ?: ""
        val prompt = """
            Create a professional commercial $templateType social media advertising poster for "$bizName" ($bizCat).
            Offer/Message: $offerDetails.
            Style: $designStyle, modern high-contrast commercial layout, brand accent color $color.
            Language context: $posterLanguage.
            ${if (phone.isNotBlank()) "Leave clean bottom footer space for contact $phone." else ""}
            Crisp typography, eye-catching product/service visual centerpiece, clean margins.
        """.trimIndent()

        viewModelScope.launch {
            _aiImageState.value = AiTaskState.Loading
            val res = aiRepo.generateMarketingImage(context, prompt, aspectRatio)
            res.onSuccess { (bitmap, localPath) ->
                _aiImageState.value = AiTaskState.ImageSuccess(bitmap, localPath)
                val bizId = biz?.id
                if (bizId != null) {
                    repo.saveAiGeneration(bizId, "IMAGE", templateType, posterLanguage, prompt, offerDetails, localPath, aspectRatio)
                }
            }.onFailure { err ->
                _aiImageState.value = AiTaskState.Error(err.localizedMessage ?: "Image generation failed.")
            }
        }
    }

    // --- AUTOMATIONS, TEAM, INTEGRATIONS, BILLING, ADMIN ---
    fun saveWorkflow(
        workflowId: String?,
        name: String,
        triggerType: String,
        conditionExpr: String?,
        delayMinutes: Long,
        actionType: String,
        actionConfig: String?,
        active: Boolean
    ) {
        val bizId = activeBusiness.value?.id ?: return notify("Create a business first")
        if (name.isBlank()) return notify("Workflow name required")
        viewModelScope.launch {
            repo.saveWorkflow(bizId, workflowId, name, triggerType, conditionExpr, delayMinutes, actionType, actionConfig, active)
                .onSuccess { notify("Automation workflow saved") }
                .onFailure { notify(it.message ?: "Failed") }
        }
    }

    fun toggleWorkflow(workflowId: String, active: Boolean) {
        viewModelScope.launch { repo.toggleWorkflowActive(workflowId, active) }
    }

    fun saveTeamMember(
        memberId: String?,
        name: String,
        email: String,
        phone: String?,
        role: String,
        permissions: String?,
        active: Boolean
    ) {
        val bizId = activeBusiness.value?.id ?: return notify("Create a business first")
        if (name.isBlank() || email.trim().length < 3) return notify("Valid name and email required")
        viewModelScope.launch {
            repo.saveTeamMember(bizId, memberId, name, email, phone, role, permissions, active)
                .onSuccess { notify("Team member saved") }
                .onFailure { notify(it.message ?: "Failed") }
        }
    }

    fun deleteTeamMember(memberId: String) {
        viewModelScope.launch { repo.deleteTeamMember(memberId) }
    }

    fun updateIntegrationConfig(
        integration: IntegrationConfig,
        accountName: String,
        accountId: String,
        connect: Boolean
    ) {
        viewModelScope.launch {
            val status = if (connect) {
                if (accountId.isNotBlank()) "CONNECTED" else "NEEDS_BACKEND_CONFIG"
            } else "DISCONNECTED"
            val note = when (status) {
                "CONNECTED" -> "Account ID $accountId linked (configure OAuth secret in Cloud Functions for live webhooks)"
                "NEEDS_BACKEND_CONFIG" -> "Requires OAuth & API credentials"
                else -> "Disconnected by user"
            }
            repo.updateIntegration(integration.id, accountName, accountId, status, note)
                .onSuccess { notify("${integration.provider}: $status") }
        }
    }

    fun requestSubscriptionCheckout(
        plan: SubscriptionPlan,
        billingCycle: String,
        couponCode: String?
    ) {
        val multiplier = when (billingCycle) {
            "SIX_MONTH" -> 5L
            "YEARLY" -> 10L
            else -> 1L
        }
        var amount = plan.priceInr * multiplier
        if (!couponCode.isNullOrBlank() && couponCode.equals("BIZGROW20", ignoreCase = true)) {
            amount = (amount * 80) / 100
        }
        viewModelScope.launch {
            repo.createPaymentRequest(activeBusiness.value?.id, plan.id, plan.name, billingCycle, amount, couponCode)
                .onSuccess {
                    notify("Checkout order created (₹$amount). Verify via Razorpay backend webhook to activate plan.")
                }
                .onFailure { notify(it.message ?: "Checkout request failed") }
        }
    }

    fun adminSavePlan(
        planId: String,
        name: String,
        priceInr: Long,
        durationDays: Long,
        maxBusinesses: Long,
        maxContacts: Long,
        maxTeamMembers: Long,
        features: String,
        active: Boolean
    ) {
        viewModelScope.launch {
            repo.adminSavePlan(planId, name, priceInr, durationDays, maxBusinesses, maxContacts, maxTeamMembers, features, active)
                .onSuccess { notify("Plan $name updated") }
                .onFailure { notify(it.message ?: "Admin update failed") }
        }
    }

    fun adminUpdateUser(targetUid: String, accountStatus: String, planId: String, subStatus: String) {
        viewModelScope.launch {
            repo.adminUpdateUserStatus(targetUid, accountStatus, planId, subStatus)
                .onSuccess { notify("User updated") }
                .onFailure { notify(it.message ?: "Admin update failed") }
        }
    }
}
