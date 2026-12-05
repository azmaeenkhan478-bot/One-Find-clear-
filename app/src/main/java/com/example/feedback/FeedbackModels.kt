package com.example.feedback

import android.util.Log
import androidx.annotation.Keep
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale

enum class FeedbackCategory(val label: String) {
    BUG_REPORT("Bug Report"),
    FEATURE_REQUEST("Feature Request"),
    SUGGESTIONS("Suggestions"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String): FeedbackCategory {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SUGGESTIONS
        }
    }
}

enum class FeedbackStatus(val label: String) {
    OPEN("Open"),
    REVIEWED("Reviewed"),
    RESOLVED("Resolved");

    companion object {
        fun fromRaw(raw: String): FeedbackStatus {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OPEN
        }
    }
}

@Keep
@IgnoreExtraProperties
data class FeedbackEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val category: String = FeedbackCategory.SUGGESTIONS.name,
    val message: String = "",
    val deviceModel: String = "",
    val status: String = FeedbackStatus.OPEN.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE
}

fun formatFeedbackTimestamp(ts: Timestamp?): String {
    if (ts == null) return "Syncing timestamp..."
    return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(ts.toDate())
}

fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String?
): Nothing {
    val auth = Firebase.auth
    val user = auth.currentUser

    val authInfo = JSONObject().apply {
        put("userId", user?.uid ?: JSONObject.NULL)
        put("email", user?.email ?: JSONObject.NULL)
        put("emailVerified", user?.isEmailVerified ?: false)
    }

    val errInfo = JSONObject().apply {
        put("error", error.message ?: error.toString())
        put("operationType", operationType.name.lowercase())
        put("path", path ?: JSONObject.NULL)
        put("authInfo", authInfo)
    }

    Log.e("FirestoreError", "Firestore Error: $errInfo", error)

    if (error is CancellationException) {
        throw error
    }
    throw if (error is FirebaseFirestoreException) {
        error
    } else {
        RuntimeException("Firestore Error: $errInfo", error)
    }
}
