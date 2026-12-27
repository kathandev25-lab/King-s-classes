package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AiSettingsStore
import com.example.core.HapticFeedbackHelper
import com.example.core.PdfTextExtractor
import com.example.core.ReminderManager
import com.example.core.SoundEffectsHelper
import com.example.data.ActiveQuiz
import com.example.data.RewardRarity
import com.example.data.AvatarCosmetic
import com.example.data.BattleAnswerEntry
import com.example.data.ChestReward
import com.example.data.DailyActivity
import com.example.data.DateUtils
import com.example.data.DifficultyLevel
import com.example.data.DocumentStatus
import com.example.data.Flashcard
import com.example.data.FriendBattle
import com.example.data.Friendship
import com.example.data.GameCatalog
import com.example.data.LeaderboardEntry
import com.example.data.LeaderboardRewardTier
import com.example.data.QuestAiRepository
import com.example.data.QuestRepository
import com.example.data.WinnerCrateReward
import com.example.data.QuizMode
import com.example.data.QuizResultSummary
import com.example.data.QuizSessionRecord
import com.example.data.StudyDocument
import com.example.data.ThemeMode
import com.example.data.TopicMastery
import com.example.data.TutorMessage
import com.example.data.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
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
    data object LeaderboardCrate : QuestOverlay
    data object Tutor : QuestOverlay
    data object AvatarStudio : QuestOverlay
    data object Achievements : QuestOverlay
    data object Stats : QuestOverlay
    data object Leaderboard : QuestOverlay {
        var pendingTab: Int = 0
    }
    data object Flashcards : QuestOverlay
    data class FriendBattleOverlay(val battleId: String) : QuestOverlay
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
    val flashcards: List<Flashcard> = emptyList(),
    val friendships: List<Friendship> = emptyList(),
    val battles: List<FriendBattle> = emptyList(),
    val overlay: QuestOverlay = QuestOverlay.None,
    val isGeneratingQuiz: Boolean = false,
    val isGeneratingFlashcards: Boolean = false,
    val isCreatingBattle: Boolean = false,
    val generatingLabel: String = "",
    val isUploadingPdf: Boolean = false,
    val uploadStatusText: String = "",
    val isTutorStreaming: Boolean = false,
    val streamingTutorText: String = "",
    val isOpeningChest: Boolean = false,
    val chestReward: ChestReward? = null,
    val isOpeningWinnerCrate: Boolean = false,
    val winnerCrateReward: WinnerCrateReward? = null,
    val selectedTreeDocId: String = "",
    val bannerError: String? = null,
    val bannerMessage: String? = null,
    val recentQuestionPrompts: List<String> = emptyList(),
    val quizStartEpochMs: Long = 0L,
    val hasPersonalApiKey: Boolean = false,
    val personalApiKeyMasked: String = "",
    val isBuyingExtraCall: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val soundEffectsEnabled: Boolean = true,
    val reminderEnabled: Boolean = false,
    val battleAlertsEnabled: Boolean = true,
    val reminderHour: Int = 19,
    val reminderMinute: Int = 0,
    val popupBattleInvite: FriendBattle? = null
) {
    val myUid: String
        get() = profile.userId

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

    val unmasteredFlashcardsCount: Int
        get() = flashcards.count { !it.mastered }

    val acceptedFriends: List<Friendship>
        get() = friendships.filter { it.status == "ACCEPTED" }

    val incomingFriendRequests: List<Friendship>
        get() = friendships.filter { it.status == "PENDING" && it.recipientId == myUid }

    val pendingSentRequests: List<Friendship>
        get() = friendships.filter { it.status == "PENDING" && it.requesterId == myUid }

    val incomingBattleChallenges: List<FriendBattle>
        get() = battles.filter {
            (it.status == "LOBBY" || it.status == "CHALLENGED") && it.opponentId == myUid && !it.opponentReady
        }

    val activeBattles: List<FriendBattle>
        get() = battles.filter {
            it.status == "LOBBY" || it.status == "CHALLENGED" || it.status == "IN_PROGRESS"
        }

    val socialBadgeCount: Int
        get() = incomingFriendRequests.size + incomingBattleChallenges.size

    val currentWeekKey: String
        get() = DateUtils.currentWeekKey()

    val previousWeekKey: String
        get() = DateUtils.previousWeekKey()

    val myLeaderboardRank: Int?
        get() {
            val wk = currentWeekKey
            val sorted = leaderboard.sortedWith(
                compareByDescending<LeaderboardEntry> { it.effectiveWeeklyXp(wk) }
                    .thenByDescending { it.level }
                    .thenByDescending { it.currentStreak }
            )
            val idx = sorted.indexOfFirst { (it.userId.ifBlank { it.id }) == myUid }
            return if (idx >= 0) idx + 1 else null
        }

    val myWeeklyXp: Long
        get() {
            val wk = currentWeekKey
            val entry = leaderboard.firstOrNull { (it.userId.ifBlank { it.id }) == myUid }
            if (entry != null) return entry.effectiveWeeklyXp(wk)
            return if (profile.weeklyXpWeekKey == wk) profile.weeklyXp else 0L
        }

    val myLastWeekRank: Int?
        get() {
            val prevWk = previousWeekKey
            val sorted = leaderboard.sortedWith(
                compareByDescending<LeaderboardEntry> { it.finalXpForWeek(prevWk) }
                    .thenByDescending { it.level }
                    .thenByDescending { it.currentStreak }
            )
            val idx = sorted.indexOfFirst { (it.userId.ifBlank { it.id }) == myUid }
            return if (idx >= 0) idx + 1 else null
        }

    val myLastWeekXp: Long
        get() {
            val prevWk = previousWeekKey
            val entry = leaderboard.firstOrNull { (it.userId.ifBlank { it.id }) == myUid } ?: return 0L
            return entry.finalXpForWeek(prevWk)
        }

    val eligibleWinnerCrateTier: LeaderboardRewardTier?
        get() {
            val rank = myLastWeekRank ?: return null
            if (rank !in 1..3) return null
            if (myLastWeekXp <= 0L) return null
            if (profile.lastLeaderboardRewardWeek == previousWeekKey) return null
            return GameCatalog.leaderboardRewardForRank(rank)
        }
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
                personalApiKeyMasked = AiSettingsStore.maskedKeyLabel(key),
                hapticsEnabled = HapticFeedbackHelper.isEnabled(appContext),
                soundEffectsEnabled = SoundEffectsHelper.isEnabled(appContext),
                reminderEnabled = ReminderManager.isEnabled(appContext),
                battleAlertsEnabled = ReminderManager.isBattleAlertsEnabled(appContext),
                reminderHour = ReminderManager.getHour(appContext),
                reminderMinute = ReminderManager.getMinute(appContext)
            )
        }
    )
    val uiState: StateFlow<QuestUiState> = _uiState.asStateFlow()
    private val settlingBattleIds = mutableSetOf<String>()
    private val dismissedPopupBattleIds = mutableSetOf<String>()
    private var pendingBattleIdFromIntent: String? = null

    init {
        ReminderManager.ensureChannel(appContext)
        initializeAccount()
        observeAllStreams()
    }

    private fun refreshDailyReminderCopy() {
        val s = _uiState.value
        val today = DateUtils.todayKey()
        val dailyDone = s.profile.dailyQuestDate == today && s.profile.dailyQuestDone
        val dueTopics = s.dueForReviewTopics.size
        val dueCards = s.unmasteredFlashcardsCount
        val challenges = s.incomingBattleChallenges.size
        val streak = s.profile.currentStreak

        val title = when {
            challenges > 0 -> "$challenges Battle Challenge${if (challenges > 1) "s" else ""} Waiting!"
            !dailyDone -> "Today's King's Classes Quest is Ready"
            dueTopics > 0 -> "Time to Revive $dueTopics Study Topic${if (dueTopics > 1) "s" else ""}"
            dueCards > 0 -> "Review $dueCards Flashcard${if (dueCards > 1) "s" else ""} Today"
            else -> "Keep Your Study Momentum Going!"
        }
        val tasks = buildList {
            if (!dailyDone) add("Finish your Daily Quest to protect your ${streak}d streak")
            if (dueTopics > 0) add("revive $dueTopics weak topic${if (dueTopics > 1) "s" else ""}")
            if (dueCards > 0) add("flip $dueCards flashcard${if (dueCards > 1) "s" else ""}")
            if (challenges > 0) add("accept $challenges friend battle${if (challenges > 1) "s" else ""} (±50 XP)")
        }
        val body = if (tasks.isEmpty()) {
            "Great job today! Challenge a friend to a 5-question quiz battle or explore your Skill Tree."
        } else {
            "To do today: ${tasks.joinToString(", ")}."
        }
        ReminderManager.updateReminderContent(appContext, title, body)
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
                        refreshDailyReminderCopy()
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
                    refreshDailyReminderCopy()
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
        viewModelScope.launch {
            repository.observeFlashcards()
                .catch { e ->
                    val root = unwrapFirestoreError(e) ?: throw e
                    Log.e(VM_TAG, "Flashcards stream error", root)
                }
                .collect { list ->
                    _uiState.update { it.copy(flashcards = list) }
                    refreshDailyReminderCopy()
                }
        }
        viewModelScope.launch {
            repository.observeFriendships()
                .catch { e ->
                    val root = unwrapFirestoreError(e) ?: throw e
                    Log.e(VM_TAG, "Friendships stream error", root)
                }
                .collect { list ->
                    _uiState.update { it.copy(friendships = list) }
                }
        }
        viewModelScope.launch {
            repository.observeBattles()
                .catch { e ->
                    val root = unwrapFirestoreError(e) ?: throw e
                    Log.e(VM_TAG, "Battles stream error", root)
                }
                .collect { list ->
                    val uid = _uiState.value.myUid.ifBlank { Firebase.auth.currentUser?.uid.orEmpty() }
                    val incoming = if (uid.isBlank()) emptyList() else list.filter {
                        (it.status == "LOBBY" || it.status == "CHALLENGED") &&
                            it.opponentId == uid &&
                            !it.opponentReady
                    }

                    // Send high-priority Android notification for any new incoming battle challenge
                    if (_uiState.value.battleAlertsEnabled) {
                        incoming.forEach { battle ->
                            if (!ReminderManager.hasNotifiedBattle(appContext, battle.id)) {
                                ReminderManager.markBattleNotified(appContext, battle.id)
                                ReminderManager.showBattleInviteNotification(
                                    context = appContext,
                                    battleId = battle.id,
                                    challengerName = battle.challengerName.ifBlank { "A friend" },
                                    docTitle = battle.docTitle.ifBlank { "Study Deck" }
                                )
                                HapticFeedbackHelper.tap(appContext)
                            }
                        }
                    }

                    // Handle deep-link intent when user taps the battle notification
                    val targetIntentId = pendingBattleIdFromIntent
                    val openFromIntent = if (!targetIntentId.isNullOrBlank()) {
                        list.firstOrNull { it.id == targetIntentId && it.status != "DECLINED" }
                    } else null
                    if (openFromIntent != null) {
                        pendingBattleIdFromIntent = null
                        ReminderManager.cancelBattleNotification(appContext, openFromIntent.id)
                        dismissedPopupBattleIds.add(openFromIntent.id)
                    }

                    _uiState.update { cur ->
                        val activeBattleId = (cur.overlay as? QuestOverlay.FriendBattleOverlay)?.battleId
                        val nextPopup = incoming.firstOrNull {
                            it.id !in dismissedPopupBattleIds && it.id != activeBattleId
                        }
                        cur.copy(
                            battles = list,
                            popupBattleInvite = if (openFromIntent != null) null else nextPopup,
                            overlay = if (openFromIntent != null) {
                                QuestOverlay.FriendBattleOverlay(openFromIntent.id)
                            } else {
                                cur.overlay
                            }
                        )
                    }
                    refreshDailyReminderCopy()
                    settlePendingBattles(list)
                }
        }
    }

    private fun settlePendingBattles(battles: List<FriendBattle>) {
        val uid = _uiState.value.myUid.ifBlank { Firebase.auth.currentUser?.uid.orEmpty() }
        if (uid.isBlank()) return
        battles.filter { it.status == "COMPLETED" && !it.mySettled(uid) && it.id !in settlingBattleIds }
            .forEach { battle ->
                settlingBattleIds.add(battle.id)
                viewModelScope.launch {
                    val res = repository.settleCompletedBattle(battle, _uiState.value.profile)
                    res.onSuccess { delta ->
                        if (delta > 0L) {
                            HapticFeedbackHelper.bossVictory(appContext)
                            SoundEffectsHelper.playLevelUp(appContext)
                            _uiState.update {
                                it.copy(bannerMessage = "Battle Won vs ${battle.rivalName(uid)}! +$delta XP")
                            }
                        } else if (delta < 0L) {
                            HapticFeedbackHelper.error(appContext)
                            _uiState.update {
                                it.copy(bannerMessage = "Battle Lost vs ${battle.rivalName(uid)} (${delta} XP)")
                            }
                        } else if (battle.winnerId == "DRAW") {
                            _uiState.update {
                                it.copy(bannerMessage = "Battle Draw vs ${battle.rivalName(uid)} (0 XP)")
                            }
                        }
                    }.onFailure {
                        settlingBattleIds.remove(battle.id)
                    }
                }
            }
    }

    // --- Navigation & Feedback ---

    fun openOverlay(overlay: QuestOverlay) {
        HapticFeedbackHelper.tap(appContext)
        _uiState.update { it.copy(overlay = overlay) }
    }

    fun openLeaderboardTab(tabIndex: Int) {
        HapticFeedbackHelper.tap(appContext)
        QuestOverlay.Leaderboard.pendingTab = tabIndex
        _uiState.update { it.copy(overlay = QuestOverlay.Leaderboard) }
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

            val statusLabel = when {
                extracted.rawPdfBytes != null -> "Reading full PDF directly with Gemini..."
                extracted.needsAiExtraction && extracted.samplePageBitmaps.isNotEmpty() ->
                    "Scanned or complex PDF detected — running AI Vision OCR..."
                else -> "Analyzing chapters & topics with Gemini..."
            }
            _uiState.update { it.copy(uploadStatusText = statusLabel) }

            val analysisRes = aiRepository.analyzeDocument(
                title = extracted.title,
                extractedText = extracted.extractedText,
                pdfBytes = extracted.rawPdfBytes,
                isLocalTextUnreadable = extracted.isTextUnreadable,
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

            val ocrWords = if (analysis.ocrText.isBlank()) 0 else analysis.ocrText.split(Regex("\\s+")).size
            val finalText = when {
                // When Gemini read the real PDF/pages directly, prefer its clean transcription over naive
                // stream-parser text (which often drops tables or emits CIDFont gibberish).
                (extracted.rawPdfBytes != null || extracted.needsAiExtraction) && ocrWords >= 25 -> analysis.ocrText
                !extracted.isTextUnreadable && extracted.extractedText.isNotBlank() && analysis.ocrText.isNotBlank() ->
                    if (ocrWords >= extracted.wordCount / 2) analysis.ocrText else "${extracted.extractedText}\n\n${analysis.ocrText}"
                !extracted.isTextUnreadable && extracted.extractedText.isNotBlank() -> extracted.extractedText
                analysis.ocrText.isNotBlank() -> analysis.ocrText
                else -> ""
            }.trim()

            val finalWords = if (finalText.isBlank()) 0 else finalText.split(Regex("\\s+")).size
            if (finalWords < 20 || !PdfTextExtractor.isReadableText(finalText) || analysis.topics.isEmpty()) {
                _uiState.update {
                    it.copy(
                        isUploadingPdf = false,
                        uploadStatusText = "",
                        bannerError = "Could not read enough clear text from \"${extracted.title}\". Please try a clearer or smaller PDF (under 15 MB)."
                    )
                }
                return@launch
            }
            val finalStatus = if (extracted.needsAiExtraction && analysis.ocrText.isNotBlank()) {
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
                        QuizMode.PRACTICE -> "Crafting $count exam-oriented PDF questions..."
                    },
                    bannerError = null
                )
            }

            val docTopicSet = docs.flatMap { it.detectedTopics + it.selectedTopics }
                .map { it.trim().lowercase() }
                .toSet()
            val scopedWeakTopics = state.weakTopics
                .map { it.topicName }
                .filter { topic ->
                    val lower = topic.trim().lowercase()
                    targetDocId.isBlank() || lower in docTopicSet || docTopicSet.any { it.contains(lower) || lower.contains(it) }
                }
                .take(5)

            val qRes = aiRepository.generateQuizQuestions(
                mode = mode,
                difficulty = difficulty,
                questionCount = count,
                documents = docs,
                selectedTopics = topics,
                weakTopics = scopedWeakTopics,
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
                when {
                    summary.bossDefeated -> {
                        HapticFeedbackHelper.bossVictory(appContext)
                        SoundEffectsHelper.playBossVictory(appContext)
                    }
                    summary.dailyChestUnlocked -> {
                        HapticFeedbackHelper.dailyReward(appContext)
                        SoundEffectsHelper.playDailyReward(appContext, RewardRarity.RARE)
                    }
                    summary.newLevel > summary.previousLevel -> {
                        HapticFeedbackHelper.dailyReward(appContext)
                        SoundEffectsHelper.playLevelUp(appContext)
                    }
                    summary.totalQuestions > 0 && summary.correctCount * 100 / summary.totalQuestions >= 70 -> {
                        HapticFeedbackHelper.success(appContext)
                    }
                }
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
                HapticFeedbackHelper.dailyReward(appContext)
                SoundEffectsHelper.playDailyReward(appContext, reward.rarity)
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

    fun openLeaderboardWinnerCrate() {
        val state = _uiState.value
        if (state.isOpeningWinnerCrate) return
        val rank = state.myLastWeekRank
        if (rank == null || rank !in 1..3 || state.myLastWeekXp <= 0L) {
            _uiState.update {
                it.copy(bannerError = "Finish Top 3 after the week ends to unlock a Winner Crate!")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isOpeningWinnerCrate = true, bannerError = null) }
            val res = repository.claimLeaderboardWinnerCrate(rank, state.profile)
            res.onSuccess { reward ->
                val isHighRarity = reward.rarity == RewardRarity.LEGENDARY || reward.rarity == RewardRarity.EPIC
                HapticFeedbackHelper.crateOpen(appContext, highRarity = isHighRarity)
                SoundEffectsHelper.playCrateOpen(appContext, reward.rarity)
                _uiState.update {
                    it.copy(
                        isOpeningWinnerCrate = false,
                        winnerCrateReward = reward,
                        overlay = QuestOverlay.LeaderboardCrate
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isOpeningWinnerCrate = false,
                        bannerError = err.localizedMessage ?: "Could not open Winner Crate."
                    )
                }
            }
        }
    }

    fun openWinnerCrateOverlay() {
        _uiState.update {
            it.copy(
                winnerCrateReward = null,
                overlay = QuestOverlay.LeaderboardCrate
            )
        }
    }

    // --- Avatar Cosmetics ---

    fun saveAvatarLoadout(
        gender: String,
        skin: String,
        hair: String,
        outfit: String,
        accessory: String,
        background: String
    ) {
        viewModelScope.launch {
            repository.saveAvatarLoadout(gender, skin, hair, outfit, accessory, background, _uiState.value.profile)
                .onSuccess {
                    HapticFeedbackHelper.tap(appContext)
                    _uiState.update { it.copy(bannerMessage = "Avatar appearance saved!") }
                }
                .onFailure { e -> _uiState.update { it.copy(bannerError = e.localizedMessage) } }
        }
    }

    fun purchaseCosmetic(item: AvatarCosmetic) {
        viewModelScope.launch {
            repository.purchaseCosmetic(item, _uiState.value.profile)
                .onSuccess {
                    HapticFeedbackHelper.success(appContext)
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
                    HapticFeedbackHelper.success(appContext)
                    _uiState.update {
                        it.copy(bannerMessage = "Master Mode active! Unlimited AI, 500 hearts/day & 10,000,000 coins unlocked.")
                    }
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
                    HapticFeedbackHelper.tap(appContext)
                    _uiState.update {
                        it.copy(bannerMessage = "Master Mode turned off. Your normal hearts and coins are restored!")
                    }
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
            "$raw Check App Check registration in Firebase Console, or add your personal Gemini API key in Settings → AI Access & Quota."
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

    // --- Flashcards ---

    fun generateFlashcards(docId: String, count: Int = 8) {
        val state = _uiState.value
        if (state.isGeneratingFlashcards) return
        val docs = if (docId.isNotBlank()) state.documents.filter { it.id == docId } else state.documents
        val topics = docs.flatMap { it.selectedTopics }.distinct().take(12)
        if (docs.isEmpty()) {
            _uiState.update { it.copy(bannerError = "Upload a study PDF in Library first to generate flashcards!") }
            return
        }
        if (!checkQuotaOrNotify()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingFlashcards = true, bannerError = null) }
            val aiRes = aiRepository.generateFlashcards(docs, topics, count)
            aiRes.onSuccess { cards ->
                recordQuotaUsageIfNeeded()
                repository.saveFlashcards(cards)
                    .onSuccess { savedCount ->
                        HapticFeedbackHelper.success(appContext)
                        _uiState.update {
                            it.copy(
                                isGeneratingFlashcards = false,
                                bannerMessage = "Created $savedCount exam flashcards!"
                            )
                        }
                    }
                    .onFailure { err ->
                        _uiState.update {
                            it.copy(isGeneratingFlashcards = false, bannerError = err.localizedMessage)
                        }
                    }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isGeneratingFlashcards = false,
                        bannerError = formatAiError(err, "Failed to generate flashcards.")
                    )
                }
            }
        }
    }

    fun markFlashcard(card: Flashcard, mastered: Boolean) {
        if (mastered) HapticFeedbackHelper.success(appContext) else HapticFeedbackHelper.tap(appContext)
        viewModelScope.launch {
            repository.updateFlashcardMastery(card.id, mastered, card.reviewCount + 1L)
                .onFailure { err -> _uiState.update { it.copy(bannerError = err.localizedMessage) } }
        }
    }

    fun deleteFlashcard(cardId: String) {
        HapticFeedbackHelper.tap(appContext)
        viewModelScope.launch {
            repository.deleteFlashcard(cardId)
                .onFailure { err -> _uiState.update { it.copy(bannerError = err.localizedMessage) } }
        }
    }

    // --- Friends ---

    fun sendFriendRequest(entry: LeaderboardEntry) {
        HapticFeedbackHelper.tap(appContext)
        viewModelScope.launch {
            repository.sendFriendRequest(_uiState.value.profile, entry)
                .onSuccess {
                    HapticFeedbackHelper.success(appContext)
                    _uiState.update { it.copy(bannerMessage = "Friend request sent to ${entry.displayName}!") }
                }
                .onFailure { err -> _uiState.update { it.copy(bannerError = err.localizedMessage) } }
        }
    }

    fun acceptFriendRequest(friendship: Friendship) {
        viewModelScope.launch {
            repository.acceptFriendRequest(friendship.id)
                .onSuccess {
                    HapticFeedbackHelper.success(appContext)
                    _uiState.update { it.copy(bannerMessage = "You and ${friendship.requesterName} are now friends!") }
                }
                .onFailure { err -> _uiState.update { it.copy(bannerError = err.localizedMessage) } }
        }
    }

    fun removeFriendship(friendship: Friendship) {
        HapticFeedbackHelper.tap(appContext)
        viewModelScope.launch {
            repository.removeFriendship(friendship.id)
                .onSuccess { _uiState.update { it.copy(bannerMessage = "Friend connection removed.") } }
                .onFailure { err -> _uiState.update { it.copy(bannerError = err.localizedMessage) } }
        }
    }

    // --- 1v1 Timed Friend Battles (5 Qs · ±50 XP) ---

    fun challengeFriendToBattle(
        friendUid: String,
        friendName: String,
        friendGender: String = "BOY",
        friendOutfit: String,
        friendAccessory: String,
        friendBackground: String,
        docId: String = ""
    ) {
        val state = _uiState.value
        if (state.isCreatingBattle) return
        val docs = if (docId.isNotBlank()) state.documents.filter { it.id == docId } else state.documents
        if (docs.isEmpty()) {
            _uiState.update {
                it.copy(bannerError = "Upload a study PDF in Library first to challenge $friendName to a battle!")
            }
            return
        }
        if (!checkQuotaOrNotify()) return
        val docLabel = if (docId.isNotBlank()) docs.firstOrNull()?.title.orEmpty() else "Mixed Study Deck"
        viewModelScope.launch {
            _uiState.update { it.copy(isCreatingBattle = true, bannerError = null) }
            val selectedTopics = docs.flatMap { it.selectedTopics }.distinct().take(10)
            val qRes = aiRepository.generateBattleQuestions(
                documents = docs,
                selectedTopics = selectedTopics
            )
            qRes.onSuccess { questions ->
                recordQuotaUsageIfNeeded()
                val studyGuide = aiRepository.generateBattleStudyGuide(
                    documents = docs,
                    selectedTopics = selectedTopics
                ).getOrDefault("")
                repository.createBattleChallenge(
                    myProfile = state.profile,
                    friendUid = friendUid,
                    friendName = friendName,
                    friendGender = friendGender,
                    friendOutfit = friendOutfit,
                    friendAccessory = friendAccessory,
                    friendBackground = friendBackground,
                    docTitle = docLabel,
                    studyDocId = docId,
                    studyGuide = studyGuide,
                    questions = questions
                ).onSuccess { battleId ->
                    HapticFeedbackHelper.success(appContext)
                    _uiState.update {
                        it.copy(
                            isCreatingBattle = false,
                            bannerMessage = "Battle lobby created! Learn with Kat AI or skip & ready up.",
                            overlay = QuestOverlay.FriendBattleOverlay(battleId)
                        )
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isCreatingBattle = false,
                            bannerError = err.localizedMessage ?: "Could not create battle."
                        )
                    }
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isCreatingBattle = false,
                        bannerError = formatAiError(err, "Could not prepare 5 battle questions.")
                    )
                }
            }
        }
    }

    fun generateBattleGuideIfMissing(battle: FriendBattle, onDone: (Boolean) -> Unit) {
        val state = _uiState.value
        val docs = if (battle.studyDocId.isNotBlank()) {
            state.documents.filter { it.id == battle.studyDocId }
        } else state.documents
        val topics = if (docs.isNotEmpty()) {
            docs.flatMap { it.selectedTopics }.distinct().take(10)
        } else {
            battle.parsedQuestions().map { it.topic }.distinct()
        }
        viewModelScope.launch {
            val res = aiRepository.generateBattleStudyGuide(docs, topics)
            res.onSuccess { guide ->
                repository.saveBattleStudyGuide(battle.id, guide)
                onDone(true)
            }.onFailure { err ->
                _uiState.update { it.copy(bannerError = formatAiError(err, "Could not load Kat AI guide.")) }
                onDone(false)
            }
        }
    }

    fun askKatAiAboutBattle(
        battle: FriendBattle,
        question: String,
        onResult: (Result<String>) -> Unit
    ) {
        val clean = question.trim()
        if (clean.isBlank()) return
        val localDoc = if (battle.studyDocId.isNotBlank()) {
            _uiState.value.documents.firstOrNull { it.id == battle.studyDocId }
        } else null
        val contextDocs = if (localDoc != null) {
            listOf(localDoc)
        } else if (battle.studyGuide.isNotBlank()) {
            listOf(
                StudyDocument(
                    id = "battle_guide_${battle.id}",
                    title = battle.docTitle.ifBlank { "Battle Study Notes" },
                    extractedText = battle.studyGuide
                )
            )
        } else {
            emptyList()
        }
        viewModelScope.launch {
            val res = aiRepository.streamTutorReply(
                userMessage = clean,
                historyMessages = emptyList(),
                contextDocs = contextDocs,
                onChunk = {}
            )
            onResult(res)
        }
    }

    fun setBattleStudyChoice(battleId: String, choice: String) {
        HapticFeedbackHelper.tap(appContext)
        viewModelScope.launch {
            repository.setBattleStudyChoice(battleId, choice)
        }
    }

    fun setBattleReady(battleId: String, ready: Boolean, studyChoice: String) {
        HapticFeedbackHelper.tap(appContext)
        viewModelScope.launch {
            repository.setBattleReady(battleId, ready, studyChoice)
                .onSuccess { bothStarted ->
                    if (bothStarted) {
                        HapticFeedbackHelper.success(appContext)
                        _uiState.update { it.copy(bannerMessage = "Both players ready — battle started!") }
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(bannerError = err.localizedMessage) }
                }
        }
    }

    fun handleNotificationBattleIntent(battleId: String?) {
        val clean = battleId?.trim().orEmpty()
        if (clean.isBlank()) return
        val existing = _uiState.value.battles.firstOrNull { it.id == clean && it.status != "DECLINED" }
        if (existing != null) {
            ReminderManager.cancelBattleNotification(appContext, existing.id)
            dismissedPopupBattleIds.add(existing.id)
            _uiState.update {
                it.copy(
                    popupBattleInvite = null,
                    overlay = QuestOverlay.FriendBattleOverlay(existing.id)
                )
            }
        } else {
            pendingBattleIdFromIntent = clean
        }
    }

    fun dismissBattlePopup(battleId: String) {
        dismissedPopupBattleIds.add(battleId)
        _uiState.update { cur ->
            cur.copy(popupBattleInvite = if (cur.popupBattleInvite?.id == battleId) null else cur.popupBattleInvite)
        }
    }

    fun setBattleAlertsEnabled(enabled: Boolean) {
        ReminderManager.setBattleAlertsEnabled(appContext, enabled)
        _uiState.update {
            it.copy(
                battleAlertsEnabled = enabled,
                bannerMessage = if (enabled) "Battle challenge alerts turned on." else "Battle challenge alerts turned off."
            )
        }
        HapticFeedbackHelper.tap(appContext)
    }

    fun acceptAndOpenBattle(battle: FriendBattle) {
        HapticFeedbackHelper.tap(appContext)
        ReminderManager.cancelBattleNotification(appContext, battle.id)
        dismissedPopupBattleIds.add(battle.id)
        _uiState.update {
            it.copy(
                popupBattleInvite = null,
                overlay = QuestOverlay.FriendBattleOverlay(battle.id)
            )
        }
    }

    fun declineBattle(battle: FriendBattle) {
        HapticFeedbackHelper.tap(appContext)
        ReminderManager.cancelBattleNotification(appContext, battle.id)
        dismissedPopupBattleIds.add(battle.id)
        _uiState.update { cur ->
            cur.copy(popupBattleInvite = if (cur.popupBattleInvite?.id == battle.id) null else cur.popupBattleInvite)
        }
        viewModelScope.launch {
            repository.declineBattle(battle.id)
                .onSuccess { _uiState.update { it.copy(bannerMessage = "Battle declined.") } }
                .onFailure { err -> _uiState.update { it.copy(bannerError = err.localizedMessage) } }
        }
    }

    fun submitBattleAnswers(battleId: String, answers: List<BattleAnswerEntry>) {
        viewModelScope.launch {
            repository.submitBattleResult(battleId, answers)
                .onSuccess {
                    HapticFeedbackHelper.success(appContext)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(bannerError = err.localizedMessage ?: "Could not submit battle results.") }
                }
        }
    }

    // --- Device Reminders & Haptics ---

    fun setHapticsEnabled(enabled: Boolean) {
        HapticFeedbackHelper.setEnabled(appContext, enabled)
        _uiState.update { it.copy(hapticsEnabled = enabled) }
        if (enabled) HapticFeedbackHelper.tap(appContext)
    }

    fun setSoundEffectsEnabled(enabled: Boolean) {
        SoundEffectsHelper.setEnabled(appContext, enabled)
        _uiState.update { it.copy(soundEffectsEnabled = enabled) }
        if (enabled) SoundEffectsHelper.playPreviewChime(appContext)
    }

    fun setDailyReminder(enabled: Boolean, hour: Int = _uiState.value.reminderHour, minute: Int = _uiState.value.reminderMinute) {
        refreshDailyReminderCopy()
        ReminderManager.setReminder(appContext, enabled, hour, minute)
        _uiState.update {
            it.copy(
                reminderEnabled = enabled,
                reminderHour = hour.coerceIn(0, 23),
                reminderMinute = minute.coerceIn(0, 59),
                bannerMessage = if (enabled) {
                    "Daily reminder set for ${ReminderManager.formatTime(hour, minute)}."
                } else {
                    "Daily reminders turned off."
                }
            )
        }
        HapticFeedbackHelper.tap(appContext)
    }

    fun sendTestReminder() {
        refreshDailyReminderCopy()
        ReminderManager.showReminderNotification(appContext)
        HapticFeedbackHelper.tap(appContext)
        _uiState.update { it.copy(bannerMessage = "Test notification sent!") }
    }
}
