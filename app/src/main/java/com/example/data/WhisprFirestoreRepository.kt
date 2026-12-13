package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.DictationEntry
import com.example.model.DictationMode
import com.example.model.DictionaryTerm
import com.example.model.Snippet
import com.example.model.SpeechEngine
import com.example.model.UsageEvent
import com.example.model.UserConfig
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

class WhisprFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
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

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    fun observeConfig(userId: String): Flow<UserConfig> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val docRef = userDoc(uid).collection("profile").document("config")
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: UserConfig(userId = uid)
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, docRef.path, uid)
                    throw error
                }
        )
    }

    fun observeDictations(userId: String): Flow<List<DictationEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val colRef = userDoc(uid).collection("dictations")
        emitAll(
            colRef.orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(500)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DictationEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, colRef.path, uid)
                    throw error
                }
        )
    }

    fun observeDictionary(userId: String): Flow<List<DictionaryTerm>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val colRef = userDoc(uid).collection("dictionary")
        emitAll(
            colRef.orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DictionaryTerm::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, colRef.path, uid)
                    throw error
                }
        )
    }

    fun observeSnippets(userId: String): Flow<List<Snippet>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val colRef = userDoc(uid).collection("snippets")
        emitAll(
            colRef.orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Snippet::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, colRef.path, uid)
                    throw error
                }
        )
    }

    fun observeUsageEvents(userId: String): Flow<List<UsageEvent>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val colRef = userDoc(uid).collection("usageEvents")
        emitAll(
            colRef.orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UsageEvent::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, colRef.path, uid)
                    throw error
                }
        )
    }

    suspend fun ensureSeededForUser(userId: String): Result<Unit> {
        var docPath = "users/$userId/profile/config"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val configRef = userDoc(uid).collection("profile").document("config")
            docPath = configRef.path
            val existing = configRef.get().await()
            if (!existing.exists()) {
                val defaultConfig = UserConfig(userId = uid)
                configRef.set(
                    mapOf(
                        "userId" to uid,
                        "engine" to defaultConfig.engine,
                        "mode" to defaultConfig.mode,
                        "lang" to defaultConfig.lang,
                        "wakeName" to defaultConfig.wakeName,
                        "customInstructions" to defaultConfig.customInstructions,
                        "autoPaste" to defaultConfig.autoPaste,
                        "aiClean" to defaultConfig.aiClean,
                        "handsFree" to defaultConfig.handsFree,
                        "notifyOnPaste" to defaultConfig.notifyOnPaste,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()

                val starterTerms = listOf(
                    "claude code" to "Claude Code",
                    "n eight n" to "n8n",
                    "go high level" to "GoHighLevel",
                )
                for ((heard, write) in starterTerms) {
                    val termRef = userDoc(uid).collection("dictionary").document()
                    termRef.set(
                        mapOf(
                            "userId" to uid,
                            "heardAs" to heard,
                            "writeAs" to write,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }

                val snipRef = userDoc(uid).collection("snippets").document()
                snipRef.set(
                    mapOf(
                        "userId" to uid,
                        "trigger" to "my booking link",
                        "expansionText" to "You can grab a time that works for you here: https://cal.com/your-link",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateConfigFields(
        userId: String,
        fields: Map<String, Any>,
    ): Result<Unit> {
        var docPath = "users/$userId/profile/config"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val allowedKeys = setOf(
                "engine", "mode", "lang", "wakeName", "customInstructions",
                "autoPaste", "aiClean", "handsFree", "notifyOnPaste"
            )
            val sanitized = fields.filterKeys { it in allowedKeys }.toMutableMap()
            require(sanitized.isNotEmpty()) { "No valid config fields to update" }
            (sanitized["wakeName"] as? String)?.let {
                require(it.isNotBlank() && it.length <= 40) { "Wake name must be 1..40 characters" }
            }
            (sanitized["customInstructions"] as? String)?.let {
                require(it.length <= 2000) { "Custom instructions must be <= 2000 characters" }
            }
            (sanitized["lang"] as? String)?.let {
                require(it.isNotBlank() && it.length <= 16) { "Invalid language code" }
            }
            (sanitized["engine"] as? String)?.let {
                require(it in SpeechEngine.entries.map { e -> e.id }) { "Invalid engine" }
            }
            (sanitized["mode"] as? String)?.let {
                require(it in DictationMode.entries.map { m -> m.id }) { "Invalid mode" }
            }
            sanitized["updatedAt"] = FieldValue.serverTimestamp()

            val configRef = userDoc(uid).collection("profile").document("config")
            docPath = configRef.path
            val snap = configRef.get().await()
            if (snap.exists()) {
                configRef.update(sanitized).await()
            } else {
                val base = UserConfig(userId = uid)
                val full = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "engine" to base.engine,
                    "mode" to base.mode,
                    "lang" to base.lang,
                    "wakeName" to base.wakeName,
                    "customInstructions" to base.customInstructions,
                    "autoPaste" to base.autoPaste,
                    "aiClean" to base.aiClean,
                    "handsFree" to base.handsFree,
                    "notifyOnPaste" to base.notifyOnPaste,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                full.putAll(sanitized)
                configRef.set(full).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addDictation(
        userId: String,
        rawText: String,
        outputText: String,
        wordCount: Long,
        rawWordCount: Long,
        durationSecs: Double,
        mode: DictationMode,
        engine: SpeechEngine,
    ): Result<Unit> {
        var docPath = "users/$userId/dictations"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val trimmedOut = outputText.trim().take(50000)
            require(trimmedOut.isNotEmpty()) { "Dictation output cannot be empty" }
            val docRef = userDoc(uid).collection("dictations").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "rawText" to rawText.take(50000),
                "outputText" to trimmedOut,
                "wordCount" to wordCount.coerceIn(0L, 20000L),
                "rawWordCount" to rawWordCount.coerceIn(0L, 20000L),
                "durationSecs" to durationSecs.coerceIn(0.0, 36000.0),
                "mode" to mode.id,
                "engine" to engine.id,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteDictation(userId: String, entryId: String): Result<Unit> {
        var docPath = "users/$userId/dictations/$entryId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(entryId.isNotBlank()) { "Entry ID must not be blank" }
            val docRef = userDoc(uid).collection("dictations").document(entryId)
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

    suspend fun addDictionaryTerm(
        userId: String,
        heardAs: String,
        writeAs: String,
    ): Result<Unit> {
        var docPath = "users/$userId/dictionary"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val cleanHeard = heardAs.trim()
            val cleanWrite = writeAs.trim()
            require(cleanHeard.length in 1..200) { "Heard-as phrase must be 1..200 chars" }
            require(cleanWrite.length in 1..200) { "Write-as phrase must be 1..200 chars" }
            val docRef = userDoc(uid).collection("dictionary").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "heardAs" to cleanHeard,
                    "writeAs" to cleanWrite,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun updateDictionaryTerm(
        userId: String,
        termId: String,
        heardAs: String,
        writeAs: String,
    ): Result<Unit> {
        var docPath = "users/$userId/dictionary/$termId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(termId.isNotBlank()) { "Term ID must not be blank" }
            val cleanHeard = heardAs.trim()
            val cleanWrite = writeAs.trim()
            require(cleanHeard.length in 1..200) { "Heard-as phrase must be 1..200 chars" }
            require(cleanWrite.length in 1..200) { "Write-as phrase must be 1..200 chars" }
            val docRef = userDoc(uid).collection("dictionary").document(termId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "heardAs" to cleanHeard,
                    "writeAs" to cleanWrite,
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun deleteDictionaryTerm(userId: String, termId: String): Result<Unit> {
        var docPath = "users/$userId/dictionary/$termId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(termId.isNotBlank()) { "Term ID must not be blank" }
            val docRef = userDoc(uid).collection("dictionary").document(termId)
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

    suspend fun addSnippet(
        userId: String,
        trigger: String,
        expansionText: String,
    ): Result<Unit> {
        var docPath = "users/$userId/snippets"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val cleanTrigger = trigger.trim()
            val cleanText = expansionText.trim()
            require(cleanTrigger.length in 1..200) { "Trigger must be 1..200 chars" }
            require(cleanText.length in 1..10000) { "Expansion text must be 1..10000 chars" }
            val docRef = userDoc(uid).collection("snippets").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "trigger" to cleanTrigger,
                    "expansionText" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun updateSnippet(
        userId: String,
        snippetId: String,
        trigger: String,
        expansionText: String,
    ): Result<Unit> {
        var docPath = "users/$userId/snippets/$snippetId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(snippetId.isNotBlank()) { "Snippet ID must not be blank" }
            val cleanTrigger = trigger.trim()
            val cleanText = expansionText.trim()
            require(cleanTrigger.length in 1..200) { "Trigger must be 1..200 chars" }
            require(cleanText.length in 1..10000) { "Expansion text must be 1..10000 chars" }
            val docRef = userDoc(uid).collection("snippets").document(snippetId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "trigger" to cleanTrigger,
                    "expansionText" to cleanText,
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun deleteSnippet(userId: String, snippetId: String): Result<Unit> {
        var docPath = "users/$userId/snippets/$snippetId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(snippetId.isNotBlank()) { "Snippet ID must not be blank" }
            val docRef = userDoc(uid).collection("snippets").document(snippetId)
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

    suspend fun addUsageEvent(userId: String, durationSecs: Double): Result<Unit> {
        var docPath = "users/$userId/usageEvents"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val docRef = userDoc(uid).collection("usageEvents").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "durationSecs" to durationSecs.coerceIn(0.0, 36000.0),
                    "createdAt" to FieldValue.serverTimestamp(),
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

    private fun handleFlowError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
