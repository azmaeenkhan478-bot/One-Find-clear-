package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.example.ai.GroundedSource
import com.example.ai.StorageHealthAuditReport

enum class AiMode {
    OFFLINE,
    ONLINE
}

data class ChatMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false,
    val mode: AiMode = AiMode.ONLINE,
    val attachmentLabel: String? = null,
    val sources: List<GroundedSource> = emptyList(),
    val searchSuggestionsHtml: String? = null
)

sealed interface AiAttachment {
    val displayName: String

    data class ImageAttachment(
        override val displayName: String,
        val bitmap: Bitmap
    ) : AiAttachment

    data class DocumentAttachment(
        override val displayName: String,
        val mimeType: String,
        val pdfBytes: ByteArray? = null,
        val textContent: String? = null
    ) : AiAttachment
}

sealed interface AiAssistantUiState {
    data object Idle : AiAssistantUiState
    data object Loading : AiAssistantUiState
    data object Streaming : AiAssistantUiState
    data class Error(val message: String) : AiAssistantUiState
}

sealed interface StorageAuditUiState {
    data object Idle : StorageAuditUiState
    data object Loading : StorageAuditUiState
    data class Success(val report: StorageHealthAuditReport) : StorageAuditUiState
    data class Error(val message: String) : StorageAuditUiState
}

object AiChatDefaults {
    fun offlineWelcome(): List<ChatMessage> = listOf(
        ChatMessage(
            id = 1001L,
            isUser = false,
            mode = AiMode.OFFLINE,
            text = "Hello! I am One Find Clear Offline AI. I work 100% without internet for daily questions, math calculations, English–Bengali translation, study tips, and live phone info."
        )
    )

    fun onlineWelcome(): List<ChatMessage> = listOf(
        ChatMessage(
            id = 2001L,
            isUser = false,
            mode = AiMode.ONLINE,
            text = "Hello! I am One Find Clear Online AI powered by cloud Gemini with Web Search, AI Phone Doctor diagnostics, coding help, essays, image understanding, and PDF/document summarization."
        )
    )
}

object AiMediaAttachmentHelper {

    private const val MAX_PDF_BYTES = 10 * 1024 * 1024 // 10 MB safe ceiling under 20 MB request limit
    private const val MAX_TEXT_CHARS = 24_000
    private const val MAX_IMAGE_DIM = 1280

    fun loadImageAttachment(context: Context, uri: Uri): Result<AiAttachment.ImageAttachment> = runCatching {
        val resolver = context.contentResolver
        val displayName = queryDisplayName(context, uri) ?: "Selected Photo"
        val rawBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(resolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val maxSide = maxOf(info.size.width, info.size.height)
                if (maxSide > MAX_IMAGE_DIM) {
                    val scale = MAX_IMAGE_DIM.toFloat() / maxSide.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * scale).toInt().coerceAtLeast(1),
                        (info.size.height * scale).toInt().coerceAtLeast(1)
                    )
                }
                decoder.isMutableRequired = false
            }
        } else {
            @Suppress("DEPRECATION")
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: throw IllegalArgumentException("Unable to decode image.")
            scaleBitmapIfNeeded(decoded, MAX_IMAGE_DIM)
        }
        AiAttachment.ImageAttachment(displayName = displayName, bitmap = rawBitmap)
    }

    fun loadDocumentAttachment(context: Context, uri: Uri): Result<AiAttachment.DocumentAttachment> = runCatching {
        val resolver = context.contentResolver
        val displayName = queryDisplayName(context, uri) ?: "Attached Document"
        val mimeType = resolver.getType(uri)?.lowercase() ?: guessMimeTypeFromName(displayName)

        if (mimeType == "application/pdf") {
            val bytes = resolver.openInputStream(uri)?.use { input ->
                val raw = input.readBytes()
                if (raw.size > MAX_PDF_BYTES) {
                    throw IllegalArgumentException("PDF exceeds 10 MB limit for inline AI analysis.")
                }
                raw
            } ?: throw IllegalArgumentException("Could not read PDF file.")

            AiAttachment.DocumentAttachment(
                displayName = displayName,
                mimeType = "application/pdf",
                pdfBytes = bytes
            )
        } else if (
            mimeType.startsWith("text/") ||
            mimeType in setOf("application/json", "application/xml", "application/csv") ||
            displayName.endsWith(".txt", ignoreCase = true) ||
            displayName.endsWith(".md", ignoreCase = true) ||
            displayName.endsWith(".csv", ignoreCase = true) ||
            displayName.endsWith(".json", ignoreCase = true) ||
            displayName.endsWith(".kt", ignoreCase = true) ||
            displayName.endsWith(".java", ignoreCase = true) ||
            displayName.endsWith(".py", ignoreCase = true) ||
            displayName.endsWith(".js", ignoreCase = true)
        ) {
            val contentText = resolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                val buffer = CharArray(MAX_TEXT_CHARS)
                val read = reader.read(buffer)
                if (read > 0) String(buffer, 0, read) else ""
            }.orEmpty()

            if (contentText.isBlank()) {
                throw IllegalArgumentException("Selected text document appears empty.")
            }

            AiAttachment.DocumentAttachment(
                displayName = displayName,
                mimeType = "text/plain",
                textContent = contentText
            )
        } else {
            throw IllegalArgumentException("Supported documents: PDF, TXT, MD, CSV, JSON, or code files.")
        }
    }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val maxSide = maxOf(bitmap.width, bitmap.height)
        if (maxSide <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        val width = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val height = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, width, height, true)
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
    }

    private fun guessMimeTypeFromName(name: String): String = when {
        name.endsWith(".pdf", ignoreCase = true) -> "application/pdf"
        else -> "text/plain"
    }
}
