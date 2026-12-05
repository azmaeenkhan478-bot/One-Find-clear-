package com.example.feedback

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface FeedbackListUiState {
    data object Loading : FeedbackListUiState
    data class Success(val items: List<FeedbackEntry>) : FeedbackListUiState
    data class Error(val message: String) : FeedbackListUiState
}

sealed interface FeedbackSubmitUiState {
    data object Idle : FeedbackSubmitUiState
    data object Submitting : FeedbackSubmitUiState
    data class Confirmed(
        val entry: FeedbackEntry,
        val formattedDateTime: String
    ) : FeedbackSubmitUiState
    data class Error(val message: String) : FeedbackSubmitUiState
}

class FeedbackViewModel(
    private val repository: FeedbackRepository,
    private val currentUserId: String,
    val isDeveloper: Boolean
) : ViewModel() {

    val feedbackListState: StateFlow<FeedbackListUiState> =
        repository.observeFeedback(currentUserId = currentUserId, isDeveloper = isDeveloper)
            .map<List<FeedbackEntry>, FeedbackListUiState> { FeedbackListUiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) {
                    val cause = error.cause
                    if (cause is FirebaseFirestoreException) {
                        emit(FeedbackListUiState.Error(cause.localizedMessage ?: "Permission denied"))
                    } else {
                        throw error
                    }
                } else {
                    emit(FeedbackListUiState.Error(error.localizedMessage ?: "Failed to load feedback"))
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = FeedbackListUiState.Loading
            )

    private val _submitState = MutableStateFlow<FeedbackSubmitUiState>(FeedbackSubmitUiState.Idle)
    val submitState: StateFlow<FeedbackSubmitUiState> = _submitState.asStateFlow()

    private val _triageError = MutableStateFlow<String?>(null)
    val triageError: StateFlow<String?> = _triageError.asStateFlow()

    fun submitFeedback(
        name: String,
        email: String,
        category: FeedbackCategory,
        message: String
    ) {
        if (_submitState.value is FeedbackSubmitUiState.Submitting) return
        viewModelScope.launch {
            _submitState.value = FeedbackSubmitUiState.Submitting
            val result = repository.submitFeedback(
                name = name,
                email = email,
                category = category,
                message = message
            )
            result.onSuccess { entry ->
                _submitState.value = FeedbackSubmitUiState.Confirmed(
                    entry = entry,
                    formattedDateTime = formatFeedbackTimestamp(entry.createdAt)
                )
            }.onFailure { err ->
                _submitState.value = FeedbackSubmitUiState.Error(
                    err.localizedMessage ?: "Failed to save feedback. Please try again."
                )
            }
        }
    }

    fun clearSubmitStatus() {
        _submitState.value = FeedbackSubmitUiState.Idle
    }

    fun updateStatus(feedbackId: String, status: FeedbackStatus) {
        viewModelScope.launch {
            _triageError.value = null
            repository.updateFeedbackStatus(feedbackId, status).onFailure { err ->
                _triageError.value = err.localizedMessage ?: "Unable to update feedback status."
            }
        }
    }

    fun deleteFeedback(feedbackId: String) {
        viewModelScope.launch {
            _triageError.value = null
            repository.deleteFeedback(feedbackId).onFailure { err ->
                _triageError.value = err.localizedMessage ?: "Unable to delete feedback entry."
            }
        }
    }

    fun clearTriageError() {
        _triageError.value = null
    }
}
