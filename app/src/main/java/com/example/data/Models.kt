package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppRoute {
    DASHBOARD,
    BUSINESSES,
    CRM_OVERVIEW,
    LEADS,
    CUSTOMERS,
    PIPELINE,
    LABELS,
    WHATSAPP_INBOX,
    WHATSAPP_CAMPAIGNS,
    FACEBOOK_ADS,
    GOOGLE_ADS,
    SOCIAL_MEDIA,
    AI_IMAGE_STUDIO,
    AI_CONTENT_WRITER,
    AUTOMATION,
    TASKS,
    ANALYTICS,
    TEAM,
    INTEGRATIONS,
    BILLING,
    APP_INSTALL,
    SETTINGS,
    SUPER_ADMIN
}

object BusinessCategories {
    val all = listOf(
        "Tours & Travels",
        "Real Estate",
        "Insurance",
        "Automobile",
        "E-commerce",
        "Education",
        "Healthcare",
        "Retail",
        "Digital Marketing",
        "Other Businesses"
    )
}

object DefaultPipelineStages {
    val names = listOf(
        "New Lead",
        "Contacted",
        "Interested",
        "Follow-up",
        "Quotation Sent",
        "Negotiation",
        "Won",
        "Lost"
    )
    val colors = listOf(
        "#2563EB",
        "#0EA5E9",
        "#8B5CF6",
        "#F59E0B",
        "#6366F1",
        "#EC4899",
        "#10B981",
        "#EF4444"
    )
}

object DefaultLabels {
    val presets = listOf(
        "Hot Lead" to "#EF4444",
        "Cold Lead" to "#64748B",
        "VIP Customer" to "#F59E0B",
        "New Customer" to "#2563EB",
        "Follow-up" to "#8B5CF6",
        "Interested" to "#10B981",
        "Pending Payment" to "#EC4899"
    )
}

object IntegrationProviders {
    val all = listOf(
        "WhatsApp Cloud API",
        "Meta Graph API",
        "Meta Marketing API",
        "Instagram Graph API",
        "Google Ads API",
        "Google Gemini API",
        "Firebase",
        "Razorpay"
    )
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val language: String = "en",
    val darkMode: Boolean = false,
    val activeBusinessId: String? = null,
    val subscriptionPlanId: String = "free_trial",
    val subscriptionStatus: String = "TRIAL",
    val accountStatus: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Business(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val category: String = "Other Businesses",
    val phone: String? = null,
    val email: String? = null,
    val address: String? = null,
    val brandColorHex: String? = "#2563EB",
    val logoUri: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Customer(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val name: String = "",
    val phone: String = "",
    val email: String? = null,
    val company: String? = null,
    val notes: String? = null,
    val labelIds: List<String> = emptyList(),
    val totalPurchases: Double = 0.0,
    val purchaseCount: Long = 0L,
    val lastActivity: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Lead(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val name: String = "",
    val phone: String = "",
    val email: String? = null,
    val source: String = "Manual",
    val priority: String = "MEDIUM",
    val estimatedValue: Double = 0.0,
    val pipelineId: String? = null,
    val stageName: String = "New Lead",
    val status: String = "OPEN",
    val followUpDate: String? = null,
    val nextAction: String? = null,
    val notes: String? = null,
    val lostReason: String? = null,
    val assignedMemberName: String? = null,
    val labelIds: List<String> = emptyList(),
    val convertedCustomerId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Pipeline(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val name: String = "Sales Pipeline",
    val defaultPipeline: Boolean = true,
    val stages: List<String> = DefaultPipelineStages.names,
    val stageColors: List<String> = DefaultPipelineStages.colors,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LabelTag(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val name: String = "",
    val colorHex: String = "#2563EB",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CrmTask(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val title: String = "",
    val description: String? = null,
    val dueDate: String? = null,
    val priority: String = "MEDIUM",
    val status: String = "PENDING",
    val assignedMemberName: String? = null,
    val relatedLeadId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ActivityLog(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val entityType: String = "",
    val entityId: String? = null,
    val title: String = "",
    val details: String? = null,
    val actorName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WhatsAppConversation(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val customerPhone: String = "",
    val customerName: String = "",
    val lastMessage: String? = null,
    val unreadCount: Long = 0L,
    val status: String = "OPEN",
    val assignedMemberName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WhatsAppMessage(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val conversationId: String = "",
    val direction: String = "OUTBOUND",
    val body: String = "",
    val mediaType: String? = null,
    val templateName: String? = null,
    val deliveryStatus: String = "QUEUED",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WhatsAppCampaign(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val name: String = "",
    val templateName: String = "",
    val languageCode: String? = "en",
    val targetLabel: String? = null,
    val status: String = "DRAFT",
    val sentCount: Long = 0L,
    val deliveredCount: Long = 0L,
    val readCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdCampaign(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val platform: String = "META",
    val name: String = "",
    val objective: String = "Leads",
    val budgetType: String? = "DAILY",
    val budgetAmount: Double = 500.0,
    val targetLocation: String? = null,
    val targetAudience: String? = null,
    val headline: String? = null,
    val primaryText: String? = null,
    val cta: String? = "Learn More",
    val landingUrl: String? = null,
    val keywords: String? = null,
    val status: String = "DRAFT",
    val impressions: Long = 0L,
    val reach: Long = 0L,
    val clicks: Long = 0L,
    val leadsCount: Long = 0L,
    val spend: Double = 0.0,
    val conversions: Long = 0L,
    val externalCampaignId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SocialPost(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val platform: String = "BOTH",
    val caption: String = "",
    val hashtags: String? = null,
    val mediaUri: String? = null,
    val scheduledAtMillis: Long = 0L,
    val status: String = "DRAFT",
    val errorMessage: String? = null,
    val externalPostId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AutomationWorkflow(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val name: String = "",
    val triggerType: String = "New Lead",
    val conditionExpr: String? = "IF Priority == HIGH",
    val delayMinutes: Long = 0L,
    val actionType: String = "Create Follow-up",
    val actionConfig: String? = null,
    val active: Boolean = true,
    val executionCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AutomationLog(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val workflowId: String = "",
    val workflowName: String = "",
    val triggerEvent: String? = null,
    val actionExecuted: String? = null,
    val status: String = "SUCCESS",
    val message: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TeamMember(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val name: String = "",
    val email: String = "",
    val phone: String? = null,
    val role: String = "SALES",
    val permissions: String? = null,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class IntegrationConfig(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val provider: String = "",
    val accountName: String? = null,
    val accountId: String? = null,
    val status: String = "DISCONNECTED",
    val lastSyncNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiGeneration(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val type: String = "CONTENT",
    val category: String = "",
    val language: String? = "English",
    val prompt: String = "",
    val outputText: String? = null,
    val localImagePath: String? = null,
    val aspectRatio: String? = "1:1",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SubscriptionPlan(
    @DocumentId val id: String = "",
    val name: String = "",
    val priceInr: Long = 0L,
    val durationDays: Long = 30L,
    val maxBusinesses: Long = 1L,
    val maxContacts: Long = 100L,
    val maxTeamMembers: Long = 1L,
    val features: String? = null,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentRecord(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val businessId: String? = null,
    val planId: String = "",
    val planName: String = "",
    val billingCycle: String = "MONTHLY",
    val amountInr: Long = 0L,
    val couponCode: String? = null,
    val status: String = "PENDING_BACKEND_VERIFICATION",
    val gatewayOrderId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val businessId: String? = null,
    val action: String = "",
    val actorEmail: String? = null,
    val details: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)
