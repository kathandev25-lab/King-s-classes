package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AiSettingsStore
import com.example.core.PdfTextExtractor
import com.example.data.ActiveQuiz
import com.example.data.AvatarCosmetic
import com.example.data.ChestReward
import com.example.data.DailyActivity
import com.example.data.DateUtils
import com.example.data.DifficultyLevel
import com.example.data.DocumentStatus
import com.example.data.GameCatalog
import com.example.data.LeaderboardEntry
import com.example.data.QuestAiRepository
import com.example.data.QuestRepository
import com.example.data.QuizMode
import com.example.data.QuizResultSummary
import com.example.data.QuizSessionRecord
import com.example.data.StudyDocument
import com.example.data.ThemeMode
import com.example.data.TopicMastery
import com.example.data.TutorMessage
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val VM_TAG = "QuestViewModel"

sealed interface QuestOverlay {
    data object None : QuestOverlay
    data class Quiz(val quiz: ActiveQuiz) : QuestOverlay
    data class Result(val summary: QuizResultSummary) : QuestOverlay
    data object DailyChest : QuestOverlay
    data object Tutor : QuestOverlay
    data object AvatarStudio : QuestOverlay
    data object Achievements : QuestOverlay
    data object Stats : QuestOverlay
    data object Leaderboard : QuestOverlay
    data object MemoryRevival : QuestOverlay
    data class TopicPicker(val docId: String) : QuestOverlay
}

data class QuestUiState(
    val isLoadingProfile: Boolean = true,
    val profile: UserProfile = UserProfile(),
    val documents: List<StudyDocument> = emptyList(),
    val topicMasteries: List<TopicMastery> = emptyList(),
    val quizHistory: List<QuizSessionRecord> = emptyList(),
    val weeklyActivity: List<DailyActivity> = emptyList(),
    val tutorMessages: List<TutorMessage> = emptyList(),
    val leaderboard: List<LeaderboardEntry> = emptyList(),
    val overlay: QuestOverlay = QuestOverlay.None,
    val isGeneratingQuiz: Boolean = false,
    val generatingLabel: String = "",
    val isUploadingPdf: Boolean = false,
    val uploadStatusText: String = "",
    val isTutorStreaming: Boolean = false,
    val streamingTutorText: String = "",
    val isOpeningChest: Boolean = false,
    val chestReward: ChestReward? = null,
    val selectedTreeDocId: String = "",
    val bannerError: String? = null,
    val bannerMessage: String? = null,
    val recentQuestionPrompts: List<String> = emptyList(),
    val quizStartEpochMs: Long = 0L,
    val hasPersonalApiKey: Boolean = false,
    val personalApiKeyMasked: String = "",
    val isBuyingExtraCall: Boolean = false
) {
    val todayPtKey: String
        get() = DateUtils.todayPacificKey()

    val aiCallsUsedToday: Long
        get() = if (profile.aiCallsDateKey == todayPtKey) profile.aiCallsToday else 0L

    val hasBoughtExtraCallToday: Boolean
        get() = profile.extraCallPurchasedDateKey == todayPtKey

    val effectiveDailyAiLimit: Long
        get() = GameCatalog.DAILY_AI_CALL_LIMIT + if (hasBoughtExtraCallToday) 1L else 0L

    val hasUnlimitedAi: Boolean
        get() = profile.isMasterMode || hasPersonalApiKey

    val remainingAiCallsToday: Long
        get() = maxOf(0L, effectiveDailyAiLimit - aiCallsUsedToday)

    val canMakeAiCall: Boolean
        get() = hasUnlimitedAi || remainingAiCallsToday > 0L

    val dueForReviewTopics: List<TopicMastery>
        get() {
            val now = System.currentTimeMillis()
            return topicMasteries.filter {
                it.attempts > 0L && (it.nextReviewEpochMs <= now || it.masteryPercent < 65L)
            }.sortedBy { it.masteryPercent }
        }

    val weakTopics: List<TopicMastery>
        get() = topicMasteries.filter { it.attempts > 0L && it.masteryPercent < 70L }
            .sortedBy { it.masteryPercent }

    val selectedTopicsAcrossDocs: List<String>
        get() = documents.flatMap { it.selectedTopics }.distinct()

    val masteredCount: Int
        get() = topicMasteries.count { it.stage == "MASTERED" }
}

