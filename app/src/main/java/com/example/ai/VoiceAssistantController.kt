package com.example.ai

import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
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

    /**
     * Builds a standard Android system speech recognizer Intent that requires zero RECORD_AUDIO
     * manifest permission because audio capture is handled safely by the system speech UI.
     */
    fun createVoiceInputIntent(preferOffline: Boolean, preferBengali: Boolean): Intent {
        val languageTag = if (preferBengali) "bn-BD" else Locale.getDefault().toLanguageTag()
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, preferOffline)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to One Find Clear AI")
        }
    }

    fun stopListening() {
        _voiceState.value = _voiceState.value.copy(isListening = false, partialTranscript = "")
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
