package com.example.ai

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

private const val TAG = "VoiceAssistantCtrl"

data class VoiceUiState(
    val isListening: Boolean = false,
    val partialTranscript: String = "",
    val isTtsReady: Boolean = false,
    val lastError: String? = null
)

class VoiceAssistantController(private val context: Context) {

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var isTtsInitialized = false

    private val _voiceState = MutableStateFlow(VoiceUiState())
    val voiceState: StateFlow<VoiceUiState> = _voiceState.asStateFlow()

    init {
        initTts()
    }

    private fun initTts() {
        runCatching {
            textToSpeech = TextToSpeech(context.applicationContext) { status ->
                isTtsInitialized = status == TextToSpeech.SUCCESS
                if (isTtsInitialized) {
                    textToSpeech?.language = Locale.US
                }
                _voiceState.value = _voiceState.value.copy(isTtsReady = isTtsInitialized)
            }
        }.onFailure {
            Log.w(TAG, "TextToSpeech init unavailable", it)
        }
    }

    fun isSpeechRecognitionAvailable(): Boolean =
        SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening(
        preferOffline: Boolean,
        preferBengali: Boolean,
        onFinalResult: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!isSpeechRecognitionAvailable()) {
            val msg = "Voice speech recognition service is not installed on this device."
            _voiceState.value = _voiceState.value.copy(isListening = false, lastError = msg)
            onError(msg)
            return
        }

        stopListening()

        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        speechRecognizer = recognizer

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _voiceState.value = _voiceState.value.copy(
                    isListening = true,
                    partialTranscript = "",
                    lastError = null
                )
            }

            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                _voiceState.value = _voiceState.value.copy(isListening = false)
            }

            override fun onError(error: Int) {
                val msg = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        if (preferOffline) "Offline speech pack unavailable for this language." else "Network error during voice recognition."
                    SpeechRecognizer.ERROR_NO_MATCH -> "Could not hear clear speech. Please try again."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required for voice input."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                    else -> "Voice recognition unavailable right now."
                }
                _voiceState.value = _voiceState.value.copy(
                    isListening = false,
                    partialTranscript = "",
                    lastError = msg
                )
                onError(msg)
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val transcript = matches?.firstOrNull()?.trim().orEmpty()
                _voiceState.value = _voiceState.value.copy(
                    isListening = false,
                    partialTranscript = "",
                    lastError = null
                )
                if (transcript.isNotEmpty()) {
                    onFinalResult(transcript)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val partial = matches?.firstOrNull()?.trim().orEmpty()
                if (partial.isNotEmpty()) {
                    _voiceState.value = _voiceState.value.copy(partialTranscript = partial)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        val languageTag = if (preferBengali) "bn-BD" else Locale.getDefault().toLanguageTag()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, preferOffline)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

        runCatching {
            recognizer.startListening(intent)
        }.onFailure { err ->
            val msg = err.localizedMessage ?: "Failed to start voice input."
            _voiceState.value = _voiceState.value.copy(isListening = false, lastError = msg)
            onError(msg)
        }
    }

    fun stopListening() {
        runCatching { speechRecognizer?.stopListening() }
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
        _voiceState.value = _voiceState.value.copy(isListening = false)
    }

    fun speak(text: String) {
        if (!isTtsInitialized || text.isBlank()) return
        val cleanText = text
            .replace(Regex("[*_`#•]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(1200)
        val hasBengali = cleanText.any { it in '\u0980'..'\u09FF' }
        val targetLocale = if (hasBengali) Locale.forLanguageTag("bn-BD") else Locale.US
        runCatching {
            val res = textToSpeech?.setLanguage(targetLocale)
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                textToSpeech?.language = Locale.US
            }
            textToSpeech?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "ai_reply_${System.currentTimeMillis()}")
        }
    }

    fun stopSpeaking() {
        runCatching { textToSpeech?.stop() }
    }

    fun release() {
        stopListening()
        stopSpeaking()
        runCatching { textToSpeech?.shutdown() }
        textToSpeech = null
    }
}
