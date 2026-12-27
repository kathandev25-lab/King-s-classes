package com.example.data

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

private const val AI_TAG = "QuestAiRepository"
private const val PRIMARY_MODEL_NAME = "gemini-3.5-flash-lite"
private const val FALLBACK_MODEL_1 = "gemini-3.8-flash"
private const val FALLBACK_MODEL_2 = "gemini-4-hydrogen"
private const val PRIMARY_TIMEOUT_MS = 35_000L
private const val FALLBACK_TIMEOUT_MS = 40_000L
private const val DOC_PRIMARY_TIMEOUT_MS = 50_000L
private const val DOC_FALLBACK_TIMEOUT_MS = 55_000L

private data class ModelSpec(
    val name: String,
    val thinkingLevel: ThinkingLevel,
    val restThinkingLevel: String,
    val timeoutMs: Long
)

private val MODEL_CANDIDATES = listOf(
    ModelSpec(PRIMARY_MODEL_NAME, ThinkingLevel.MINIMAL, "MINIMAL", PRIMARY_TIMEOUT_MS),
    ModelSpec(FALLBACK_MODEL_1, ThinkingLevel.LOW, "LOW", FALLBACK_TIMEOUT_MS),
    ModelSpec(FALLBACK_MODEL_2, ThinkingLevel.LOW, "LOW", FALLBACK_TIMEOUT_MS)
)

private val DOC_MODEL_CANDIDATES = listOf(
    ModelSpec(PRIMARY_MODEL_NAME, ThinkingLevel.LOW, "LOW", DOC_PRIMARY_TIMEOUT_MS),
    ModelSpec(FALLBACK_MODEL_1, ThinkingLevel.LOW, "LOW", DOC_FALLBACK_TIMEOUT_MS),
    ModelSpec(FALLBACK_MODEL_2, ThinkingLevel.LOW, "LOW", DOC_FALLBACK_TIMEOUT_MS)
)

private val QUIZ_MODEL_CANDIDATES = listOf(
    ModelSpec(PRIMARY_MODEL_NAME, ThinkingLevel.LOW, "LOW", PRIMARY_TIMEOUT_MS),
    ModelSpec(FALLBACK_MODEL_1, ThinkingLevel.LOW, "LOW", FALLBACK_TIMEOUT_MS),
    ModelSpec(FALLBACK_MODEL_2, ThinkingLevel.LOW, "LOW", FALLBACK_TIMEOUT_MS)
)

private val BOILERPLATE_LINE_REGEX = Regex(
    "(?i)(all rights reserved|isbn[-\\s:]*[0-9xX-]+|copyright\\s*[©(c)]|printed in\\s+[a-z]+|" +
        "published by|table of contents|acknowledg(e)?ments?|\\.{4,}|_{5,}|" +
        "https?://\\S+|www\\.\\S+|\\b[\\w.+-]+@[\\w-]+\\.[\\w.-]+\\b)"
)

private val EXAM_SIGNAL_KEYWORDS = listOf(
    "definition", "defined as", "refers to", "known as", "law", "theorem", "principle",
    "formula", "equation", "unit", "si unit", "calculate", "derivation", "proof",
    "difference between", "distinguish", "compare", "contrast", "versus", "vs",
    "cause", "causes", "effect", "effects", "reason", "mechanism", "process",
    "steps", "stage", "stages", "phase", "function", "functions", "role",
    "property", "properties", "characteristic", "features", "advantage", "disadvantage",
    "limitation", "application", "exception", "rule", "types of", "classification",
    "factor", "factors", "conditions", "required", "important", "key", "note:",
    "summary", "conclusion", "therefore", "consequently", "result", "because"
)

private fun geminiRestUrl(modelName: String): String =
    "https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent"

private fun isTransientOverload(error: Throwable): Boolean {
    if (error is TimeoutCancellationException) return true
    val msg = error.message.orEmpty().lowercase()
    return "503" in msg ||
        "high demand" in msg ||
        "overloaded" in msg ||
        "unavailable" in msg ||
        "try again later" in msg ||
        "429" in msg ||
        "rate limit" in msg ||
        "resource_exhausted" in msg ||
        "resource exhausted" in msg ||
        "quota" in msg ||
        "500" in msg ||
        "502" in msg ||
        "504" in msg ||
        "internal error" in msg
}

