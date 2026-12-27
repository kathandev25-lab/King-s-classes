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
                .limit(100)
                .snapshots()
                .map { snap ->
                    val currentWeek = DateUtils.currentWeekKey()
                    snap.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<LeaderboardEntry> { it.effectiveWeeklyXp(currentWeek) }
                                .thenByDescending { it.level }
                                .thenByDescending { it.currentStreak }
                        )
                        .take(50)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeFlashcards(): Flow<List<Flashcard>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/flashcards"
        emitAll(
            userDoc(uid).collection("flashcards")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(120)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Flashcard::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeFriendships(): Flow<List<Friendship>> = flow {
        val uid = requireUserId()
        val path = "friendships"
        emitAll(
            db.collection("friendships")
                .whereArrayContains("userIds", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Friendship::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeBattles(): Flow<List<FriendBattle>> = flow {
        val uid = requireUserId()
        val path = "battles"
        emitAll(
            db.collection("battles")
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FriendBattle::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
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
                    "savedNormalHearts" to GameCatalog.MAX_HEARTS,
                    "savedNormalCoins" to 60L,
                    "masterHeartsDateKey" to "",
                    "lastLeaderboardRewardWeek" to "",
                    "weeklyXp" to 0L,
                    "weeklyXpWeekKey" to DateUtils.currentWeekKey(),
                    "totalQuizzesCompleted" to 0L,
                    "totalQuestionsAnswered" to 0L,
                    "totalCorrectAnswers" to 0L,
                    "totalLearningSeconds" to 0L,
                    "bossesDefeated" to 0L,
                    "unlockedAchievements" to emptyList<String>(),
                    "avatarGender" to "BOY",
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
                        weekKey = DateUtils.currentWeekKey(),
                        level = 1L,
                        streak = 0L,
                        gender = "BOY",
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
                    if (profile.isMasterMode) {
                        if (profile.masterHeartsDateKey != today) {
                            updates["hearts"] = GameCatalog.MASTER_MAX_HEARTS
                            updates["masterHeartsDateKey"] = today
                        }
                        if (profile.coins > GameCatalog.MAX_COINS) {
                            updates["coins"] = GameCatalog.MAX_COINS
                        }
                    } else if (profile.hearts < GameCatalog.MAX_HEARTS) {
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
                    val currentWeek = DateUtils.currentWeekKey()
                    val weekRolledOver = profile.weeklyXpWeekKey != currentWeek
                    if (weekRolledOver) {
                        updates["weeklyXp"] = 0L
                        updates["weeklyXpWeekKey"] = currentWeek
                    }
                    if (updates.isNotEmpty()) {
                        updates["updatedAt"] = FieldValue.serverTimestamp()
                        ref.update(updates).await()
                    }
                    if (weekRolledOver && profile.profilePublic) {
                        runCatching {
                            syncLeaderboardEntry(
                                uid = uid,
                                displayName = profile.displayName,
                                weeklyXp = 0L,
                                weekKey = currentWeek,
                                level = profile.level,
                                streak = (updates["currentStreak"] as? Long) ?: profile.currentStreak,
                                gender = profile.avatarGender,
                                outfit = profile.equippedOutfit,
                                accessory = profile.equippedAccessory,
                                background = profile.equippedBackground
                            )
                        }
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
                val currentWeek = DateUtils.currentWeekKey()
                syncLeaderboardEntry(
                    uid = uid,
                    displayName = (displayName ?: currentProfile.displayName).trim().take(60).ifBlank { "Learner" },
                    weeklyXp = effectiveWeeklyXp(currentProfile, currentWeek),
                    weekKey = currentWeek,
                    level = currentProfile.level,
                    streak = currentProfile.currentStreak,
                    gender = currentProfile.avatarGender,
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

    private fun effectiveWeeklyXp(profile: UserProfile, currentWeek: String): Long =
        if (profile.weeklyXpWeekKey == currentWeek) profile.weeklyXp.coerceAtLeast(0L) else 0L

    private fun computeNextWeeklyXp(
        previousWeeklyXp: Long,
        previousWeekKey: String,
        deltaXp: Long,
        currentWeek: String
    ): Long {
        val base = if (previousWeekKey == currentWeek) previousWeeklyXp else 0L
        return (base + deltaXp).coerceAtLeast(0L)
    }

    private suspend fun syncLeaderboardEntry(
        uid: String,
        displayName: String,
        weeklyXp: Long,
        weekKey: String = DateUtils.currentWeekKey(),
        level: Long,
        streak: Long,
        gender: String = "BOY",
        outfit: String,
        accessory: String,
        background: String
    ) {
        val safeGender = if (gender.equals("GIRL", ignoreCase = true)) "GIRL" else "BOY"
        val lbRef = db.collection("leaderboard").document(uid)
        val existingSnap = runCatching { lbRef.get().await() }.getOrNull()
        val existingWeekKey = existingSnap?.getString("weekKey").orEmpty()
        val existingWeeklyXp = (existingSnap?.getLong("weeklyXp") ?: 0L).coerceAtLeast(0L)
        val existingLastWeekKey = existingSnap?.getString("lastWeekKey").orEmpty()
        val existingLastWeekXp = (existingSnap?.getLong("lastWeekXp") ?: 0L).coerceAtLeast(0L)

        // Preserve completed previous week's final XP when rolling over into a new week
        val (archivedWeekKey, archivedWeekXp) = if (existingWeekKey.isNotBlank() && existingWeekKey != weekKey) {
            existingWeekKey to existingWeeklyXp
        } else {
            existingLastWeekKey to existingLastWeekXp
        }

        val payload = mapOf(
            "userId" to uid,
            "displayName" to displayName.trim().take(60).ifBlank { "Learner" },
            "weeklyXp" to weeklyXp.coerceAtLeast(0L),
            "weekKey" to weekKey.take(20),
            "lastWeekXp" to archivedWeekXp.coerceAtLeast(0L),
            "lastWeekKey" to archivedWeekKey.take(20),
            "level" to level.coerceIn(1L, 200L),
            "currentStreak" to streak.coerceAtLeast(0L),
            "avatarGender" to safeGender,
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
            val isMaster = snap.getBoolean("isMasterMode") == true
            val maxHearts = if (isMaster) GameCatalog.MASTER_MAX_HEARTS else GameCatalog.MAX_HEARTS
            val cur = snap.getLong("hearts") ?: maxHearts
            val next = maxOf(0L, cur - 1L)
            val updates = mutableMapOf<String, Any>(
                "hearts" to next,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!isMaster && cur == GameCatalog.MAX_HEARTS) {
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

            // Unlock PDF bookworm achievements
            runCatching {
                val docCount = userDoc(uid).collection("documents").get().await().size()
                val pSnap = userDoc(uid).get().await()
                val curAch = (pSnap.get("unlockedAchievements") as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?.toMutableSet() ?: mutableSetOf()
                val beforeSize = curAch.size
                if (docCount >= 1) curAch.add("bookworm_1")
                if (docCount >= 3) curAch.add("bookworm_3")
                if (docCount >= 5) curAch.add("bookworm")
                if (docCount >= 10) curAch.add("bookworm_10")
                if (docCount >= 20) curAch.add("bookworm_20")
                if (curAch.size != beforeSize) {
                    userDoc(uid).update(
                        mapOf(
                            "unlockedAchievements" to curAch.toList().take(100),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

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
            val currentWeek = DateUtils.currentWeekKey()
            val prevXp = currentProfile.totalXp
            val newXp = prevXp + xpEarned
            val newWeeklyXp = computeNextWeeklyXp(
                previousWeeklyXp = currentProfile.weeklyXp,
                previousWeekKey = currentProfile.weeklyXpWeekKey,
                deltaXp = xpEarned,
                currentWeek = currentWeek
            )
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
            val maxHeartsCap = if (currentProfile.isMasterMode) GameCatalog.MASTER_MAX_HEARTS else GameCatalog.MAX_HEARTS
            val heartsRestored = if (quiz.mode == QuizMode.MEMORY_REVIVAL && correctCount >= (total + 1) / 2 && currentProfile.hearts < maxHeartsCap) 1 else 0
            val nextHearts = minOf(maxHeartsCap, currentProfile.hearts + heartsRestored)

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
            val masteredTopicsCount = existingTopics.count { it.stage == TopicStage.MASTERED.name }
            val finalCoins = (currentProfile.coins + coinsEarned + (milestoneHit?.bonusCoins ?: 0L)).coerceAtMost(GameCatalog.MAX_COINS)

            // Quizzes completed
            unlockIf(totalQuizzes >= 1L, "first_quiz")
            unlockIf(totalQuizzes >= 5L, "quizzes_5")
            unlockIf(totalQuizzes >= 10L, "quizzes_10")
            unlockIf(totalQuizzes >= 15L, "quizzes_15")
            unlockIf(totalQuizzes >= 25L, "quizzes_25")
            unlockIf(totalQuizzes >= 50L, "quizzes_50")
            unlockIf(totalQuizzes >= 75L, "quizzes_75")
            unlockIf(totalQuizzes >= 100L, "dedicated_100")
            unlockIf(totalQuizzes >= 150L, "quizzes_150")
            unlockIf(totalQuizzes >= 250L, "quizzes_250")
            unlockIf(totalQuizzes >= 500L, "quizzes_500")
            // Accuracy
            unlockIf(perfect, "perfect_score")
            // Streaks
            unlockIf(newStreak >= 3L, "streak_3")
            unlockIf(newStreak >= 5L, "streak_5")
            unlockIf(newStreak >= 7L, "streak_7")
            unlockIf(newStreak >= 14L, "streak_14")
            unlockIf(newStreak >= 21L, "streak_21")
            unlockIf(newStreak >= 30L, "streak_30")
            unlockIf(newStreak >= 60L, "streak_60")
            unlockIf(newStreak >= 100L, "streak_100")
            unlockIf(newStreak >= 180L, "streak_180")
            unlockIf(newStreak >= 365L, "streak_365")
            // PDFs
            unlockIf(existingDocsCount >= 1, "bookworm_1")
            unlockIf(existingDocsCount >= 3, "bookworm_3")
            unlockIf(existingDocsCount >= 5, "bookworm")
            unlockIf(existingDocsCount >= 10, "bookworm_10")
            unlockIf(existingDocsCount >= 20, "bookworm_20")
            // Topics explored & mastered
            unlockIf(practicedTopicsCount >= 5, "explorer")
            unlockIf(practicedTopicsCount >= 15, "explorer_15")
            unlockIf(practicedTopicsCount >= 30, "explorer_30")
            unlockIf(masteredTopicsCount >= 1, "master_topic_1")
            unlockIf(masteredTopicsCount >= 5, "master_topic_5")
            unlockIf(masteredTopicsCount >= 15, "master_topic_15")
            // Bosses
            unlockIf(bossDefeated || totalBosses >= 1L, "boss_slayer")
            unlockIf(totalBosses >= 3L, "boss_3")
            unlockIf(totalBosses >= 5L, "boss_5")
            unlockIf(totalBosses >= 10L, "boss_10")
            unlockIf(totalBosses >= 25L, "boss_25")
            unlockIf(totalBosses >= 50L, "boss_50")
            // RPG Levels
            unlockIf(newLevel >= 5L, "level_5")
            unlockIf(newLevel >= 10L, "level_10")
            unlockIf(newLevel >= 20L, "level_20")
            unlockIf(newLevel >= 30L, "level_30")
            unlockIf(newLevel >= 40L, "level_40")
            unlockIf(newLevel >= 50L, "level_50")
            // Questions answered & correct
            unlockIf(totalQ >= 50L, "questions_50")
            unlockIf(totalQ >= 100L, "questions_100")
            unlockIf(totalQ >= 250L, "questions_250")
            unlockIf(totalQ >= 500L, "questions_500")
            unlockIf(totalQ >= 1000L, "questions_1000")
            unlockIf(totalQ >= 1500L, "questions_1500")
            unlockIf(totalQ >= 2500L, "questions_2500")
            unlockIf(totalCorrect >= 50L, "correct_50")
            unlockIf(totalCorrect >= 100L, "correct_100")
            unlockIf(totalCorrect >= 250L, "correct_250")
            unlockIf(totalCorrect >= 500L, "correct_500")
            unlockIf(totalCorrect >= 1000L, "correct_1000")
            // Total XP
            unlockIf(newXp >= 500L, "xp_500")
            unlockIf(newXp >= 1000L, "xp_1000")
            unlockIf(newXp >= 2500L, "xp_2500")
            unlockIf(newXp >= 5000L, "xp_5000")
            unlockIf(newXp >= 10000L, "xp_10000")
            unlockIf(newXp >= 20000L, "xp_20000")
            unlockIf(newXp >= 50000L, "xp_50000")
            // Study Time
            unlockIf(totalSec >= 1800L, "study_30m")
            unlockIf(totalSec >= 7200L, "study_2h")
            unlockIf(totalSec >= 36000L, "study_10h")
            // Cosmetics & Coins
            unlockIf(owned.size >= 10, "collector_10")
            unlockIf(owned.size >= 15, "collector")
            unlockIf(owned.size >= 20, "collector_20")
            unlockIf(owned.size >= 25, "collector_25")
            unlockIf(owned.size >= 30, "collector_30")
            unlockIf(finalCoins >= 200L, "coins_200")
            unlockIf(finalCoins >= 500L, "coins_500")
            unlockIf(finalCoins >= 1000L, "coins_1000")
            unlockIf(finalCoins >= 2500L, "coins_2500")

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
                    "weeklyXp" to newWeeklyXp,
                    "weeklyXpWeekKey" to currentWeek,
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
                    "unlockedAchievements" to unlocked.toList().take(100),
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
                        weeklyXp = newWeeklyXp,
                        weekKey = currentWeek,
                        level = newLevel,
                        streak = newStreak,
                        gender = currentProfile.avatarGender,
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

            val currentWeek = DateUtils.currentWeekKey()
            val newXp = currentProfile.totalXp + bonusXp
            val newWeeklyXp = computeNextWeeklyXp(
                previousWeeklyXp = currentProfile.weeklyXp,
                previousWeekKey = currentProfile.weeklyXpWeekKey,
                deltaXp = bonusXp,
                currentWeek = currentWeek
            )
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
            val nextCoins = (currentProfile.coins + coins).coerceAtMost(GameCatalog.MAX_COINS)
            val unlocked = currentProfile.unlockedAchievements.toMutableSet()
            unlocked.add("chest_opener")
            if (owned.size >= 10) unlocked.add("collector_10")
            if (owned.size >= 15) unlocked.add("collector")
            if (owned.size >= 20) unlocked.add("collector_20")
            if (owned.size >= 25) unlocked.add("collector_25")
            if (owned.size >= 30) unlocked.add("collector_30")
            if (nextCoins >= 200L) unlocked.add("coins_200")
            if (nextCoins >= 500L) unlocked.add("coins_500")
            if (nextCoins >= 1000L) unlocked.add("coins_1000")
            if (nextCoins >= 2500L) unlocked.add("coins_2500")
            if (newXp >= 500L) unlocked.add("xp_500")
            if (newXp >= 1000L) unlocked.add("xp_1000")
            if (newXp >= 2500L) unlocked.add("xp_2500")
            if (newXp >= 5000L) unlocked.add("xp_5000")
            if (newXp >= 10000L) unlocked.add("xp_10000")
            if (newXp >= 20000L) unlocked.add("xp_20000")
            if (newXp >= 50000L) unlocked.add("xp_50000")
            if (newLevel >= 5L) unlocked.add("level_5")
            if (newLevel >= 10L) unlocked.add("level_10")
            if (newLevel >= 20L) unlocked.add("level_20")
            if (newLevel >= 30L) unlocked.add("level_30")
            if (newLevel >= 40L) unlocked.add("level_40")
            if (newLevel >= 50L) unlocked.add("level_50")
            batch.update(
                userDoc(uid),
                mapOf(
                    "totalXp" to newXp,
                    "weeklyXp" to newWeeklyXp,
                    "weeklyXpWeekKey" to currentWeek,
                    "level" to newLevel,
                    "coins" to nextCoins,
                    "dailyChestClaimedDate" to today,
                    "ownedCosmetics" to owned.toList().take(100),
                    "unlockedAchievements" to unlocked.toList().take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            if (currentProfile.profilePublic) {
                runCatching {
                    syncLeaderboardEntry(
                        uid = uid,
                        displayName = currentProfile.displayName,
                        weeklyXp = newWeeklyXp,
                        weekKey = currentWeek,
                        level = newLevel,
                        streak = currentProfile.currentStreak,
                        gender = currentProfile.avatarGender,
                        outfit = currentProfile.equippedOutfit,
                        accessory = currentProfile.equippedAccessory,
                        background = currentProfile.equippedBackground
                    )
                }
            }

            Result.success(ChestReward(rarity, bonusXp, coins, chosen, isDuplicate))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun claimLeaderboardWinnerCrate(
        rank: Int,
        currentProfile: UserProfile
    ): Result<WinnerCrateReward> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val tier = GameCatalog.leaderboardRewardForRank(rank)
                ?: return Result.failure(IllegalArgumentException("Only top 3 leaderboard ranks receive a Winner Crate."))
            val rewardWeekKey = DateUtils.previousWeekKey()
            val currentWeekKey = DateUtils.currentWeekKey()
            if (currentProfile.lastLeaderboardRewardWeek == rewardWeekKey) {
                return Result.failure(IllegalStateException("You already claimed last week's Winner Crate!"))
            }

            val profileRef = userDoc(uid)
            val txRef = profileRef.collection("xpTransactions").document("lb_reward_$rewardWeekKey")
            path = txRef.path

            val rarityPool = when (tier.rank) {
                1 -> listOf(RewardRarity.LEGENDARY, RewardRarity.EPIC)
                2 -> listOf(RewardRarity.EPIC, RewardRarity.RARE)
                else -> listOf(RewardRarity.RARE, RewardRarity.EPIC)
            }
            val tierCosmetics = GameCatalog.COSMETICS.filter { it.coinPrice > 0L && it.rarity in rarityPool }
            val unownedTier = tierCosmetics.filter { it.id !in currentProfile.ownedCosmetics }
            val chosen = (unownedTier.ifEmpty { tierCosmetics }).randomOrNull()

            var isDuplicate = false
            var totalCoinsAwarded = tier.bonusCoins
            var rolledRarity = tier.crateRarity
            var newXp = currentProfile.totalXp
            var newLevel = currentProfile.level

            db.runTransaction { tx ->
                val txSnap = tx.get(txRef)
                if (txSnap.exists()) {
                    throw IllegalStateException("You already claimed last week's Winner Crate!")
                }
                val pSnap = tx.get(profileRef)
                if (!pSnap.exists()) {
                    throw IllegalStateException("Profile not found.")
                }
                val lastClaimed = pSnap.getString("lastLeaderboardRewardWeek").orEmpty()
                if (lastClaimed == rewardWeekKey) {
                    throw IllegalStateException("You already claimed last week's Winner Crate!")
                }

                @Suppress("UNCHECKED_CAST")
                val owned = ((pSnap.get("ownedCosmetics") as? List<String>) ?: currentProfile.ownedCosmetics).toMutableSet()
                isDuplicate = false
                totalCoinsAwarded = tier.bonusCoins
                if (chosen != null) {
                    rolledRarity = chosen.rarity
                    if (chosen.id in owned) {
                        isDuplicate = true
                        totalCoinsAwarded += tier.duplicateBonusCoins
                    } else {
                        owned.add(chosen.id)
                    }
                }

                val baseXp = pSnap.getLong("totalXp") ?: currentProfile.totalXp
                val baseCoins = pSnap.getLong("coins") ?: currentProfile.coins
                newXp = baseXp + tier.bonusXp
                newLevel = GameCatalog.computeLevel(newXp)
                val nextCoins = (baseCoins + totalCoinsAwarded).coerceAtMost(GameCatalog.MAX_COINS)

                val unlocked = ((pSnap.get("unlockedAchievements") as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?.toMutableSet() ?: currentProfile.unlockedAchievements.toMutableSet())
                unlocked.add("lb_top3")
                if (tier.rank == 1) unlocked.add("lb_champion")
                if (owned.size >= 10) unlocked.add("collector_10")
                if (owned.size >= 15) unlocked.add("collector")
                if (owned.size >= 20) unlocked.add("collector_20")
                if (owned.size >= 25) unlocked.add("collector_25")
                if (owned.size >= 30) unlocked.add("collector_30")
                if (nextCoins >= 200L) unlocked.add("coins_200")
                if (nextCoins >= 500L) unlocked.add("coins_500")
                if (nextCoins >= 1000L) unlocked.add("coins_1000")
                if (nextCoins >= 2500L) unlocked.add("coins_2500")
                if (newXp >= 500L) unlocked.add("xp_500")
                if (newXp >= 1000L) unlocked.add("xp_1000")
                if (newXp >= 2500L) unlocked.add("xp_2500")
                if (newXp >= 5000L) unlocked.add("xp_5000")
                if (newXp >= 10000L) unlocked.add("xp_10000")
                if (newXp >= 20000L) unlocked.add("xp_20000")
                if (newXp >= 50000L) unlocked.add("xp_50000")
                if (newLevel >= 5L) unlocked.add("level_5")
                if (newLevel >= 10L) unlocked.add("level_10")
                if (newLevel >= 20L) unlocked.add("level_20")
                if (newLevel >= 30L) unlocked.add("level_30")
                if (newLevel >= 40L) unlocked.add("level_40")
                if (newLevel >= 50L) unlocked.add("level_50")

                tx.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "sourceId" to "lb_reward_$rewardWeekKey",
                        "reason" to "Last Week Leaderboard #${tier.rank} ${tier.title} Crate",
                        "amount" to tier.bonusXp,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    profileRef,
                    mapOf(
                        "totalXp" to newXp,
                        "level" to newLevel,
                        "coins" to nextCoins,
                        "lastLeaderboardRewardWeek" to rewardWeekKey,
                        "ownedCosmetics" to owned.toList().take(100),
                        "unlockedAchievements" to unlocked.toList().take(100),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            if (currentProfile.profilePublic) {
                runCatching {
                    syncLeaderboardEntry(
                        uid = uid,
                        displayName = currentProfile.displayName,
                        weeklyXp = effectiveWeeklyXp(currentProfile, currentWeekKey),
                        weekKey = currentWeekKey,
                        level = newLevel,
                        streak = currentProfile.currentStreak,
                        gender = currentProfile.avatarGender,
                        outfit = currentProfile.equippedOutfit,
                        accessory = currentProfile.equippedAccessory,
                        background = currentProfile.equippedBackground
                    )
                }
            }

            Result.success(
                WinnerCrateReward(
                    rank = tier.rank,
                    tierTitle = tier.title,
                    crateName = tier.crateName,
                    rarity = rolledRarity,
                    bonusXp = tier.bonusXp,
                    coins = totalCoinsAwarded,
                    cosmetic = chosen,
                    convertedDuplicate = isDuplicate
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Avatar Cosmetics ---

    suspend fun saveAvatarLoadout(
        gender: String,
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
            val safeGender = if (gender.equals("GIRL", ignoreCase = true)) "GIRL" else "BOY"
            ref.update(
                mapOf(
                    "avatarGender" to safeGender,
                    "equippedSkin" to skin,
                    "equippedHair" to hair,
                    "equippedOutfit" to outfit,
                    "equippedAccessory" to accessory,
                    "equippedBackground" to background,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (currentProfile.profilePublic) {
                val currentWeek = DateUtils.currentWeekKey()
                runCatching {
                    syncLeaderboardEntry(
                        uid = uid,
                        displayName = currentProfile.displayName,
                        weeklyXp = effectiveWeeklyXp(currentProfile, currentWeek),
                        weekKey = currentWeek,
                        level = currentProfile.level,
                        streak = currentProfile.currentStreak,
                        gender = safeGender,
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
            if (owned.size >= 10) unlocked.add("collector_10")
            if (owned.size >= 15) unlocked.add("collector")
            if (owned.size >= 20) unlocked.add("collector_20")
            if (owned.size >= 25) unlocked.add("collector_25")
            if (owned.size >= 30) unlocked.add("collector_30")
            ref.update(
                mapOf(
                    "coins" to currentProfile.coins - item.coinPrice,
                    "ownedCosmetics" to owned,
                    "unlockedAchievements" to unlocked.toList().take(100),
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
            val today = DateUtils.todayKey()
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (!snap.exists()) return@runTransaction
                val currentlyMaster = snap.getBoolean("isMasterMode") == true
                if (enabled && !currentlyMaster) {
                    val normalHearts = (snap.getLong("hearts") ?: GameCatalog.MAX_HEARTS).coerceIn(0L, GameCatalog.MAX_HEARTS)
                    val normalCoins = (snap.getLong("coins") ?: 0L).coerceIn(0L, GameCatalog.MAX_COINS)
                    tx.update(
                        ref,
                        mapOf(
                            "isMasterMode" to true,
                            "savedNormalHearts" to normalHearts,
                            "savedNormalCoins" to normalCoins,
                            "hearts" to GameCatalog.MASTER_MAX_HEARTS,
                            "coins" to GameCatalog.MASTER_COINS,
                            "masterHeartsDateKey" to today,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else if (!enabled && currentlyMaster) {
                    val restoreHearts = (snap.getLong("savedNormalHearts") ?: GameCatalog.MAX_HEARTS).coerceIn(0L, GameCatalog.MAX_HEARTS)
                    val restoreCoins = (snap.getLong("savedNormalCoins") ?: 0L).coerceIn(0L, GameCatalog.MAX_COINS)
                    tx.update(
                        ref,
                        mapOf(
                            "isMasterMode" to false,
                            "hearts" to restoreHearts,
                            "coins" to restoreCoins,
                            "masterHeartsDateKey" to "",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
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

    // --- Flashcards ---

    suspend fun saveFlashcards(cards: List<Flashcard>): Result<Int> {
        var path = "users/unknown/flashcards"
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("flashcards")
            path = col.path
            val batch = db.batch()
            val safeCards = cards.take(20)
            safeCards.forEach { card ->
                val docId = card.id.ifBlank { UUID.randomUUID().toString() }
                val ref = col.document(docId)
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "documentId" to card.documentId.take(128),
                        "docTitle" to card.docTitle.take(140),
                        "topic" to card.topic.take(120),
                        "front" to card.front.trim().take(600),
                        "back" to card.back.trim().take(1500),
                        "hint" to card.hint.trim().take(400),
                        "mastered" to false,
                        "reviewCount" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(safeCards.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateFlashcardMastery(cardId: String, mastered: Boolean, reviewCount: Long): Result<Unit> {
        var path = "users/unknown/flashcards/$cardId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("flashcards").document(cardId)
            path = ref.path
            ref.update(
                mapOf(
                    "mastered" to mastered,
                    "reviewCount" to reviewCount.coerceIn(0L, 100_000L),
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

    suspend fun deleteFlashcard(cardId: String): Result<Unit> {
        var path = "users/unknown/flashcards/$cardId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("flashcards").document(cardId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Friends ---

    private fun pairIdFor(uidA: String, uidB: String): String =
        if (uidA <= uidB) "${uidA}_$uidB" else "${uidB}_$uidA"

    suspend fun sendFriendRequest(myProfile: UserProfile, target: LeaderboardEntry): Result<Unit> {
        var path = "friendships"
        return try {
            val uid = requireUserId()
            val targetId = target.userId.ifBlank { target.id }
            if (targetId.isBlank() || targetId == uid) {
                return Result.failure(IllegalArgumentException("You cannot add yourself as a friend."))
            }
            val pairId = pairIdFor(uid, targetId)
            val ref = db.collection("friendships").document(pairId)
            path = ref.path
            val existing = ref.get().await()
            if (existing.exists()) {
                val status = existing.getString("status").orEmpty()
                val msg = if (status == "ACCEPTED") "You are already friends!" else "Friend request already pending."
                return Result.failure(IllegalStateException(msg))
            }
            val sortedIds = listOf(uid, targetId).sorted()
            ref.set(
                mapOf(
                    "userIds" to sortedIds,
                    "requesterId" to uid,
                    "recipientId" to targetId,
                    "requesterName" to myProfile.displayName.trim().take(60).ifBlank { "Learner" },
                    "requesterGender" to (if (myProfile.avatarGender.equals("GIRL", true)) "GIRL" else "BOY"),
                    "requesterOutfit" to myProfile.equippedOutfit.take(40),
                    "requesterAccessory" to myProfile.equippedAccessory.take(40),
                    "requesterBackground" to myProfile.equippedBackground.take(40),
                    "requesterLevel" to myProfile.level.coerceIn(1L, 200L),
                    "recipientName" to target.displayName.trim().take(60).ifBlank { "Learner" },
                    "recipientGender" to (if (target.avatarGender.equals("GIRL", true)) "GIRL" else "BOY"),
                    "recipientOutfit" to target.equippedOutfit.take(40),
                    "recipientAccessory" to target.equippedAccessory.take(40),
                    "recipientBackground" to target.equippedBackground.take(40),
                    "recipientLevel" to target.level.coerceIn(1L, 200L),
                    "status" to "PENDING",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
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

    suspend fun acceptFriendRequest(friendshipId: String): Result<Unit> {
        var path = "friendships/$friendshipId"
        return try {
            requireUserId()
            val ref = db.collection("friendships").document(friendshipId)
            path = ref.path
            ref.update(
                mapOf(
                    "status" to "ACCEPTED",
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

    suspend fun removeFriendship(friendshipId: String): Result<Unit> {
        var path = "friendships/$friendshipId"
        return try {
            requireUserId()
            val ref = db.collection("friendships").document(friendshipId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- 1v1 Timed Friend Battles (5 questions, ±50 XP) ---

    suspend fun createBattleChallenge(
        myProfile: UserProfile,
        friendUid: String,
        friendName: String,
        friendGender: String = "BOY",
        friendOutfit: String,
        friendAccessory: String,
        friendBackground: String,
        docTitle: String,
        studyDocId: String,
        studyGuide: String,
        questions: List<BattleQuestion>
    ): Result<String> {
        var path = "battles"
        return try {
            val uid = requireUserId()
            if (friendUid.isBlank() || friendUid == uid) {
                return Result.failure(IllegalArgumentException("Select a valid friend to battle."))
            }
            if (questions.size != GameCatalog.BATTLE_QUESTION_COUNT) {
                return Result.failure(
                    IllegalStateException("Battle requires exactly ${GameCatalog.BATTLE_QUESTION_COUNT} questions.")
                )
            }
            val battleId = UUID.randomUUID().toString()
            val ref = db.collection("battles").document(battleId)
            path = ref.path
            val sortedIds = listOf(uid, friendUid).sorted()
            ref.set(
                mapOf(
                    "participantIds" to sortedIds,
                    "challengerId" to uid,
                    "challengerName" to myProfile.displayName.trim().take(60).ifBlank { "Challenger" },
                    "challengerGender" to (if (myProfile.avatarGender.equals("GIRL", true)) "GIRL" else "BOY"),
                    "challengerOutfit" to myProfile.equippedOutfit.take(40),
                    "challengerAccessory" to myProfile.equippedAccessory.take(40),
                    "challengerBackground" to myProfile.equippedBackground.take(40),
                    "opponentId" to friendUid,
                    "opponentName" to friendName.trim().take(60).ifBlank { "Friend" },
                    "opponentGender" to (if (friendGender.equals("GIRL", true)) "GIRL" else "BOY"),
                    "opponentOutfit" to friendOutfit.take(40),
                    "opponentAccessory" to friendAccessory.take(40),
                    "opponentBackground" to friendBackground.take(40),
                    "docTitle" to docTitle.trim().take(140),
                    "studyDocId" to studyDocId.take(128),
                    "studyGuide" to studyGuide.trim().take(5900),
                    "status" to "LOBBY",
                    "challengerReady" to false,
                    "opponentReady" to false,
                    "challengerStudyChoice" to "PENDING",
                    "opponentStudyChoice" to "PENDING",
                    "questions" to questions.map { it.toMap() },
                    "challengerAnswers" to emptyList<Map<String, Any>>(),
                    "opponentAnswers" to emptyList<Map<String, Any>>(),
                    "challengerScore" to 0L,
                    "challengerPoints" to 0L,
                    "challengerTotalTimeMs" to 0L,
                    "challengerFinished" to false,
                    "challengerSettled" to false,
                    "opponentScore" to 0L,
                    "opponentPoints" to 0L,
                    "opponentTotalTimeMs" to 0L,
                    "opponentFinished" to false,
                    "opponentSettled" to false,
                    "winnerId" to "",
                    "loserId" to "",
                    "xpStake" to GameCatalog.BATTLE_XP_STAKE,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(battleId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveBattleStudyGuide(battleId: String, studyGuide: String): Result<Unit> {
        var path = "battles/$battleId"
        return try {
            requireUserId()
            val ref = db.collection("battles").document(battleId)
            path = ref.path
            ref.update(
                mapOf(
                    "studyGuide" to studyGuide.trim().take(5900),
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

    suspend fun setBattleStudyChoice(battleId: String, choice: String): Result<Unit> {
        var path = "battles/$battleId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("battles").document(battleId)
            path = ref.path
            val safeChoice = if (choice in listOf("LEARN", "SKIP", "PENDING")) choice else "LEARN"
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (!snap.exists()) return@runTransaction
                val isChallenger = uid == snap.getString("challengerId").orEmpty()
                val field = if (isChallenger) "challengerStudyChoice" else "opponentStudyChoice"
                tx.update(
                    ref,
                    mapOf(
                        field to safeChoice,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Marks a player as Ready (either after learning with Kat AI or skipping/denying study).
     * When BOTH players are Ready, transitions status to IN_PROGRESS so the battle starts!
     */
    suspend fun setBattleReady(
        battleId: String,
        ready: Boolean,
        studyChoice: String
    ): Result<Boolean> {
        var path = "battles/$battleId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("battles").document(battleId)
            path = ref.path
            val safeChoice = if (studyChoice in listOf("LEARN", "SKIP", "PENDING")) studyChoice else "SKIP"
            var bothStarted = false
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (!snap.exists()) return@runTransaction
                val challengerId = snap.getString("challengerId").orEmpty()
                val isChallenger = uid == challengerId
                val cReady = if (isChallenger) ready else (snap.getBoolean("challengerReady") ?: false)
                val oReady = if (!isChallenger) ready else (snap.getBoolean("opponentReady") ?: false)
                val currentStatus = snap.getString("status").orEmpty()

                val updates = mutableMapOf<String, Any>(
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (isChallenger) {
                    updates["challengerReady"] = ready
                    updates["challengerStudyChoice"] = safeChoice
                } else {
                    updates["opponentReady"] = ready
                    updates["opponentStudyChoice"] = safeChoice
                }
                if (cReady && oReady && currentStatus in listOf("LOBBY", "CHALLENGED")) {
                    updates["status"] = "IN_PROGRESS"
                    bothStarted = true
                }
                tx.update(ref, updates)
            }.await()
            Result.success(bothStarted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun declineBattle(battleId: String): Result<Unit> {
        var path = "battles/$battleId"
        return try {
            requireUserId()
            val ref = db.collection("battles").document(battleId)
            path = ref.path
            ref.update(
                mapOf(
                    "status" to "DECLINED",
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

    @Suppress("UNCHECKED_CAST")
    suspend fun submitBattleResult(
        battleId: String,
        answers: List<BattleAnswerEntry>
    ): Result<Unit> {
        var path = "battles/$battleId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("battles").document(battleId)
            path = ref.path
            val safeAnswers = answers.take(GameCatalog.BATTLE_QUESTION_COUNT)
            val safeScore = safeAnswers.count { it.correct }.coerceIn(0, GameCatalog.BATTLE_QUESTION_COUNT).toLong()
            val safeTime = safeAnswers.sumOf { it.timeMs.coerceIn(0L, 120_000L) }.coerceIn(0L, 600_000L)
            val serialized = safeAnswers.map { it.toMap() }

            db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (!snap.exists()) throw IllegalStateException("Battle not found.")
                val challengerId = snap.getString("challengerId").orEmpty()
                val opponentId = snap.getString("opponentId").orEmpty()
                val isChallenger = uid == challengerId

                val cFinished = if (isChallenger) true else (snap.getBoolean("challengerFinished") ?: false)
                val oFinished = if (!isChallenger) true else (snap.getBoolean("opponentFinished") ?: false)
                val cTime = if (isChallenger) safeTime else (snap.getLong("challengerTotalTimeMs") ?: 0L)
                val oTime = if (!isChallenger) safeTime else (snap.getLong("opponentTotalTimeMs") ?: 0L)

                val cAns = if (isChallenger) {
                    safeAnswers
                } else {
                    (snap.get("challengerAnswers") as? List<Map<String, Any?>>).orEmpty().map { BattleAnswerEntry.fromMap(it) }
                }
                val oAns = if (!isChallenger) {
                    safeAnswers
                } else {
                    (snap.get("opponentAnswers") as? List<Map<String, Any?>>).orEmpty().map { BattleAnswerEntry.fromMap(it) }
                }

                val updates = mutableMapOf<String, Any>(
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (isChallenger) {
                    updates["challengerAnswers"] = serialized
                    updates["challengerScore"] = safeScore
                    updates["challengerTotalTimeMs"] = safeTime
                    updates["challengerFinished"] = true
                } else {
                    updates["opponentAnswers"] = serialized
                    updates["opponentScore"] = safeScore
                    updates["opponentTotalTimeMs"] = safeTime
                    updates["opponentFinished"] = true
                }

                if (cFinished && oFinished) {
                    var cPoints = 0L
                    var oPoints = 0L
                    val qCount = maxOf(cAns.size, oAns.size).coerceAtMost(GameCatalog.BATTLE_QUESTION_COUNT)
                    for (i in 0 until qCount) {
                        val ca = cAns.getOrNull(i) ?: BattleAnswerEntry(false, 0L)
                        val oa = oAns.getOrNull(i) ?: BattleAnswerEntry(false, 0L)
                        val (cp, op) = GameCatalog.scoreQuestionPair(ca.correct, ca.timeMs, oa.correct, oa.timeMs)
                        cPoints += cp
                        oPoints += op
                    }

                    updates["challengerPoints"] = cPoints.coerceIn(0L, 50L)
                    updates["opponentPoints"] = oPoints.coerceIn(0L, 50L)
                    updates["status"] = "COMPLETED"
                    when {
                        cPoints > oPoints -> {
                            updates["winnerId"] = challengerId
                            updates["loserId"] = opponentId
                        }
                        oPoints > cPoints -> {
                            updates["winnerId"] = opponentId
                            updates["loserId"] = challengerId
                        }
                        cTime < oTime -> {
                            updates["winnerId"] = challengerId
                            updates["loserId"] = opponentId
                        }
                        oTime < cTime -> {
                            updates["winnerId"] = opponentId
                            updates["loserId"] = challengerId
                        }
                        else -> {
                            updates["winnerId"] = "DRAW"
                            updates["loserId"] = ""
                        }
                    }
                } else {
                    updates["status"] = "IN_PROGRESS"
                }

                tx.update(ref, updates)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Idempotently applies +50 XP (winner), -50 XP (loser, clamped >= 0), or 0 XP (draw).
     * Never writes a negative xpTransactions record (rules enforce amount > 0).
     */
    suspend fun settleCompletedBattle(
        battle: FriendBattle,
        currentProfile: UserProfile
    ): Result<Long> {
        var path = "battles/${battle.id}"
        return try {
            val uid = requireUserId()
            if (battle.status != "COMPLETED" || battle.mySettled(uid)) return Result.success(0L)
            val isChallenger = battle.challengerId == uid
            val settledField = if (isChallenger) "challengerSettled" else "opponentSettled"
            val battleRef = db.collection("battles").document(battle.id)
            path = battleRef.path

            val xpDelta = when {
                battle.winnerId == "DRAW" -> 0L
                battle.winnerId == uid -> battle.xpStake
                battle.loserId == uid -> -battle.xpStake
                else -> 0L
            }

            val profileRef = userDoc(uid)
            val txRef = profileRef.collection("xpTransactions").document("battle_${battle.id}")
            val currentWeek = DateUtils.currentWeekKey()
            var applied = false
            var newXp = currentProfile.totalXp
            var newWeeklyXp = effectiveWeeklyXp(currentProfile, currentWeek)
            var newLevel = currentProfile.level

            db.runTransaction { tx ->
                val bSnap = tx.get(battleRef)
                if (!bSnap.exists()) return@runTransaction
                if (bSnap.getBoolean(settledField) == true) return@runTransaction
                val pSnap = tx.get(profileRef)
                if (!pSnap.exists()) return@runTransaction

                val currentXp = pSnap.getLong("totalXp") ?: currentProfile.totalXp
                val curWeeklyXp = pSnap.getLong("weeklyXp") ?: 0L
                val curWeekKey = pSnap.getString("weeklyXpWeekKey").orEmpty()
                newXp = (currentXp + xpDelta).coerceAtLeast(0L)
                newWeeklyXp = computeNextWeeklyXp(curWeeklyXp, curWeekKey, xpDelta, currentWeek)
                newLevel = GameCatalog.computeLevel(newXp)

                if (xpDelta > 0L) {
                    val txSnap = tx.get(txRef)
                    if (!txSnap.exists()) {
                        tx.set(
                            txRef,
                            mapOf(
                                "userId" to uid,
                                "sourceId" to "battle_${battle.id}",
                                "reason" to "Won 1v1 Battle vs ${battle.rivalName(uid)}".take(150),
                                "amount" to xpDelta.coerceIn(1L, 2000L),
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                if (xpDelta != 0L) {
                    val existingAch = (pSnap.get("unlockedAchievements") as? List<*>)
                        ?.mapNotNull { it as? String }
                        ?.toMutableSet() ?: currentProfile.unlockedAchievements.toMutableSet()
                    if (xpDelta > 0L) existingAch.add("battle_victor")
                    if (newXp >= 500L) existingAch.add("xp_500")
                    if (newXp >= 1000L) existingAch.add("xp_1000")
                    if (newXp >= 2500L) existingAch.add("xp_2500")
                    if (newXp >= 5000L) existingAch.add("xp_5000")
                    if (newXp >= 10000L) existingAch.add("xp_10000")
                    if (newXp >= 20000L) existingAch.add("xp_20000")
                    if (newXp >= 50000L) existingAch.add("xp_50000")
                    if (newLevel >= 5L) existingAch.add("level_5")
                    if (newLevel >= 10L) existingAch.add("level_10")
                    if (newLevel >= 20L) existingAch.add("level_20")
                    if (newLevel >= 30L) existingAch.add("level_30")
                    if (newLevel >= 40L) existingAch.add("level_40")
                    if (newLevel >= 50L) existingAch.add("level_50")
                    tx.update(
                        profileRef,
                        mapOf(
                            "totalXp" to newXp,
                            "weeklyXp" to newWeeklyXp,
                            "weeklyXpWeekKey" to currentWeek,
                            "level" to newLevel,
                            "unlockedAchievements" to existingAch.toList().take(100),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.update(
                    battleRef,
                    mapOf(
                        settledField to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                applied = true
            }.await()

            if (applied && xpDelta != 0L && currentProfile.profilePublic) {
                runCatching {
                    syncLeaderboardEntry(
                        uid = uid,
                        displayName = currentProfile.displayName,
                        weeklyXp = newWeeklyXp,
                        weekKey = currentWeek,
                        level = newLevel,
                        streak = currentProfile.currentStreak,
                        gender = currentProfile.avatarGender,
                        outfit = currentProfile.equippedOutfit,
                        accessory = currentProfile.equippedAccessory,
                        background = currentProfile.equippedBackground
                    )
                }
            }
            Result.success(if (applied) xpDelta else 0L)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