class QuestViewModel(
    private val appContext: Context,
    private val repository: QuestRepository,
    private val aiRepository: QuestAiRepository,
    private val displayName: String,
    private val photoUrl: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AiSettingsStore.getPersonalApiKey(appContext).let { key ->
            QuestUiState(
                hasPersonalApiKey = key.isNotBlank(),
                personalApiKeyMasked = AiSettingsStore.maskedKeyLabel(key)
            )
        }
    )
    val uiState: StateFlow<QuestUiState> = _uiState.asStateFlow()

    init {
        initializeAccount()
        observeAllStreams()
    }

    private fun checkQuotaOrNotify(): Boolean {
        val state = _uiState.value
        if (state.canMakeAiCall) return true
        val buyTip = if (!state.hasBoughtExtraCallToday) {
            " Buy +1 extra call in Settings (${GameCatalog.EXTRA_CALL_COIN_COST} coins),"
        } else ""
        _uiState.update {
            it.copy(
                bannerError = "Daily AI limit reached (${state.effectiveDailyAiLimit}/${state.effectiveDailyAiLimit}).$buyTip add your own API key, or wait for midnight PT reset."
            )
        }
        return false
    }

    private fun recordQuotaUsageIfNeeded() {
        val state = _uiState.value
        if (state.hasUnlimitedAi) return
        viewModelScope.launch {
            repository.recordAiCallUsed(state.profile)
        }
    }

    private fun initializeAccount() {
        viewModelScope.launch {
            val res = repository.ensureProfileInitialized(displayName, photoUrl)
            res.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingProfile = false,
                        bannerError = err.localizedMessage ?: "Failed to initialize learner profile."
                    )
                }
            }
        }
    }

    private fun unwrapFirestoreError(error: Throwable): Throwable? {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) return null
        return fsError ?: error
    }

    private fun observeAllStreams() {
        viewModelScope.launch {
            repository.observeProfile()
                .catch { e ->
                    val root = unwrapFirestoreError(e) ?: throw e
                    _uiState.update { it.copy(isLoadingProfile = false, bannerError = root.localizedMessage) }
                }
                .collect { profile ->
                    if (profile != null) {
                        _uiState.update { it.copy(isLoadingProfile = false, profile = profile) }
                    }
                }
        }
        viewModelScope.launch {
            repository.observeDocuments()
                .catch { e ->
                    val root = unwrapFirestoreError(e) ?: throw e
                    Log.e(VM_TAG, "Docs stream error", root)
                }
                .collect { docs ->
                    _uiState.update { state ->
                        val nextTreeId = if (state.selectedTreeDocId.isNotBlank() && docs.any { it.id == state.selectedTreeDocId }) {
                            state.selectedTreeDocId
                        } else {
                            docs.firstOrNull()?.id ?: ""
                        }
                        state.copy(documents = docs, selectedTreeDocId = nextTreeId)
                    }
                }
        }
        viewModelScope.launch {
            repository.observeTopicMasteries()
                .catch { e ->
                    val root = unwrapFirestoreError(e) ?: throw e
                    Log.e(VM_TAG, "Mastery stream error", root)
                }
                .collect { list ->
                    _uiState.update { it.copy(topicMasteries = list) }
                }
        }
        viewModelScope.launch {
            repository.observeQuizHistory()
                .catch { e ->
                    val root = unwrapFirestoreError(e) ?: throw e
                    Log.e(VM_TAG, "Quiz history stream error", root)
                }
                .collect { list ->
                    _uiState.update { it.copy(quizHistory = list) }
                }
        }
        viewModelScope.launch {
            repository.observeWeeklyActivity()
                .catch { e ->
                    val root = unwrapFirestoreError(e) ?: throw e
                    Log.e(VM_TAG, "Activity stream error", root)
                }
                .collect { list ->
                    _uiState.update { it.copy(weeklyActivity = list) }
                }
        }
        viewModelScope.launch {
            repository.observeTutorMessages()
                .catch { e ->
                    val root = unwrapFirestoreError(e) ?: throw e
                    Log.e(VM_TAG, "Tutor stream error", root)
                }
                .collect { list ->
                    _uiState.update { it.copy(tutorMessages = list) }
                }
        }
        viewModelScope.launch {
            repository.observeLeaderboard()
                .catch { e ->
                    val root = unwrapFirestoreError(e) ?: throw e
                    Log.e(VM_TAG, "Leaderboard stream error", root)
                }
                .collect { list ->
                    _uiState.update { it.copy(leaderboard = list) }
                }
        }
    }

    // --- Navigation & Feedback ---

    fun openOverlay(overlay: QuestOverlay) {
        _uiState.update { it.copy(overlay = overlay) }
    }

    fun closeOverlay() {
        _uiState.update {
            it.copy(
                overlay = QuestOverlay.None,
                chestReward = if (it.overlay is QuestOverlay.DailyChest) null else it.chestReward
            )
        }
    }

    fun selectTreeDocument(docId: String) {
        _uiState.update { it.copy(selectedTreeDocId = docId) }
    }

    fun clearBannerError() = _uiState.update { it.copy(bannerError = null) }
    fun clearBannerMessage() = _uiState.update { it.copy(bannerMessage = null) }

    // --- PDF Upload, Text Extraction, OCR & Topic Analysis ---

    fun uploadPdf(context: Context, uri: Uri, collectionName: String = "General") {
        if (!checkQuotaOrNotify()) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isUploadingPdf = true,
                    uploadStatusText = "Reading PDF pages...",
                    bannerError = null
                )
            }
            val extractedRes = PdfTextExtractor.extract(context, uri)
            val extracted = extractedRes.getOrElse { err ->
                _uiState.update {
                    it.copy(
                        isUploadingPdf = false,
                        uploadStatusText = "",
                        bannerError = err.localizedMessage ?: "Failed to read PDF."
                    )
                }
                return@launch
            }

            val statusLabel = if (extracted.isScannedLikely && extracted.samplePageBitmaps.isNotEmpty()) {
                "Scanned PDF detected — running AI Vision OCR & topic analysis..."
            } else {
                "Analyzing chapters & topics with Gemini..."
            }
            _uiState.update { it.copy(uploadStatusText = statusLabel) }

            val analysisRes = aiRepository.analyzeDocument(
                title = extracted.title,
                extractedText = extracted.extractedText,
                scannedPages = extracted.samplePageBitmaps
            )

            // Recycle bitmaps promptly to free memory
            extracted.samplePageBitmaps.forEach { if (!it.isRecycled) it.recycle() }

            val analysis = analysisRes.getOrElse { err ->
                _uiState.update {
                    it.copy(
                        isUploadingPdf = false,
                        uploadStatusText = "",
                        bannerError = formatAiError(err, "AI document analysis failed. Please try again.")
                    )
                }
                return@launch
            }
            recordQuotaUsageIfNeeded()

            val finalText = buildString {
                if (extracted.extractedText.isNotBlank()) append(extracted.extractedText)
                if (analysis.ocrText.isNotBlank()) {
                    if (isNotEmpty()) append("\n\n")
                    append(analysis.ocrText)
                }
            }.trim()

            val finalWords = if (finalText.isBlank()) 0 else finalText.split(Regex("\\s+")).size
            val finalStatus = if (extracted.isScannedLikely && analysis.ocrText.isNotBlank()) {
                DocumentStatus.SCANNED_NEEDS_OCR
            } else {
                DocumentStatus.READY
            }

            val docId = UUID.randomUUID().toString()
            val saveRes = repository.saveDocument(
                docId = docId,
                title = extracted.title,
                fileName = extracted.fileName,
                collectionName = collectionName,
                pageCount = extracted.pageCount,
                wordCount = finalWords,
                status = finalStatus,
                extractedText = finalText,
                summary = analysis.summary,
                chapters = analysis.chapters,
                detectedTopics = analysis.topics,
                selectedTopics = analysis.topics
            )
            saveRes.onSuccess {
                _uiState.update {
                    it.copy(
                        isUploadingPdf = false,
                        uploadStatusText = "",
                        selectedTreeDocId = docId,
                        bannerMessage = "\"${extracted.title}\" analyzed: ${analysis.topics.size} topics ready!",
                        overlay = QuestOverlay.TopicPicker(docId)
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isUploadingPdf = false,
                        uploadStatusText = "",
                        bannerError = err.localizedMessage ?: "Failed to save study document."
                    )
                }
            }
        }
    }

    fun renameDocument(docId: String, newTitle: String, newCollection: String) {
        viewModelScope.launch {
            repository.renameDocument(docId, newTitle, newCollection)
                .onSuccess { _uiState.update { it.copy(bannerMessage = "Document updated.") } }
                .onFailure { e -> _uiState.update { it.copy(bannerError = e.localizedMessage) } }
        }
    }

    fun deleteDocument(docId: String) {
        viewModelScope.launch {
            repository.deleteDocument(docId)
                .onSuccess { _uiState.update { it.copy(bannerMessage = "Document removed.") } }
                .onFailure { e -> _uiState.update { it.copy(bannerError = e.localizedMessage) } }
        }
    }

    fun saveDocumentTopics(
        doc: StudyDocument,
        detected: List<String>,
        selected: List<String>
    ) {
        viewModelScope.launch {
            repository.updateDocumentTopics(doc.id, detected, selected, doc.chapters)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            overlay = QuestOverlay.None,
                            bannerMessage = "${selected.size} learning topics saved to your Skill Tree."
                        )
                    }
                }
                .onFailure { e -> _uiState.update { it.copy(bannerError = e.localizedMessage) } }
        }
    }

    // --- Quiz Generation (Daily Quest, Practice, Boss Battle, Memory Revival) ---

    fun startQuiz(
        mode: QuizMode,
        difficulty: DifficultyLevel = DifficultyLevel.fromRaw(_uiState.value.profile.difficultyPref),
        questionCount: Int = _uiState.value.profile.dailyQuestionCount.toInt(),
        targetDocId: String = "",
        overrideTopics: List<String> = emptyList(),
        loseHearts: Boolean = mode != QuizMode.PRACTICE && mode != QuizMode.MEMORY_REVIVAL
    ) {
        val state = _uiState.value
        if (loseHearts && state.profile.hearts <= 0L) {
            _uiState.update {
                it.copy(bannerError = "Out of hearts! Wait for a refill or run a Memory Revival session to restore +1 heart.")
            }
            return
        }
        val docs = if (targetDocId.isNotBlank()) {
            state.documents.filter { it.id == targetDocId }
        } else {
            state.documents
        }
        val topics = overrideTopics.ifEmpty {
            when (mode) {
                QuizMode.MEMORY_REVIVAL -> state.dueForReviewTopics.map { it.topicName }.distinct().take(6)
                else -> docs.flatMap { it.selectedTopics }.distinct().take(10)
            }
        }
        if (docs.isEmpty() && topics.isEmpty()) {
            _uiState.update {
                it.copy(bannerError = "Upload a PDF in Library first so King's Classes can generate grounded questions!")
            }
            return
        }

        val count = when (mode) {
            QuizMode.BOSS_BATTLE -> 10
            QuizMode.DAILY_QUEST -> state.profile.dailyQuestionCount.toInt().coerceIn(3, 15)
            else -> questionCount.coerceIn(3, 15)
        }
        val primaryDoc = docs.firstOrNull()
        val bossName = if (mode == QuizMode.BOSS_BATTLE) {
            GameCatalog.bossNameForChapter(overrideTopics.firstOrNull() ?: primaryDoc?.title.orEmpty())
        } else ""
        val quizTitle = when (mode) {
            QuizMode.DAILY_QUEST -> "Daily Quest"
            QuizMode.BOSS_BATTLE -> bossName
            QuizMode.MEMORY_REVIVAL -> "Memory Revival"
            QuizMode.PRACTICE -> overrideTopics.firstOrNull() ?: primaryDoc?.title ?: "Practice Session"
        }

        if (!checkQuotaOrNotify()) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGeneratingQuiz = true,
                    generatingLabel = when (mode) {
                        QuizMode.BOSS_BATTLE -> "Summoning $bossName..."
                        QuizMode.DAILY_QUEST -> "Crafting today's personalized Daily Quest..."
                        QuizMode.MEMORY_REVIVAL -> "Selecting weak concepts for spaced repetition..."
                        QuizMode.PRACTICE -> "Generating $count grounded questions..."
                    },
                    bannerError = null
                )
            }

            val qRes = aiRepository.generateQuizQuestions(
                mode = mode,
                difficulty = difficulty,
                questionCount = count,
                documents = docs,
                selectedTopics = topics,
                weakTopics = state.weakTopics.map { it.topicName }.take(5),
                recentPrompts = state.recentQuestionPrompts
            )
            qRes.onSuccess { questions ->
                recordQuotaUsageIfNeeded()
                val active = ActiveQuiz(
                    sessionId = UUID.randomUUID().toString(),
                    mode = mode,
                    title = quizTitle,
                    difficulty = difficulty,
                    documentId = targetDocId.ifBlank { primaryDoc?.id.orEmpty() },
                    bossName = bossName,
                    loseHeartsOnWrong = loseHearts,
                    questions = questions
                )
                _uiState.update {
                    it.copy(
                        isGeneratingQuiz = false,
                        generatingLabel = "",
                        overlay = QuestOverlay.Quiz(active),
                        quizStartEpochMs = System.currentTimeMillis(),
                        recentQuestionPrompts = (questions.map { q -> q.prompt } + it.recentQuestionPrompts).distinct().take(24)
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isGeneratingQuiz = false,
                        generatingLabel = "",
                        bannerError = formatAiError(err, "Failed to generate quiz.")
                    )
                }
            }
        }
    }

    fun onWrongAnswerHeartPenalty() {
        viewModelScope.launch {
            repository.consumeHeart()
        }
    }

    fun finishQuiz(quiz: ActiveQuiz, correctByQuestionId: Map<String, Boolean>) {
        val state = _uiState.value
        val durationSec = ((System.currentTimeMillis() - state.quizStartEpochMs) / 1000L).coerceAtLeast(15L)
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingQuiz = true, generatingLabel = "Recording XP & mastery...") }
            val res = repository.completeQuizSession(
                quiz = quiz,
                correctByQuestionId = correctByQuestionId,
                durationSeconds = durationSec,
                currentProfile = state.profile,
                existingDocsCount = state.documents.size,
                existingTopics = state.topicMasteries
            )
            res.onSuccess { summary ->
                _uiState.update {
                    it.copy(
                        isGeneratingQuiz = false,
                        generatingLabel = "",
                        overlay = QuestOverlay.Result(summary)
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isGeneratingQuiz = false,
                        generatingLabel = "",
                        overlay = QuestOverlay.None,
                        bannerError = err.localizedMessage ?: "Failed to save quiz results."
                    )
                }
            }
        }
    }

    // --- Mystery Chest ---

    fun openDailyChest() {
        val state = _uiState.value
        if (state.isOpeningChest) return
        viewModelScope.launch {
            _uiState.update { it.copy(isOpeningChest = true, bannerError = null) }
            val res = repository.claimDailyChest(state.profile)
            res.onSuccess { reward ->
                _uiState.update { it.copy(isOpeningChest = false, chestReward = reward) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isOpeningChest = false,
                        bannerError = err.localizedMessage ?: "Could not open chest."
                    )
                }
            }
        }
    }

    // --- Avatar Cosmetics ---

    fun saveAvatarLoadout(skin: String, hair: String, outfit: String, accessory: String, background: String) {
        viewModelScope.launch {
            repository.saveAvatarLoadout(skin, hair, outfit, accessory, background, _uiState.value.profile)
                .onSuccess {
                    _uiState.update { it.copy(bannerMessage = "Avatar appearance saved!") }
                }
                .onFailure { e -> _uiState.update { it.copy(bannerError = e.localizedMessage) } }
        }
    }

    fun purchaseCosmetic(item: AvatarCosmetic) {
        viewModelScope.launch {
            repository.purchaseCosmetic(item, _uiState.value.profile)
                .onSuccess {
                    _uiState.update { it.copy(bannerMessage = "Unlocked ${item.name}!") }
                }
                .onFailure { e -> _uiState.update { it.copy(bannerError = e.localizedMessage) } }
        }
    }

    // --- Profile & Settings ---

    fun updateSettings(
        displayName: String? = null,
        difficulty: DifficultyLevel? = null,
        dailyCount: Long? = null,
        themeMode: ThemeMode? = null,
        profilePublic: Boolean? = null
    ) {
        viewModelScope.launch {
            repository.updateProfilePreferences(
                displayName = displayName,
                difficultyPref = difficulty,
                dailyQuestionCount = dailyCount,
                themeMode = themeMode,
                profilePublic = profilePublic,
                currentProfile = _uiState.value.profile
            ).onFailure { e ->
                _uiState.update { it.copy(bannerError = e.localizedMessage) }
            }
        }
    }

    // --- AI Quota, Personal API Key & Master Mode ---

    fun savePersonalApiKey(apiKey: String) {
        val clean = apiKey.trim()
        if (clean.isBlank()) {
            _uiState.update { it.copy(bannerError = "Please paste a valid Gemini API key.") }
            return
        }
        AiSettingsStore.savePersonalApiKey(appContext, clean)
        _uiState.update {
            it.copy(
                hasPersonalApiKey = true,
                personalApiKeyMasked = AiSettingsStore.maskedKeyLabel(clean),
                bannerMessage = "Personal Gemini API key saved privately on this device."
            )
        }
    }

    fun clearPersonalApiKey() {
        AiSettingsStore.clearPersonalApiKey(appContext)
        _uiState.update {
            it.copy(
                hasPersonalApiKey = false,
                personalApiKeyMasked = "",
                bannerMessage = "Personal API key removed. Using King's Classes daily quota."
            )
        }
    }

    fun buyExtraDailyAiCall() {
        val state = _uiState.value
        if (state.isBuyingExtraCall) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBuyingExtraCall = true, bannerError = null) }
            repository.buyExtraDailyAiCall(state.profile)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isBuyingExtraCall = false,
                            bannerMessage = "+1 extra AI call unlocked for today!"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isBuyingExtraCall = false,
                            bannerError = err.localizedMessage ?: "Could not buy extra AI call."
                        )
                    }
                }
        }
    }

    fun unlockMasterMode(password: String) {
        if (!AiSettingsStore.verifyMasterPassword(password)) {
            _uiState.update { it.copy(bannerError = "Incorrect Master Mode password.") }
            return
        }
        viewModelScope.launch {
            repository.setMasterMode(true)
                .onSuccess {
                    _uiState.update { it.copy(bannerMessage = "Master Mode unlocked! Unlimited AI access enabled.") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(bannerError = err.localizedMessage ?: "Could not enable Master Mode.") }
                }
        }
    }

    fun disableMasterMode() {
        viewModelScope.launch {
            repository.setMasterMode(false)
                .onSuccess {
                    _uiState.update { it.copy(bannerMessage = "Master Mode turned off.") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(bannerError = err.localizedMessage ?: "Could not update Master Mode.") }
                }
        }
    }

    // --- Kat AI ---

    fun sendTutorMessage(text: String, selectedDocId: String = "") {
        val clean = text.trim()
        if (clean.isBlank() || _uiState.value.isTutorStreaming) return
        if (!checkQuotaOrNotify()) return
        val state = _uiState.value
        val contextDocs = if (selectedDocId.isNotBlank()) {
            state.documents.filter { it.id == selectedDocId }
        } else {
            state.documents.take(3)
        }
        val docLabel = contextDocs.firstOrNull()?.title.orEmpty()

        viewModelScope.launch {
            _uiState.update { it.copy(isTutorStreaming = true, streamingTutorText = "", bannerError = null) }
            repository.saveTutorMessage("user", clean, docLabel)
            val replyRes = aiRepository.streamTutorReply(
                userMessage = clean,
                historyMessages = state.tutorMessages,
                contextDocs = contextDocs,
                onChunk = { partial ->
                    _uiState.update { it.copy(streamingTutorText = partial) }
                }
            )
            replyRes.onSuccess { finalReply ->
                recordQuotaUsageIfNeeded()
                repository.saveTutorMessage("model", finalReply, docLabel)
                _uiState.update { it.copy(isTutorStreaming = false, streamingTutorText = "") }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isTutorStreaming = false,
                        streamingTutorText = "",
                        bannerError = formatAiError(err, "Kat AI failed to reply.")
                    )
                }
            }
        }
    }

    private fun formatAiError(err: Throwable, fallback: String): String {
        val raw = err.localizedMessage?.trim().orEmpty().ifBlank { fallback }
        val lower = raw.lowercase()
        return if ("app check" in lower || "token is invalid" in lower || "token invalid" in lower) {
            "$raw Reopen the app preview to refresh the verification token and try again."
        } else {
            raw
        }
    }

    fun clearTutorChat() {
        viewModelScope.launch {
            repository.clearTutorMessages()
                .onSuccess { _uiState.update { it.copy(bannerMessage = "Kat AI chat cleared.") } }
        }
    }
}
