package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ApiCallResult(
    val success: Boolean,
    val statusCode: Int,
    val externalId: String? = null,
    val message: String
)

/**
 * Official Meta Graph API / WhatsApp Business Cloud API HTTP client.
 * Never fabricates or simulates success: requires real user-supplied runtime OAuth access tokens
 * and IDs, or reports honest configuration / API error status.
 */
class ExternalApiClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun sendWhatsAppCloudMessage(
        phoneNumberId: String,
        accessToken: String,
        recipientPhone: String,
        bodyText: String,
        templateName: String? = null
    ): ApiCallResult = withContext(Dispatchers.IO) {
        if (phoneNumberId.isBlank() || accessToken.isBlank()) {
            return@withContext ApiCallResult(
                success = false,
                statusCode = 0,
                message = "Missing Phone Number ID or Meta Cloud API Access Token. Configure in Integration Center."
            )
        }
        try {
            val payload = JSONObject().apply {
                put("messaging_product", "whatsapp")
                put("to", recipientPhone.replace("+", "").replace(" ", ""))
                if (!templateName.isNullOrBlank()) {
                    put("type", "template")
                    put("template", JSONObject().apply {
                        put("name", templateName)
                        put("language", JSONObject().put("code", "en_US"))
                    })
                } else {
                    put("type", "text")
                    put("text", JSONObject().put("body", bodyText))
                }
            }
            val request = Request.Builder()
                .url("https://graph.facebook.com/v21.0/${phoneNumberId.trim()}/messages")
                .addHeader("Authorization", "Bearer ${accessToken.trim()}")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val respBody = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    val msgId = try {
                        JSONObject(respBody).optJSONArray("messages")?.optJSONObject(0)?.optString("id")
                    } catch (_: Exception) { null }
                    ApiCallResult(true, response.code, msgId, "Sent via WhatsApp Cloud API (${msgId ?: "OK"})")
                } else {
                    ApiCallResult(false, response.code, null, "Meta API HTTP ${response.code}: $respBody")
                }
            }
        } catch (e: Exception) {
            ApiCallResult(false, 0, null, "Network error: ${e.localizedMessage ?: "Unknown"}")
        }
    }

    suspend fun publishFacebookPagePost(
        pageId: String,
        pageAccessToken: String,
        message: String
    ): ApiCallResult = withContext(Dispatchers.IO) {
        if (pageId.isBlank() || pageAccessToken.isBlank()) {
            return@withContext ApiCallResult(
                success = false,
                statusCode = 0,
                message = "Missing Facebook Page ID or Page Access Token. Connect Meta Graph API in Integration Center."
            )
        }
        try {
            val payload = JSONObject().apply {
                put("message", message)
            }
            val request = Request.Builder()
                .url("https://graph.facebook.com/v21.0/${pageId.trim()}/feed")
                .addHeader("Authorization", "Bearer ${pageAccessToken.trim()}")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val respBody = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    val postId = try { JSONObject(respBody).optString("id") } catch (_: Exception) { null }
                    ApiCallResult(true, response.code, postId, "Published to Facebook Page ($postId)")
                } else {
                    ApiCallResult(false, response.code, null, "Meta Graph HTTP ${response.code}: $respBody")
                }
            }
        } catch (e: Exception) {
            ApiCallResult(false, 0, null, "Network error: ${e.localizedMessage ?: "Unknown"}")
        }
    }

    suspend fun publishMetaAdCampaign(
        adAccountId: String,
        accessToken: String,
        name: String,
        objective: String,
        dailyBudgetInr: Double
    ): ApiCallResult = withContext(Dispatchers.IO) {
        if (adAccountId.isBlank() || accessToken.isBlank()) {
            return@withContext ApiCallResult(
                success = false,
                statusCode = 0,
                message = "Missing Meta Ad Account ID or Marketing API Access Token. Saved locally as Draft; connect in Integration Center to publish live."
            )
        }
        try {
            val actId = if (adAccountId.startsWith("act_")) adAccountId.trim() else "act_${adAccountId.trim()}"
            val metaObjective = when (objective.lowercase()) {
                "brand awareness" -> "OUTCOME_AWARENESS"
                "traffic" -> "OUTCOME_TRAFFIC"
                "engagement" -> "OUTCOME_ENGAGEMENT"
                "sales" -> "OUTCOME_SALES"
                else -> "OUTCOME_LEADS"
            }
            val payload = JSONObject().apply {
                put("name", name)
                put("objective", metaObjective)
                put("status", "PAUSED")
                put("special_ad_categories", org.json.JSONArray())
                put("daily_budget", (dailyBudgetInr * 100).toLong().coerceAtLeast(10000L))
            }
            val request = Request.Builder()
                .url("https://graph.facebook.com/v21.0/$actId/campaigns")
                .addHeader("Authorization", "Bearer ${accessToken.trim()}")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val respBody = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    val id = try { JSONObject(respBody).optString("id") } catch (_: Exception) { null }
                    ApiCallResult(true, response.code, id, "Campaign created on Meta Ads ($id)")
                } else {
                    ApiCallResult(false, response.code, null, "Meta Marketing HTTP ${response.code}: $respBody")
                }
            }
        } catch (e: Exception) {
            ApiCallResult(false, 0, null, "Network error: ${e.localizedMessage ?: "Unknown"}")
        }
    }
}
