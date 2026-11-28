package com.example.data.firestore

import android.content.Context
import com.example.R
import com.example.data.model.CommandLog
import com.example.data.model.IntentClassificationResult
import com.example.data.model.IntentModule
import com.example.data.model.IntentModuleDraft
import com.example.data.model.StarterIntentModules
import com.google.firebase.Firebase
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
import org.json.JSONObject

class OpenJarvisRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUid: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (expectedUid != null) {
            check(uid == expectedUid) { "Signed-in user changed; refusing cross-user access." }
        }
        return uid
    }

    fun observeModules(userId: String): Flow<List<IntentModule>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/intentModules"
        emitAll(
            db.collection("users").document(uid).collection("intentModules")
                .orderBy("priorityWeight", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        IntentModule::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCommandLogs(userId: String): Flow<List<CommandLog>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/commandLogs"
        emitAll(
            db.collection("users").document(uid).collection("commandLogs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CommandLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun seedStarterModulesIfEmpty(userId: String): Result<Boolean> {
        val path = "users/$userId/intentModules"
        return try {
            val uid = requireUserId(userId)
            val colRef = db.collection("users").document(uid).collection("intentModules")
            val existing = colRef.limit(1).get().await()
            if (!existing.isEmpty) {
                return Result.success(false)
            }
            val batch = db.batch()
            StarterIntentModules.defaults.forEach { draft ->
                val docRef = colRef.document()
                batch.set(docRef, buildModuleCreateMap(uid, normalizeDraft(draft)))
            }
            batch.commit().await()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun restoreStarterModules(userId: String): Result<Unit> {
        val path = "users/$userId/intentModules"
        return try {
            val uid = requireUserId(userId)
            val colRef = db.collection("users").document(uid).collection("intentModules")
            val existingSnap = colRef.get().await()
            val existingKeys = existingSnap.documents.mapNotNull { it.getString("intentKey") }.toSet()
            val batch = db.batch()
            var added = 0
            StarterIntentModules.defaults.forEach { draft ->
                if (draft.intentKey !in existingKeys) {
                    val docRef = colRef.document()
                    batch.set(docRef, buildModuleCreateMap(uid, normalizeDraft(draft)))
                    added++
                }
            }
            if (added > 0) {
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createModule(userId: String, draft: IntentModuleDraft): Result<Unit> {
        var docPath = "users/$userId/intentModules"
        return try {
            val uid = requireUserId(userId)
            val normalized = normalizeDraft(draft)
            validateDraft(normalized)
            val docRef = db.collection("users").document(uid).collection("intentModules").document()
            docPath = docRef.path
            docRef.set(buildModuleCreateMap(uid, normalized)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateModule(
        userId: String,
        moduleId: String,
        draft: IntentModuleDraft
    ): Result<Unit> {
        var docPath = "users/$userId/intentModules/$moduleId"
        return try {
            val uid = requireUserId(userId)
            require(moduleId.isNotBlank()) { "Module ID must not be blank." }
            val normalized = normalizeDraft(draft)
            validateDraft(normalized)
            val docRef = db.collection("users").document(uid)
                .collection("intentModules").document(moduleId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "name" to normalized.name,
                    "intentKey" to normalized.intentKey,
                    "description" to normalized.description,
                    "triggerPhrases" to normalized.triggerPhrases,
                    "slotNames" to normalized.slotNames,
                    "actionType" to normalized.actionType.name,
                    "responseTemplate" to normalized.responseTemplate,
                    "enabled" to normalized.enabled,
                    "priorityWeight" to normalized.priorityWeight.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleModuleEnabled(
        userId: String,
        moduleId: String,
        enabled: Boolean
    ): Result<Unit> {
        var docPath = "users/$userId/intentModules/$moduleId"
        return try {
            val uid = requireUserId(userId)
            require(moduleId.isNotBlank()) { "Module ID must not be blank." }
            val docRef = db.collection("users").document(uid)
                .collection("intentModules").document(moduleId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "enabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteModule(userId: String, moduleId: String): Result<Unit> {
        var docPath = "users/$userId/intentModules/$moduleId"
        return try {
            val uid = requireUserId(userId)
            require(moduleId.isNotBlank()) { "Module ID must not be blank." }
            val docRef = db.collection("users").document(uid)
                .collection("intentModules").document(moduleId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveCommandLog(
        userId: String,
        transcript: String,
        inputSource: String,
        result: IntentClassificationResult
    ): Result<Unit> {
        var docPath = "users/$userId/commandLogs"
        return try {
            val uid = requireUserId(userId)
            val cleanTranscript = transcript.trim().take(500).ifBlank { "(empty)" }
            val cleanSource = if (inputSource == "VOICE") "VOICE" else "TEXT"
            val slotsJson = JSONObject(result.slots).toString().take(4000)
            val docRef = db.collection("users").document(uid).collection("commandLogs").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "transcript" to cleanTranscript,
                    "inputSource" to cleanSource,
                    "matchedModuleId" to result.matchedModuleId.ifBlank { "fallback_general" }.take(128),
                    "matchedModuleName" to result.matchedModuleName.ifBlank { "General Assistant" }.take(80),
                    "matchedIntentKey" to result.matchedIntentKey.ifBlank { "general_query" }.take(60),
                    "confidenceScore" to result.confidenceScore.coerceIn(0.0, 1.0),
                    "extractedSlotsJson" to slotsJson,
                    "assistantReply" to result.assistantReply.ifBlank { "Done." }.take(8000),
                    "latencyMs" to result.latencyMs.coerceIn(0L, 600_000L),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCommandLog(userId: String, logId: String): Result<Unit> {
        var docPath = "users/$userId/commandLogs/$logId"
        return try {
            val uid = requireUserId(userId)
            require(logId.isNotBlank()) { "Log ID must not be blank." }
            val docRef = db.collection("users").document(uid)
                .collection("commandLogs").document(logId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearCommandLogs(userId: String): Result<Unit> {
        val path = "users/$userId/commandLogs"
        return try {
            val uid = requireUserId(userId)
            val snap = db.collection("users").document(uid).collection("commandLogs").get().await()
            val batch = db.batch()
            snap.documents.forEach { batch.delete(it.reference) }
            if (!snap.isEmpty) {
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun normalizeDraft(draft: IntentModuleDraft): IntentModuleDraft {
        val cleanName = draft.name.trim().take(60)
        val rawKey = draft.intentKey.trim().lowercase()
            .replace(Regex("[^a-z0-9_]+"), "_")
            .trim('_')
            .take(48)
        val cleanKey = if (rawKey.length >= 2) rawKey else "custom_intent"
        val cleanDesc = draft.description.trim().take(240)
        val cleanTriggers = draft.triggerPhrases
            .map { it.trim().take(80) }
            .filter { it.isNotBlank() }
            .distinct()
            .take(10)
        val cleanSlots = draft.slotNames
            .map { it.trim().lowercase().replace(Regex("[^a-z0-9_]+"), "_").trim('_').take(40) }
            .filter { it.isNotBlank() }
            .distinct()
            .take(8)
        return draft.copy(
            name = cleanName,
            intentKey = cleanKey,
            description = cleanDesc,
            triggerPhrases = cleanTriggers,
            slotNames = cleanSlots,
            responseTemplate = draft.responseTemplate.trim().take(300),
            priorityWeight = draft.priorityWeight.coerceIn(1, 10)
        )
    }

    private fun validateDraft(draft: IntentModuleDraft) {
        require(draft.name.length in 2..60) {
            "Module name must be between 2 and 60 characters."
        }
        require(draft.intentKey.matches(Regex("^[a-z0-9_]{2,48}$"))) {
            "Intent key must be 2–48 lowercase letters, numbers, or underscores."
        }
        require(draft.description.length in 4..240) {
            "Routing description must be between 4 and 240 characters."
        }
    }

    private fun buildModuleCreateMap(uid: String, draft: IntentModuleDraft): Map<String, Any> {
        return mapOf(
            "userId" to uid,
            "name" to draft.name,
            "intentKey" to draft.intentKey,
            "description" to draft.description,
            "triggerPhrases" to draft.triggerPhrases,
            "slotNames" to draft.slotNames,
            "actionType" to draft.actionType.name,
            "responseTemplate" to draft.responseTemplate,
            "enabled" to draft.enabled,
            "priorityWeight" to draft.priorityWeight.toLong(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}
