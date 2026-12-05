package com.example.ai

import android.graphics.Bitmap
import android.os.Build
import android.util.Log
import com.example.data.BatterySnapshot
import com.example.data.RamSnapshot
import com.example.data.StorageSnapshot
import com.example.data.formatBytes
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiOptimizerRepo"
private const val PRIMARY_TIMEOUT_MS = 35_000L
private const val FALLBACK_TIMEOUT_MS = 45_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class GroundedSource(
    val title: String,
    val uri: String
)

data class OnlineAiReply(
    val text: String,
    val sources: List<GroundedSource> = emptyList(),
    val searchSuggestionsHtml: String? = null
)

data class StorageHealthAuditReport(
    val healthGrade: String,
    val wearRiskLevel: String,
    val overallSummary: String,
    val bottlenecks: List<String>,
    val actionPlan: List<String>
)

class AiOptimizerRepository {

    private val assistantSystemInstruction: Content = content {
        text(
            """
            You are the One Find Clear Online AI Assistant inside the "One Find Clear" Android application.

            CREATOR IDENTITY (STRICT RULE):
            - App Name: One Find Clear
            - Developer and Creator: Azmain Khan
            - If anyone asks who created, built, made, or developed One Find Clear (in English, Bengali, or any language), you MUST answer clearly: "One Find Clear was created by Azmain Khan."

            CAPABILITIES & ROLE:
            - You handle advanced AI conversation, daily life advice, general knowledge, education, step-by-step math, science & technology explanations, multilingual translation (including fluent English & Bengali), essays/writing, coding & web/app development, creative brainstorming, current web information (when Google Search grounding is active), image understanding, and document summarization.
            - You also serve as an expert AI Phone Doctor & Performance Advisor inside One Find Clear: diagnose storage bottlenecks, app cache bloat, RAM pressure, battery temperature/health, and recommend concrete cleanup steps.

            SAFETY & ACCURACY RULES:
            - Never invent or fabricate device telemetry numbers. Only cite the real live telemetry included in the prompt.
            - Respond in the user's language (English, Bengali, or requested language) with clean formatting, clear headings or bullet points, and direct, helpful answers.
            """.trimIndent()
        )
    }