class QuestAiRepository(
    private val personalApiKeyProvider: () -> String = { "" }
) {

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private val docAnalysisSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "summary" to Schema.string(description = "Concise 2-4 sentence summary grounded only in the document"),
                "chapters" to Schema.array(
                    items = Schema.string(),
                    description = "Substantive academic chapter titles or core sections only (skip Cover, Preface, TOC, Acknowledgements, References, Index)"
                ),
                "topics" to Schema.array(
                    items = Schema.string(),
                    description = "High-yield, exam-testable core concepts and topics actually taught in the document (5 to 12 items)"
                ),
                "ocrText" to Schema.string(
                    description = "Faithful plain-text extraction of ALL substantive content from the attached PDF/pages (headings, names, monuments, rulers, dates, places, definitions, facts, formulas, tables, lists). Copy only what is actually written; never invent outside facts."
                )
            ),
            optionalProperties = listOf("ocrText")
        )
    }

    private fun docAnalysisSchemaJson(): JSONObject = JSONObject().apply {
        put("type", "OBJECT")
        put(
            "properties",
            JSONObject().apply {
                put("summary", JSONObject().put("type", "STRING").put("description", "Concise 2-4 sentence summary grounded only in the document"))
                put("chapters", JSONObject().put("type", "ARRAY").put("items", JSONObject().put("type", "STRING")))
                put("topics", JSONObject().put("type", "ARRAY").put("items", JSONObject().put("type", "STRING")))
                put("ocrText", JSONObject().put("type", "STRING"))
            }
        )
        put("required", JSONArray(listOf("summary", "chapters", "topics")))
    }

    private val quizSchema by lazy {
        val pairSchema = Schema.obj(
            properties = mapOf(
                "left" to Schema.string(description = "Unique term or concept (never repeated in other pairs)"),
                "right" to Schema.string(description = "Unique matching definition, builder, date, unit, or fact (strictly 1-to-1; never repeated across pairs)")
            )
        )
        val questionSchema = Schema.obj(
            properties = mapOf(
                "type" to Schema.enumeration(
                    values = listOf("MULTIPLE_CHOICE", "TRUE_FALSE", "FILL_BLANK", "MATCHING", "SHORT_ANSWER"),
                    description = "Question format"
                ),
                "topic" to Schema.string(description = "Exact topic name covered"),
                "difficulty" to Schema.enumeration(
                    values = listOf("EASY", "MEDIUM", "HARD", "EXPERT"),
                    description = "Question difficulty"
                ),
                "prompt" to Schema.string(description = "High-yield, exam-oriented question stem grounded strictly in core concepts of the PDF"),
                "options" to Schema.array(
                    items = Schema.string(),
                    description = "4 plausible exam-grade choices (realistic distractors based on related PDF concepts/common misconceptions) for MULTIPLE_CHOICE, [True, False] for TRUE_FALSE, empty list for other types"
                ),
                "correctAnswer" to Schema.string(
                    description = "Exact matching option text, True/False, crucial technical term/formula/value for FILL_BLANK, or marking-scheme-ready model answer for SHORT_ANSWER"
                ),
                "matchPairs" to Schema.array(
                    items = pairSchema,
                    description = "3 to 4 strictly 1-to-1 concept-to-definition/unit/effect pairs with ALL unique left values and ALL unique right values (ONLY for MATCHING questions, otherwise empty array)"
                ),
                "hint" to Schema.string(description = "Helpful conceptual hint without giving away the answer"),
                "explanation" to Schema.string(description = "Clear exam-style explanation justifying why the answer is correct (and key takeaway) using only facts present in the PDF"),
                "sourceRef" to Schema.string(description = "Exact document title and section/heading supporting this answer"),
                "evidenceQuote" to Schema.string(description = "Short verbatim phrase (3-25 words) copied directly from SOURCE PDF EXCERPTS that proves correctAnswer")
            ),
            optionalProperties = listOf("options", "matchPairs", "hint", "sourceRef")
        )
        Schema.obj(
            properties = mapOf(
                "questions" to Schema.array(
                    items = questionSchema,
                    description = "List of validated quiz questions"
                )
            )
        )
    }

    private fun quizSchemaJson(): JSONObject = JSONObject().apply {
        val pairObj = JSONObject().apply {
            put("type", "OBJECT")
            put(
                "properties",
                JSONObject().apply {
                    put("left", JSONObject().put("type", "STRING"))
                    put("right", JSONObject().put("type", "STRING"))
                }
            )
            put("required", JSONArray(listOf("left", "right")))
        }
        val questionObj = JSONObject().apply {
            put("type", "OBJECT")
            put(
                "properties",
                JSONObject().apply {
                    put(
                        "type",
                        JSONObject().put("type", "STRING").put(
                            "enum",
                            JSONArray(listOf("MULTIPLE_CHOICE", "TRUE_FALSE", "FILL_BLANK", "MATCHING", "SHORT_ANSWER"))
                        )
                    )
                    put("topic", JSONObject().put("type", "STRING"))
                    put(
                        "difficulty",
                        JSONObject().put("type", "STRING").put(
                            "enum",
                            JSONArray(listOf("EASY", "MEDIUM", "HARD", "EXPERT"))
                        )
                    )
                    put("prompt", JSONObject().put("type", "STRING"))
                    put("options", JSONObject().put("type", "ARRAY").put("items", JSONObject().put("type", "STRING")))
                    put("correctAnswer", JSONObject().put("type", "STRING"))
                    put("matchPairs", JSONObject().put("type", "ARRAY").put("items", pairObj))
                    put("hint", JSONObject().put("type", "STRING"))
                    put("explanation", JSONObject().put("type", "STRING"))
                    put("sourceRef", JSONObject().put("type", "STRING"))
                    put("evidenceQuote", JSONObject().put("type", "STRING"))
                }
            )
            put("required", JSONArray(listOf("type", "topic", "difficulty", "prompt", "correctAnswer", "explanation", "evidenceQuote")))
        }
        put("type", "OBJECT")
        put(
            "properties",
            JSONObject().apply {
                put("questions", JSONObject().put("type", "ARRAY").put("items", questionObj))
            }
        )
        put("required", JSONArray(listOf("questions")))
    }

    private val flashcardSchema by lazy {
        val cardSchema = Schema.obj(
            properties = mapOf(
                "topic" to Schema.string(description = "Core syllabus topic for this flashcard"),
                "front" to Schema.string(description = "Concise exam prompt, term, law, formula question, or concept to recall"),
                "back" to Schema.string(description = "Crisp, accurate, exam-ready definition, formula, key distinction, or answer"),
                "hint" to Schema.string(description = "Short memory cue or clue without giving away the full answer")
            ),
            optionalProperties = listOf("hint")
        )
        Schema.obj(
            properties = mapOf(
                "flashcards" to Schema.array(
                    items = cardSchema,
                    description = "High-yield exam revision flashcards strictly from the PDF"
                )
            )
        )
    }

    private fun flashcardSchemaJson(): JSONObject = JSONObject().apply {
        val cardObj = JSONObject().apply {
            put("type", "OBJECT")
            put(
                "properties",
                JSONObject().apply {
                    put("topic", JSONObject().put("type", "STRING"))
                    put("front", JSONObject().put("type", "STRING"))
                    put("back", JSONObject().put("type", "STRING"))
                    put("hint", JSONObject().put("type", "STRING"))
                }
            )
            put("required", JSONArray(listOf("topic", "front", "back")))
        }
        put("type", "OBJECT")
        put(
            "properties",
            JSONObject().apply {
                put("flashcards", JSONObject().put("type", "ARRAY").put("items", cardObj))
            }
        )
        put("required", JSONArray(listOf("flashcards")))
    }

    private fun buildModel(
        spec: ModelSpec,
        schema: Schema? = null,
        maxTokens: Int = 4096,
        sysInstruction: String? = null
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = spec.name,
        generationConfig = generationConfig {
            if (schema != null) {
                responseMimeType = "application/json"
                responseSchema = schema
            }
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig {
                thinkingLevel = spec.thinkingLevel
            }
        },
        systemInstruction = sysInstruction?.let { content { text(it) } }
    )

    private val quizSystemPrompt =
        "You are a strict closed-book academic examiner for King's Classes. " +
            "You have ZERO outside knowledge. Your ONLY source of truth is the SOURCE PDF EXCERPTS provided in the user message. " +
            "Every single monument, building, place, person, ruler, dynasty, date, topic, term, formula, law, option, distractor, and explanation MUST come ONLY from what is literally written in those excerpts. " +
            "Never introduce outside examples, related monuments, famous facts, or chapters that are not explicitly mentioned in the PDF text—even as wrong MCQ options. " +
            "Prioritize exam-worthy concepts actually taught in the PDF: definitions, facts, builders/dates/locations (when in the PDF), formulas/units/numericals, cause-and-effect, comparisons, exceptions, and applications. " +
            "NEVER ask trivial questions about author names, publisher/edition/copyright metadata, ISBNs, page numbers, table of contents, acknowledgements, or preface fluff. " +
            "For every question, copy a short verbatim evidenceQuote directly from the SOURCE PDF EXCERPTS that proves the correct answer."

    private val docModels by lazy {
        DOC_MODEL_CANDIDATES.map { it to buildModel(it, docAnalysisSchema, maxTokens = 8192) }
    }
    private val quizModels by lazy {
        QUIZ_MODEL_CANDIDATES.map { it to buildModel(it, quizSchema, maxTokens = 8192, sysInstruction = quizSystemPrompt) }
    }

    private val flashcardSystemPrompt =
        "You are a strict closed-book exam revision coach for King's Classes. " +
            "Create crisp, high-yield active-recall flashcards using ONLY facts, terms, names, dates, formulas, and concepts that literally appear in the provided SOURCE PDF EXCERPTS. " +
            "Never add outside topics, examples, or knowledge not present in the PDF. " +
            "Never create cards about author names, publisher/copyright/ISBN metadata, page numbers, table of contents, or acknowledgements. " +
            "Keep the front short and focused (one clear question or term), and keep the back accurate, concise, and easy to memorize."

    private val flashcardModels by lazy {
        QUIZ_MODEL_CANDIDATES.map { it to buildModel(it, flashcardSchema, maxTokens = 6144, sysInstruction = flashcardSystemPrompt) }
    }

    private val tutorSystemPrompt =
        "You are Kat AI, the King's Classes personal study assistant. Answer strictly using the provided study document excerpts when available. " +
            "Explain concepts clearly, break down mistakes gently, offer concrete examples, highlight exam-important points, and cite which document section supports your answer. " +
            "If something is not present in the uploaded notes, explicitly say so before offering general context."

    private val tutorModels by lazy {
        MODEL_CANDIDATES.map { it to buildModel(it, maxTokens = 2048, sysInstruction = tutorSystemPrompt) }
    }

    private suspend fun callWithPersonalKey(
        apiKey: String,
        contents: JSONArray,
        maxTokens: Int,
        responseSchema: JSONObject? = null,
        sysInstruction: String? = null,
        candidates: List<ModelSpec> = MODEL_CANDIDATES
    ): String = withContext(Dispatchers.IO) {
        var lastError: Throwable? = null
        for ((index, spec) in candidates.withIndex()) {
            try {
                val body = JSONObject().apply {
                    put("contents", contents)
                    if (!sysInstruction.isNullOrBlank()) {
                        put(
                            "systemInstruction",
                            JSONObject().put("parts", JSONArray().put(JSONObject().put("text", sysInstruction)))
                        )
                    }
                    put(
                        "generationConfig",
                        JSONObject().apply {
                            put("maxOutputTokens", maxTokens)
                            put("thinkingConfig", JSONObject().put("thinkingLevel", spec.restThinkingLevel))
                            if (responseSchema != null) {
                                put("responseMimeType", "application/json")
                                put("responseSchema", responseSchema)
                            }
                        }
                    )
                }
                val request = Request.Builder()
                    .url(geminiRestUrl(spec.name))
                    .addHeader("x-goog-api-key", apiKey)
                    .addHeader("Content-Type", "application/json")
                    .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()

                val text = withTimeout(spec.timeoutMs) {
                    httpClient.newCall(request).execute().use { response ->
                        val raw = response.body?.string().orEmpty()
                        if (!response.isSuccessful) {
                            val errMsg = runCatching {
                                JSONObject(raw).optJSONObject("error")?.optString("message")
                            }.getOrNull()?.takeIf { it.isNotBlank() }
                                ?: "Gemini API returned HTTP ${response.code}."
                            val prefix = if (response.code in listOf(429, 500, 502, 503, 504)) {
                                "HTTP ${response.code}: $errMsg"
                            } else {
                                "Personal API key error: $errMsg"
                            }
                            throw IllegalStateException(prefix)
                        }
                        val root = JSONObject(raw)
                        val candidates = root.optJSONArray("candidates")
                        val parts = candidates?.optJSONObject(0)
                            ?.optJSONObject("content")
                            ?.optJSONArray("parts")
                        buildString {
                            if (parts != null) {
                                for (i in 0 until parts.length()) {
                                    val p = parts.optJSONObject(i) ?: continue
                                    if (!p.optBoolean("thought", false)) {
                                        append(p.optString("text", ""))
                                    }
                                }
                            }
                        }
                    }
                }
                if (text.isNotBlank()) return@withContext text
                lastError = IllegalStateException("AI returned an empty response from ${spec.name}.")
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
                lastError = e
                Log.w(AI_TAG, "Personal key model ${spec.name} timed out; trying fallback if available.")
            } catch (e: Exception) {
                lastError = e
                val msgLower = e.message.orEmpty().lowercase()
                val modelMissing = index > 0 && ("404" in msgLower || "not found" in msgLower)
                val retryable = isTransientOverload(e) || modelMissing
                Log.w(AI_TAG, "Personal key model ${spec.name} failed (retryable=$retryable): ${e.message}")
                if (!retryable) throw e
            }
            if (index < candidates.lastIndex) {
                delay(400L)
            }
        }
        throw (lastError ?: IllegalStateException("All Gemini models are currently busy. Please try again shortly."))
    }

    private suspend fun runFirebaseWithFallback(
        models: List<Pair<ModelSpec, GenerativeModel>>,
        block: suspend (GenerativeModel) -> String
    ): String {
        var lastError: Throwable? = null
        for ((index, entry) in models.withIndex()) {
            val (spec, model) = entry
            try {
                val result = withTimeout(spec.timeoutMs) { block(model) }
                if (result.isNotBlank()) return result
                lastError = IllegalStateException("AI returned an empty response from ${spec.name}.")
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
                lastError = e
                Log.w(AI_TAG, "Firebase model ${spec.name} timed out; trying fallback if available.")
            } catch (e: Exception) {
                lastError = e
                val msgLower = e.message.orEmpty().lowercase()
                val modelMissing = index > 0 && ("404" in msgLower || "not found" in msgLower)
                val retryable = isTransientOverload(e) || modelMissing
                Log.w(AI_TAG, "Firebase model ${spec.name} failed (retryable=$retryable): ${e.message}")
                if (!retryable) throw e
            }
            if (index < models.lastIndex) {
                delay(400L)
            }
        }
        throw (lastError ?: IllegalStateException("All Gemini models are currently busy. Please try again shortly."))
    }

    private fun bitmapToBase64Jpeg(bitmap: Bitmap): String {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 78, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun cleanBoilerplate(rawText: String): String {
        if (rawText.isBlank()) return ""
        val kept = rawText.lineSequence()
            .map { it.trimEnd() }
            .filter { line ->
                val trimmed = line.trim()
                if (trimmed.isEmpty()) return@filter true
                if (trimmed.matches(Regex("^\\d{1,4}$"))) return@filter false // lone page number
                if (trimmed.matches(Regex("^(?i)page\\s+\\d+(\\s+of\\s+\\d+)?$"))) return@filter false
                !BOILERPLATE_LINE_REGEX.containsMatchIn(trimmed)
            }
            .joinToString("\n")
        return kept.replace(Regex("\\n{3,}"), "\n\n").trim()
    }

    /**
     * Selects the highest-yield excerpts across the entire PDF rather than blindly taking
     * only the first few pages (which are often cover/TOC/preface filler).
     */
    private fun selectExamContext(
        rawText: String,
        targetTopics: List<String>,
        maxChars: Int
    ): String {
        val cleaned = cleanBoilerplate(rawText)
        if (cleaned.isBlank()) return ""
        if (cleaned.length <= maxChars) return cleaned

        val chunkSize = 2_000
        val step = 1_800
        val chunks = mutableListOf<Pair<Int, String>>()
        var pos = 0
        var index = 0
        while (pos < cleaned.length) {
            val end = minOf(cleaned.length, pos + chunkSize)
            chunks.add(index to cleaned.substring(pos, end).trim())
            if (end >= cleaned.length) break
            pos += step
            index++
        }
        if (chunks.isEmpty()) return cleaned.take(maxChars)

        val topicKeywords = targetTopics
            .flatMap { it.lowercase().split(Regex("[^a-z0-9]+")) }
            .filter { it.length >= 4 }
            .distinct()

        val scored = chunks.map { (idx, text) ->
            val lower = text.lowercase()
            var score = 0
            // Boost chunks matching selected/weak topics or user question
            topicKeywords.forEach { kw ->
                if (kw in lower) score += 8
            }
            // Boost chunks rich in exam-oriented signals
            EXAM_SIGNAL_KEYWORDS.forEach { signal ->
                if (signal in lower) score += 2
            }
            // Boost chunks with formulas/numbers/structured lists typical of core notes
            if (text.contains('=')) score += 3
            if (Regex("\\b\\d+(\\.\\d+)?\\s*(%|m/s|kg|mol|Hz|V|A|W|J|N|°C|K|cm|mm|km|sec|s)\\b").containsMatchIn(text)) score += 3
            // Penalize very first chunk slightly if it looks like cover/metadata/TOC
            if (idx == 0 && (lower.contains("contents") || lower.contains("preface") || lower.contains("edition") || lower.contains("syllabus"))) {
                score -= 10
            }
            // Penalize sparse chunks (likely headings/cover page)
            if (text.count { it.isLetterOrDigit() } < 400) score -= 5
            Triple(idx, text, score)
        }

        val maxChunks = maxOf(2, maxChars / chunkSize)
        val picked = linkedSetOf<Int>()

        // 1) Guarantee spread across the body of the PDF (skipping chunk 0 if doc has many chunks)
        val spreadPool = if (chunks.size >= 4) chunks.drop(1) else chunks
        val spreadTargets = minOf(maxChunks / 2, spreadPool.size).coerceAtLeast(1)
        for (i in 0 until spreadTargets) {
            val pickIdx = (i * (spreadPool.size - 1)) / maxOf(1, spreadTargets - 1)
            picked.add(spreadPool[pickIdx].first)
        }

        // 2) Fill remaining budget with highest-scoring topic & exam-signal chunks
        scored.sortedByDescending { it.third }.forEach { (idx, _, _) ->
            if (picked.size < maxChunks) {
                picked.add(idx)
            }
        }

        val ordered = picked.sorted().mapNotNull { idx ->
            chunks.firstOrNull { it.first == idx }?.second?.let { idx to it }
        }

        return buildString {
            ordered.forEachIndexed { posIdx, (chunkIdx, text) ->
                if (length + text.length > maxChars) return@forEachIndexed
                appendLine("[Excerpt ${posIdx + 1} · Part ${chunkIdx + 1}/${chunks.size}]")
                appendLine(text)
                appendLine()
            }
        }.trim()
    }

    suspend fun analyzeDocument(
        title: String,
        extractedText: String,
        pdfBytes: ByteArray? = null,
        isLocalTextUnreadable: Boolean = false,
        scannedPages: List<Bitmap> = emptyList()
    ): Result<DocumentAnalysisResult> = try {
        val hasRawPdf = pdfBytes != null && pdfBytes.isNotEmpty()
        val useLocalText = !isLocalTextUnreadable && extractedText.isNotBlank()
        val excerpt = if (useLocalText && !hasRawPdf) {
            selectExamContext(extractedText, emptyList(), maxChars = 42_000)
        } else if (useLocalText) {
            selectExamContext(extractedText, emptyList(), maxChars = 16_000)
        } else {
            ""
        }

        if (!hasRawPdf && scannedPages.isEmpty() && excerpt.isBlank()) {
            return Result.failure(
                IllegalStateException("Could not read text from this PDF. Please try a clearer PDF file.")
            )
        }

        val promptInstructions = buildString {
            appendLine("Read ONLY the attached study PDF / page images / document text below for exam preparation.")
            appendLine("STRICT CLOSED-BOOK GROUNDING RULES:")
            appendLine("- Extract summary, major chapters/headings, and distinct high-yield EXAM-TESTABLE topics ONLY from what is literally written inside the provided PDF/pages/text.")
            appendLine("- NEVER guess, assume, or add any topic, monument, person, place, date, or concept from the filename/title or outside knowledge.")
            appendLine("- Ignore front-matter/metadata (cover page, copyright, ISBN, acknowledgements, preface, table of contents, references, index).")
            appendLine("- If the PDF/pages are blank or completely unreadable, return empty arrays for chapters and topics and an empty string for ocrText.")
            if (hasRawPdf || scannedPages.isNotEmpty()) {
                appendLine("- IMPORTANT: In ocrText, write out ALL substantive chapter facts and readable prose directly from the attached PDF/pages (every section heading, monument/topic name, builder, dynasty, location, year, architectural/key feature, definition, formula, list, table entry, and exam point). Do NOT summarize away specific names or facts, and do NOT invent anything.")
            }
            if (excerpt.isNotBlank() && !hasRawPdf) {
                appendLine("\n--- DOCUMENT TEXT ---\n$excerpt")
            }
        }

        val personalKey = personalApiKeyProvider().trim()
        val jsonString = if (personalKey.isNotEmpty()) {
            val parts = JSONArray().apply {
                put(JSONObject().put("text", promptInstructions))
                if (hasRawPdf) {
                    put(
                        JSONObject().put(
                            "inlineData",
                            JSONObject()
                                .put("mimeType", "application/pdf")
                                .put("data", Base64.encodeToString(pdfBytes, Base64.NO_WRAP))
                        )
                    )
                } else {
                    scannedPages.take(10).forEach { bmp ->
                        put(
                            JSONObject().put(
                                "inlineData",
                                JSONObject()
                                    .put("mimeType", "image/jpeg")
                                    .put("data", bitmapToBase64Jpeg(bmp))
                            )
                        )
                    }
                }
            }
            val contents = JSONArray().put(JSONObject().put("role", "user").put("parts", parts))
            callWithPersonalKey(
                apiKey = personalKey,
                contents = contents,
                maxTokens = 8192,
                responseSchema = docAnalysisSchemaJson(),
                candidates = DOC_MODEL_CANDIDATES
            )
        } else {
            val promptContent = content {
                text(promptInstructions)
                if (hasRawPdf) {
                    inlineData(pdfBytes!!, "application/pdf")
                } else {
                    scannedPages.take(10).forEach { image(it) }
                }
            }
            runFirebaseWithFallback(docModels) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(promptContent).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
        }

        if (jsonString.isBlank()) {
            Result.failure(IllegalStateException("AI returned an empty analysis."))
        } else {
            val json = JSONObject(jsonString)
            val summary = json.optString("summary", "").trim().take(3800)
            val chaptersArr = json.optJSONArray("chapters")
            val chapters = buildList {
                if (chaptersArr != null) {
                    for (i in 0 until chaptersArr.length()) {
                        val c = chaptersArr.optString(i).trim()
                        if (c.isNotBlank() && size < 20) add(c.take(100))
                    }
                }
            }

            val topicsArr = json.optJSONArray("topics")
            val topics = buildList {
                if (topicsArr != null) {
                    for (i in 0 until topicsArr.length()) {
                        val t = topicsArr.optString(i).trim()
                        if (t.isNotBlank() && size < 24) add(t.take(100))
                    }
                }
            }.distinct()

            val ocrText = json.optString("ocrText", "").trim().take(120_000)
            Result.success(DocumentAnalysisResult(summary, chapters, topics, ocrText))
        }
    } catch (e: TimeoutCancellationException) {
        Log.e(AI_TAG, "Document analysis timed out", e)
        Result.failure(IllegalStateException("Document analysis timed out. Please retry."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(AI_TAG, "Document analysis failed: ${e.javaClass.simpleName}: ${e.message}", e)
        Result.failure(e)
    }

    suspend fun generateQuizQuestions(
        mode: QuizMode,
        difficulty: DifficultyLevel,
        questionCount: Int,
        documents: List<StudyDocument>,
        selectedTopics: List<String>,
        weakTopics: List<String>,
        recentPrompts: List<String> = emptyList()
    ): Result<List<QuizQuestion>> = try {
        val count = questionCount.coerceIn(3, 15)
        val targetTopics = (selectedTopics + weakTopics).distinct()
        val usableDocs = documents.take(4)
        val perDocBudget = when {
            usableDocs.size <= 1 -> 45_000
            usableDocs.size == 2 -> 26_000
            else -> 18_000
        }
        val combinedContext = buildString {
            usableDocs.forEach { doc ->
                val raw = doc.extractedText.trim()
                if (raw.length >= 60 && com.example.core.PdfTextExtractor.isReadableText(raw)) {
                    val slice = selectExamContext(raw, targetTopics, maxChars = perDocBudget)
                    if (slice.isNotBlank()) {
                        appendLine("=== DOCUMENT: ${doc.title} ===")
                        appendLine(slice)
                        appendLine()
                    }
                }
            }
        }.take(55_000)

        if (combinedContext.count { it.isLetterOrDigit() } < 80) {
            return Result.failure(
                IllegalStateException(
                    "This PDF does not have readable text saved yet. Please delete and re-upload it in Library so King's Classes can read every page directly."
                )
            )
        }

        val promptText = buildString {
            appendLine("Generate exactly $count HIGH-YIELD, EXAM-ORIENTED quiz questions using ONLY the SOURCE PDF EXCERPTS below.")
            appendLine("Quiz Mode: ${mode.title}.")
            appendLine(
                "Target Difficulty: ${difficulty.label} " +
                    "(Easy=core definitions/key facts/terms, Medium=conceptual understanding/comparisons/application, " +
                    "Hard=multi-step reasoning/numericals/exceptions/case scenarios, Expert=deep synthesis/tricky exam traps/multi-concept integration)."
            )
            if (selectedTopics.isNotEmpty()) {
                appendLine("Focus on these topics (ONLY where actually present in the PDF excerpts below): ${selectedTopics.joinToString(", ")}")
            }
            if (weakTopics.isNotEmpty()) {
                appendLine("Prioritize revision on these weak topics (ONLY where actually present in the PDF excerpts below): ${weakTopics.joinToString(", ")}")
            }
            appendLine("Question mix: emphasize MULTIPLE_CHOICE (majority) plus TRUE_FALSE, FILL_BLANK, MATCHING, and SHORT_ANSWER.")
            appendLine("STRICT CLOSED-BOOK PDF-ONLY RULES:")
            appendLine("- EVERY SINGLE monument, building, place, person, ruler, dynasty, date, term, formula, law, and concept mentioned in the question, ALL options/distractors, correctAnswer, and explanation MUST literally appear in the SOURCE PDF EXCERPTS below.")
            appendLine("- NEVER introduce outside topics, famous monuments, people, or facts that are NOT written in the PDF excerpts—even as wrong MCQ options.")
            appendLine("- If the PDF mentions only a few items, ask deeper exam questions about the specific details, dates, builders, locations, features, and comparisons written in the PDF instead of bringing in outside topics.")
            appendLine("- Ask ONLY IMPORTANT, EXAM-WORTHY concepts (definitions, key facts, dates/builders/locations when present, formulas/units, laws, cause-and-effect, mechanisms, comparisons, classifications, exceptions, applications).")
            appendLine("- NEVER ask trivial questions about author names, edition/year/publisher, ISBN, page numbers, table of contents, figure/table numbers, acknowledgements, or preface fluff.")
            appendLine("- For EVERY question, copy a short verbatim `evidenceQuote` (3-25 words) straight from the SOURCE PDF EXCERPTS proving `correctAnswer`. If you cannot quote it directly from the excerpts, DO NOT include that question.")
            appendLine("- For MULTIPLE_CHOICE: provide exactly 4 distinct options of similar length/tone drawn ONLY from concepts/names/values inside the PDF excerpts; set correctAnswer to the EXACT text of the right option.")
            appendLine("- For TRUE_FALSE: test a meaningful factual/conceptual statement from the PDF (set options to [\"True\", \"False\"] and correctAnswer to \"True\" or \"False\").")
            appendLine("- For FILL_BLANK: include \"____\" in prompt and blank out an important term, name, date, formula component, unit, or value from the PDF.")
            appendLine("- For MATCHING: include 3 or 4 strictly 1-to-1 pairs strictly from the PDF excerpts and leave options empty. EVERY left item AND EVERY right item MUST be completely unique—NEVER repeat the same right-side answer across pairs (for example, do not match multiple monuments to the same city; match each to its own unique builder, date, style, material, or fact instead). If the PDF cannot support at least 3 distinct 1-to-1 pairs, use MULTIPLE_CHOICE or SHORT_ANSWER instead.")
            appendLine("- For SHORT_ANSWER: ask a concise exam question and put a crisp marking-scheme answer strictly from the PDF in correctAnswer.")
            appendLine("- Spread questions across different excerpts/sections of the PDF.")
            appendLine("- Provide a helpful hint, a clear exam-ready explanation, and cite the document title + section/excerpt in sourceRef.")
            if (recentPrompts.isNotEmpty()) {
                appendLine("Do NOT repeat or paraphrase these recent questions:")
                recentPrompts.take(10).forEach { appendLine("- ${it.take(120)}") }
            }
            appendLine("\n--- SOURCE PDF EXCERPTS ---\n$combinedContext")
        }

        val personalKey = personalApiKeyProvider().trim()
        val jsonString = if (personalKey.isNotEmpty()) {
            val contents = JSONArray().put(
                JSONObject()
                    .put("role", "user")
                    .put("parts", JSONArray().put(JSONObject().put("text", promptText)))
            )
            callWithPersonalKey(
                apiKey = personalKey,
                contents = contents,
                maxTokens = 8192,
                responseSchema = quizSchemaJson(),
                sysInstruction = quizSystemPrompt,
                candidates = QUIZ_MODEL_CANDIDATES
            )
        } else {
            runFirebaseWithFallback(quizModels) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(promptText).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
        }

        if (jsonString.isBlank()) {
            Result.failure(IllegalStateException("AI returned an empty quiz."))
        } else {
            val parsed = parseQuizQuestions(jsonString, selectedTopics, difficulty, combinedContext)
            if (parsed.isEmpty()) {
                Result.failure(IllegalStateException("Could not verify generated questions against your PDF text. Please try again."))
            } else {
                Result.success(parsed)
            }
        }
    } catch (e: TimeoutCancellationException) {
        Log.e(AI_TAG, "Quiz generation timed out", e)
        Result.failure(IllegalStateException("Quiz generation timed out. Please try again."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(AI_TAG, "Quiz generation failed: ${e.javaClass.simpleName}: ${e.message}", e)
        Result.failure(e)
    }

    private fun isQuoteGrounded(evidenceQuote: String, normalizedSource: String): Boolean {
        val quote = evidenceQuote.trim()
        if (quote.length < 4) return false
        val normQuote = quote.lowercase().replace(Regex("[^a-z0-9\\s]"), " ").replace(Regex("\\s+"), " ").trim()
        if (normQuote.length >= 6 && normQuote in normalizedSource) return true
        val stopWords = setOf(
            "the", "and", "for", "that", "this", "with", "from", "are", "was", "were",
            "have", "has", "had", "been", "into", "about", "which", "their", "they", "also"
        )
        val keywords = normQuote.split(" ")
            .filter { it.length >= 4 && it !in stopWords }
            .distinct()
        if (keywords.isEmpty()) return true
        val matched = keywords.count { it in normalizedSource }
        // Require at least half of significant evidence words (min 1) to literally appear in the PDF
        val minNeeded = maxOf(1, (keywords.size + 1) / 2)
        return matched >= minNeeded
    }

    private fun parseQuizQuestions(
        rawJson: String,
        fallbackTopics: List<String>,
        fallbackDifficulty: DifficultyLevel,
        sourceContext: String
    ): List<QuizQuestion> {
        val root = JSONObject(rawJson)
        val arr = root.optJSONArray("questions") ?: return emptyList()
        val normalizedSource = sourceContext.lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
        val seenPrompts = mutableSetOf<String>()
        val result = mutableListOf<QuizQuestion>()

        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val prompt = obj.optString("prompt").trim()
            if (prompt.length < 6) continue
            val evidenceQuote = obj.optString("evidenceQuote", "").trim()
            if (normalizedSource.isNotBlank() && evidenceQuote.isNotBlank() && !isQuoteGrounded(evidenceQuote, normalizedSource)) {
                Log.w(AI_TAG, "Dropped ungrounded quiz question (evidence not in PDF): $evidenceQuote")
                continue
            }
            val normPrompt = prompt.lowercase()
            if (!seenPrompts.add(normPrompt)) continue

            val type = QuestionType.fromRaw(obj.optString("type"))
            val topic = obj.optString("topic").trim()
                .ifBlank { fallbackTopics.getOrNull(i % maxOf(1, fallbackTopics.size)) ?: "General" }
            val diff = DifficultyLevel.fromRaw(obj.optString("difficulty").ifBlank { fallbackDifficulty.name })
            val optionsArr = obj.optJSONArray("options")
            var options = buildList {
                if (optionsArr != null) {
                    for (j in 0 until optionsArr.length()) {
                        val opt = optionsArr.optString(j).trim()
                        if (opt.isNotBlank()) add(opt)
                    }
                }
            }.distinct()

            val seenLeft = mutableSetOf<String>()
            val seenRight = mutableSetOf<String>()
            var pairs = buildList {
                val pArr = obj.optJSONArray("matchPairs")
                if (pArr != null) {
                    for (j in 0 until pArr.length()) {
                        val pObj = pArr.optJSONObject(j) ?: continue
                        val left = pObj.optString("left").trim()
                        val right = pObj.optString("right").trim()
                        val normLeft = left.lowercase().replace(Regex("\\s+"), " ")
                        val normRight = right.lowercase().replace(Regex("\\s+"), " ")
                        if (
                            left.isNotBlank() &&
                            right.isNotBlank() &&
                            normLeft != normRight &&
                            normLeft !in seenLeft &&
                            normRight !in seenRight
                        ) {
                            seenLeft.add(normLeft)
                            seenRight.add(normRight)
                            add(MatchingPair(left, right))
                        }
                    }
                }
            }

            val correct = obj.optString("correctAnswer").trim()
            if (type == QuestionType.MATCHING && pairs.size < 2 && options.size < 2 && correct.isBlank()) {
                continue
            }
            val finalType = when {
                type == QuestionType.MATCHING && pairs.size < 2 && options.size >= 2 -> QuestionType.MULTIPLE_CHOICE
                type == QuestionType.MATCHING && pairs.size < 2 -> QuestionType.SHORT_ANSWER
                type == QuestionType.MULTIPLE_CHOICE && options.size < 2 -> QuestionType.SHORT_ANSWER
                else -> type
            }

            if (finalType == QuestionType.TRUE_FALSE) {
                options = listOf("True", "False")
            }
            if (finalType == QuestionType.MATCHING) {
                pairs = pairs.take(4)
            }

            val validatedCorrect = when (finalType) {
                QuestionType.TRUE_FALSE -> if (correct.equals("false", ignoreCase = true)) "False" else "True"
                QuestionType.MULTIPLE_CHOICE -> options.firstOrNull { it.equals(correct, ignoreCase = true) }
                    ?: options.firstOrNull() ?: correct
                else -> correct.ifBlank { "Concept explained in notes" }
            }

            result.add(
                QuizQuestion(
                    id = UUID.randomUUID().toString(),
                    type = finalType,
                    topic = topic,
                    difficulty = diff,
                    prompt = prompt,
                    options = options,
                    correctAnswer = validatedCorrect,
                    matchPairs = pairs,
                    hint = obj.optString("hint", "").trim(),
                    explanation = obj.optString("explanation", "Review the referenced document section to reinforce this concept.").trim(),
                    sourceRef = obj.optString("sourceRef", "").trim()
                )
            )
        }
        return result
    }

    suspend fun generateFlashcards(
        documents: List<StudyDocument>,
        selectedTopics: List<String>,
        count: Int = 8
    ): Result<List<Flashcard>> = try {
        val safeCount = count.coerceIn(4, 16)
        val usableDocs = documents.take(4)
        val perDocBudget = when {
            usableDocs.size <= 1 -> 45_000
            usableDocs.size == 2 -> 25_000
            else -> 16_000
        }
        val combinedContext = buildString {
            usableDocs.forEach { doc ->
                val raw = doc.extractedText.trim()
                if (raw.length >= 60 && com.example.core.PdfTextExtractor.isReadableText(raw)) {
                    val slice = selectExamContext(raw, selectedTopics, maxChars = perDocBudget)
                    if (slice.isNotBlank()) {
                        appendLine("=== DOCUMENT: ${doc.title} ===")
                        appendLine(slice)
                        appendLine()
                    }
                }
            }
        }.take(52_000)

        if (combinedContext.count { it.isLetterOrDigit() } < 80) {
            return Result.failure(
                IllegalStateException(
                    "This PDF does not have readable text saved yet. Please delete and re-upload it in Library first."
                )
            )
        }

        val primaryDoc = usableDocs.firstOrNull()
        val promptText = buildString {
            appendLine("Create exactly $safeCount HIGH-YIELD, EXAM-ORIENTED flashcards using ONLY the SOURCE PDF EXCERPTS below.")
            if (selectedTopics.isNotEmpty()) {
                appendLine("Focus on these topics (ONLY where actually present in the PDF excerpts): ${selectedTopics.joinToString(", ")}")
            }
            appendLine("STRICT CLOSED-BOOK RULES:")
            appendLine("- Every single name, monument, place, date, term, formula, and fact MUST literally appear in the PDF excerpts below. Never add outside topics.")
            appendLine("- Each card must test one important concept: definition, key fact, formula/unit, theorem/law, difference, process step, or exception.")
            appendLine("- Skip cover pages, copyright, author names, TOC, references, and unimportant trivia.")
            appendLine("- front: concise prompt/term/question (max ~150 chars).")
            appendLine("- back: crisp, accurate, exam-ready explanation/answer (max ~400 chars).")
            appendLine("- hint: brief memory trigger without revealing the full answer.")
            appendLine("- Spread cards across different sections of the PDF.")
            appendLine("\n--- SOURCE PDF EXCERPTS ---\n$combinedContext")
        }

        val personalKey = personalApiKeyProvider().trim()
        val jsonString = if (personalKey.isNotEmpty()) {
            val contents = JSONArray().put(
                JSONObject()
                    .put("role", "user")
                    .put("parts", JSONArray().put(JSONObject().put("text", promptText)))
            )
            callWithPersonalKey(
                apiKey = personalKey,
                contents = contents,
                maxTokens = 6144,
                responseSchema = flashcardSchemaJson(),
                sysInstruction = flashcardSystemPrompt,
                candidates = QUIZ_MODEL_CANDIDATES
            )
        } else {
            runFirebaseWithFallback(flashcardModels) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(promptText).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
        }

        if (jsonString.isBlank()) {
            Result.failure(IllegalStateException("AI returned empty flashcards."))
        } else {
            val arr = JSONObject(jsonString).optJSONArray("flashcards")
            val seenFronts = mutableSetOf<String>()
            val cards = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val front = obj.optString("front").trim().take(580)
                        val back = obj.optString("back").trim().take(1450)
                        if (front.length < 3 || back.length < 2) continue
                        if (!seenFronts.add(front.lowercase())) continue
                        add(
                            Flashcard(
                                id = UUID.randomUUID().toString(),
                                documentId = primaryDoc?.id.orEmpty().take(120),
                                docTitle = primaryDoc?.title.orEmpty().take(130),
                                topic = obj.optString("topic").trim()
                                    .ifBlank { selectedTopics.firstOrNull() ?: "Key Concept" }
                                    .take(110),
                                front = front,
                                back = back,
                                hint = obj.optString("hint", "").trim().take(380),
                                mastered = false,
                                reviewCount = 0L
                            )
                        )
                    }
                }
            }
            if (cards.isEmpty()) {
                Result.failure(IllegalStateException("Could not parse generated flashcards. Please try again."))
            } else {
                Result.success(cards)
            }
        }
    } catch (e: TimeoutCancellationException) {
        Log.e(AI_TAG, "Flashcard generation timed out", e)
        Result.failure(IllegalStateException("Flashcard generation timed out. Please try again."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(AI_TAG, "Flashcard generation failed: ${e.javaClass.simpleName}: ${e.message}", e)
        Result.failure(e)
    }

    suspend fun generateBattleQuestions(
        documents: List<StudyDocument>,
        selectedTopics: List<String>
    ): Result<List<BattleQuestion>> {
        val targetCount = GameCatalog.BATTLE_QUESTION_COUNT
        val usableDocs = documents.take(4)
        val topics = selectedTopics.ifEmpty {
            usableDocs.flatMap { it.selectedTopics }.distinct().take(10)
        }
        if (usableDocs.isEmpty() && topics.isEmpty()) {
            return Result.failure(
                IllegalStateException("Upload a study PDF in Library first so we can create 5 battle questions!")
            )
        }
        // Request slightly more than 5 so we can filter out MATCHING cleanly and keep exact 5 varied questions.
        val rawRes = generateQuizQuestions(
            mode = QuizMode.PRACTICE,
            difficulty = DifficultyLevel.MEDIUM,
            questionCount = 8,
            documents = usableDocs,
            selectedTopics = topics,
            weakTopics = emptyList()
        )
        return rawRes.mapCatching { list ->
            val eligible = list.filter { it.type != QuestionType.MATCHING }
                .ifEmpty { list }
            // Ensure variety of difficulty/type when possible while picking exact 5
            val ordered = eligible.sortedBy {
                when (it.type) {
                    QuestionType.MULTIPLE_CHOICE -> 0
                    QuestionType.TRUE_FALSE -> 1
                    QuestionType.FILL_BLANK -> 2
                    QuestionType.SHORT_ANSWER -> 3
                    QuestionType.MATCHING -> 4
                }
            }
            val selected = ordered.take(targetCount)
            if (selected.size < targetCount) {
                throw IllegalStateException("Could not prepare $targetCount battle questions. Please try again.")
            }
            selected.map { q ->
                val adjustedType = if (q.type == QuestionType.MATCHING) QuestionType.SHORT_ANSWER else q.type
                BattleQuestion(
                    id = q.id,
                    type = adjustedType,
                    topic = q.topic,
                    difficulty = q.difficulty,
                    prompt = q.prompt,
                    options = if (adjustedType == QuestionType.TRUE_FALSE) listOf("True", "False") else q.options.take(4),
                    correctAnswer = q.correctAnswer,
                    timeLimitSeconds = GameCatalog.battleTimeLimitSeconds(adjustedType, q.difficulty),
                    explanation = q.explanation,
                    sourceRef = q.sourceRef
                )
            }
        }
    }

    suspend fun generateBattleStudyGuide(
        documents: List<StudyDocument>,
        selectedTopics: List<String>
    ): Result<String> = try {
        val usableDocs = documents.take(4)
        val perDocBudget = when {
            usableDocs.size <= 1 -> 38_000
            usableDocs.size == 2 -> 22_000
            else -> 14_000
        }
        val combinedContext = buildString {
            usableDocs.forEach { doc ->
                val raw = doc.extractedText.trim()
                if (raw.length >= 60 && com.example.core.PdfTextExtractor.isReadableText(raw)) {
                    val slice = selectExamContext(raw, selectedTopics, maxChars = perDocBudget)
                    if (slice.isNotBlank()) {
                        appendLine("=== DOCUMENT: ${doc.title} ===")
                        appendLine(slice)
                        appendLine()
                    }
                }
            }
        }.take(45_000)

        if (combinedContext.count { it.isLetterOrDigit() } < 80) {
            return Result.failure(
                IllegalStateException(
                    "This PDF does not have readable text saved yet. Please delete and re-upload it in Library so Kat AI can teach from every page."
                )
            )
        }

        val promptText = buildString {
            appendLine("You are Kat AI preparing TWO students for an upcoming 5-question timed 1v1 exam battle.")
            appendLine("Write a clear, complete, easy-to-scan pre-battle study guide grounded STRICTLY in the SOURCE PDF EXCERPTS below.")
            if (selectedTopics.isNotEmpty()) {
                appendLine("Priority topics (ONLY where actually present in the PDF): ${selectedTopics.joinToString(", ")}")
            }
            appendLine("Use these clean headings (plain text with bullet points, no markdown tables):")
            appendLine("1. Big Picture Summary")
            appendLine("2. Core Facts, Definitions & Laws")
            appendLine("3. Key Formulas, Dates, Places & Values (only if present)")
            appendLine("4. Important Differences & Relationships")
            appendLine("5. Common Exam Traps & Quick Tips")
            appendLine("Keep it crisp, accurate, and high-yield (under 5,000 characters). NEVER mention any monument, topic, name, or fact that does not literally appear in the PDF excerpts below.")
            appendLine("\n--- SOURCE PDF EXCERPTS ---\n$combinedContext")
        }

        val personalKey = personalApiKeyProvider().trim()
        val reply = if (personalKey.isNotEmpty()) {
            val contents = JSONArray().put(
                JSONObject()
                    .put("role", "user")
                    .put("parts", JSONArray().put(JSONObject().put("text", promptText)))
            )
            callWithPersonalKey(
                apiKey = personalKey,
                contents = contents,
                maxTokens = 2048,
                sysInstruction = tutorSystemPrompt,
                candidates = MODEL_CANDIDATES
            )
        } else {
            runFirebaseWithFallback(tutorModels) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(promptText).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
        }

        if (reply.isBlank()) {
            Result.failure(IllegalStateException("Kat AI returned an empty study guide."))
        } else {
            Result.success(reply.trim().take(5800))
        }
    } catch (e: TimeoutCancellationException) {
        Log.e(AI_TAG, "Battle study guide timed out", e)
        Result.failure(IllegalStateException("Kat AI study guide timed out. Please try again."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(AI_TAG, "Battle study guide failed: ${e.javaClass.simpleName}: ${e.message}", e)
        Result.failure(e)
    }

    suspend fun streamTutorReply(
        userMessage: String,
        historyMessages: List<TutorMessage>,
        contextDocs: List<StudyDocument>,
        onChunk: (String) -> Unit
    ): Result<String> = try {
        val queryHints = listOf(userMessage)
        val docContext = buildString {
            contextDocs.take(3).forEach { doc ->
                val raw = doc.extractedText.ifBlank { doc.summary }
                val text = selectExamContext(raw, queryHints, maxChars = 10_000)
                if (text.isNotBlank()) {
                    appendLine("=== ${doc.title} ===")
                    appendLine(text)
                    appendLine()
                }
            }
        }.take(24_000)

        val personalKey = personalApiKeyProvider().trim()
        val fullReply = if (personalKey.isNotEmpty()) {
            val contents = JSONArray()
            if (docContext.isNotBlank()) {
                contents.put(
                    JSONObject().put("role", "user").put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", "Here are my uploaded study notes for context:\n$docContext"))
                    )
                )
                contents.put(
                    JSONObject().put("role", "model").put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", "Understood. I am Kat AI and I will ground my explanations and citations in your uploaded study notes."))
                    )
                )
            }
            historyMessages.takeLast(12).forEach { msg ->
                val role = if (msg.role == "model") "model" else "user"
                contents.put(
                    JSONObject().put("role", role).put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", msg.text.take(3000)))
                    )
                )
            }
            contents.put(
                JSONObject().put("role", "user").put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", userMessage))
                )
            )
            val reply = callWithPersonalKey(
                apiKey = personalKey,
                contents = contents,
                maxTokens = 2048,
                sysInstruction = tutorSystemPrompt
            )
            if (reply.isNotBlank()) onChunk(reply)
            reply
        } else {
            val chatHistory = mutableListOf<Content>()
            if (docContext.isNotBlank()) {
                chatHistory.add(
                    content("user") {
                        text("Here are my uploaded study notes for context:\n$docContext")
                    }
                )
                chatHistory.add(
                    content("model") {
                        text("Understood. I am Kat AI and I will ground my explanations and citations in your uploaded study notes.")
                    }
                )
            }
            historyMessages.takeLast(12).forEach { msg ->
                val role = if (msg.role == "model") "model" else "user"
                chatHistory.add(content(role) { text(msg.text.take(3000)) })
            }

            runFirebaseWithFallback(tutorModels) { model ->
                val chat = model.startChat(history = chatHistory)
                val buffer = StringBuilder()
                chat.sendMessageStream(userMessage).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onChunk(buffer.toString())
                    }
                }
                buffer.toString()
            }
        }

        if (fullReply.isBlank()) {
            Result.failure(IllegalStateException("Kat AI returned an empty response."))
        } else {
            Result.success(fullReply.trim())
        }
    } catch (e: TimeoutCancellationException) {
        Log.e(AI_TAG, "Kat AI timed out", e)
        Result.failure(IllegalStateException("Kat AI took too long to respond. Please try again."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(AI_TAG, "Kat AI failed: ${e.javaClass.simpleName}: ${e.message}", e)
        Result.failure(e)
    }
}
