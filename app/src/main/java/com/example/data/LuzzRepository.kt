package com.example.data

import com.example.core.OperationType
import com.example.core.handleFirestoreError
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

private val ALLOWED_MODELS = setOf(
    "gemini-4-hydrogen",
    "gemini-3.5-flash-lite",
    "gemini-3.8-flash"
)
private val ALLOWED_TIMEFRAMES = setOf("M1", "M5", "M15", "M30", "H1", "H4", "D1")
private val ALLOWED_CHANNELS = setOf("chat", "voice", "whatsapp", "mt5", "agent")
private val ALLOWED_TASK_STATUSES = setOf("PENDING", "RUNNING", "COMPLETED", "FAILED", "CANCELLED")

class LuzzRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        displayName: String,
        email: String?,
        onboardingDone: Boolean = false
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { "Pengguna LUZZ" }.take(100)
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", safeName)
                    if (!email.isNullOrBlank()) {
                        put("email", email.trim().take(200))
                    }
                    put("aiProviderMode", "FIREBASE_GEMINI")
                    put("preferredModel", "gemini-4-hydrogen")
                    put("ttsEnabled", true)
                    put("ttsSpeechRate", 1.0)
                    put("wakePhraseEnabled", false)
                    put("onboardingDone", onboardingDone)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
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

    suspend fun updateProfilePreferences(
        preferredModel: String? = null,
        ttsEnabled: Boolean? = null,
        ttsSpeechRate: Double? = null,
        wakePhraseEnabled: Boolean? = null,
        onboardingDone: Boolean? = null
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (preferredModel != null && preferredModel in ALLOWED_MODELS) {
                updates["preferredModel"] = preferredModel
            }
            if (ttsEnabled != null) updates["ttsEnabled"] = ttsEnabled
            if (ttsSpeechRate != null) updates["ttsSpeechRate"] = ttsSpeechRate.coerceIn(0.5, 2.0)
            if (wakePhraseEnabled != null) updates["wakePhraseEnabled"] = wakePhraseEnabled
            if (onboardingDone != null) updates["onboardingDone"] = onboardingDone
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeMessages(userId: String): Flow<List<ChatMessage>> = flow {
        val path = "users/$userId/messages"
        emitAll(
            db.collection("users").document(userId).collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addMessage(
        role: String,
        text: String,
        channel: String = "chat",
        modelUsed: String? = null
    ): Result<String> {
        var path = "users/messages"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("messages").document()
            path = docRef.path
            val safeRole = if (role in setOf("user", "assistant", "system")) role else "user"
            val safeChannel = if (channel in ALLOWED_CHANNELS) channel else "chat"
            val safeText = text.trim().ifBlank { "(kosong)" }.take(16000)
            val payload = buildMap<String, Any> {
                put("role", safeRole)
                put("text", safeText)
                put("channel", safeChannel)
                if (!modelUsed.isNullOrBlank()) {
                    put("modelUsed", modelUsed.take(80))
                }
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(messageId: String): Result<Unit> {
        var path = "users/messages/$messageId"
        return try {
            val uid = requireUserId()
            require(messageId.isNotBlank())
            path = "users/$uid/messages/$messageId"
            db.collection("users").document(uid).collection("messages").document(messageId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeTasks(userId: String): Flow<List<AgentTaskRecord>> = flow {
        val path = "users/$userId/tasks"
        emitAll(
            db.collection("users").document(userId).collection("tasks")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AgentTaskRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createTask(
        title: String,
        prompt: String,
        status: String,
        steps: List<String>,
        summary: String
    ): Result<String> {
        var path = "users/tasks"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("tasks").document()
            path = docRef.path
            val safeStatus = if (status in ALLOWED_TASK_STATUSES) status else "PENDING"
            val payload = mapOf(
                "title" to title.trim().ifBlank { "Tugas LUZZ AI" }.take(200),
                "prompt" to prompt.trim().ifBlank { "-" }.take(2000),
                "status" to safeStatus,
                "steps" to steps.take(20).map { it.take(300) },
                "summary" to summary.take(4000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTask(
        taskId: String,
        status: String,
        steps: List<String>,
        summary: String,
        title: String? = null
    ): Result<Unit> {
        var path = "users/tasks/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank())
            path = "users/$uid/tasks/$taskId"
            val safeStatus = if (status in ALLOWED_TASK_STATUSES) status else "RUNNING"
            val updates = mutableMapOf<String, Any>(
                "status" to safeStatus,
                "steps" to steps.take(20).map { it.take(300) },
                "summary" to summary.take(4000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!title.isNullOrBlank()) {
                updates["title"] = title.trim().take(200)
            }
            db.collection("users").document(uid).collection("tasks").document(taskId)
                .update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(taskId: String): Result<Unit> {
        var path = "users/tasks/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank())
            path = "users/$uid/tasks/$taskId"
            db.collection("users").document(uid).collection("tasks").document(taskId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeMt5Analyses(userId: String): Flow<List<Mt5AnalysisRecord>> = flow {
        val path = "users/$userId/mt5_analyses"
        emitAll(
            db.collection("users").document(userId).collection("mt5_analyses")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Mt5AnalysisRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveMt5Analysis(record: Mt5AnalysisRecord): Result<String> {
        var path = "users/mt5_analyses"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("mt5_analyses").document()
            path = docRef.path
            val safeTf = if (record.timeframe in ALLOWED_TIMEFRAMES) record.timeframe else "M5"
            val payload = mapOf(
                "symbol" to record.symbol.trim().ifBlank { "XAUUSD" }.take(30),
                "timeframe" to safeTf,
                "trend" to record.trend.trim().ifBlank { "Tidak jelas" }.take(100),
                "marketStructure" to record.marketStructure.trim().ifBlank { "Data visual terbatas." }.take(2000),
                "supportLevels" to record.supportLevels.take(500),
                "resistanceLevels" to record.resistanceLevels.take(500),
                "supplyDemandZones" to record.supplyDemandZones.take(1000),
                "liquidityNotes" to record.liquidityNotes.take(1500),
                "entryZone" to record.entryZone.take(300),
                "stopLossZone" to record.stopLossZone.take(300),
                "takeProfitZone" to record.takeProfitZone.take(300),
                "invalidation" to record.invalidation.take(1000),
                "confidence" to record.confidence.take(60),
                "disclaimer" to record.disclaimer.trim().ifBlank {
                    "Analisis edukatif berbasis AI visual, bukan saran finansial otomatis."
                }.take(500),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMt5Analysis(analysisId: String): Result<Unit> {
        var path = "users/mt5_analyses/$analysisId"
        return try {
            val uid = requireUserId()
            require(analysisId.isNotBlank())
            path = "users/$uid/mt5_analyses/$analysisId"
            db.collection("users").document(uid).collection("mt5_analyses").document(analysisId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