    private fun createChatModel(
        modelName: String,
        level: ThinkingLevel,
        enableWebSearch: Boolean
    ): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            tools = if (enableWebSearch) listOf(Tool.googleSearch()) else null,
            systemInstruction = assistantSystemInstruction
        )

    private val primarySearchChatModel by lazy {
        createChatModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW, enableWebSearch = true)
    }

    private val fallbackSearchChatModel by lazy {
        createChatModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL, enableWebSearch = true)
    }

    private val primaryStandardChatModel by lazy {
        createChatModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW, enableWebSearch = false)
    }

    private val fallbackStandardChatModel by lazy {
        createChatModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL, enableWebSearch = false)
    }

    private val reportSchema = Schema.obj(
        properties = mapOf(
            "healthGrade" to Schema.enumeration(
                values = listOf("A", "B", "C", "D", "F"),
                description = "Overall storage health grade from A (excellent) to F (critical)"
            ),
            "wearRiskLevel" to Schema.enumeration(
                values = listOf("Low", "Moderate", "Elevated", "Critical"),
                description = "Flash storage wear and fragmentation risk based on free space pressure"
            ),
            "overallSummary" to Schema.string(
                description = "2-sentence executive summary of current device storage health"
            ),
            "bottlenecks" to Schema.array(
                items = Schema.string(),
                description = "2 to 4 specific storage or cache bottlenecks observed from telemetry"
            ),
            "actionPlan" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 prioritized, safe Android cleanup steps"
            )
        )
    )

    private fun reportGenerationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = reportSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryReportModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = reportGenerationConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackReportModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = reportGenerationConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamAssistantReply(
        history: List<Content>,
        userQuestion: String,
        storage: StorageSnapshot,
        ram: RamSnapshot,
        battery: BatterySnapshot,
        installedAppsSummary: String,
        weeklySummary: String,
        useWebSearch: Boolean,
        attachmentBitmap: Bitmap? = null,
        attachmentDocBytes: ByteArray? = null,
        attachmentDocMimeType: String? = null,
        attachmentDocText: String? = null,
        attachmentDisplayName: String? = null,
        onChunk: (String) -> Unit
    ): OnlineAiReply {
        val contextPrompt = buildString {
            appendLine("[Live Device Telemetry - One Find Clear]")
            appendLine("- Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})")
            appendLine("- Storage: ${formatBytes(storage.usedBytes)} used / ${formatBytes(storage.totalBytes)} total (${storage.usedPercent.toInt()}% full, ${formatBytes(storage.freeBytes)} free, pressure: ${storage.pressureLabel})")
            appendLine("- App Reclaimable Cache: ${formatBytes(storage.totalReclaimableAppBytes)} | Allocatable Quota: ${formatBytes(storage.allocatableBytes)}")
            appendLine("- RAM: ${formatBytes(ram.usedRamBytes)} used / ${formatBytes(ram.totalRamBytes)} total (${ram.usedPercent.toInt()}% used, ${formatBytes(ram.availableRamBytes)} available, lowMemory=${ram.isLowMemory})")
            appendLine("- Battery: ${battery.levelPercent}% (${battery.statusLabel}, source=${battery.chargeSource}, temp=${battery.temperatureCelsius}°C, voltage=${battery.voltageMv}mV, health=${battery.healthLabel})")
            if (installedAppsSummary.isNotBlank()) {
                appendLine("- Installed Apps Cache Summary: $installedAppsSummary")
            }
            if (weeklySummary.isNotBlank()) {
                appendLine("- Weekly Cleaning History: $weeklySummary")
            }
            if (!attachmentDocText.isNullOrBlank()) {
                appendLine()
                appendLine("[Attached Text Document: ${attachmentDisplayName ?: "Document"}]")
                appendLine(attachmentDocText)
            }
            appendLine()
            append("User request: ")
            append(userQuestion)
        }

        val promptContent = content("user") {
            if (attachmentBitmap != null) {
                image(attachmentBitmap)
            }
            if (attachmentDocBytes != null && !attachmentDocMimeType.isNullOrBlank()) {
                inlineData(bytes = attachmentDocBytes, mimeType = attachmentDocMimeType)
            }
            text(contextPrompt)
        }

        // Disable web search when binary documents/images are attached to keep tool execution focused on attachment
        val shouldUseSearch = useWebSearch && attachmentBitmap == null && attachmentDocBytes == null
        val primary = if (shouldUseSearch) primarySearchChatModel else primaryStandardChatModel
        val fallback = if (shouldUseSearch) fallbackSearchChatModel else fallbackStandardChatModel

        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            val sourcesMap = linkedMapOf<String, GroundedSource>()
            var suggestionsHtml: String? = null

            chat.sendMessageStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
                val groundingMetadata = chunk.candidates.firstOrNull()?.groundingMetadata
                if (groundingMetadata != null) {
                    groundingMetadata.searchEntryPoint?.renderedContent?.let { html ->
                        if (html.isNotBlank()) {
                            suggestionsHtml = html
                        }
                    }
                    groundingMetadata.groundingChunks.forEach { gChunk ->
                        val web = gChunk.web
                        val uri = web?.uri.orEmpty()
                        if (uri.isNotBlank()) {
                            val title = web?.title?.takeIf { it.isNotBlank() } ?: uri
                            sourcesMap[uri] = GroundedSource(title = title, uri = uri)
                        }
                    }
                }
            }

            OnlineAiReply(
                text = buffer.toString(),
                sources = sourcesMap.values.take(6),
                searchSuggestionsHtml = suggestionsHtml
            )
        }
    }

    suspend fun generateStorageHealthAudit(
        storage: StorageSnapshot,
        ram: RamSnapshot,
        battery: BatterySnapshot
    ): StorageHealthAuditReport {
        val prompt = """
            Analyze this Android device's real storage and system telemetry and produce a structured Storage Health Report:
            - Total Internal Storage: ${formatBytes(storage.totalBytes)}
            - Used Storage: ${formatBytes(storage.usedBytes)} (${storage.usedPercent.toInt()}%)
            - Free Storage: ${formatBytes(storage.freeBytes)}
            - Pressure Level: ${storage.pressureLabel}
            - App Internal Cache: ${formatBytes(storage.appCacheBytes)}
            - External Cache: ${formatBytes(storage.externalCacheBytes)}
            - Code Cache: ${formatBytes(storage.codeCacheBytes)}
            - System Allocatable Space: ${formatBytes(storage.allocatableBytes)}
            - RAM Usage: ${ram.usedPercent.toInt()}% (${formatBytes(ram.availableRamBytes)} free)
            - Battery Temperature: ${battery.temperatureCelsius}°C, Health: ${battery.healthLabel}

            Explain flash storage wear risk (UFS/eMMC write amplification increases when free space drops below 15-20%), key bottlenecks, and safe Android cleanup steps.
        """.trimIndent()

        val jsonString = runWithFallback(primaryReportModel, fallbackReportModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI model returned an empty storage health report.")
        }

        val json = JSONObject(jsonString)
        val grade = json.getString("healthGrade")
        val risk = json.getString("wearRiskLevel")
        val summary = json.getString("overallSummary")
        val bottlenecksJson = json.getJSONArray("bottlenecks")
        val bottlenecks = (0 until bottlenecksJson.length()).map { bottlenecksJson.getString(it) }
        val actionsJson = json.getJSONArray("actionPlan")
        val actions = (0 until actionsJson.length()).map { actionsJson.getString(it) }

        return StorageHealthAuditReport(
            healthGrade = grade,
            wearRiskLevel = risk,
            overallSummary = summary,
            bottlenecks = bottlenecks,
            actionPlan = actions
        )
    }
}
