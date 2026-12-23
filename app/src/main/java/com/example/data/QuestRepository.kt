package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import java.util.UUID
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class QuestRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing King's Classes data.")
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    // --- Real-Time Flows (using ESTIMATE server timestamps & safe error unwrapping) ---

    fun observeProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            userDoc(uid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeDocuments(): Flow<List<StudyDocument>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/documents"
        emitAll(
            userDoc(uid).collection("documents")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StudyDocument::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeTopicMasteries(): Flow<List<TopicMastery>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/topicMastery"
        emitAll(
            userDoc(uid).collection("topicMastery")
                .snapshots()
                .map { snap ->
                    snap.toObjects(TopicMastery::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeQuizHistory(): Flow<List<QuizSessionRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/quizSessions"
        emitAll(
            userDoc(uid).collection("quizSessions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(40)
                .snapshots()
                .map { snap ->
                    snap.toObjects(QuizSessionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeWeeklyActivity(): Flow<List<DailyActivity>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/weeklyActivity"
        emitAll(
            userDoc(uid).collection("weeklyActivity")
                .orderBy("dateKey", Query.Direction.DESCENDING)
                .limit(35)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DailyActivity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeTutorMessages(): Flow<List<TutorMessage>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/tutorMessages"
        emitAll(
            userDoc(uid).collection("tutorMessages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limit(60)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TutorMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeLeaderboard(): Flow<List<LeaderboardEntry>> = flow {
        val uid = requireUserId()
        val path = "leaderboard"
        emitAll(
            db.collection("leaderboard")
                .orderBy("weeklyXp", Query.Direction.DESCENDING)
                .limit(25)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    private fun logStreamError(error: Throwable, op: OperationType, path: String, uid: String) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) return
        val ex = fsError ?: (error as? Exception)
        if (ex != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(ex, op, path)
        }
    }

    // --- Profile Initialization & Heart Regeneration ---

    suspend fun ensureProfileInitialized(displayName: String, photoUrl: String): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val snap = ref.get().await()
            val today = DateUtils.todayKey()
            if (!snap.exists()) {
                val safeName = displayName.trim().take(60).ifBlank { "Quest Learner" }
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "photoUrl" to photoUrl.take(500),
                    "totalXp" to 0L,
                    "level" to 1L,
                    "coins" to 60L,
                    "currentStreak" to 0L,
                    "longestStreak" to 0L,
                    "lastStudyDate" to "",
                    "hearts" to GameCatalog.MAX_HEARTS,
                    "lastHeartRefillAt" to FieldValue.serverTimestamp(),
                    "dailyQuestDate" to today,
                    "dailyQuestDone" to false,
                    "dailyChestClaimedDate" to "",
                    "dailyQuestionCount" to 5L,
                    "difficultyPref" to DifficultyLevel.MEDIUM.name,
                    "darkModePref" to ThemeMode.SYSTEM.name,
                    "profilePublic" to true,
                    "aiCallsToday" to 0L,
                    "aiCallsDateKey" to DateUtils.todayPacificKey(),
                    "extraCallPurchasedDateKey" to "",
                    "isMasterMode" to false,
                    "totalQuizzesCompleted" to 0L,
                    "totalQuestionsAnswered" to 0L,
                    "totalCorrectAnswers" to 0L,
                    "totalLearningSeconds" to 0L,
                    "bossesDefeated" to 0L,
                    "unlockedAchievements" to emptyList<String>(),
                    "equippedSkin" to "skin_warm",
                    "equippedHair" to "hair_scout",
                    "equippedOutfit" to "outfit_emerald",
                    "equippedAccessory" to "acc_none",
                    "equippedBackground" to "bg_twilight",
                    "ownedCosmetics" to UserProfile().ownedCosmetics,
                    "streakHistory" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
                runCatching {
                    syncLeaderboardEntry(
                        uid = uid,
                        displayName = safeName,
                        weeklyXp = 0L,
                        level = 1L,
                        streak = 0L,
                        outfit = "outfit_emerald",
                        accessory = "acc_none",
                        background = "bg_twilight"
                    )
                }
            } else {
                // Regenerate hearts lazily based on elapsed 30-min intervals and refresh daily quest flag
                val profile = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (profile != null) {
                    val updates = mutableMapOf<String, Any>()
                    if (profile.hearts < GameCatalog.MAX_HEARTS) {
                        val lastMs = profile.lastHeartRefillAt?.toDate()?.time ?: System.currentTimeMillis()
                        val elapsedMin = (System.currentTimeMillis() - lastMs) / 60_000L
                        val gained = (elapsedMin / GameCatalog.HEART_REFILL_MINUTES)
                        if (gained > 0L) {
                            updates["hearts"] = minOf(GameCatalog.MAX_HEARTS, profile.hearts + gained)
                            updates["lastHeartRefillAt"] = FieldValue.serverTimestamp()
                        }
                    }
                    if (profile.dailyQuestDate != today) {
                        updates["dailyQuestDate"] = today
                        updates["dailyQuestDone"] = false
                    }
                    // Check if streak lapsed beyond yesterday
                    if (profile.lastStudyDate.isNotBlank() &&
                        profile.lastStudyDate != today &&
                        !DateUtils.isYesterday(profile.lastStudyDate, today) &&
                        profile.currentStreak > 0L
                    ) {
                        updates["currentStreak"] = 0L
                    }
                    if (updates.isNotEmpty()) {
                        updates["updatedAt"] = FieldValue.serverTimestamp()
                        ref.update(updates).await()
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfilePreferences(
        displayName: String? = null,
        difficultyPref: DifficultyLevel? = null,
        dailyQuestionCount: Long? = null,
        themeMode: ThemeMode? = null,
        profilePublic: Boolean? = null,
        currentProfile: UserProfile? = null
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (displayName != null) updates["displayName"] = displayName.trim().take(60).ifBlank { "Learner" }
            if (difficultyPref != null) updates["difficultyPref"] = difficultyPref.name
            if (dailyQuestionCount != null) updates["dailyQuestionCount"] = dailyQuestionCount.coerceIn(3L, 20L)
            if (themeMode != null) updates["darkModePref"] = themeMode.name
            if (profilePublic != null) updates["profilePublic"] = profilePublic
            ref.update(updates).await()

            if (profilePublic == false) {
                runCatching { db.collection("leaderboard").document(uid).delete().await() }
            } else if ((profilePublic == true || currentProfile?.profilePublic == true) && currentProfile != null) {
                syncLeaderboardEntry(
                    uid = uid,
                    displayName = (displayName ?: currentProfile.displayName).trim().take(60).ifBlank { "Learner" },
                    weeklyXp = currentProfile.totalXp,
                    level = currentProfile.level,
                    streak = currentProfile.currentStreak,
                    outfit = currentProfile.equippedOutfit,
                    accessory = currentProfile.equippedAccessory,
                    background = currentProfile.equippedBackground
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun syncLeaderboardEntry(
        uid: String,
        displayName: String,
        weeklyXp: Long,
        level: Long,
        streak: Long,
        outfit: String,
        accessory: String,
        background: String
    ) {
        val lbRef = db.collection("leaderboard").document(uid)
        val payload = mapOf(
            "userId" to uid,
            "displayName" to displayName.trim().take(60).ifBlank { "Learner" },
            "weeklyXp" to weeklyXp.coerceAtLeast(0L),
            "level" to level.coerceIn(1L, 200L),
            "currentStreak" to streak.coerceAtLeast(0L),
            "equippedOutfit" to outfit.take(40),
            "equippedAccessory" to accessory.take(40),
            "equippedBackground" to background.take(40),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        lbRef.set(payload).await()
    }

    suspend fun consumeHeart(): Result<Long> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val snap = ref.get().await()
            val cur = snap.getLong("hearts") ?: GameCatalog.MAX_HEARTS
            val next = maxOf(0L, cur - 1L)
            val updates = mutableMapOf<String, Any>(
                "hearts" to next,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cur == GameCatalog.MAX_HEARTS) {
                updates["lastHeartRefillAt"] = FieldValue.serverTimestamp()
            }
            ref.update(updates).await()
            Result.success(next)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Documents & Topics ---

    suspend fun saveDocument(
        docId: String,
        title: String,
        fileName: String,
        collectionName: String,
        pageCount: Int,
        wordCount: Int,
        status: DocumentStatus,
        extractedText: String,
        summary: String,
        chapters: List<String>,
        detectedTopics: List<String>,
        selectedTopics: List<String>
    ): Result<String> {
        var path = "users/unknown/documents"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("documents").document(docId)
            path = ref.path
            val safeTopics = detectedTopics.map { it.trim().take(100) }.filter { it.isNotBlank() }.distinct().take(40)
            val safeSelected = selectedTopics.map { it.trim().take(100) }.filter { it.isNotBlank() }.distinct().take(40)
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().take(120).ifBlank { "Study Document" },
                "fileName" to fileName.trim().take(180).ifBlank { "document.pdf" },
                "collectionName" to collectionName.trim().take(80).ifBlank { "General" },
                "pageCount" to pageCount.coerceIn(0, 2000).toLong(),
                "wordCount" to wordCount.coerceIn(0, 500000).toLong(),
                "status" to status.name,
                "extractedText" to extractedText.take(180_000),
                "summary" to summary.take(3900),
                "chapters" to chapters.map { it.trim().take(100) }.filter { it.isNotBlank() }.take(30),
                "detectedTopics" to safeTopics,
                "selectedTopics" to safeSelected,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()

            // Seed topicMastery nodes for skill tree
            safeSelected.forEachIndexed { idx, topic ->
                val nodeId = toSafeFirestoreId("${docId}_$topic")
                val nodeRef = userDoc(uid).collection("topicMastery").document(nodeId)
                val chapter = chapters.getOrNull(idx % maxOf(1, chapters.size)) ?: "Core Concepts"
                val nodeSnap = nodeRef.get().await()
                if (!nodeSnap.exists()) {
                    nodeRef.set(
                        mapOf(
                            "userId" to uid,
                            "documentId" to docId,
                            "topicName" to topic,
                            "chapterName" to chapter.take(100),
                            "stage" to TopicStage.NOT_STARTED.name,
                            "masteryPercent" to 0L,
                            "attempts" to 0L,
                            "correctCount" to 0L,
                            "consecutiveCorrect" to 0L,
                            "repetitionStep" to 0L,
                            "nextReviewEpochMs" to 0L,
                            "bossDefeated" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun renameDocument(docId: String, newTitle: String, newCollection: String): Result<Unit> {
        var path = "users/unknown/documents/$docId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("documents").document(docId)
            path = ref.path
            ref.update(
                mapOf(
                    "title" to newTitle.trim().take(120).ifBlank { "Study Document" },
                    "collectionName" to newCollection.trim().take(80).ifBlank { "General" },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDocumentTopics(
        docId: String,
        detectedTopics: List<String>,
        selectedTopics: List<String>,
        chapters: List<String>
    ): Result<Unit> {
        var path = "users/unknown/documents/$docId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("documents").document(docId)
            path = ref.path
            val safeDetected = detectedTopics.map { it.trim().take(100) }.filter { it.isNotBlank() }.distinct().take(40)
            val safeSelected = selectedTopics.map { it.trim().take(100) }.filter { it.isNotBlank() }.distinct().take(40)
            ref.update(
                mapOf(
                    "detectedTopics" to safeDetected,
                    "selectedTopics" to safeSelected,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            safeSelected.forEachIndexed { idx, topic ->
                val nodeId = toSafeFirestoreId("${docId}_$topic")
                val nodeRef = userDoc(uid).collection("topicMastery").document(nodeId)
                if (!nodeRef.get().await().exists()) {
                    val chapter = chapters.getOrNull(idx % maxOf(1, chapters.size)) ?: "Core Concepts"
                    nodeRef.set(
                        mapOf(
                            "userId" to uid,
                            "documentId" to docId,
                            "topicName" to topic,
                            "chapterName" to chapter.take(100),
                            "stage" to TopicStage.NOT_STARTED.name,
                            "masteryPercent" to 0L,
                            "attempts" to 0L,
                            "correctCount" to 0L,
                            "consecutiveCorrect" to 0L,
                            "repetitionStep" to 0L,
                            "nextReviewEpochMs" to 0L,
                            "bossDefeated" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDocument(docId: String): Result<Unit> {
        var path = "users/unknown/documents/$docId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("documents").document(docId)
            path = ref.path
            // Delete associated mastery nodes cleanly
            val nodes = userDoc(uid).collection("topicMastery")
                .whereEqualTo("documentId", docId)
                .get()
                .await()
            val batch = db.batch()
            nodes.documents.forEach { batch.delete(it.reference) }
            batch.delete(ref)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Quiz Completion, Anti-Duplicate XP, Streaks, SM-2 Spaced Repetition & Achievements ---

    suspend fun completeQuizSession(
        quiz: ActiveQuiz,
        correctByQuestionId: Map<String, Boolean>,
        durationSeconds: Long,
        currentProfile: UserProfile,
        existingDocsCount: Int,
        existingTopics: List<TopicMastery>
    ): Result<QuizResultSummary> {
        var path = "users/unknown/quizSessions"
        return try {
            val uid = requireUserId()
            val sessionRef = userDoc(uid).collection("quizSessions").document(quiz.sessionId)
            val txRef = userDoc(uid).collection("xpTransactions").document("quiz_${quiz.sessionId}")
            path = sessionRef.path

            // Anti-duplicate reward claim check
            if (txRef.get().await().exists()) {
                return Result.failure(IllegalStateException("Rewards for this quiz have already been claimed."))
            }

            val total = quiz.questions.size
            val correctCount = quiz.questions.count { correctByQuestionId[it.id] == true }
            val perfect = correctCount == total && total > 0
            val bossDefeated = quiz.mode == QuizMode.BOSS_BATTLE && total > 0 && correctCount * 100 / total >= 70

            val answerXp = correctCount * 10L
            val modeBonus = when (quiz.mode) {
                QuizMode.DAILY_QUEST -> 50L
                QuizMode.BOSS_BATTLE -> if (bossDefeated) 150L else 25L
                QuizMode.MEMORY_REVIVAL -> 20L
                QuizMode.PRACTICE -> 25L
            }
            val perfectBonus = if (perfect) 20L else 0L
            val xpEarned = ((answerXp + modeBonus + perfectBonus) * quiz.difficulty.xpMultiplier).toLong()
                .coerceIn(10L, 1800L)
            val coinsEarned = (correctCount * 3L + if (bossDefeated) 50L else 0L + if (perfect) 15L else 0L)

            // Topic performance breakdown
            val topicStats = quiz.questions.groupBy { it.topic }
            val strongTopics = mutableListOf<String>()
            val weakTopics = mutableListOf<String>()
            topicStats.forEach { (topic, qs) ->
                val ok = qs.count { correctByQuestionId[it.id] == true }
                val ratio = ok.toFloat() / qs.size.toFloat()
                if (ratio >= 0.7f) strongTopics.add(topic) else weakTopics.add(topic)
            }

            val today = DateUtils.todayKey()
            val prevXp = currentProfile.totalXp
            val newXp = prevXp + xpEarned
            val prevLevel = GameCatalog.computeLevel(prevXp)
            val newLevel = GameCatalog.computeLevel(newXp)

            // Streak calculation in local timezone
            var newStreak = currentProfile.currentStreak
            val streakHistory = currentProfile.streakHistory.toMutableList()
            if (currentProfile.lastStudyDate != today) {
                newStreak = if (DateUtils.isYesterday(currentProfile.lastStudyDate, today)) {
                    currentProfile.currentStreak + 1L
                } else {
                    1L
                }
                if (today !in streakHistory) {
                    streakHistory.add(today)
                }
            }
            val trimmedHistory = streakHistory.takeLast(365)
            val newLongest = maxOf(currentProfile.longestStreak, newStreak)
            val milestoneHit = if (currentProfile.lastStudyDate != today) {
                GameCatalog.STREAK_MILESTONES.firstOrNull { it.days == newStreak }
            } else null

            val totalQuizzes = currentProfile.totalQuizzesCompleted + 1L
            val totalQ = currentProfile.totalQuestionsAnswered + total.toLong()
            val totalCorrect = currentProfile.totalCorrectAnswers + correctCount.toLong()
            val totalSec = currentProfile.totalLearningSeconds + durationSeconds.coerceAtLeast(10L)
            val totalBosses = currentProfile.bossesDefeated + if (bossDefeated) 1L else 0L
            val dailyQuestDone = currentProfile.dailyQuestDone || quiz.mode == QuizMode.DAILY_QUEST
            val dailyChestUnlocked = quiz.mode == QuizMode.DAILY_QUEST && currentProfile.dailyChestClaimedDate != today

            // Heart restoration for Memory Revival
            val heartsRestored = if (quiz.mode == QuizMode.MEMORY_REVIVAL && correctCount >= (total + 1) / 2 && currentProfile.hearts < GameCatalog.MAX_HEARTS) 1 else 0
            val nextHearts = minOf(GameCatalog.MAX_HEARTS, currentProfile.hearts + heartsRestored)

            // Cosmetics & achievements evaluation
            val owned = currentProfile.ownedCosmetics.toMutableSet()
            if (bossDefeated) {
                owned.add("outfit_royal")
                owned.add("acc_crown")
            }
            if (newStreak >= 7L) {
                owned.add("acc_laurel")
            }

            val unlocked = currentProfile.unlockedAchievements.toMutableSet()
            val newlyUnlocked = mutableListOf<AchievementDef>()
            fun unlockIf(cond: Boolean, id: String) {
                if (cond && id !in unlocked) {
                    unlocked.add(id)
                    GameCatalog.ACHIEVEMENTS.firstOrNull { it.id == id }?.let { newlyUnlocked.add(it) }
                }
            }

            val practicedTopicsCount = (existingTopics.filter { it.attempts > 0L }.map { it.topicName } + topicStats.keys).distinct().size
            unlockIf(totalQuizzes >= 1L, "first_quiz")
            unlockIf(perfect, "perfect_score")
            unlockIf(newStreak >= 7L, "streak_7")
            unlockIf(existingDocsCount >= 5, "bookworm")
            unlockIf(practicedTopicsCount >= 5, "explorer")
            unlockIf(bossDefeated || totalBosses >= 1L, "boss_slayer")
            unlockIf(newLevel >= 5L, "level_5")
            unlockIf(newLevel >= 10L, "level_10")
            unlockIf(totalQuizzes >= 100L, "dedicated_100")
            unlockIf(owned.size >= 15, "collector")

            val finalCoins = currentProfile.coins + coinsEarned + (milestoneHit?.bonusCoins ?: 0L)

            // Write immutable session record & XP transaction ledger + update profile & daily activity
            val batch = db.batch()
            batch.set(
                txRef,
                mapOf(
                    "userId" to uid,
                    "sourceId" to quiz.sessionId,
                    "reason" to "${quiz.mode.title}: ${quiz.title.take(80)}",
                    "amount" to xpEarned,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                sessionRef,
                mapOf(
                    "userId" to uid,
                    "mode" to quiz.mode.name,
                    "title" to quiz.title.take(150),
                    "difficulty" to quiz.difficulty.name,
                    "topicNames" to topicStats.keys.take(25),
                    "totalQuestions" to total.toLong(),
                    "correctCount" to correctCount.toLong(),
                    "xpAwarded" to xpEarned,
                    "durationSeconds" to durationSeconds.coerceIn(0L, 86400L),
                    "bossName" to quiz.bossName.take(90),
                    "bossDefeated" to bossDefeated,
                    "weakTopics" to weakTopics.take(20),
                    "strongTopics" to strongTopics.take(20),
                    "claimed" to true,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                userDoc(uid),
                mapOf(
                    "totalXp" to newXp,
                    "level" to newLevel,
                    "coins" to finalCoins,
                    "currentStreak" to newStreak,
                    "longestStreak" to newLongest,
                    "lastStudyDate" to today,
                    "hearts" to nextHearts,
                    "dailyQuestDate" to today,
                    "dailyQuestDone" to dailyQuestDone,
                    "totalQuizzesCompleted" to totalQuizzes,
                    "totalQuestionsAnswered" to totalQ,
                    "totalCorrectAnswers" to totalCorrect,
                    "totalLearningSeconds" to totalSec,
                    "bossesDefeated" to totalBosses,
                    "unlockedAchievements" to unlocked.toList().take(50),
                    "ownedCosmetics" to owned.toList().take(100),
                    "streakHistory" to trimmedHistory,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            // Update weeklyActivity/{today}
            val actRef = userDoc(uid).collection("weeklyActivity").document(today)
            val actSnap = actRef.get().await()
            val addedMinutes = maxOf(1L, (durationSeconds + 30L) / 60L)
            if (!actSnap.exists()) {
                actRef.set(
                    mapOf(
                        "userId" to uid,
                        "dateKey" to today,
                        "xpEarned" to xpEarned,
                        "questionsAnswered" to total.toLong(),
                        "correctAnswers" to correctCount.toLong(),
                        "minutesSpent" to addedMinutes,
                        "quizzesDone" to 1L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val curXp = actSnap.getLong("xpEarned") ?: 0L
                val curQ = actSnap.getLong("questionsAnswered") ?: 0L
                val curC = actSnap.getLong("correctAnswers") ?: 0L
                val curM = actSnap.getLong("minutesSpent") ?: 0L
                val curZ = actSnap.getLong("quizzesDone") ?: 0L
                actRef.update(
                    mapOf(
                        "xpEarned" to curXp + xpEarned,
                        "questionsAnswered" to curQ + total.toLong(),
                        "correctAnswers" to curC + correctCount.toLong(),
                        "minutesSpent" to curM + addedMinutes,
                        "quizzesDone" to curZ + 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Update SM-2 spaced repetition & topic mastery per topic
            val nowMs = System.currentTimeMillis()
            topicStats.forEach { (topic, qs) ->
                val ok = qs.count { correctByQuestionId[it.id] == true }
                val existingNode = existingTopics.firstOrNull {
                    it.topicName.equals(topic, ignoreCase = true) &&
                        (quiz.documentId.isBlank() || it.documentId == quiz.documentId)
                }
                val docId = existingNode?.documentId ?: quiz.documentId.ifBlank { "general" }
                val nodeId = existingNode?.id?.ifBlank { null } ?: toSafeFirestoreId("${docId}_$topic")
                val nodeRef = userDoc(uid).collection("topicMastery").document(nodeId)
                val nodeSnap = nodeRef.get().await()

                val prevAttempts = nodeSnap.getLong("attempts") ?: 0L
                val prevCorrect = nodeSnap.getLong("correctCount") ?: 0L
                val prevConsec = nodeSnap.getLong("consecutiveCorrect") ?: 0L
                val prevStep = nodeSnap.getLong("repetitionStep") ?: 0L
                val prevMastery = nodeSnap.getLong("masteryPercent") ?: 0L

                val newAttempts = prevAttempts + qs.size.toLong()
                val newCorrect = prevCorrect + ok.toLong()
                val sessionPass = ok.toFloat() / qs.size.toFloat() >= 0.65f
                val newConsec = if (sessionPass) prevConsec + 1L else 0L
                val newStep = if (sessionPass) minOf(4L, prevStep + 1L) else maxOf(0L, prevStep - 1L)
                val intervalDays = GameCatalog.SPACED_REPETITION_DAYS[newStep.toInt().coerceIn(0, 4)]
                val nextReview = nowMs + intervalDays * 86_400_000L

                val blendedAccuracy = ((newCorrect.toDouble() / maxOf(1L, newAttempts).toDouble()) * 100.0).toLong()
                val delta = if (sessionPass) 18L else -6L
                val newMastery = maxOf(blendedAccuracy, prevMastery + delta).coerceIn(0L, 100L)
                val bossWinHere = bossDefeated || (nodeSnap.getBoolean("bossDefeated") == true)
                val newStage = when {
                    newMastery >= 88L && newAttempts >= 4L -> TopicStage.MASTERED
                    newMastery >= 70L -> TopicStage.ADVANCED
                    newMastery >= 40L -> TopicStage.PRACTICING
                    newAttempts >= 1L -> TopicStage.LEARNING
                    else -> TopicStage.NOT_STARTED
                }

                if (!nodeSnap.exists()) {
                    nodeRef.set(
                        mapOf(
                            "userId" to uid,
                            "documentId" to docId,
                            "topicName" to topic.take(120),
                            "chapterName" to (existingNode?.chapterName ?: "Core Concepts").take(100),
                            "stage" to newStage.name,
                            "masteryPercent" to newMastery,
                            "attempts" to newAttempts,
                            "correctCount" to newCorrect,
                            "consecutiveCorrect" to newConsec,
                            "repetitionStep" to newStep,
                            "nextReviewEpochMs" to nextReview,
                            "bossDefeated" to bossWinHere,
                            "lastStudiedAt" to FieldValue.serverTimestamp(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    nodeRef.update(
                        mapOf(
                            "stage" to newStage.name,
                            "masteryPercent" to newMastery,
                            "attempts" to newAttempts,
                            "correctCount" to newCorrect,
                            "consecutiveCorrect" to newConsec,
                            "repetitionStep" to newStep,
                            "nextReviewEpochMs" to nextReview,
                            "bossDefeated" to bossWinHere,
                            "lastStudiedAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            if (currentProfile.profilePublic) {
                runCatching {
                    syncLeaderboardEntry(
                        uid = uid,
                        displayName = currentProfile.displayName,
                        weeklyXp = newXp,
                        level = newLevel,
                        streak = newStreak,
                        outfit = currentProfile.equippedOutfit,
                        accessory = currentProfile.equippedAccessory,
                        background = currentProfile.equippedBackground
                    )
                }
            }

            Result.success(
                QuizResultSummary(
                    sessionId = quiz.sessionId,
                    mode = quiz.mode,
                    title = quiz.title,
                    totalQuestions = total,
                    correctCount = correctCount,
                    xpEarned = xpEarned,
                    coinsEarned = coinsEarned + (milestoneHit?.bonusCoins ?: 0L),
                    previousLevel = prevLevel,
                    newLevel = newLevel,
                    newAchievements = newlyUnlocked,
                    strongTopics = strongTopics,
                    weakTopics = weakTopics,
                    bossName = quiz.bossName,
                    bossDefeated = bossDefeated,
                    dailyChestUnlocked = dailyChestUnlocked,
                    streakUpdatedTo = newStreak,
                    streakMilestoneHit = milestoneHit,
                    heartsRestored = heartsRestored
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Daily Mystery Treasure Chest ---

    suspend fun claimDailyChest(currentProfile: UserProfile): Result<ChestReward> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val today = DateUtils.todayKey()
            if (currentProfile.dailyChestClaimedDate == today) {
                return Result.failure(IllegalStateException("Today's treasure chest has already been opened."))
            }
            val txRef = userDoc(uid).collection("xpTransactions").document("chest_$today")
            path = txRef.path
            if (txRef.get().await().exists()) {
                return Result.failure(IllegalStateException("Today's treasure chest has already been opened."))
            }

            val roll = Random.nextInt(100)
            val rarity = when {
                roll < 55 -> RewardRarity.COMMON
                roll < 83 -> RewardRarity.RARE
                roll < 96 -> RewardRarity.EPIC
                else -> RewardRarity.LEGENDARY
            }
            val bonusXp = when (rarity) {
                RewardRarity.COMMON -> 25L
                RewardRarity.RARE -> 45L
                RewardRarity.EPIC -> 80L
                RewardRarity.LEGENDARY -> 140L
            }
            var coins = when (rarity) {
                RewardRarity.COMMON -> 25L
                RewardRarity.RARE -> 50L
                RewardRarity.EPIC -> 85L
                RewardRarity.LEGENDARY -> 150L
            }
            val candidates = GameCatalog.COSMETICS.filter { it.rarity == rarity && it.coinPrice > 0L }
            val chosen = candidates.ifEmpty { GameCatalog.COSMETICS.filter { it.coinPrice > 0L } }.randomOrNull()
            val owned = currentProfile.ownedCosmetics.toMutableSet()
            var isDuplicate = false
            if (chosen != null) {
                if (chosen.id in owned) {
                    isDuplicate = true
                    coins += (chosen.coinPrice / 2L).coerceAtLeast(25L)
                } else {
                    owned.add(chosen.id)
                }
            }

            val newXp = currentProfile.totalXp + bonusXp
            val newLevel = GameCatalog.computeLevel(newXp)
            val batch = db.batch()
            batch.set(
                txRef,
                mapOf(
                    "userId" to uid,
                    "sourceId" to "chest_$today",
                    "reason" to "Daily Mystery Chest (${rarity.label})",
                    "amount" to bonusXp,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                userDoc(uid),
                mapOf(
                    "totalXp" to newXp,
                    "level" to newLevel,
                    "coins" to currentProfile.coins + coins,
                    "dailyChestClaimedDate" to today,
                    "ownedCosmetics" to owned.toList().take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            Result.success(ChestReward(rarity, bonusXp, coins, chosen, isDuplicate))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Avatar Cosmetics ---

    suspend fun saveAvatarLoadout(
        skin: String,
        hair: String,
        outfit: String,
        accessory: String,
        background: String,
        currentProfile: UserProfile
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "equippedSkin" to skin,
                    "equippedHair" to hair,
                    "equippedOutfit" to outfit,
                    "equippedAccessory" to accessory,
                    "equippedBackground" to background,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (currentProfile.profilePublic) {
                runCatching {
                    syncLeaderboardEntry(
                        uid = uid,
                        displayName = currentProfile.displayName,
                        weeklyXp = currentProfile.totalXp,
                        level = currentProfile.level,
                        streak = currentProfile.currentStreak,
                        outfit = outfit,
                        accessory = accessory,
                        background = background
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun purchaseCosmetic(item: AvatarCosmetic, currentProfile: UserProfile): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            if (item.id in currentProfile.ownedCosmetics) return Result.success(Unit)
            if (currentProfile.coins < item.coinPrice) {
                return Result.failure(IllegalStateException("Not enough Quest Coins yet. Complete quizzes or open daily chests!"))
            }
            val owned = (currentProfile.ownedCosmetics + item.id).distinct().take(100)
            val unlocked = currentProfile.unlockedAchievements.toMutableSet()
            if (owned.size >= 15) unlocked.add("collector")
            ref.update(
                mapOf(
                    "coins" to currentProfile.coins - item.coinPrice,
                    "ownedCosmetics" to owned,
                    "unlockedAchievements" to unlocked.toList().take(50),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordAiCallUsed(currentProfile: UserProfile): Result<Long> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val todayPt = DateUtils.todayPacificKey()
            val snap = ref.get().await()
            val storedDate = snap.getString("aiCallsDateKey").orEmpty()
            val storedCount = snap.getLong("aiCallsToday") ?: if (currentProfile.aiCallsDateKey == todayPt) currentProfile.aiCallsToday else 0L
            val nextCount = if (storedDate == todayPt) storedCount + 1L else 1L
            ref.update(
                mapOf(
                    "aiCallsDateKey" to todayPt,
                    "aiCallsToday" to nextCount,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(nextCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun buyExtraDailyAiCall(currentProfile: UserProfile): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val todayPt = DateUtils.todayPacificKey()
            val snap = ref.get().await()
            val alreadyBoughtDate = snap.getString("extraCallPurchasedDateKey").orEmpty()
            if (alreadyBoughtDate == todayPt) {
                return Result.failure(IllegalStateException("You already bought your extra AI call for today."))
            }
            val currentCoins = snap.getLong("coins") ?: currentProfile.coins
            if (currentCoins < GameCatalog.EXTRA_CALL_COIN_COST) {
                return Result.failure(
                    IllegalStateException("You need ${GameCatalog.EXTRA_CALL_COIN_COST} coins to buy +1 extra AI call.")
                )
            }
            ref.update(
                mapOf(
                    "coins" to (currentCoins - GameCatalog.EXTRA_CALL_COIN_COST),
                    "extraCallPurchasedDateKey" to todayPt,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setMasterMode(enabled: Boolean): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "isMasterMode" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Kat AI History ---

    suspend fun saveTutorMessage(role: String, text: String, docTitle: String = ""): Result<Unit> {
        var path = "users/unknown/tutorMessages"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("tutorMessages").document(UUID.randomUUID().toString())
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "role" to if (role == "model") "model" else "user",
                    "text" to text.trim().take(15_500).ifBlank { "..." },
                    "docTitle" to docTitle.take(130),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearTutorMessages(): Result<Unit> {
        var path = "users/unknown/tutorMessages"
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("tutorMessages")
            path = col.path
            val snap = col.get().await()
            val batch = db.batch()
            snap.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
