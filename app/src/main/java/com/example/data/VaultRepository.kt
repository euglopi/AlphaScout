package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.CompanyStage
import com.example.model.GrowthSector
import com.example.model.SavedAnalysis
import com.example.model.WatchlistItem
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class VaultRepository(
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

    fun observeWatchlist(userId: String): Flow<List<WatchlistItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user mismatch." }
        val path = "users/$userId/watchlist"
        emitAll(
            db.collection("users").document(userId).collection("watchlist")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WatchlistItem::class.java,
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

    fun observeAnalyses(userId: String): Flow<List<SavedAnalysis>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user mismatch." }
        val path = "users/$userId/analyses"
        emitAll(
            db.collection("users").document(userId).collection("analyses")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavedAnalysis::class.java,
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

    suspend fun upsertWatchlistItem(
        userId: String,
        docId: String?,
        ticker: String,
        companyName: String,
        sector: GrowthSector,
        stage: CompanyStage,
        convictionScore: Int,
        latestExcitementScore: Int,
        latestSentimentLabel: String,
        thesisNote: String
    ): Result<String> {
        var docPath = "users/$userId/watchlist"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val cleanTicker = ticker.trim().uppercase().take(20).ifBlank { "CUSTOM" }
            val cleanName = companyName.trim().take(100)
            require(cleanName.isNotEmpty()) { "Company name must not be empty." }
            val cleanSector = sector.name.take(60)
            val cleanStage = stage.name
            val clampedConviction = convictionScore.coerceIn(0, 100).toLong()
            val clampedExcitement = latestExcitementScore.coerceIn(0, 100).toLong()
            val cleanSentiment = latestSentimentLabel.trim().take(40)
            val cleanNote = thesisNote.trim().take(1000)

            val colRef = db.collection("users").document(uid).collection("watchlist")
            if (docId.isNullOrBlank()) {
                val docRef = colRef.document()
                docPath = docRef.path
                val payload = mapOf(
                    "userId" to uid,
                    "ticker" to cleanTicker,
                    "companyName" to cleanName,
                    "sector" to cleanSector,
                    "stage" to cleanStage,
                    "convictionScore" to clampedConviction,
                    "latestExcitementScore" to clampedExcitement,
                    "latestSentimentLabel" to cleanSentiment,
                    "thesisNote" to cleanNote,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(docRef.id)
            } else {
                val docRef = colRef.document(docId)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "stage" to cleanStage,
                        "convictionScore" to clampedConviction,
                        "latestExcitementScore" to clampedExcitement,
                        "latestSentimentLabel" to cleanSentiment,
                        "thesisNote" to cleanNote,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(docId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (docId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteWatchlistItem(userId: String, docId: String): Result<Unit> {
        val docPath = "users/$userId/watchlist/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user delete." }
            require(docId.isNotBlank()) { "Document ID required for delete." }
            db.collection("users").document(uid).collection("watchlist").document(docId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveAnalysis(
        userId: String,
        ticker: String,
        companyName: String,
        sector: String,
        analysisType: String,
        excitementScore: Int,
        fundamentalScore: Int,
        sentimentLabel: String,
        summary: String,
        newsScore: Int,
        researchScore: Int,
        socialScore: Int,
        sourceCount: Int,
        catalysts: List<String>,
        risks: List<String>
    ): Result<String> {
        var docPath = "users/$userId/analyses"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val cleanTicker = ticker.trim().uppercase().take(20).ifBlank { "CUSTOM" }
            val cleanName = companyName.trim().take(100)
            require(cleanName.isNotEmpty()) { "Company name must not be empty." }
            val cleanSector = sector.trim().take(60).ifBlank { GrowthSector.QUANTUM_COMPUTING.displayName }
            val cleanType = if (analysisType == "FUNDAMENTAL") "FUNDAMENTAL" else "SENTIMENT"
            val cleanSummary = summary.trim().take(2500).ifBlank { "Analysis summary recorded." }
            val cleanSentiment = sentimentLabel.trim().take(40)
            val cleanCatalysts = catalysts.map { it.trim().take(220) }.filter { it.isNotEmpty() }.take(8)
            val cleanRisks = risks.map { it.trim().take(220) }.filter { it.isNotEmpty() }.take(8)

            val docRef = db.collection("users").document(uid).collection("analyses").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "ticker" to cleanTicker,
                "companyName" to cleanName,
                "sector" to cleanSector,
                "analysisType" to cleanType,
                "excitementScore" to excitementScore.coerceIn(0, 100).toLong(),
                "fundamentalScore" to fundamentalScore.coerceIn(0, 100).toLong(),
                "sentimentLabel" to cleanSentiment,
                "summary" to cleanSummary,
                "newsScore" to newsScore.coerceIn(0, 100).toLong(),
                "researchScore" to researchScore.coerceIn(0, 100).toLong(),
                "socialScore" to socialScore.coerceIn(0, 100).toLong(),
                "sourceCount" to sourceCount.coerceIn(0, 200).toLong(),
                "catalysts" to cleanCatalysts,
                "risks" to cleanRisks,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAnalysis(userId: String, docId: String): Result<Unit> {
        val docPath = "users/$userId/analyses/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user delete." }
            require(docId.isNotBlank()) { "Document ID required for delete." }
            db.collection("users").document(uid).collection("analyses").document(docId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
