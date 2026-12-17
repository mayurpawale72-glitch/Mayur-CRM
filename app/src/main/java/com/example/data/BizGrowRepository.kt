package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class BizGrowRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private inline fun <reified T> observeQuery(
        path: String,
        crossinline buildQuery: (String) -> Query
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        emitAll(
            buildQuery(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        T::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    private fun cleanMap(pairs: Map<String, Any?>): Map<String, Any> {
        @Suppress("UNCHECKED_CAST")
        return pairs.filterValues { it != null } as Map<String, Any>
    }

    // --- USER PROFILE ---
    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(email: String, displayName: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = cleanMap(
                    mapOf(
                        "userId" to uid,
                        "email" to email.take(254),
                        "displayName" to displayName.ifBlank { "BizGrow User" }.take(120),
                        "language" to "en",
                        "darkMode" to false,
                        "subscriptionPlanId" to "free_trial",
                        "subscriptionStatus" to "TRIAL",
                        "accountStatus" to "ACTIVE",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserPreferences(
        language: String? = null,
        darkMode: Boolean? = null,
        activeBusinessId: String? = null,
        displayName: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (language != null) updates["language"] = language
            if (darkMode != null) updates["darkMode"] = darkMode
            if (activeBusinessId != null) updates["activeBusinessId"] = activeBusinessId
            if (displayName != null && displayName.isNotBlank()) updates["displayName"] = displayName.take(120)
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- BUSINESSES ---
    fun observeBusinesses(): Flow<List<Business>> =
        observeQuery<Business>("businesses") { uid ->
            db.collection("businesses").whereEqualTo("ownerId", uid)
        }.map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }

    suspend fun createBusiness(
        name: String,
        category: String,
        phone: String?,
        email: String?,
        address: String?,
        brandColorHex: String?,
        logoUri: String?
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("businesses").document()
        val businessId = docRef.id
        return try {
            val payload = cleanMap(
                mapOf(
                    "ownerId" to uid,
                    "name" to name.trim().take(120),
                    "category" to category.trim().take(80),
                    "phone" to phone?.trim()?.takeIf { it.isNotEmpty() }?.take(40),
                    "email" to email?.trim()?.takeIf { it.isNotEmpty() }?.take(254),
                    "address" to address?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
                    "brandColorHex" to (brandColorHex?.take(16) ?: "#2563EB"),
                    "logoUri" to logoUri?.takeIf { it.isNotEmpty() }?.take(1000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            docRef.set(payload).await()
            // Initialize default pipeline, labels, and integrations for the new business
            seedBusinessDefaults(businessId, uid)
            updateUserPreferences(activeBusinessId = businessId)
            Result.success(businessId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    private suspend fun seedBusinessDefaults(businessId: String, uid: String) {
        try {
            val batch = db.batch()
            val pipeRef = db.collection("pipelines").document()
            batch.set(
                pipeRef,
                cleanMap(
                    mapOf(
                        "businessId" to businessId,
                        "ownerId" to uid,
                        "name" to "Default Sales Pipeline",
                        "defaultPipeline" to true,
                        "stages" to DefaultPipelineStages.names,
                        "stageColors" to DefaultPipelineStages.colors,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            DefaultLabels.presets.forEach { (lblName, lblColor) ->
                val lblRef = db.collection("labels").document()
                batch.set(
                    lblRef,
                    cleanMap(
                        mapOf(
                            "businessId" to businessId,
                            "ownerId" to uid,
                            "name" to lblName,
                            "colorHex" to lblColor,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
            IntegrationProviders.all.forEach { provider ->
                val intRef = db.collection("integrations").document()
                val initialStatus = when (provider) {
                    "Firebase", "Google Gemini API" -> "CONNECTED"
                    else -> "NEEDS_BACKEND_CONFIG"
                }
                val note = when (provider) {
                    "Firebase" -> "Cloud Firestore Enterprise & Google Auth active"
                    "Google Gemini API" -> "Firebase AI Logic (App Check attested) active"
                    else -> "Configure OAuth / API credentials in Integration Center"
                }
                batch.set(
                    intRef,
                    cleanMap(
                        mapOf(
                            "businessId" to businessId,
                            "ownerId" to uid,
                            "provider" to provider,
                            "status" to initialStatus,
                            "lastSyncNote" to note,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "seedBusinessDefaults/$businessId")
        }
    }

    suspend fun updateBusiness(
        businessId: String,
        name: String,
        category: String,
        phone: String?,
        email: String?,
        address: String?,
        brandColorHex: String?,
        logoUri: String?
    ): Result<Unit> {
        val path = "businesses/$businessId"
        return try {
            requireUserId()
            val payload = cleanMap(
                mapOf(
                    "name" to name.trim().take(120),
                    "category" to category.trim().take(80),
                    "phone" to phone?.trim()?.take(40),
                    "email" to email?.trim()?.take(254),
                    "address" to address?.trim()?.take(300),
                    "brandColorHex" to (brandColorHex?.take(16) ?: "#2563EB"),
                    "logoUri" to logoUri?.take(1000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            db.collection("businesses").document(businessId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBusiness(businessId: String): Result<Unit> {
        val path = "businesses/$businessId"
        return try {
            requireUserId()
            db.collection("businesses").document(businessId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- CUSTOMERS ---
    fun observeCustomers(businessId: String): Flow<List<Customer>> =
        observeQuery<Customer>("customers") { uid ->
            db.collection("customers")
                .whereEqualTo("businessId", businessId)
                .whereEqualTo("ownerId", uid)
        }.map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }

    suspend fun saveCustomer(
        businessId: String,
        customerId: String?,
        name: String,
        phone: String,
        email: String?,
        company: String?,
        notes: String?,
        labelIds: List<String>,
        totalPurchases: Double,
        purchaseCount: Long
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val isNew = customerId.isNullOrBlank()
        val docRef = if (isNew) db.collection("customers").document() else db.collection("customers").document(customerId!!)
        return try {
            if (isNew) {
                val payload = cleanMap(
                    mapOf(
                        "businessId" to businessId,
                        "ownerId" to uid,
                        "name" to name.trim().take(120),
                        "phone" to phone.trim().take(40),
                        "email" to email?.trim()?.takeIf { it.isNotEmpty() }?.take(254),
                        "company" to company?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
                        "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(2000),
                        "labelIds" to labelIds.take(15),
                        "totalPurchases" to totalPurchases.coerceAtLeast(0.0),
                        "purchaseCount" to purchaseCount.coerceAtLeast(0L),
                        "lastActivity" to "Customer added",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                docRef.set(payload).await()
                logActivity(businessId, "CUSTOMER", docRef.id, "Customer Added", name)
            } else {
                val payload = cleanMap(
                    mapOf(
                        "name" to name.trim().take(120),
                        "phone" to phone.trim().take(40),
                        "email" to (email?.trim()?.take(254) ?: ""),
                        "company" to (company?.trim()?.take(120) ?: ""),
                        "notes" to (notes?.trim()?.take(2000) ?: ""),
                        "labelIds" to labelIds.take(15),
                        "totalPurchases" to totalPurchases.coerceAtLeast(0.0),
                        "purchaseCount" to purchaseCount.coerceAtLeast(0L),
                        "lastActivity" to "Profile updated",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                docRef.update(payload).await()
                logActivity(businessId, "CUSTOMER", docRef.id, "Customer Updated", name)
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomer(customerId: String): Result<Unit> {
        val path = "customers/$customerId"
        return try {
            requireUserId()
            db.collection("customers").document(customerId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- LEADS ---
    fun observeLeads(businessId: String): Flow<List<Lead>> =
        observeQuery<Lead>("leads") { uid ->
            db.collection("leads")
                .whereEqualTo("businessId", businessId)
                .whereEqualTo("ownerId", uid)
        }.map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }

    suspend fun saveLead(
        businessId: String,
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
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val isNew = leadId.isNullOrBlank()
        val docRef = if (isNew) db.collection("leads").document() else db.collection("leads").document(leadId!!)
        return try {
            if (isNew) {
                val payload = cleanMap(
                    mapOf(
                        "businessId" to businessId,
                        "ownerId" to uid,
                        "name" to name.trim().take(120),
                        "phone" to phone.trim().take(40),
                        "email" to email?.trim()?.takeIf { it.isNotEmpty() }?.take(254),
                        "source" to source.ifBlank { "Manual" }.take(80),
                        "priority" to priority.ifBlank { "MEDIUM" },
                        "estimatedValue" to estimatedValue.coerceAtLeast(0.0),
                        "pipelineId" to pipelineId?.takeIf { it.isNotEmpty() },
                        "stageName" to stageName.ifBlank { "New Lead" }.take(80),
                        "status" to status.ifBlank { "OPEN" },
                        "followUpDate" to followUpDate?.takeIf { it.isNotEmpty() }?.take(64),
                        "nextAction" to nextAction?.takeIf { it.isNotEmpty() }?.take(240),
                        "notes" to notes?.takeIf { it.isNotEmpty() }?.take(2000),
                        "lostReason" to lostReason?.takeIf { it.isNotEmpty() }?.take(300),
                        "assignedMemberName" to assignedMemberName?.takeIf { it.isNotEmpty() }?.take(120),
                        "labelIds" to labelIds.take(15),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                docRef.set(payload).await()
                logActivity(businessId, "LEAD", docRef.id, "New Lead Created", "$name ($source)")
            } else {
                val payload = cleanMap(
                    mapOf(
                        "name" to name.trim().take(120),
                        "phone" to phone.trim().take(40),
                        "email" to (email?.trim()?.take(254) ?: ""),
                        "source" to source.ifBlank { "Manual" }.take(80),
                        "priority" to priority.ifBlank { "MEDIUM" },
                        "estimatedValue" to estimatedValue.coerceAtLeast(0.0),
                        "pipelineId" to (pipelineId ?: ""),
                        "stageName" to stageName.ifBlank { "New Lead" }.take(80),
                        "status" to status.ifBlank { "OPEN" },
                        "followUpDate" to (followUpDate ?: ""),
                        "nextAction" to (nextAction ?: ""),
                        "notes" to (notes ?: ""),
                        "lostReason" to (lostReason ?: ""),
                        "assignedMemberName" to (assignedMemberName ?: ""),
                        "labelIds" to labelIds.take(15),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                docRef.update(payload).await()
                logActivity(businessId, "LEAD", docRef.id, "Lead Updated", "$name -> $stageName")
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun moveLeadStage(businessId: String, leadId: String, newStage: String): Result<Unit> {
        val path = "leads/$leadId"
        return try {
            requireUserId()
            val newStatus = when (newStage) {
                "Won" -> "WON"
                "Lost" -> "LOST"
                else -> "OPEN"
            }
            db.collection("leads").document(leadId).update(
                mapOf(
                    "stageName" to newStage.take(80),
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logActivity(businessId, "LEAD", leadId, "Pipeline Stage Changed", "Moved to $newStage")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun convertLeadToCustomer(businessId: String, lead: Lead): Result<String> {
        return try {
            val custResult = saveCustomer(
                businessId = businessId,
                customerId = null,
                name = lead.name,
                phone = lead.phone,
                email = lead.email,
                company = lead.source,
                notes = lead.notes,
                labelIds = lead.labelIds,
                totalPurchases = lead.estimatedValue,
                purchaseCount = 1L
            )
            val customerId = custResult.getOrThrow()
            db.collection("leads").document(lead.id).update(
                mapOf(
                    "stageName" to "Won",
                    "status" to "WON",
                    "convertedCustomerId" to customerId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logActivity(businessId, "LEAD", lead.id, "Lead Converted", "${lead.name} converted to Customer")
            Result.success(customerId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "leads/${lead.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteLead(leadId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("leads").document(leadId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "leads/$leadId")
            Result.failure(e)
        }
    }

    // --- PIPELINES ---
    fun observePipelines(businessId: String): Flow<List<Pipeline>> =
        observeQuery<Pipeline>("pipelines") { uid ->
            db.collection("pipelines")
                .whereEqualTo("businessId", businessId)
                .whereEqualTo("ownerId", uid)
        }.map { list -> list.sortedBy { it.createdAt ?: Timestamp(0, 0) } }

    suspend fun savePipeline(
        businessId: String,
        pipelineId: String?,
        name: String,
        stages: List<String>,
        stageColors: List<String>
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val isNew = pipelineId.isNullOrBlank()
        val docRef = if (isNew) db.collection("pipelines").document() else db.collection("pipelines").document(pipelineId!!)
        return try {
            val cleanStages = stages.map { it.trim() }.filter { it.isNotEmpty() }.take(15)
            require(cleanStages.isNotEmpty()) { "At least one stage is required." }
            val cleanColors = stageColors.take(15)
            if (isNew) {
                docRef.set(
                    cleanMap(
                        mapOf(
                            "businessId" to businessId,
                            "ownerId" to uid,
                            "name" to name.trim().take(80),
                            "defaultPipeline" to false,
                            "stages" to cleanStages,
                            "stageColors" to cleanColors,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "name" to name.trim().take(80),
                        "stages" to cleanStages,
                        "stageColors" to cleanColors,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    // --- LABELS ---
    fun observeLabels(businessId: String): Flow<List<LabelTag>> =
        observeQuery<LabelTag>("labels") { uid ->
            db.collection("labels")
                .whereEqualTo("businessId", businessId)
                .whereEqualTo("ownerId", uid)
        }.map { list -> list.sortedBy { it.name.lowercase() } }

    suspend fun saveLabel(businessId: String, labelId: String?, name: String, colorHex: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val isNew = labelId.isNullOrBlank()
        val docRef = if (isNew) db.collection("labels").document() else db.collection("labels").document(labelId!!)
        return try {
            if (isNew) {
                docRef.set(
                    mapOf(
                        "businessId" to businessId,
                        "ownerId" to uid,
                        "name" to name.trim().take(50),
                        "colorHex" to colorHex.take(16),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "name" to name.trim().take(50),
                        "colorHex" to colorHex.take(16),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteLabel(labelId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("labels").document(labelId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "labels/$labelId")
            Result.failure(e)
        }
    }

    // --- TASKS & FOLLOW-UPS ---
    fun observeTasks(businessId: String): Flow<List<CrmTask>> =
        observeQuery<CrmTask>("tasks") { uid ->
            db.collection("tasks")
                .whereEqualTo("businessId", businessId)
                .whereEqualTo("ownerId", uid)
        }.map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }

    suspend fun saveTask(
        businessId: String,
        taskId: String?,
        title: String,
        description: String?,
        dueDate: String?,
        priority: String,
        status: String,
        assignedMemberName: String?,
        relatedLeadId: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val isNew = taskId.isNullOrBlank()
        val docRef = if (isNew) db.collection("tasks").document() else db.collection("tasks").document(taskId!!)
        return try {
            if (isNew) {
                docRef.set(
                    cleanMap(
                        mapOf(
                            "businessId" to businessId,
                            "ownerId" to uid,
                            "title" to title.trim().take(160),
                            "description" to description?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
                            "dueDate" to dueDate?.takeIf { it.isNotEmpty() }?.take(64),
                            "priority" to priority.ifBlank { "MEDIUM" },
                            "status" to status.ifBlank { "PENDING" },
                            "assignedMemberName" to assignedMemberName?.takeIf { it.isNotEmpty() }?.take(120),
                            "relatedLeadId" to relatedLeadId?.takeIf { it.isNotEmpty() }?.take(128),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                ).await()
            } else {
                docRef.update(
                    cleanMap(
                        mapOf(
                            "title" to title.trim().take(160),
                            "description" to (description?.trim()?.take(1000) ?: ""),
                            "dueDate" to (dueDate ?: ""),
                            "priority" to priority.ifBlank { "MEDIUM" },
                            "status" to status.ifBlank { "PENDING" },
                            "assignedMemberName" to (assignedMemberName ?: ""),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleTaskStatus(taskId: String, newStatus: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("tasks").document(taskId).update(
                mapOf("status" to newStatus, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "tasks/$taskId")
            Result.failure(e)
        }
    }

    suspend fun deleteTask(taskId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("tasks").document(taskId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "tasks/$taskId")
            Result.failure(e)
        }
    }

    // --- ACTIVITIES ---
    fun observeActivities(businessId: String): Flow<List<ActivityLog>> =
        observeQuery<ActivityLog>("activities") { uid ->
            db.collection("activities")
                .whereEqualTo("businessId", businessId)
                .whereEqualTo("ownerId", uid)
        }.map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }

    suspend fun logActivity(
        businessId: String,
        entityType: String,
        entityId: String?,
        title: String,
        details: String?
    ) {
        val uid = auth.currentUser?.uid ?: return
        val email = auth.currentUser?.email ?: "Owner"
        try {
            db.collection("activities").document().set(
                cleanMap(
                    mapOf(
                        "businessId" to businessId,
                        "ownerId" to uid,
                        "entityType" to entityType.take(50),
                        "entityId" to entityId?.take(128),
                        "title" to title.take(200),
                        "details" to details?.take(1000),
                        "actorName" to email.take(120),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "activities")
        }
    }

    // --- WHATSAPP CLOUD API ---
    fun observeWhatsAppConversations(businessId: String): Flow<List<WhatsAppConversation>> =
        observeQuery<WhatsAppConversation>("whatsapp_conversations") { uid ->
            db.collection("whatsapp_conversations")
                .whereEqualTo("businessId", businessId)
                .whereEqualTo("ownerId", uid)
        }.map { list -> list.sortedByDescending { it.updatedAt ?: Timestamp(0, 0) } }

    fun observeWhatsAppMessages(businessId: String): Flow<List<WhatsAppMessage>> =
        observeQuery<WhatsAppMessage>("whatsapp_messages") { uid ->
            db.collection("whatsapp_messages")
                .whereEqualTo("businessId", businessId)
                .whereEqualTo("ownerId", uid)
        }.map { list -> list.sortedBy { it.createdAt ?: Timestamp(0, 0) } }

    suspend fun createWhatsAppConversation(
        businessId: String,
        customerName: String,
        customerPhone: String,
        initialMessage: String
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val convRef = db.collection("whatsapp_conversations").document()
        return try {
            convRef.set(
                mapOf(
                    "businessId" to businessId,
                    "ownerId" to uid,
                    "customerPhone" to customerPhone.trim().take(40),
                    "customerName" to customerName.trim().take(120),
                    "lastMessage" to initialMessage.take(1000),
                    "unreadCount" to 1L,
                    "status" to "OPEN",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            addWhatsAppMessage(
                businessId = businessId,
                conversationId = convRef.id,
                direction = "INBOUND",
                body = initialMessage,
                mediaType = "TEXT",
                templateName = null,
                deliveryStatus = "RECEIVED"
            )
            Result.success(convRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, convRef.path)
            Result.failure(e)
        }
    }

    suspend fun addWhatsAppMessage(
        businessId: String,
        conversationId: String,
        direction: String,
        body: String,
        mediaType: String?,
        templateName: String?,
        deliveryStatus: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val msgRef = db.collection("whatsapp_messages").document()
        return try {
            msgRef.set(
                cleanMap(
                    mapOf(
                        "businessId" to businessId,
                        "ownerId" to uid,
                        "conversationId" to conversationId,
                        "direction" to direction,
                        "body" to body.take(4096),
                        "mediaType" to mediaType?.take(40),
                        "templateName" to templateName?.take(120),
                        "deliveryStatus" to deliveryStatus.take(40),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            ).await()
            db.collection("whatsapp_conversations").document(conversationId).update(
                mapOf(
                    "lastMessage" to body.take(1000),
                    "unreadCount" to if (direction == "INBOUND") 1L else 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgRef.path)
            Result.failure(e)
        }
    }

    fun observeWhatsAppCampaigns(businessId: String): Flow<List<WhatsAppCampaign>> =
        observeQuery<WhatsAppCampaign>("whatsapp_campaigns") { uid ->
            db.collection("whatsapp_campaigns")
                .whereEqualTo("businessId", businessId)
                .whereEqualTo("ownerId", uid)
        }.map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }

    suspend fun saveWhatsAppCampaign(
        businessId: String,
        name: String,
        templateName: String,
        languageCode: String,
        targetLabel: String?,
        status: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("whatsapp_campaigns").document()
        return try {
            docRef.set(
                cleanMap(
                    mapOf(
                        "businessId" to businessId,
                        "ownerId" to uid,
                        "name" to name.trim().take(120),
                        "templateName" to templateName.trim().take(120),
                        "languageCode" to languageCode.take(16),
                        "targetLabel" to targetLabel?.takeIf { it.isNotEmpty() }?.take(60),
                        "status" to status.take(40),
                        "sentCount" to 0L,
                        "deliveredCount" to 0L,
                        "readCount" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- META & GOOGLE AD CAMPAIGNS ---
    fun observeAdCampaigns(businessId: String): Flow<List<AdCampaign>> =
        observeQuery<AdCampaign>("ad_campaigns") { uid ->
            db.collection("ad_campaigns")
                .whereEqualTo("businessId", businessId)
                .whereEqualTo("ownerId", uid)
        }.map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }

    suspend fun saveAdCampaign(
        businessId: String,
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
        status: String,
        externalCampaignId: String? = null
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val isNew = campaignId.isNullOrBlank()
        val docRef = if (isNew) db.collection("ad_campaigns").document() else db.collection("ad_campaigns").document(campaignId!!)
        return try {
            if (isNew) {
                docRef.set(
                    cleanMap(
                        mapOf(
                            "businessId" to businessId,
                            "ownerId" to uid,
                            "platform" to platform,
                            "name" to name.trim().take(140),
                            "objective" to objective.trim().ifBlank { "Leads" }.take(80),
                            "budgetType" to budgetType.trim().ifBlank { "DAILY" }.take(40),
                            "budgetAmount" to budgetAmount.coerceAtLeast(0.0),
                            "targetLocation" to targetLocation?.takeIf { it.isNotEmpty() }?.take(200),
                            "targetAudience" to targetAudience?.takeIf { it.isNotEmpty() }?.take(400),
                            "headline" to headline?.takeIf { it.isNotEmpty() }?.take(200),
                            "primaryText" to primaryText?.takeIf { it.isNotEmpty() }?.take(1000),
                            "cta" to cta?.takeIf { it.isNotEmpty() }?.take(60),
                            "landingUrl" to landingUrl?.takeIf { it.isNotEmpty() }?.take(500),
                            "keywords" to keywords?.takeIf { it.isNotEmpty() }?.take(500),
                            "status" to status.take(40),
                            "impressions" to 0L,
                            "reach" to 0L,
                            "clicks" to 0L,
                            "leadsCount" to 0L,
                            "spend" to 0.0,
                            "conversions" to 0L,
                            "externalCampaignId" to externalCampaignId?.takeIf { it.isNotEmpty() }?.take(128),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                ).await()
            } else {
                docRef.update(
                    cleanMap(
                        mapOf(
                            "name" to name.trim().take(140),
                            "objective" to objective.trim().ifBlank { "Leads" }.take(80),
                            "budgetType" to budgetType.trim().ifBlank { "DAILY" }.take(40),
                            "budgetAmount" to budgetAmount.coerceAtLeast(0.0),
                            "targetLocation" to (targetLocation ?: ""),
                            "targetAudience" to (targetAudience ?: ""),
                            "headline" to (headline ?: ""),
                            "primaryText" to (primaryText ?: ""),
                            "cta" to (cta ?: "Learn More"),
                            "landingUrl" to (landingUrl ?: ""),
                            "keywords" to (keywords ?: ""),
                            "status" to status.take(40),
                            "externalCampaignId" to (externalCampaignId ?: ""),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateAdCampaignStatus(campaignId: String, status: String, externalId: String? = null): Result<Unit> {
        return try {
            requireUserId()
            val map = mutableMapOf<String, Any>(
                "status" to status,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (externalId != null) map["externalCampaignId"] = externalId
            db.collection("ad_campaigns").document(campaignId).update(map).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "ad_campaigns/$campaignId")
            Result.failure(e)
        }
    }

    // --- SOCIAL MEDIA ---
    fun observeSocialPosts(businessId: String): Flow<List<SocialPost>> =
        observeQuery<SocialPost>("social_posts") { uid ->
            db.collection("social_posts")
                .whereEqualTo("businessId", businessId)
                .whereEqualTo("ownerId", uid)
        }.map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }

    suspend fun saveSocialPost(
        businessId: String,
        postId: String?,
        platform: String,
        caption: String,
        hashtags: String?,
        mediaUri: String?,
        scheduledAtMillis: Long,
        status: String,
        errorMessage: String? = null,
        externalPostId: String? = null
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val isNew = postId.isNullOrBlank()
        val docRef = if (isNew) db.collection("social_posts").document() else db.collection("social_posts").document(postId!!)
        return try {
            if (isNew) {
                docRef.set(
                    cleanMap(
                        mapOf(
                            "businessId" to businessId,
                            "ownerId" to uid,
                            "platform" to platform,
                            "caption" to caption.trim().take(3000),
                            "hashtags" to hashtags?.takeIf { it.isNotEmpty() }?.take(500),
                            "mediaUri" to mediaUri?.takeIf { it.isNotEmpty() }?.take(1000),
                            "scheduledAtMillis" to scheduledAtMillis.coerceAtLeast(0L),
                            "status" to status,
                            "errorMessage" to errorMessage?.takeIf { it.isNotEmpty() }?.take(500),
                            "externalPostId" to externalPostId?.takeIf { it.isNotEmpty() }?.take(128),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                ).await()
            } else {
                docRef.update(
                    cleanMap(
                        mapOf(
                            "platform" to platform,
                            "caption" to caption.trim().take(3000),
                            "hashtags" to (hashtags ?: ""),
                            "mediaUri" to (mediaUri ?: ""),
                            "scheduledAtMillis" to scheduledAtMillis.coerceAtLeast(0L),
                            "status" to status,
                            "errorMessage" to (errorMessage ?: ""),
                            "externalPostId" to (externalPostId ?: ""),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    // --- AUTOMATION WORKFLOWS & LOGS ---
    fun observeWorkflows(businessId: String): Flow<List<AutomationWorkflow>> =
        observeQuery<AutomationWorkflow>("automation_workflows") { uid ->
            db.collection("automation_workflows")
                .whereEqualTo("businessId", businessId)
                .whereEqualTo("ownerId", uid)
        }.map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }

    fun observeAutomationLogs(businessId: String): Flow<List<AutomationLog>> =
        observeQuery<AutomationLog>("automation_logs") { uid ->
            db.collection("automation_logs")
                .whereEqualTo("businessId", businessId)
                .whereEqualTo("ownerId", uid)
        }.map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }

    suspend fun saveWorkflow(
        businessId: String,
        workflowId: String?,
        name: String,
        triggerType: String,
        conditionExpr: String?,
        delayMinutes: Long,
        actionType: String,
        actionConfig: String?,
        active: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val isNew = workflowId.isNullOrBlank()
        val docRef = if (isNew) db.collection("automation_workflows").document() else db.collection("automation_workflows").document(workflowId!!)
        return try {
            if (isNew) {
                docRef.set(
                    cleanMap(
                        mapOf(
                            "businessId" to businessId,
                            "ownerId" to uid,
                            "name" to name.trim().take(120),
                            "triggerType" to triggerType.take(80),
                            "conditionExpr" to conditionExpr?.takeIf { it.isNotEmpty() }?.take(300),
                            "delayMinutes" to delayMinutes.coerceAtLeast(0L),
                            "actionType" to actionType.take(80),
                            "actionConfig" to actionConfig?.takeIf { it.isNotEmpty() }?.take(500),
                            "active" to active,
                            "executionCount" to 0L,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                ).await()
            } else {
                docRef.update(
                    cleanMap(
                        mapOf(
                            "name" to name.trim().take(120),
                            "triggerType" to triggerType.take(80),
                            "conditionExpr" to (conditionExpr ?: ""),
                            "delayMinutes" to delayMinutes.coerceAtLeast(0L),
                            "actionType" to actionType.take(80),
                            "actionConfig" to (actionConfig ?: ""),
                            "active" to active,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleWorkflowActive(workflowId: String, active: Boolean): Result<Unit> {
        return try {
            requireUserId()
            db.collection("automation_workflows").document(workflowId).update(
                mapOf("active" to active, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "automation_workflows/$workflowId")
            Result.failure(e)
        }
    }

    suspend fun recordAutomationExecution(
        businessId: String,
        workflow: AutomationWorkflow,
        triggerEvent: String,
        status: String,
        message: String
    ) {
        val uid = auth.currentUser?.uid ?: return
        try {
            db.collection("automation_logs").document().set(
                cleanMap(
                    mapOf(
                        "businessId" to businessId,
                        "ownerId" to uid,
                        "workflowId" to workflow.id,
                        "workflowName" to workflow.name.take(120),
                        "triggerEvent" to triggerEvent.take(120),
                        "actionExecuted" to workflow.actionType.take(120),
                        "status" to status,
                        "message" to message.take(1000),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            ).await()
            if (status == "SUCCESS") {
                db.collection("automation_workflows").document(workflow.id).update(
                    mapOf(
                        "executionCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "automation_logs")
        }
    }

    // --- TEAM MEMBERS ---
    fun observeTeamMembers(businessId: String): Flow<List<TeamMember>> =
        observeQuery<TeamMember>("team_members") { uid ->
            db.collection("team_members")
                .whereEqualTo("businessId", businessId)
                .whereEqualTo("ownerId", uid)
        }.map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }

    suspend fun saveTeamMember(
        businessId: String,
        memberId: String?,
        name: String,
        email: String,
        phone: String?,
        role: String,
        permissions: String?,
        active: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val isNew = memberId.isNullOrBlank()
        val docRef = if (isNew) db.collection("team_members").document() else db.collection("team_members").document(memberId!!)
        return try {
            if (isNew) {
                docRef.set(
                    cleanMap(
                        mapOf(
                            "businessId" to businessId,
                            "ownerId" to uid,
                            "name" to name.trim().take(120),
                            "email" to email.trim().take(254),
                            "phone" to phone?.trim()?.takeIf { it.isNotEmpty() }?.take(40),
                            "role" to role,
                            "permissions" to permissions?.takeIf { it.isNotEmpty() }?.take(400),
                            "active" to active,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                ).await()
            } else {
                docRef.update(
                    cleanMap(
                        mapOf(
                            "name" to name.trim().take(120),
                            "email" to email.trim().take(254),
                            "phone" to (phone?.trim()?.take(40) ?: ""),
                            "role" to role,
                            "permissions" to (permissions ?: ""),
                            "active" to active,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteTeamMember(memberId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("team_members").document(memberId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "team_members/$memberId")
            Result.failure(e)
        }
    }

    // --- INTEGRATIONS ---
    fun observeIntegrations(businessId: String): Flow<List<IntegrationConfig>> =
        observeQuery<IntegrationConfig>("integrations") { uid ->
            db.collection("integrations")
                .whereEqualTo("businessId", businessId)
                .whereEqualTo("ownerId", uid)
        }.map { list -> list.sortedBy { it.provider } }

    suspend fun updateIntegration(
        integrationId: String,
        accountName: String?,
        accountId: String?,
        status: String,
        lastSyncNote: String?
    ): Result<Unit> {
        return try {
            requireUserId()
            db.collection("integrations").document(integrationId).update(
                cleanMap(
                    mapOf(
                        "accountName" to (accountName ?: ""),
                        "accountId" to (accountId ?: ""),
                        "status" to status,
                        "lastSyncNote" to (lastSyncNote ?: ""),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "integrations/$integrationId")
            Result.failure(e)
        }
    }

    // --- AI GENERATIONS ---
    fun observeAiGenerations(businessId: String): Flow<List<AiGeneration>> =
        observeQuery<AiGeneration>("ai_generations") { uid ->
            db.collection("ai_generations")
                .whereEqualTo("businessId", businessId)
                .whereEqualTo("ownerId", uid)
        }.map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }

    suspend fun saveAiGeneration(
        businessId: String,
        type: String,
        category: String,
        language: String?,
        prompt: String,
        outputText: String?,
        localImagePath: String?,
        aspectRatio: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("ai_generations").document()
        return try {
            docRef.set(
                cleanMap(
                    mapOf(
                        "businessId" to businessId,
                        "ownerId" to uid,
                        "type" to type,
                        "category" to category.take(80),
                        "language" to language?.take(40),
                        "prompt" to prompt.take(3000),
                        "outputText" to outputText?.take(10000),
                        "localImagePath" to localImagePath?.take(1000),
                        "aspectRatio" to aspectRatio?.take(20),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- SUBSCRIPTION PLANS, PAYMENTS & AUDIT ---
    fun observeSubscriptionPlans(): Flow<List<SubscriptionPlan>> =
        observeQuery<SubscriptionPlan>("subscription_plans") {
            db.collection("subscription_plans")
        }.map { list -> list.sortedBy { it.priceInr } }

    fun observePayments(): Flow<List<PaymentRecord>> =
        observeQuery<PaymentRecord>("payments") { uid ->
            db.collection("payments").whereEqualTo("ownerId", uid)
        }.map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }

    fun observeAuditLogs(): Flow<List<AuditLog>> =
        observeQuery<AuditLog>("audit_logs") { uid ->
            db.collection("audit_logs").whereEqualTo("ownerId", uid)
        }.map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }

    suspend fun createPaymentRequest(
        businessId: String?,
        planId: String,
        planName: String,
        billingCycle: String,
        amountInr: Long,
        couponCode: String?
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("payments").document()
        return try {
            docRef.set(
                cleanMap(
                    mapOf(
                        "ownerId" to uid,
                        "businessId" to businessId?.takeIf { it.isNotEmpty() },
                        "planId" to planId.take(64),
                        "planName" to planName.take(80),
                        "billingCycle" to billingCycle,
                        "amountInr" to amountInr.coerceAtLeast(0L),
                        "couponCode" to couponCode?.takeIf { it.isNotEmpty() }?.take(40),
                        "status" to "PENDING_BACKEND_VERIFICATION",
                        "gatewayOrderId" to "rzp_req_${docRef.id.take(10)}",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            ).await()
            recordAuditLog(businessId, "PAYMENT_REQUESTED", "Requested $planName ($billingCycle) ₹$amountInr")
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun recordAuditLog(businessId: String?, action: String, details: String) {
        val uid = auth.currentUser?.uid ?: return
        val email = auth.currentUser?.email ?: ""
        try {
            db.collection("audit_logs").document().set(
                cleanMap(
                    mapOf(
                        "ownerId" to uid,
                        "businessId" to businessId?.takeIf { it.isNotEmpty() },
                        "action" to action.take(140),
                        "actorEmail" to email.take(254),
                        "details" to details.take(1000),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "audit_logs")
        }
    }

    // --- SUPER ADMIN OPERATIONS (Verified Admin Only) ---
    fun observeAllUsersForAdmin(): Flow<List<UserProfile>> =
        observeQuery<UserProfile>("users") {
            db.collection("users")
        }.map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }

    suspend fun seedDefaultPlansIfEmpty(): Result<Unit> {
        return try {
            requireUserId()
            val existing = db.collection("subscription_plans").get().await()
            if (!existing.isEmpty) return Result.success(Unit)
            val defaults = listOf(
                Triple("free_trial", "Free Trial", Triple(0L, 7L, listOf(1L, 100L, 1L))) to "7 Days • 1 Business • 100 Contacts • Basic CRM",
                Triple("starter", "Starter", Triple(499L, 30L, listOf(1L, 1000L, 3L))) to "1 Business • 1,000 Contacts • 3 Team Members • WhatsApp Cloud",
                Triple("professional", "Professional", Triple(999L, 30L, listOf(3L, 10000L, 10L))) to "3 Businesses • 10,000 Contacts • Meta & Google Ads • AI Studio • Social Scheduler",
                Triple("enterprise", "Enterprise", Triple(2499L, 30L, listOf(15L, 50000L, 30L))) to "10+ Businesses • 50,000 Contacts • 25+ Team • Full Automation & Priority Support"
            )
            val batch = db.batch()
            defaults.forEach { (meta, features) ->
                val (id, name, nums) = meta
                val (price, days, limits) = nums
                val ref = db.collection("subscription_plans").document(id)
                batch.set(
                    ref,
                    mapOf(
                        "name" to name,
                        "priceInr" to price,
                        "durationDays" to days,
                        "maxBusinesses" to limits[0],
                        "maxContacts" to limits[1],
                        "maxTeamMembers" to limits[2],
                        "features" to features,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "subscription_plans")
            Result.failure(e)
        }
    }

    suspend fun adminSavePlan(
        planId: String,
        name: String,
        priceInr: Long,
        durationDays: Long,
        maxBusinesses: Long,
        maxContacts: Long,
        maxTeamMembers: Long,
        features: String,
        active: Boolean
    ): Result<Unit> {
        return try {
            requireUserId()
            val ref = db.collection("subscription_plans").document(planId)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "name" to name.take(80),
                        "priceInr" to priceInr.coerceAtLeast(0L),
                        "durationDays" to durationDays.coerceAtLeast(1L),
                        "maxBusinesses" to maxBusinesses.coerceAtLeast(1L),
                        "maxContacts" to maxContacts.coerceAtLeast(1L),
                        "maxTeamMembers" to maxTeamMembers.coerceAtLeast(1L),
                        "features" to features.take(1000),
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "name" to name.take(80),
                        "priceInr" to priceInr.coerceAtLeast(0L),
                        "durationDays" to durationDays.coerceAtLeast(1L),
                        "maxBusinesses" to maxBusinesses.coerceAtLeast(1L),
                        "maxContacts" to maxContacts.coerceAtLeast(1L),
                        "maxTeamMembers" to maxTeamMembers.coerceAtLeast(1L),
                        "features" to features.take(1000),
                        "active" to active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "subscription_plans/$planId")
            Result.failure(e)
        }
    }

    suspend fun adminUpdateUserStatus(
        targetUserId: String,
        accountStatus: String,
        subscriptionPlanId: String,
        subscriptionStatus: String
    ): Result<Unit> {
        return try {
            requireUserId()
            db.collection("users").document(targetUserId).update(
                mapOf(
                    "accountStatus" to accountStatus,
                    "subscriptionPlanId" to subscriptionPlanId,
                    "subscriptionStatus" to subscriptionStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$targetUserId")
            Result.failure(e)
        }
    }
}
