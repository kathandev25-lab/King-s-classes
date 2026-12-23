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
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

private const val AI_TAG = "QuestAiRepository"
private const val MODEL_NAME = "gemini-3.5-flash-lite"
private const val REQUEST_TIMEOUT_MS = 50_000L
private const val GEMINI_REST_URL =
    "https://generativelanguage.googleapis.com/v1beta/models/$MODEL_NAME:generateContent"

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
                    description = "Main chapter titles or sections detected (3 to 8 items)"
                ),
                "topics" to Schema.array(
                    items = Schema.string(),
                    description = "Specific study topics and key concepts detected (4 to 12 items)"
                ),
                "ocrText" to Schema.string(
                    description = "Transcribed readable text from scanned pages if images were provided, otherwise empty string"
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
                "left" to Schema.string(description = "Term or concept"),
                "right" to Schema.string(description = "Matching definition or value")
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
                "prompt" to Schema.string(description = "Clear question text grounded strictly in the study material"),
                "options" to Schema.array(
                    items = Schema.string(),
                    description = "4 choices for MULTIPLE_CHOICE, [True, False] for TRUE_FALSE, empty list for other types"
                ),
                "correctAnswer" to Schema.string(
                    description = "Exact matching option text, True/False, missing blank word/phrase, or concise model answer"
                ),
                "matchPairs" to Schema.array(
                    items = pairSchema,
                    description = "3 to 4 pairs ONLY for MATCHING questions, otherwise empty array"
                ),
                "hint" to Schema.string(description = "Helpful subtle hint without giving away the answer"),
                "explanation" to Schema.string(description = "Clear explanation referencing the study material"),
                "sourceRef" to Schema.string(description = "Document title or section name supporting this answer")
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
                }
            )
            put("required", JSONArray(listOf("type", "topic", "difficulty", "prompt", "correctAnswer", "explanation")))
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

    private fun buildModel(
        schema: Schema? = null,
        maxTokens: Int = 4096,
        sysInstruction: String? = null
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = MODEL_NAME,
        generationConfig = generationConfig {
            if (schema != null) {
                responseMimeType = "application/json"
                responseSchema = schema
            }
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig {
                thinkingLevel = ThinkingLevel.MINIMAL
            }
        },
        systemInstruction = sysInstruction?.let { content { text(it) } }
    )

    private val docModel by lazy { buildModel(docAnalysisSchema, maxTokens = 4096) }
    private val quizModel by lazy { buildModel(quizSchema, maxTokens = 8192) }

    private val tutorSystemPrompt =
        "You are Kat AI, the King's Classes personal study assistant. Answer strictly using the provided study document excerpts when available. " +
            "Explain concepts clearly, break down mistakes gently, offer concrete examples, and cite which document section supports your answer. " +
            "If something is not present in the uploaded notes, explicitly say so before offering general context."

    private val tutorModel by lazy {
        buildModel(maxTokens = 2048, sysInstruction = tutorSystemPrompt)
    }

    private suspend fun callWithPersonalKey(
        apiKey: String,
        contents: JSONArray,
        maxTokens: Int,
        responseSchema: JSONObject? = null,
        sysInstruction: String? = null
    ): String = withContext(Dispatchers.IO) {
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
                    put("thinkingConfig", JSONObject().put("thinkingLevel", "MINIMAL"))
                    if (responseSchema != null) {
                        put("responseMimeType", "application/json")
                        put("responseSchema", responseSchema)
                    }
                }
            )
        }
        val request = Request.Builder()
            .url(GEMINI_REST_URL)
            .addHeader("x-goog-api-key", apiKey)
            .addHeader("Content-Type", "application/json")
            .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val errMsg = runCatching {
                    JSONObject(raw).optJSONObject("error")?.optString("message")
                }.getOrNull()?.takeIf { it.isNotBlank() }
                    ?: "Gemini API returned HTTP ${response.code}."
                throw IllegalStateException("Personal API key error: $errMsg")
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

    private fun bitmapToBase64Jpeg(bitmap: Bitmap): String {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 78, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    suspend fun analyzeDocument(
        title: String,
        extractedText: String,
        scannedPages: List<Bitmap> = emptyList()
    ): Result<DocumentAnalysisResult> = try {
        val excerpt = extractedText.take(24_000)
        val promptInstructions = buildString {
            appendLine("Analyze the study document titled \"$title\".")
            appendLine("Extract a concise summary, major chapters/headings, and distinct testable study topics.")
            appendLine("Only report concepts actually present in the provided text or page images. Do not invent topics.")
            if (scannedPages.isNotEmpty()) {
                appendLine("This PDF appears to be scanned/image-based. Transcribe the key readable text from the attached pages into ocrText.")
            }
            if (excerpt.isNotBlank()) {
                appendLine("\n--- DOCUMENT TEXT ---\n$excerpt")
            }
        }

        val personalKey = personalApiKeyProvider().trim()
        val jsonString = if (personalKey.isNotEmpty()) {
            val parts = JSONArray().apply {
                put(JSONObject().put("text", promptInstructions))
                scannedPages.take(3).forEach { bmp ->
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
            val contents = JSONArray().put(JSONObject().put("role", "user").put("parts", parts))
            withTimeout(REQUEST_TIMEOUT_MS) {
                callWithPersonalKey(
                    apiKey = personalKey,
                    contents = contents,
                    maxTokens = 4096,
                    responseSchema = docAnalysisSchemaJson()
                )
            }
        } else {
            val promptContent = content {
                text(promptInstructions)
                scannedPages.take(3).forEach { image(it) }
            }
            withTimeout(REQUEST_TIMEOUT_MS) {
                val buffer = StringBuilder()
                docModel.generateContentStream(promptContent).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
        }

        if (jsonString.isBlank()) {
            Result.failure(IllegalStateException("AI returned an empty analysis."))
        } else {
            val json = JSONObject(jsonString)
            val summary = json.optString("summary", "Study document analyzed.").trim().take(3800)
            val chaptersArr = json.optJSONArray("chapters")
            val chapters = buildList {
                if (chaptersArr != null) {
                    for (i in 0 until chaptersArr.length()) {
                        val c = chaptersArr.optString(i).trim()
                        if (c.isNotBlank() && size < 20) add(c.take(100))
                    }
                }
            }.ifEmpty { listOf(title.take(80)) }

            val topicsArr = json.optJSONArray("topics")
            val topics = buildList {
                if (topicsArr != null) {
                    for (i in 0 until topicsArr.length()) {
                        val t = topicsArr.optString(i).trim()
                        if (t.isNotBlank() && size < 24) add(t.take(100))
                    }
                }
            }.distinct().ifEmpty { chapters.take(5) }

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
        val combinedContext = buildString {
            documents.take(4).forEach { doc ->
                val slice = doc.extractedText.ifBlank { doc.summary }.take(9_000)
                if (slice.isNotBlank()) {
                    appendLine("=== DOCUMENT: ${doc.title} ===")
                    appendLine(slice)
                    appendLine()
                }
            }
        }.take(28_000)

        val promptText = buildString {
            appendLine("Generate exactly $count high-quality quiz questions for King's Classes.")
            appendLine("Quiz Mode: ${mode.title}.")
            appendLine("Target Difficulty: ${difficulty.label} (Easy=recall/definitions, Medium=understanding/application, Hard=reasoning/problem-solving, Expert=deep synthesis).")
            if (selectedTopics.isNotEmpty()) {
                appendLine("Selected Topics: ${selectedTopics.joinToString(", ")}")
            }
            if (weakTopics.isNotEmpty()) {
                appendLine("Prioritize reinforcement for these weak/due-for-revision topics: ${weakTopics.joinToString(", ")}")
            }
            appendLine("Include a variety of question types: MULTIPLE_CHOICE, TRUE_FALSE, FILL_BLANK, MATCHING, and SHORT_ANSWER.")
            appendLine("Rules:")
            appendLine("- Ground EVERY question strictly in the provided study documents below. Never fabricate unsupported facts.")
            appendLine("- For MULTIPLE_CHOICE provide exactly 4 distinct options and set correctAnswer to the EXACT text of the right option.")
            appendLine("- For TRUE_FALSE set options to [\"True\", \"False\"] and correctAnswer to \"True\" or \"False\".")
            appendLine("- For FILL_BLANK include \"____\" in prompt and set correctAnswer to the missing word or short phrase.")
            appendLine("- For MATCHING include 3 or 4 matchPairs and leave options empty.")
            appendLine("- For SHORT_ANSWER leave options/matchPairs empty and set correctAnswer to a concise ideal phrase/answer.")
            appendLine("- Provide a helpful hint and clear explanation citing the source document section in sourceRef.")
            if (recentPrompts.isNotEmpty()) {
                appendLine("Avoid repeating these recent questions:")
                recentPrompts.take(8).forEach { appendLine("- ${it.take(120)}") }
            }
            if (combinedContext.isNotBlank()) {
                appendLine("\n--- SOURCE STUDY MATERIALS ---\n$combinedContext")
            } else {
                appendLine("\nNote: No PDF text was provided; generate foundational conceptual questions covering the selected topics only.")
            }
        }

        val personalKey = personalApiKeyProvider().trim()
        val jsonString = if (personalKey.isNotEmpty()) {
            val contents = JSONArray().put(
                JSONObject()
                    .put("role", "user")
                    .put("parts", JSONArray().put(JSONObject().put("text", promptText)))
            )
            withTimeout(REQUEST_TIMEOUT_MS) {
                callWithPersonalKey(
                    apiKey = personalKey,
                    contents = contents,
                    maxTokens = 8192,
                    responseSchema = quizSchemaJson()
                )
            }
        } else {
            withTimeout(REQUEST_TIMEOUT_MS) {
                val buffer = StringBuilder()
                quizModel.generateContentStream(promptText).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
        }

        if (jsonString.isBlank()) {
            Result.failure(IllegalStateException("AI returned an empty quiz."))
        } else {
            val parsed = parseQuizQuestions(jsonString, selectedTopics, difficulty)
            if (parsed.isEmpty()) {
                Result.failure(IllegalStateException("Could not validate generated quiz questions. Please try again."))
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

    private fun parseQuizQuestions(
        rawJson: String,
        fallbackTopics: List<String>,
        fallbackDifficulty: DifficultyLevel
    ): List<QuizQuestion> {
        val root = JSONObject(rawJson)
        val arr = root.optJSONArray("questions") ?: return emptyList()
        val seenPrompts = mutableSetOf<String>()
        val result = mutableListOf<QuizQuestion>()

        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val prompt = obj.optString("prompt").trim()
            if (prompt.length < 6) continue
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

            var pairs = buildList {
                val pArr = obj.optJSONArray("matchPairs")
                if (pArr != null) {
                    for (j in 0 until pArr.length()) {
                        val pObj = pArr.optJSONObject(j) ?: continue
                        val left = pObj.optString("left").trim()
                        val right = pObj.optString("right").trim()
                        if (left.isNotBlank() && right.isNotBlank()) add(MatchingPair(left, right))
                    }
                }
            }

            val correct = obj.optString("correctAnswer").trim()
            val finalType = when {
                type == QuestionType.MATCHING && pairs.size < 2 -> QuestionType.MULTIPLE_CHOICE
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

    suspend fun streamTutorReply(
        userMessage: String,
        historyMessages: List<TutorMessage>,
        contextDocs: List<StudyDocument>,
        onChunk: (String) -> Unit
    ): Result<String> = try {
        val docContext = buildString {
            contextDocs.take(3).forEach { doc ->
                val text = doc.extractedText.ifBlank { doc.summary }.take(7_000)
                if (text.isNotBlank()) {
                    appendLine("=== ${doc.title} ===")
                    appendLine(text)
                    appendLine()
                }
            }
        }.take(20_000)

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
            withTimeout(REQUEST_TIMEOUT_MS) {
                val reply = callWithPersonalKey(
                    apiKey = personalKey,
                    contents = contents,
                    maxTokens = 2048,
                    sysInstruction = tutorSystemPrompt
                )
                if (reply.isNotBlank()) onChunk(reply)
                reply
            }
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

            withTimeout(REQUEST_TIMEOUT_MS) {
                val chat = tutorModel.startChat(history = chatHistory)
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
