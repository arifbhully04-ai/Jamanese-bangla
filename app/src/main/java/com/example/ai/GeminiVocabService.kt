package com.example.ai

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID

private const val TAG = "GeminiVocabService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_PDF_BYTES = 20 * 1024 * 1024 // 20 MB inlineData limit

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

data class ExtractedWordDto(
    val id: String,
    val japanese: String,
    val kana: String,
    val romaji: String,
    val bangla: String
)

data class ExtractedDeckDto(
    val deckTitle: String,
    val sourceFileName: String,
    val words: List<ExtractedWordDto>
)

class PdfExtractionException(message: String, cause: Throwable? = null) : Exception(message, cause)

class GeminiVocabService {

    private val vocabSchema = Schema.obj(
        properties = mapOf(
            "deckTitle" to Schema.string(
                description = "A concise 2-5 word title summarizing the Japanese vocabulary set in the PDF"
            ),
            "words" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "id" to Schema.string(
                            description = "Unique short identifier string for this vocabulary entry"
                        ),
                        "japanese" to Schema.string(
                            description = "Japanese word in Kanji and/or Kana exactly as shown in the source"
                        ),
                        "kana" to Schema.string(
                            description = "Accurate Hiragana or Katakana reading of the word"
                        ),
                        "romaji" to Schema.string(
                            description = "Clean Hepburn romanized pronunciation"
                        ),
                        "bangla" to Schema.string(
                            description = "Accurate natural Bangla meaning written in Bengali script"
                        )
                    )
                ),
                description = "List of unique Japanese vocabulary words extracted from the document"
            )
        )
    )

    private val extractionSystemInstruction = content {
        text(
            """
            You are an expert Japanese-to-Bangla language curriculum extractor.
            Analyze the attached PDF carefully and extract ONLY Japanese vocabulary words.
            Rules:
            1. Ignore unrelated non-Japanese sentences, page numbers, headers, footnotes, exercises, or grammar explanations that are not vocabulary entries.
            2. For each distinct Japanese vocabulary word found, provide:
               - id: a unique short string ID (e.g. "w1", "w2", ...)
               - japanese: the Japanese word in Kanji and/or Kana as shown in the source
               - kana: the full Hiragana or Katakana reading (never leave blank; copy japanese if already pure kana)
               - romaji: accurate Hepburn romanization
               - bangla: clear, accurate Bangla meaning in Bengali script (বাংলা অর্থ)
            3. Deduplicate identical Japanese words.
            4. If the document contains no Japanese vocabulary words at all, return an empty words array.
            """.trimIndent()
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = vocabSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = extractionSystemInstruction
        )

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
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
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun extractVocabularyFromPdf(
        uri: Uri,
        contentResolver: ContentResolver
    ): ExtractedDeckDto {
        val fileName = resolveFileName(uri, contentResolver)
        val mimeType = contentResolver.getType(uri)
        val isPdfMime = mimeType == null || mimeType.equals("application/pdf", ignoreCase = true)
        val hasPdfExtension = fileName.endsWith(".pdf", ignoreCase = true)
        if (!isPdfMime && !hasPdfExtension) {
            throw PdfExtractionException("Please select a valid PDF file (.pdf).")
        }

        val pdfBytes = withContext(Dispatchers.IO) {
            contentResolver.openInputStream(uri)?.use { stream ->
                stream.readBytes()
            }
        } ?: throw PdfExtractionException("Could not open the selected PDF file.")

        if (pdfBytes.isEmpty()) {
            throw PdfExtractionException("The selected PDF file appears to be empty.")
        }
        if (pdfBytes.size > MAX_PDF_BYTES) {
            throw PdfExtractionException(
                "PDF exceeds the 20 MB size limit. Please upload a smaller PDF."
            )
        }
        if (!looksLikePdfHeader(pdfBytes)) {
            throw PdfExtractionException("The selected file is not a valid PDF document.")
        }

        return runExtraction(
            bytes = pdfBytes,
            mimeType = "application/pdf",
            fileName = fileName,
            promptInstruction = "Extract all Japanese vocabulary words with their kana reading, romaji, and Bangla meaning."
        )
    }

    suspend fun extractVocabularyFromImage(
        uri: Uri,
        contentResolver: ContentResolver
    ): ExtractedDeckDto {
        val fileName = resolveFileName(uri, contentResolver).ifBlank { "vocabulary_photo.jpg" }
        val mimeType = contentResolver.getType(uri)?.takeIf { it.startsWith("image/", ignoreCase = true) }
            ?: "image/jpeg"

        val imageBytes = withContext(Dispatchers.IO) {
            contentResolver.openInputStream(uri)?.use { stream ->
                stream.readBytes()
            }
        } ?: throw PdfExtractionException("Could not open the selected image.")

        if (imageBytes.isEmpty()) {
            throw PdfExtractionException("The selected image file appears to be empty.")
        }
        if (imageBytes.size > MAX_PDF_BYTES) {
            throw PdfExtractionException(
                "Image exceeds the 20 MB size limit. Please upload a smaller photo."
            )
        }

        return runExtraction(
            bytes = imageBytes,
            mimeType = mimeType,
            fileName = fileName,
            promptInstruction = "Read this Japanese vocabulary table or image and extract all Japanese vocabulary words with their kana reading, romaji, and accurate Bangla meaning."
        )
    }

    private suspend fun runExtraction(
        bytes: ByteArray,
        mimeType: String,
        fileName: String,
        promptInstruction: String
    ): ExtractedDeckDto {
        val prompt = content {
            inlineData(bytes, mimeType)
            text(promptInstruction)
        }

        val jsonText = try {
            runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Extraction timed out after fallback", e)
            throw PdfExtractionException(
                "Reading the file timed out. Please try a smaller file or try again.",
                e
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini vocabulary extraction failed", e)
            throw PdfExtractionException(
                e.localizedMessage ?: "Failed to extract vocabulary from the file.",
                e
            )
        }

        if (jsonText.isBlank()) {
            throw PdfExtractionException("Gemini returned an empty response for this file.")
        }

        return parseExtractedJson(jsonText, fileName)
    }

    private fun parseExtractedJson(jsonText: String, fileName: String): ExtractedDeckDto {
        val root = try {
            JSONObject(jsonText)
        } catch (e: Exception) {
            Log.e(TAG, "Malformed JSON from model", e)
            throw PdfExtractionException("Could not parse the extracted vocabulary format.", e)
        }

        val fallbackTitle = fileName.removeSuffix(".pdf").ifBlank { "Japanese Deck" }
        val deckTitle = root.optString("deckTitle").trim().ifBlank { fallbackTitle }
        val wordsArray = root.optJSONArray("words")
            ?: throw PdfExtractionException("No vocabulary list was found in this PDF.")

        val seenKeys = HashSet<String>()
        val words = ArrayList<ExtractedWordDto>(wordsArray.length())

        for (i in 0 until wordsArray.length()) {
            val item = wordsArray.optJSONObject(i) ?: continue
            val japanese = item.optString("japanese").trim()
            val kanaRaw = item.optString("kana").trim()
            val romaji = item.optString("romaji").trim()
            val bangla = item.optString("bangla").trim()

            if (japanese.isBlank() || bangla.isBlank()) continue
            val kana = kanaRaw.ifBlank { japanese }
            val dedupeKey = "$japanese|$kana"
            if (!seenKeys.add(dedupeKey)) continue

            val id = item.optString("id").trim().ifBlank { UUID.randomUUID().toString() }
            words.add(
                ExtractedWordDto(
                    id = id,
                    japanese = japanese,
                    kana = kana,
                    romaji = romaji,
                    bangla = bangla
                )
            )
        }

        if (words.isEmpty()) {
            throw PdfExtractionException(
                "No Japanese vocabulary words were detected in \"$fileName\". Try a PDF containing Japanese word lists."
            )
        }

        return ExtractedDeckDto(
            deckTitle = deckTitle,
            sourceFileName = fileName,
            words = words
        )
    }

    private fun resolveFileName(uri: Uri, contentResolver: ContentResolver): String {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) {
                    val name = cursor.getString(index)
                    if (!name.isNullOrBlank()) return name
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "document.pdf" } ?: "document.pdf"
    }

    private fun looksLikePdfHeader(bytes: ByteArray): Boolean {
        if (bytes.size < 5) return false
        val header = String(bytes.copyOfRange(0, minOf(bytes.size, 1024)), Charsets.US_ASCII)
        return header.contains("%PDF-")
    }
}
