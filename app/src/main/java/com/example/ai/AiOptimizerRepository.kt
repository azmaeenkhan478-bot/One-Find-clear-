package com.example.ai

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
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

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
            "You are the One Find Clear AI Smart Assistant inside an Android device cleaner & performance utility app. " +
                "Give practical, accurate, concise advice about Android storage cleanup, cache behavior, RAM management, " +
                "and battery thermal health. Never invent fake telemetry numbers; always use the real device metrics provided in the prompt. " +
                "Keep responses clear and structured with short actionable steps."
        )
    }

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = assistantSystemInstruction
        )

    private val primaryChatModel by lazy {
        createChatModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        createChatModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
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
        onChunk: (String) -> Unit
    ): String {
        val telemetryContext = buildString {
            appendLine("[Live Device Telemetry]")
            appendLine("- Storage: ${formatBytes(storage.usedBytes)} used / ${formatBytes(storage.totalBytes)} total (${storage.usedPercent.toInt()}% full, ${formatBytes(storage.freeBytes)} free, pressure: ${storage.pressureLabel})")
            appendLine("- App Reclaimable Cache: ${formatBytes(storage.totalReclaimableAppBytes)}")
            appendLine("- System Allocatable Quota: ${formatBytes(storage.allocatableBytes)}")
            appendLine("- RAM: ${formatBytes(ram.usedRamBytes)} used / ${formatBytes(ram.totalRamBytes)} total (${ram.usedPercent.toInt()}% used, ${formatBytes(ram.availableRamBytes)} available, lowMemory=${ram.isLowMemory})")
            appendLine("- Battery: ${battery.levelPercent}% (${battery.statusLabel}, source=${battery.chargeSource}, temp=${battery.temperatureCelsius}°C, voltage=${battery.voltageMv}mV, health=${battery.healthLabel})")
            appendLine()
            append("User question: ")
            append(userQuestion)
        }

        return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            chat.sendMessageStream(telemetryContext).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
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
