package com.example.feedback

import android.content.Context
import android.os.Build
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

const val DEVELOPER_EMAIL = "azmaeenkhan478@gmail.com"

class FeedbackRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        auth = Firebase.auth
    )

    fun isDeveloperUser(user: FirebaseUser?): Boolean {
        return user?.email.equals(DEVELOPER_EMAIL, ignoreCase = true) && user?.isEmailVerified == true
    }

    fun observeFeedback(currentUserId: String, isDeveloper: Boolean): Flow<List<FeedbackEntry>> {
        if (auth.currentUser == null || currentUserId.isBlank()) {
            return flowOf(emptyList())
        }

        val query: Query = if (isDeveloper) {
            db.collection(COLLECTION_FEEDBACK)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(200)
        } else {
            // Omit chained orderBy on whereEqualTo to avoid composite index dependency; sort client-side.
            db.collection(COLLECTION_FEEDBACK)
                .whereEqualTo("userId", currentUserId)
                .limit(100)
        }

        return query.snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        FeedbackEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedByDescending { entry ->
                    entry.createdAt?.seconds ?: Long.MAX_VALUE
                }
            }
            .catch { error ->
                handleFirestoreError(error, OperationType.LIST, COLLECTION_FEEDBACK)
            }
    }

    suspend fun submitFeedback(
        name: String,
        email: String,
        category: FeedbackCategory,
        message: String
    ): Result<FeedbackEntry> = withContext(Dispatchers.IO) {
        val user = auth.currentUser
            ?: return@withContext Result.failure(
                IllegalStateException("Please sign in with Google before submitting feedback.")
            )

        val cleanMessage = message.trim()
        if (cleanMessage.length < 3) {
            return@withContext Result.failure(
                IllegalArgumentException("Feedback message must be at least 3 characters.")
            )
        }
        val cappedMessage = cleanMessage.take(2000)
        val cleanName = name.trim().take(80).takeIf { it.isNotEmpty() }
        val cleanEmail = email.trim().take(120).takeIf { it.isNotEmpty() }
        val deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(80).takeIf { it.isNotEmpty() }

        val payload = hashMapOf<String, Any?>(
            "userId" to user.uid,
            "name" to cleanName,
            "email" to cleanEmail,
            "category" to category.name,
            "message" to cappedMessage,
            "deviceModel" to deviceModel,
            "status" to FeedbackStatus.OPEN.name,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }

        try {
            val docRef = db.collection(COLLECTION_FEEDBACK).document()
            docRef.set(payload).await()
            val localConfirmation = FeedbackEntry(
                id = docRef.id,
                userId = user.uid,
                name = cleanName.orEmpty(),
                email = cleanEmail.orEmpty(),
                category = category.name,
                message = cappedMessage,
                deviceModel = deviceModel.orEmpty(),
                status = FeedbackStatus.OPEN.name,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            Result.success(localConfirmation)
        } catch (e: CancellationException) {
            if (e.cause is FirebaseFirestoreException) {
                runCatching { handleFirestoreError(e.cause!!, OperationType.CREATE, COLLECTION_FEEDBACK) }
            }
            throw e
        } catch (e: Exception) {
            runCatching { handleFirestoreError(e, OperationType.CREATE, COLLECTION_FEEDBACK) }
            Result.failure(e)
        }
    }

    suspend fun updateFeedbackStatus(feedbackId: String, status: FeedbackStatus): Result<Unit> =
        withContext(Dispatchers.IO) {
            val user = auth.currentUser
            if (!isDeveloperUser(user)) {
                return@withContext Result.failure(
                    SecurityException("Only verified developer Azmain Khan can update feedback status.")
                )
            }
            try {
                db.collection(COLLECTION_FEEDBACK)
                    .document(feedbackId)
                    .update(
                        mapOf(
                            "status" to status.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    .await()
                Result.success(Unit)
            } catch (e: CancellationException) {
                if (e.cause is FirebaseFirestoreException) {
                    runCatching {
                        handleFirestoreError(
                            e.cause!!,
                            OperationType.UPDATE,
                            "$COLLECTION_FEEDBACK/$feedbackId"
                        )
                    }
                }
                throw e
            } catch (e: Exception) {
                runCatching {
                    handleFirestoreError(
                        e,
                        OperationType.UPDATE,
                        "$COLLECTION_FEEDBACK/$feedbackId"
                    )
                }
                Result.failure(e)
            }
        }

    suspend fun deleteFeedback(feedbackId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (auth.currentUser == null) {
                return@withContext Result.failure(IllegalStateException("Authentication required."))
            }
            try {
                db.collection(COLLECTION_FEEDBACK)
                    .document(feedbackId)
                    .delete()
                    .await()
                Result.success(Unit)
            } catch (e: CancellationException) {
                if (e.cause is FirebaseFirestoreException) {
                    runCatching {
                        handleFirestoreError(
                            e.cause!!,
                            OperationType.DELETE,
                            "$COLLECTION_FEEDBACK/$feedbackId"
                        )
                    }
                }
                throw e
            } catch (e: Exception) {
                runCatching {
                    handleFirestoreError(
                        e,
                        OperationType.DELETE,
                        "$COLLECTION_FEEDBACK/$feedbackId"
                    )
                }
                Result.failure(e)
            }
        }

    companion object {
        const val COLLECTION_FEEDBACK = "feedback"
    }
}
