package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class DifficultyLevel(val label: String, val xpMultiplier: Double) {
    EASY("Easy", 1.0),
    MEDIUM("Medium", 1.2),
    HARD("Hard", 1.5),
    EXPERT("Expert", 1.8);

    companion object {
        fun fromRaw(raw: String?): DifficultyLevel =
            entries.firstOrNull { it.name == raw?.uppercase(Locale.US) } ?: MEDIUM
    }
}

enum class ThemeMode {
    SYSTEM, LIGHT, DARK;

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw?.uppercase(Locale.US) } ?: SYSTEM
    }
}

enum class DocumentStatus(val label: String) {
    PROCESSING("Analyzing..."),
    READY("Ready"),
    SCANNED_NEEDS_OCR("Scanned · OCR"),
    ERROR("Needs Retry");

    companion object {
        fun fromRaw(raw: String?): DocumentStatus =
            entries.firstOrNull { it.name == raw?.uppercase(Locale.US) } ?: READY
    }
}

enum class TopicStage(val label: String, val rank: Int) {
    NOT_STARTED("Not Started", 0),
    LEARNING("Learning", 1),
    PRACTICING("Practicing", 2),
    ADVANCED("Advanced", 3),
    MASTERED("Mastered", 4);

    companion object {
        fun fromRaw(raw: String?): TopicStage =
            entries.firstOrNull { it.name == raw?.uppercase(Locale.US) } ?: NOT_STARTED
    }
}

enum class QuizMode(val title: String) {
    DAILY_QUEST("Daily Quest"),
    PRACTICE("Practice Quiz"),
    BOSS_BATTLE("Boss Battle"),
    MEMORY_REVIVAL("Memory Revival");

    companion object {
        fun fromRaw(raw: String?): QuizMode =
            entries.firstOrNull { it.name == raw?.uppercase(Locale.US) } ?: PRACTICE
    }
}

enum class QuestionType(val label: String) {
    MULTIPLE_CHOICE("Multiple Choice"),
    TRUE_FALSE("True or False"),
    FILL_BLANK("Fill in the Blank"),
    MATCHING("Match the Following"),
    SHORT_ANSWER("Short Answer");

    companion object {
        fun fromRaw(raw: String?): QuestionType =
            entries.firstOrNull { it.name == raw?.uppercase(Locale.US) } ?: MULTIPLE_CHOICE
    }
}

enum class RewardRarity(val label: String, val colorHex: Long) {
    COMMON("Common", 0xFF64748B),
    RARE("Rare", 0xFF2563EB),
    EPIC("Epic", 0xFF9333EA),
    LEGENDARY("Legendary", 0xFFF59E0B)
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Learner",
    val photoUrl: String = "",
    val totalXp: Long = 0L,
    val level: Long = 1L,
    val coins: Long = 0L,
    val currentStreak: Long = 0L,
    val longestStreak: Long = 0L,
    val lastStudyDate: String = "",
    val hearts: Long = 5L,
    @ServerTimestamp val lastHeartRefillAt: Timestamp? = null,
    val dailyQuestDate: String = "",
    val dailyQuestDone: Boolean = false,
    val dailyChestClaimedDate: String = "",
    val dailyQuestionCount: Long = 5L,
    val difficultyPref: String = DifficultyLevel.MEDIUM.name,
    val darkModePref: String = ThemeMode.SYSTEM.name,
    val profilePublic: Boolean = true,
    val aiCallsToday: Long = 0L,
    val aiCallsDateKey: String = "",
    val extraCallPurchasedDateKey: String = "",
    @get:PropertyName("isMasterMode")
    @PropertyName("isMasterMode")
    val isMasterMode: Boolean = false,
    val savedNormalHearts: Long = 5L,
    val savedNormalCoins: Long = 0L,
    val masterHeartsDateKey: String = "",
    val lastLeaderboardRewardWeek: String = "",
    val weeklyXp: Long = 0L,
    val weeklyXpWeekKey: String = "",
    val totalQuizzesCompleted: Long = 0L,
    val totalQuestionsAnswered: Long = 0L,
    val totalCorrectAnswers: Long = 0L,
    val totalLearningSeconds: Long = 0L,
    val bossesDefeated: Long = 0L,
    val unlockedAchievements: List<String> = emptyList(),
    val avatarGender: String = "BOY", // BOY | GIRL
    val equippedSkin: String = "skin_warm",
    val equippedHair: String = "hair_scout",
    val equippedOutfit: String = "outfit_emerald",
    val equippedAccessory: String = "acc_none",
    val equippedBackground: String = "bg_twilight",
    val ownedCosmetics: List<String> = listOf(
        "skin_warm", "skin_fair", "skin_amber", "skin_deep",
        "hair_scout", "hair_scholar", "hair_sage",
        "outfit_emerald", "outfit_indigo",
        "acc_none", "acc_glasses",
        "bg_twilight", "bg_meadow"
    ),
    val streakHistory: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val fileName: String = "",
    val collectionName: String = "General",
    val pageCount: Long = 1L,
    val wordCount: Long = 0L,
    val status: String = DocumentStatus.READY.name,
    val extractedText: String = "",
    val summary: String = "",
    val chapters: List<String> = emptyList(),
    val detectedTopics: List<String> = emptyList(),
    val selectedTopics: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TopicMastery(
    @DocumentId val id: String = "",
    val userId: String = "",
    val documentId: String = "",
    val topicName: String = "",
    val chapterName: String = "Core Concepts",
    val stage: String = TopicStage.NOT_STARTED.name,
    val masteryPercent: Long = 0L,
    val attempts: Long = 0L,
    val correctCount: Long = 0L,
    val consecutiveCorrect: Long = 0L,
    val repetitionStep: Long = 0L,
    val nextReviewEpochMs: Long = 0L,
    val bossDefeated: Boolean = false,
    @ServerTimestamp val lastStudiedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class QuizSessionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val mode: String = QuizMode.PRACTICE.name,
    val title: String = "",
    val difficulty: String = DifficultyLevel.MEDIUM.name,
    val topicNames: List<String> = emptyList(),
    val totalQuestions: Long = 0L,
    val correctCount: Long = 0L,
    val xpAwarded: Long = 0L,
    val durationSeconds: Long = 0L,
    val bossName: String = "",
    val bossDefeated: Boolean = false,
    val weakTopics: List<String> = emptyList(),
    val strongTopics: List<String> = emptyList(),
    val claimed: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DailyActivity(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val xpEarned: Long = 0L,
    val questionsAnswered: Long = 0L,
    val correctAnswers: Long = 0L,
    val minutesSpent: Long = 0L,
    val quizzesDone: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TutorMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val text: String = "",
    val docTitle: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val weeklyXp: Long = 0L,
    val weekKey: String = "",
    val lastWeekXp: Long = 0L,
    val lastWeekKey: String = "",
    val level: Long = 1L,
    val currentStreak: Long = 0L,
    val avatarGender: String = "BOY",
    val equippedOutfit: String = "outfit_emerald",
    val equippedAccessory: String = "acc_none",
    val equippedBackground: String = "bg_twilight",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun effectiveWeeklyXp(currentWeekKey: String): Long =
        if (weekKey == currentWeekKey) weeklyXp else 0L

    fun finalXpForWeek(targetWeekKey: String): Long = when {
        weekKey == targetWeekKey -> weeklyXp
        lastWeekKey == targetWeekKey -> lastWeekXp
        else -> 0L
    }
}

@Keep
@IgnoreExtraProperties
data class Flashcard(
    @DocumentId val id: String = "",
    val userId: String = "",
    val documentId: String = "",
    val docTitle: String = "",
    val topic: String = "",
    val front: String = "",
    val back: String = "",
    val hint: String = "",
    val mastered: Boolean = false,
    val reviewCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Friendship(
    @DocumentId val id: String = "",
    val userIds: List<String> = emptyList(),
    val requesterId: String = "",
    val recipientId: String = "",
    val requesterName: String = "",
    val requesterGender: String = "BOY",
    val requesterOutfit: String = "outfit_emerald",
    val requesterAccessory: String = "acc_none",
    val requesterBackground: String = "bg_twilight",
    val requesterLevel: Long = 1L,
    val recipientName: String = "",
    val recipientGender: String = "BOY",
    val recipientOutfit: String = "outfit_emerald",
    val recipientAccessory: String = "acc_none",
    val recipientBackground: String = "bg_twilight",
    val recipientLevel: Long = 1L,
    val status: String = "PENDING", // PENDING | ACCEPTED
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun otherUserId(myUid: String): String =
        if (requesterId == myUid) recipientId else requesterId

    fun otherName(myUid: String): String =
        if (requesterId == myUid) recipientName else requesterName

    fun otherGender(myUid: String): String =
        if (requesterId == myUid) recipientGender else requesterGender

    fun otherLevel(myUid: String): Long =
        if (requesterId == myUid) recipientLevel else requesterLevel

    fun otherOutfit(myUid: String): String =
        if (requesterId == myUid) recipientOutfit else requesterOutfit

    fun otherAccessory(myUid: String): String =
        if (requesterId == myUid) recipientAccessory else requesterAccessory

    fun otherBackground(myUid: String): String =
        if (requesterId == myUid) recipientBackground else requesterBackground
}

data class BattleQuestion(
    val id: String = "",
    val type: QuestionType = QuestionType.MULTIPLE_CHOICE,
    val topic: String = "",
    val difficulty: DifficultyLevel = DifficultyLevel.MEDIUM,
    val prompt: String = "",
    val options: List<String> = emptyList(),
    val correctAnswer: String = "",
    val timeLimitSeconds: Int = 20,
    val explanation: String = "",
    val sourceRef: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "type" to type.name,
        "topic" to topic.take(100),
        "difficulty" to difficulty.name,
        "prompt" to prompt.take(600),
        "options" to options.map { it.take(200) }.take(4),
        "correctAnswer" to correctAnswer.take(300),
        "timeLimitSeconds" to timeLimitSeconds.coerceIn(10, 60).toLong(),
        "explanation" to explanation.take(600),
        "sourceRef" to sourceRef.take(160)
    )

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun fromMap(map: Map<String, Any?>): BattleQuestion {
            val rawOptions = (map["options"] as? List<*>)
                ?.mapNotNull { it as? String }
                .orEmpty()
            return BattleQuestion(
                id = map["id"] as? String ?: "",
                type = QuestionType.fromRaw(map["type"] as? String),
                topic = map["topic"] as? String ?: "General",
                difficulty = DifficultyLevel.fromRaw(map["difficulty"] as? String),
                prompt = map["prompt"] as? String ?: "",
                options = rawOptions,
                correctAnswer = map["correctAnswer"] as? String ?: "",
                timeLimitSeconds = ((map["timeLimitSeconds"] as? Number)?.toInt() ?: 20).coerceIn(10, 60),
                explanation = map["explanation"] as? String ?: "",
                sourceRef = map["sourceRef"] as? String ?: ""
            )
        }
    }
}

data class BattleAnswerEntry(
    val correct: Boolean = false,
    val timeMs: Long = 0L
) {
    fun toMap(): Map<String, Any> = mapOf(
        "correct" to correct,
        "timeMs" to timeMs.coerceIn(0L, 120_000L)
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): BattleAnswerEntry = BattleAnswerEntry(
            correct = map["correct"] as? Boolean ?: false,
            timeMs = ((map["timeMs"] as? Number)?.toLong() ?: 0L).coerceIn(0L, 120_000L)
        )
    }
}

data class BattleQuestionBreakdown(
    val questionIndex: Int,
    val myCorrect: Boolean,
    val myTimeMs: Long,
    val myPoints: Long,
    val rivalCorrect: Boolean,
    val rivalTimeMs: Long,
    val rivalPoints: Long
)

@Keep
@IgnoreExtraProperties
data class FriendBattle(
    @DocumentId val id: String = "",
    val participantIds: List<String> = emptyList(),
    val challengerId: String = "",
    val challengerName: String = "",
    val challengerGender: String = "BOY",
    val challengerOutfit: String = "outfit_emerald",
    val challengerAccessory: String = "acc_none",
    val challengerBackground: String = "bg_twilight",
    val opponentId: String = "",
    val opponentName: String = "",
    val opponentGender: String = "BOY",
    val opponentOutfit: String = "outfit_emerald",
    val opponentAccessory: String = "acc_none",
    val opponentBackground: String = "bg_twilight",
    val docTitle: String = "",
    val studyDocId: String = "",
    val studyGuide: String = "",
    val status: String = "LOBBY", // LOBBY | CHALLENGED | IN_PROGRESS | COMPLETED | DECLINED
    val challengerReady: Boolean = false,
    val opponentReady: Boolean = false,
    val challengerStudyChoice: String = "PENDING", // PENDING | LEARN | SKIP
    val opponentStudyChoice: String = "PENDING",
    val questions: List<Map<String, Any>> = emptyList(),
    val challengerAnswers: List<Map<String, Any>> = emptyList(),
    val opponentAnswers: List<Map<String, Any>> = emptyList(),
    val challengerScore: Long = 0L,
    val challengerPoints: Long = 0L,
    val challengerTotalTimeMs: Long = 0L,
    val challengerFinished: Boolean = false,
    val challengerSettled: Boolean = false,
    val opponentScore: Long = 0L,
    val opponentPoints: Long = 0L,
    val opponentTotalTimeMs: Long = 0L,
    val opponentFinished: Boolean = false,
    val opponentSettled: Boolean = false,
    val winnerId: String = "",
    val loserId: String = "",
    val xpStake: Long = 50L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedQuestions(): List<BattleQuestion> = questions.map { BattleQuestion.fromMap(it) }
    fun parsedChallengerAnswers(): List<BattleAnswerEntry> = challengerAnswers.map { BattleAnswerEntry.fromMap(it) }
    fun parsedOpponentAnswers(): List<BattleAnswerEntry> = opponentAnswers.map { BattleAnswerEntry.fromMap(it) }

    fun myFinished(myUid: String): Boolean = if (challengerId == myUid) challengerFinished else opponentFinished
    fun mySettled(myUid: String): Boolean = if (challengerId == myUid) challengerSettled else opponentSettled
    fun myReady(myUid: String): Boolean = if (challengerId == myUid) challengerReady else opponentReady
    fun rivalReady(myUid: String): Boolean = if (challengerId == myUid) opponentReady else challengerReady
    fun myStudyChoice(myUid: String): String = if (challengerId == myUid) challengerStudyChoice else opponentStudyChoice
    fun rivalStudyChoice(myUid: String): String = if (challengerId == myUid) opponentStudyChoice else challengerStudyChoice
    fun myScore(myUid: String): Long = if (challengerId == myUid) challengerScore else opponentScore
    fun myPoints(myUid: String): Long = if (challengerId == myUid) challengerPoints else opponentPoints
    fun myTimeMs(myUid: String): Long = if (challengerId == myUid) challengerTotalTimeMs else opponentTotalTimeMs
    fun rivalName(myUid: String): String = if (challengerId == myUid) opponentName else challengerName
    fun rivalGender(myUid: String): String = if (challengerId == myUid) opponentGender else challengerGender
    fun rivalScore(myUid: String): Long = if (challengerId == myUid) opponentScore else challengerScore
    fun rivalPoints(myUid: String): Long = if (challengerId == myUid) opponentPoints else challengerPoints
    fun rivalTimeMs(myUid: String): Long = if (challengerId == myUid) opponentTotalTimeMs else challengerTotalTimeMs
    fun rivalFinished(myUid: String): Boolean = if (challengerId == myUid) opponentFinished else challengerFinished
    fun rivalOutfit(myUid: String): String = if (challengerId == myUid) opponentOutfit else challengerOutfit
    fun rivalAccessory(myUid: String): String = if (challengerId == myUid) opponentAccessory else challengerAccessory
    fun rivalBackground(myUid: String): String = if (challengerId == myUid) opponentBackground else challengerBackground

    fun computeBreakdown(myUid: String): List<BattleQuestionBreakdown> {
        val isChallenger = challengerId == myUid
        val myAns = if (isChallenger) parsedChallengerAnswers() else parsedOpponentAnswers()
        val rivalAns = if (isChallenger) parsedOpponentAnswers() else parsedChallengerAnswers()
        val count = maxOf(questions.size, maxOf(myAns.size, rivalAns.size)).coerceAtMost(5)
        return (0 until count).map { i ->
            val m = myAns.getOrNull(i) ?: BattleAnswerEntry(false, 0L)
            val r = rivalAns.getOrNull(i) ?: BattleAnswerEntry(false, 0L)
            val (mPts, rPts) = GameCatalog.scoreQuestionPair(m.correct, m.timeMs, r.correct, r.timeMs)
            BattleQuestionBreakdown(
                questionIndex = i,
                myCorrect = m.correct,
                myTimeMs = m.timeMs,
                myPoints = mPts,
                rivalCorrect = r.correct,
                rivalTimeMs = r.timeMs,
                rivalPoints = rPts
            )
        }
    }
}

// --- Domain models for active AI Quizzes & Rewards (in-memory during session) ---

data class MatchingPair(
    val left: String,
    val right: String
)

data class QuizQuestion(
    val id: String,
    val type: QuestionType,
    val topic: String,
    val difficulty: DifficultyLevel,
    val prompt: String,
    val options: List<String> = emptyList(),
    val correctAnswer: String = "",
    val matchPairs: List<MatchingPair> = emptyList(),
    val hint: String = "",
    val explanation: String = "",
    val sourceRef: String = ""
)

data class ActiveQuiz(
    val sessionId: String,
    val mode: QuizMode,
    val title: String,
    val difficulty: DifficultyLevel,
    val documentId: String = "",
    val bossName: String = "",
    val loseHeartsOnWrong: Boolean = true,
    val questions: List<QuizQuestion>
)

data class QuizResultSummary(
    val sessionId: String,
    val mode: QuizMode,
    val title: String,
    val totalQuestions: Int,
    val correctCount: Int,
    val xpEarned: Long,
    val coinsEarned: Long,
    val previousLevel: Long,
    val newLevel: Long,
    val newAchievements: List<AchievementDef>,
    val strongTopics: List<String>,
    val weakTopics: List<String>,
    val bossName: String = "",
    val bossDefeated: Boolean = false,
    val dailyChestUnlocked: Boolean = false,
    val streakUpdatedTo: Long = 0L,
    val streakMilestoneHit: StreakMilestone? = null,
    val heartsRestored: Int = 0
)

data class ChestReward(
    val rarity: RewardRarity,
    val bonusXp: Long,
    val coins: Long,
    val cosmetic: AvatarCosmetic?,
    val convertedDuplicate: Boolean = false
)

data class LeaderboardRewardTier(
    val rank: Int,
    val title: String,
    val bonusXp: Long,
    val bonusCoins: Long,
    val crateRarity: RewardRarity,
    val crateName: String,
    val duplicateBonusCoins: Long
)

data class WinnerCrateReward(
    val rank: Int,
    val tierTitle: String,
    val crateName: String,
    val rarity: RewardRarity,
    val bonusXp: Long,
    val coins: Long,
    val cosmetic: AvatarCosmetic?,
    val convertedDuplicate: Boolean = false
)

data class DocumentAnalysisResult(
    val summary: String,
    val chapters: List<String>,
    val topics: List<String>,
    val ocrText: String = ""
)

data class AchievementDef(
    val id: String,
    val title: String,
    val description: String,
    val rarity: RewardRarity,
    val iconKey: String,
    val targetLabel: String
)

data class StreakMilestone(
    val days: Long,
    val title: String,
    val bonusCoins: Long
)

data class AvatarCosmetic(
    val id: String,
    val slot: CosmeticSlot,
    val name: String,
    val rarity: RewardRarity,
    val coinPrice: Long,
    val unlockHint: String,
    val primaryHex: Long,
    val accentHex: Long = 0xFFFFFFFF
)

enum class CosmeticSlot(val label: String) {
    SKIN("Skin"),
    HAIR("Hair"),
    OUTFIT("Outfit"),
    ACCESSORY("Accessory"),
    BACKGROUND("Backdrop")
}

object GameCatalog {
    const val MAX_HEARTS = 5L
    const val MASTER_MAX_HEARTS = 500L
    const val MASTER_COINS = 10_000_000L
    const val MAX_COINS = 10_000_000L
    const val MAX_LEVEL = 50L
    const val HEART_REFILL_MINUTES = 30L
    const val DAILY_AI_CALL_LIMIT = 10L
    const val EXTRA_CALL_COIN_COST = 150L
    const val BATTLE_XP_STAKE = 50L
    const val BATTLE_QUESTION_COUNT = 5
    const val BATTLE_FAST_POINTS = 10L
    const val BATTLE_SLOW_POINTS = 5L
    val SPACED_REPETITION_DAYS = longArrayOf(1L, 3L, 7L, 14L, 30L)

    /**
     * Speed-based battle scoring per question:
     * - Wrong/timeout: 0 points
     * - Only one right: 10 points vs 0
     * - Both right: faster gets 10 points, slower gets 5 points (exact ms tie: both get 10)
     */
    fun scoreQuestionPair(
        aCorrect: Boolean,
        aTimeMs: Long,
        bCorrect: Boolean,
        bTimeMs: Long
    ): Pair<Long, Long> = when {
        aCorrect && !bCorrect -> BATTLE_FAST_POINTS to 0L
        !aCorrect && bCorrect -> 0L to BATTLE_FAST_POINTS
        !aCorrect && !bCorrect -> 0L to 0L
        aTimeMs < bTimeMs -> BATTLE_FAST_POINTS to BATTLE_SLOW_POINTS
        bTimeMs < aTimeMs -> BATTLE_SLOW_POINTS to BATTLE_FAST_POINTS
        else -> BATTLE_FAST_POINTS to BATTLE_FAST_POINTS
    }

    fun formatCompactCoins(coins: Long): String = when {
        coins >= 1_000_000L -> {
            val m = coins / 1_000_000.0
            if (coins % 1_000_000L == 0L) "${coins / 1_000_000L}M" else String.format(Locale.US, "%.1fM", m)
        }
        coins >= 10_000L -> String.format(Locale.US, "%.1fK", coins / 1_000.0)
        else -> coins.toString()
    }

    fun battleTimeLimitSeconds(type: QuestionType, difficulty: DifficultyLevel): Int = when (type) {
        QuestionType.TRUE_FALSE -> 12
        QuestionType.MULTIPLE_CHOICE -> when (difficulty) {
            DifficultyLevel.EASY -> 15
            DifficultyLevel.MEDIUM -> 20
            DifficultyLevel.HARD -> 25
            DifficultyLevel.EXPERT -> 30
        }
        QuestionType.FILL_BLANK -> 22
        QuestionType.SHORT_ANSWER -> 30
        QuestionType.MATCHING -> 35
    }

    val STREAK_MILESTONES = listOf(
        StreakMilestone(3L, "First Steps", 30L),
        StreakMilestone(7L, "One Week Warrior", 75L),
        StreakMilestone(14L, "Consistent Learner", 150L),
        StreakMilestone(30L, "Dedicated Scholar", 300L),
        StreakMilestone(100L, "Learning Legend", 750L),
        StreakMilestone(365L, "Legendary Streak", 1500L)
    )

    val LEADERBOARD_REWARD_TIERS = listOf(
        LeaderboardRewardTier(1, "Champion", 500L, 500L, RewardRarity.LEGENDARY, "Legendary Winner Crate", 250L),
        LeaderboardRewardTier(2, "Runner-Up", 300L, 300L, RewardRarity.EPIC, "Epic Winner Crate", 150L),
        LeaderboardRewardTier(3, "Third Place", 150L, 150L, RewardRarity.RARE, "Rare Winner Crate", 100L)
    )

    fun leaderboardRewardForRank(rank: Int): LeaderboardRewardTier? =
        LEADERBOARD_REWARD_TIERS.firstOrNull { it.rank == rank }

    fun levelTitle(level: Long): String = when {
        level <= 1L -> "Beginner"
        level in 2L..4L -> "Curious Learner"
        level in 5L..7L -> "Knowledge Seeker"
        level in 8L..10L -> "Scholar"
        level in 11L..14L -> "Adept"
        level in 15L..19L -> "Expert"
        level in 20L..24L -> "Strategist"
        level in 25L..29L -> "Master"
        level in 30L..34L -> "Grandmaster"
        level in 35L..39L -> "Sage"
        level in 40L..44L -> "Archmage"
        level in 45L..47L -> "Imperial Scholar"
        level in 48L..49L -> "Sovereign"
        else -> "King"
    }

    /** Cumulative XP required to reach a given level (capped at Level 50 = King). */
    fun xpForLevel(level: Long): Long {
        val target = level.coerceIn(1L, MAX_LEVEL)
        if (target <= 1L) return 0L
        var total = 0L
        for (l in 1L until target) {
            total += 120L + (l - 1L) * 65L
        }
        return total
    }

    fun computeLevel(totalXp: Long): Long {
        var lvl = 1L
        while (lvl < MAX_LEVEL && totalXp >= xpForLevel(lvl + 1L)) {
            lvl++
        }
        return lvl
    }

    fun xpProgressInCurrentLevel(totalXp: Long): Pair<Long, Long> {
        val lvl = computeLevel(totalXp)
        if (lvl >= MAX_LEVEL) {
            return 1L to 1L
        }
        val floor = xpForLevel(lvl)
        val ceil = xpForLevel(lvl + 1L)
        return (totalXp - floor) to maxOf(1L, ceil - floor)
    }

    fun bossNameForChapter(@Suppress("UNUSED_PARAMETER") subject: String): String =
        "Kathan The King"

    val ACHIEVEMENTS = listOf(
        // Quizzes Completed (1-11)
        AchievementDef("first_quiz", "First Quest", "Complete your first quiz.", RewardRarity.COMMON, "flag", "1 quiz"),
        AchievementDef("quizzes_5", "Quiz Starter", "Complete 5 quizzes.", RewardRarity.COMMON, "flag", "5 quizzes"),
        AchievementDef("quizzes_10", "Regular Challenger", "Complete 10 quizzes.", RewardRarity.RARE, "flag", "10 quizzes"),
        AchievementDef("quizzes_15", "Momentum Builder", "Complete 15 quizzes.", RewardRarity.RARE, "flag", "15 quizzes"),
        AchievementDef("quizzes_25", "Seasoned Student", "Complete 25 quizzes.", RewardRarity.RARE, "medal", "25 quizzes"),
        AchievementDef("quizzes_50", "Half-Century Hero", "Complete 50 quizzes.", RewardRarity.EPIC, "medal", "50 quizzes"),
        AchievementDef("quizzes_75", "Dedicated Ace", "Complete 75 quizzes.", RewardRarity.EPIC, "medal", "75 quizzes"),
        AchievementDef("dedicated_100", "Dedicated Learner", "Complete 100 quizzes.", RewardRarity.LEGENDARY, "medal", "100 quizzes"),
        AchievementDef("quizzes_150", "Relentless Scholar", "Complete 150 quizzes.", RewardRarity.LEGENDARY, "trophy", "150 quizzes"),
        AchievementDef("quizzes_250", "Exam Marathoner", "Complete 250 quizzes.", RewardRarity.LEGENDARY, "trophy", "250 quizzes"),
        AchievementDef("quizzes_500", "Eternal Student", "Complete 500 quizzes.", RewardRarity.LEGENDARY, "crown", "500 quizzes"),
        // Accuracy & Perfection (12)
        AchievementDef("perfect_score", "Flawless Mind", "Score 100% on any quiz.", RewardRarity.RARE, "stars", "100% score"),
        // Streaks (13-22)
        AchievementDef("streak_3", "Three-Day Spark", "Study for 3 consecutive days.", RewardRarity.COMMON, "flame", "3-day streak"),
        AchievementDef("streak_5", "High Five Streak", "Study for 5 consecutive days.", RewardRarity.COMMON, "flame", "5-day streak"),
        AchievementDef("streak_7", "Seven-Day Flame", "Study for 7 consecutive days.", RewardRarity.RARE, "flame", "7-day streak"),
        AchievementDef("streak_14", "Fortnight Focus", "Study for 14 consecutive days.", RewardRarity.RARE, "flame", "14-day streak"),
        AchievementDef("streak_21", "Habit Formed", "Study for 21 consecutive days.", RewardRarity.EPIC, "flame", "21-day streak"),
        AchievementDef("streak_30", "Monthly Scholar", "Study for 30 consecutive days.", RewardRarity.EPIC, "flame", "30-day streak"),
        AchievementDef("streak_60", "Iron Discipline", "Study for 60 consecutive days.", RewardRarity.EPIC, "flame", "60-day streak"),
        AchievementDef("streak_100", "Century Streak", "Study for 100 consecutive days.", RewardRarity.LEGENDARY, "crown", "100-day streak"),
        AchievementDef("streak_180", "Half-Year Flame", "Study for 180 consecutive days.", RewardRarity.LEGENDARY, "crown", "180-day streak"),
        AchievementDef("streak_365", "Immortal Streak", "Study for 365 consecutive days.", RewardRarity.LEGENDARY, "crown", "365-day streak"),
        // Study PDFs (23-27)
        AchievementDef("bookworm_1", "First Scroll", "Upload your first study PDF.", RewardRarity.COMMON, "book", "1 PDF"),
        AchievementDef("bookworm_3", "Chapter Builder", "Upload 3 study PDFs.", RewardRarity.COMMON, "book", "3 PDFs"),
        AchievementDef("bookworm", "Bookworm", "Upload 5 study PDFs.", RewardRarity.RARE, "book", "5 PDFs"),
        AchievementDef("bookworm_10", "Library Keeper", "Upload 10 study PDFs.", RewardRarity.EPIC, "book", "10 PDFs"),
        AchievementDef("bookworm_20", "Grand Archivist", "Upload 20 study PDFs.", RewardRarity.LEGENDARY, "book", "20 PDFs"),
        // Topics Explored (28-30)
        AchievementDef("explorer", "Topic Explorer", "Practice 5 different topics.", RewardRarity.COMMON, "compass", "5 topics"),
        AchievementDef("explorer_15", "Syllabus Scout", "Practice 15 different topics.", RewardRarity.RARE, "compass", "15 topics"),
        AchievementDef("explorer_30", "Broad Thinker", "Practice 30 different topics.", RewardRarity.EPIC, "compass", "30 topics"),
        // Topics Mastered (31-33)
        AchievementDef("master_topic_1", "First Mastery", "Master 1 topic in Skill Tree.", RewardRarity.COMMON, "stars", "1 mastered"),
        AchievementDef("master_topic_5", "Skill Crafter", "Master 5 topics in Skill Tree.", RewardRarity.RARE, "stars", "5 mastered"),
        AchievementDef("master_topic_15", "Master Strategist", "Master 15 topics in Skill Tree.", RewardRarity.LEGENDARY, "crown", "15 mastered"),
        // Boss Battles (34-39)
        AchievementDef("boss_slayer", "Boss Slayer", "Defeat your first chapter boss.", RewardRarity.EPIC, "shield", "1 boss"),
        AchievementDef("boss_3", "King Challenger", "Defeat 3 chapter bosses.", RewardRarity.EPIC, "shield", "3 bosses"),
        AchievementDef("boss_5", "Throne Contender", "Defeat 5 chapter bosses.", RewardRarity.EPIC, "shield", "5 bosses"),
        AchievementDef("boss_10", "Crown Breaker", "Defeat 10 chapter bosses.", RewardRarity.LEGENDARY, "shield", "10 bosses"),
        AchievementDef("boss_25", "Sovereign Slayer", "Defeat 25 chapter bosses.", RewardRarity.LEGENDARY, "crown", "25 bosses"),
        AchievementDef("boss_50", "Mythic Conqueror", "Defeat 50 chapter bosses.", RewardRarity.LEGENDARY, "crown", "50 bosses"),
        // RPG Levels (40-45)
        AchievementDef("level_5", "Rising Expert", "Reach RPG Level 5.", RewardRarity.COMMON, "trophy", "Level 5"),
        AchievementDef("level_10", "Knowledge Master", "Reach RPG Level 10.", RewardRarity.RARE, "crown", "Level 10"),
        AchievementDef("level_20", "Veteran Strategist", "Reach RPG Level 20.", RewardRarity.EPIC, "trophy", "Level 20"),
        AchievementDef("level_30", "Grandmaster Mind", "Reach RPG Level 30.", RewardRarity.EPIC, "crown", "Level 30"),
        AchievementDef("level_40", "Archmage Scholar", "Reach RPG Level 40.", RewardRarity.LEGENDARY, "crown", "Level 40"),
        AchievementDef("level_50", "The King", "Reach maximum Level 50 (King).", RewardRarity.LEGENDARY, "crown", "Level 50"),
        // Questions Answered (46-52)
        AchievementDef("questions_50", "Curious Mind", "Answer 50 total questions.", RewardRarity.COMMON, "compass", "50 answers"),
        AchievementDef("questions_100", "Century Thinker", "Answer 100 total questions.", RewardRarity.COMMON, "compass", "100 answers"),
        AchievementDef("questions_250", "Sharp Reflex", "Answer 250 total questions.", RewardRarity.RARE, "stars", "250 answers"),
        AchievementDef("questions_500", "Quiz Veteran", "Answer 500 total questions.", RewardRarity.EPIC, "medal", "500 answers"),
        AchievementDef("questions_1000", "Thousand Answers", "Answer 1,000 total questions.", RewardRarity.LEGENDARY, "trophy", "1,000 answers"),
        AchievementDef("questions_1500", "Unstoppable Brain", "Answer 1,500 total questions.", RewardRarity.LEGENDARY, "trophy", "1,500 answers"),
        AchievementDef("questions_2500", "Oracle of Knowledge", "Answer 2,500 total questions.", RewardRarity.LEGENDARY, "crown", "2,500 answers"),
        // Correct Answers (53-57)
        AchievementDef("correct_50", "Quick Learner", "Get 50 correct answers.", RewardRarity.COMMON, "stars", "50 correct"),
        AchievementDef("correct_100", "Century Correct", "Get 100 correct answers.", RewardRarity.RARE, "stars", "100 correct"),
        AchievementDef("correct_250", "Razor Focus", "Get 250 correct answers.", RewardRarity.EPIC, "stars", "250 correct"),
        AchievementDef("correct_500", "Precision Scholar", "Get 500 correct answers.", RewardRarity.LEGENDARY, "stars", "500 correct"),
        AchievementDef("correct_1000", "Grand Precision", "Get 1,000 correct answers.", RewardRarity.LEGENDARY, "crown", "1,000 correct"),
        // Total XP (58-64)
        AchievementDef("xp_500", "First Milestone", "Earn 500 total XP.", RewardRarity.COMMON, "trophy", "500 XP"),
        AchievementDef("xp_1000", "Rising Aura", "Earn 1,000 total XP.", RewardRarity.COMMON, "trophy", "1,000 XP"),
        AchievementDef("xp_2500", "Bright Scholar", "Earn 2,500 total XP.", RewardRarity.RARE, "trophy", "2,500 XP"),
        AchievementDef("xp_5000", "Starlight Scholar", "Earn 5,000 total XP.", RewardRarity.EPIC, "trophy", "5,000 XP"),
        AchievementDef("xp_10000", "Royal Aura", "Earn 10,000 total XP.", RewardRarity.EPIC, "crown", "10,000 XP"),
        AchievementDef("xp_20000", "Imperial XP", "Earn 20,000 total XP.", RewardRarity.LEGENDARY, "crown", "20,000 XP"),
        AchievementDef("xp_50000", "Legendary Sovereign", "Earn 50,000 total XP.", RewardRarity.LEGENDARY, "crown", "50,000 XP"),
        // Study Time (65-67)
        AchievementDef("study_30m", "Focused Half-Hour", "Study for 30 total minutes.", RewardRarity.COMMON, "compass", "30m studied"),
        AchievementDef("study_2h", "Deep Work", "Study for 2 total hours.", RewardRarity.RARE, "book", "2h studied"),
        AchievementDef("study_10h", "Iron Focus", "Study for 10 total hours.", RewardRarity.LEGENDARY, "crown", "10h studied"),
        // Cosmetics & Coins (68-75)
        AchievementDef("collector_10", "Style Starter", "Own 10 avatar cosmetics.", RewardRarity.COMMON, "gem", "10 items"),
        AchievementDef("collector", "Grand Collector", "Own 15 avatar cosmetics.", RewardRarity.EPIC, "gem", "15 items"),
        AchievementDef("collector_20", "Fashion Scholar", "Own 20 avatar cosmetics.", RewardRarity.EPIC, "gem", "20 items"),
        AchievementDef("collector_25", "Wardrobe Legend", "Own 25 avatar cosmetics.", RewardRarity.LEGENDARY, "gem", "25 items"),
        AchievementDef("collector_30", "Royal Vault", "Own 30 avatar cosmetics.", RewardRarity.LEGENDARY, "crown", "30 items"),
        AchievementDef("coins_200", "Smart Saver", "Hold 200 or more Quest Coins.", RewardRarity.COMMON, "gem", "200 coins"),
        AchievementDef("coins_500", "Coin Hoarder", "Hold 500 or more Quest Coins.", RewardRarity.RARE, "gem", "500 coins"),
        AchievementDef("coins_1000", "Golden Vault", "Hold 1,000 or more Quest Coins.", RewardRarity.EPIC, "gem", "1,000 coins"),
        AchievementDef("coins_2500", "Royal Treasurer", "Hold 2,500 or more Quest Coins.", RewardRarity.LEGENDARY, "crown", "2,500 coins"),
        // Daily Chest, Weekly Leaderboard & Social Battles (76-80)
        AchievementDef("chest_opener", "Treasure Hunter", "Open a Daily Mystery Chest.", RewardRarity.COMMON, "gem", "1 chest"),
        AchievementDef("battle_victor", "Arena Victor", "Win a 1v1 Friend Battle.", RewardRarity.EPIC, "shield", "1 battle win"),
        AchievementDef("lb_top3", "Podium Finish", "Claim a Top-3 Weekly Winner Crate.", RewardRarity.EPIC, "trophy", "Top 3 weekly"),
        AchievementDef("lb_champion", "Weekly Champion", "Finish #1 and claim the Champion Crate.", RewardRarity.LEGENDARY, "crown", "#1 weekly")
    )

    val COSMETICS = listOf(
        // Skins
        AvatarCosmetic("skin_fair", CosmeticSlot.SKIN, "Porcelain", RewardRarity.COMMON, 0L, "Starter", 0xFFF7D5BE, 0xFFE6B79A),
        AvatarCosmetic("skin_warm", CosmeticSlot.SKIN, "Sunlit", RewardRarity.COMMON, 0L, "Starter", 0xFFE8B48A, 0xFFC99065),
        AvatarCosmetic("skin_amber", CosmeticSlot.SKIN, "Amber", RewardRarity.COMMON, 0L, "Starter", 0xFFC68652, 0xFF9F6336),
        AvatarCosmetic("skin_deep", CosmeticSlot.SKIN, "Espresso", RewardRarity.COMMON, 0L, "Starter", 0xFF835035, 0xFF613923),
        // Hair
        AvatarCosmetic("hair_scout", CosmeticSlot.HAIR, "Scout Crop", RewardRarity.COMMON, 0L, "Starter", 0xFF2E233A, 0xFF4B3A5E),
        AvatarCosmetic("hair_scholar", CosmeticSlot.HAIR, "Academy Wave", RewardRarity.COMMON, 0L, "Starter", 0xFF5A3724, 0xFF7B4F37),
        AvatarCosmetic("hair_sage", CosmeticSlot.HAIR, "Silver Sage", RewardRarity.COMMON, 0L, "Starter", 0xFFD9E1EE, 0xFF9AA8C2),
        AvatarCosmetic("hair_ember", CosmeticSlot.HAIR, "Copper Flame", RewardRarity.RARE, 80L, "Chest or 80 coins", 0xFFC84B31, 0xFFF08A5D),
        AvatarCosmetic("hair_astral", CosmeticSlot.HAIR, "Astral Teal", RewardRarity.EPIC, 140L, "Chest or 140 coins", 0xFF0D9488, 0xFF5EEAD4),
        AvatarCosmetic("hair_royal_gold", CosmeticSlot.HAIR, "Solar Crown Locks", RewardRarity.LEGENDARY, 600L, "600 coins", 0xFFF59E0B, 0xFFFEF08A),
        AvatarCosmetic("hair_obsidian", CosmeticSlot.HAIR, "Midnight Sovereign", RewardRarity.LEGENDARY, 950L, "950 coins", 0xFF0F172A, 0xFF8B5CF6),
        AvatarCosmetic("hair_phoenix", CosmeticSlot.HAIR, "Phoenix Crest", RewardRarity.LEGENDARY, 1500L, "1,500 coins", 0xFFDC2626, 0xFFFBBF24),
        AvatarCosmetic("hair_void_star", CosmeticSlot.HAIR, "Nebula Crown Locks", RewardRarity.LEGENDARY, 2100L, "2,100 coins", 0xFF312E81, 0xFFC084FC),
        // Outfits
        AvatarCosmetic("outfit_emerald", CosmeticSlot.OUTFIT, "Ranger Cloak", RewardRarity.COMMON, 0L, "Starter", 0xFF0E9F6E, 0xFFF59E0B),
        AvatarCosmetic("outfit_indigo", CosmeticSlot.OUTFIT, "Academy Tunic", RewardRarity.COMMON, 0L, "Starter", 0xFF3949AB, 0xFF81D4FA),
        AvatarCosmetic("outfit_crimson", CosmeticSlot.OUTFIT, "Guardian Mantle", RewardRarity.RARE, 100L, "Chest or 100 coins", 0xFFBE123C, 0xFFFCD34D),
        AvatarCosmetic("outfit_royal", CosmeticSlot.OUTFIT, "Royal Archivist", RewardRarity.EPIC, 180L, "Boss or 180 coins", 0xFF5B21B6, 0xFFFBBF24),
        AvatarCosmetic("outfit_starlight", CosmeticSlot.OUTFIT, "Starlight Regalia", RewardRarity.LEGENDARY, 320L, "Chest or 320 coins", 0xFF0F172A, 0xFF34D399),
        AvatarCosmetic("outfit_emperor", CosmeticSlot.OUTFIT, "Emperor Silk", RewardRarity.LEGENDARY, 750L, "750 coins", 0xFF7F1D1D, 0xFFFBBF24),
        AvatarCosmetic("outfit_celestial", CosmeticSlot.OUTFIT, "Celestial Armor", RewardRarity.LEGENDARY, 1200L, "1,200 coins", 0xFF1E3A8A, 0xFF38BDF8),
        AvatarCosmetic("outfit_dragon_scale", CosmeticSlot.OUTFIT, "Dragonscale Mantle", RewardRarity.LEGENDARY, 1800L, "1,800 coins", 0xFF450A0A, 0xFFF59E0B),
        AvatarCosmetic("outfit_sovereign", CosmeticSlot.OUTFIT, "King's Imperial Robe", RewardRarity.LEGENDARY, 2000L, "2,000 coins", 0xFF18181B, 0xFFF59E0B),
        AvatarCosmetic("outfit_phoenix_regalia", CosmeticSlot.OUTFIT, "Solar Phoenix Coat", RewardRarity.LEGENDARY, 2400L, "2,400 coins", 0xFFEA580C, 0xFFFEF08A),
        // Accessories
        AvatarCosmetic("acc_none", CosmeticSlot.ACCESSORY, "None", RewardRarity.COMMON, 0L, "Starter", 0xFF64748B),
        AvatarCosmetic("acc_glasses", CosmeticSlot.ACCESSORY, "Scholar Specs", RewardRarity.COMMON, 0L, "Starter", 0xFFF59E0B),
        AvatarCosmetic("acc_scarf", CosmeticSlot.ACCESSORY, "Amber Scarf", RewardRarity.RARE, 70L, "Chest or 70 coins", 0xFFF97316),
        AvatarCosmetic("acc_hat", CosmeticSlot.ACCESSORY, "Arcane Hat", RewardRarity.EPIC, 150L, "Chest or 150 coins", 0xFF312E81, 0xFFFBBF24),
        AvatarCosmetic("acc_laurel", CosmeticSlot.ACCESSORY, "Golden Laurel", RewardRarity.EPIC, 200L, "Streak or 200 coins", 0xFFF59E0B),
        AvatarCosmetic("acc_crown", CosmeticSlot.ACCESSORY, "Legend Crown", RewardRarity.LEGENDARY, 350L, "Boss or 350 coins", 0xFFFBBF24, 0xFF10B981),
        AvatarCosmetic("acc_halo", CosmeticSlot.ACCESSORY, "Radiant Halo", RewardRarity.EPIC, 500L, "500 coins", 0xFFFDE047, 0xFFF59E0B),
        AvatarCosmetic("acc_diamond_crown", CosmeticSlot.ACCESSORY, "Imperial Diamond Crown", RewardRarity.LEGENDARY, 1100L, "1,100 coins", 0xFF38BDF8, 0xFFE0F2FE),
        AvatarCosmetic("acc_wings_aureole", CosmeticSlot.ACCESSORY, "Seraphic Wings Halo", RewardRarity.LEGENDARY, 1900L, "1,900 coins", 0xFFFDE047, 0xFFF59E0B),
        AvatarCosmetic("acc_kings_diadem", CosmeticSlot.ACCESSORY, "Kathan's Royal Diadem", RewardRarity.LEGENDARY, 2500L, "2,500 coins", 0xFFF59E0B, 0xFFEF4444),
        AvatarCosmetic("acc_celestial_visor", CosmeticSlot.ACCESSORY, "Astral Starlight Crown", RewardRarity.LEGENDARY, 2800L, "2,800 coins", 0xFFE0F2FE, 0xFF38BDF8),
        // Backgrounds
        AvatarCosmetic("bg_twilight", CosmeticSlot.BACKGROUND, "Twilight Spire", RewardRarity.COMMON, 0L, "Starter", 0xFF1E2547, 0xFF0F766E),
        AvatarCosmetic("bg_meadow", CosmeticSlot.BACKGROUND, "Jade Meadow", RewardRarity.COMMON, 0L, "Starter", 0xFF065F46, 0xFF34D399),
        AvatarCosmetic("bg_aurora", CosmeticSlot.BACKGROUND, "Aurora Veil", RewardRarity.RARE, 90L, "Chest or 90 coins", 0xFF1D4ED8, 0xFF2DD4BF),
        AvatarCosmetic("bg_ember", CosmeticSlot.BACKGROUND, "Lantern Dusk", RewardRarity.EPIC, 160L, "Chest or 160 coins", 0xFF7C2D12, 0xFFF59E0B),
        AvatarCosmetic("bg_cosmic", CosmeticSlot.BACKGROUND, "Nebula Atlas", RewardRarity.LEGENDARY, 280L, "Chest or 280 coins", 0xFF1E1B4B, 0xFFA855F7),
        AvatarCosmetic("bg_golden_hall", CosmeticSlot.BACKGROUND, "Golden Throne Hall", RewardRarity.EPIC, 650L, "650 coins", 0xFF78350F, 0xFFFBBF24),
        AvatarCosmetic("bg_eclipse", CosmeticSlot.BACKGROUND, "Royal Eclipse", RewardRarity.LEGENDARY, 1400L, "1,400 coins", 0xFF09090B, 0xFFDC2626),
        AvatarCosmetic("bg_crimson_cosmos", CosmeticSlot.BACKGROUND, "Supernova Citadel", RewardRarity.LEGENDARY, 1800L, "1,800 coins", 0xFF7F1D1D, 0xFFF59E0B),
        AvatarCosmetic("bg_astral_palace", CosmeticSlot.BACKGROUND, "Astral Citadel", RewardRarity.LEGENDARY, 2200L, "2,200 coins", 0xFF0F172A, 0xFF38BDF8),
        AvatarCosmetic("bg_olympus_dawn", CosmeticSlot.BACKGROUND, "Olympus Zenith", RewardRarity.LEGENDARY, 2600L, "2,600 coins", 0xFF1E3A8A, 0xFFFBBF24)
    )

    fun cosmeticById(id: String): AvatarCosmetic =
        COSMETICS.firstOrNull { it.id == id } ?: COSMETICS.first()
}

object DateUtils {
    private fun formatter(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun todayKey(): String = formatter().format(Date())

    fun todayPacificKey(): String {
        val f = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        f.timeZone = TimeZone.getTimeZone("America/Los_Angeles")
        return f.format(Date())
    }

    fun currentWeekKey(): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("America/Los_Angeles"))
        cal.firstDayOfWeek = Calendar.MONDAY
        cal.minimalDaysInFirstWeek = 4
        val year = cal.weekYear
        val week = cal.get(Calendar.WEEK_OF_YEAR)
        return String.format(Locale.US, "%04d_W%02d", year, week)
    }

    fun previousWeekKey(): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("America/Los_Angeles"))
        cal.firstDayOfWeek = Calendar.MONDAY
        cal.minimalDaysInFirstWeek = 4
        cal.add(Calendar.DAY_OF_YEAR, -7)
        val year = cal.weekYear
        val week = cal.get(Calendar.WEEK_OF_YEAR)
        return String.format(Locale.US, "%04d_W%02d", year, week)
    }

    fun currentWeekShortLabel(): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("America/Los_Angeles"))
        cal.firstDayOfWeek = Calendar.MONDAY
        cal.minimalDaysInFirstWeek = 4
        val week = cal.get(Calendar.WEEK_OF_YEAR)
        return "Week $week"
    }

    fun previousWeekShortLabel(): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("America/Los_Angeles"))
        cal.firstDayOfWeek = Calendar.MONDAY
        cal.minimalDaysInFirstWeek = 4
        cal.add(Calendar.DAY_OF_YEAR, -7)
        val week = cal.get(Calendar.WEEK_OF_YEAR)
        return "Week $week"
    }

    fun msUntilNextWeekReset(): Long {
        val tz = TimeZone.getTimeZone("America/Los_Angeles")
        val now = Calendar.getInstance(tz)
        val nextMonday = Calendar.getInstance(tz).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis) {
                add(Calendar.DAY_OF_YEAR, 7)
            }
        }
        return maxOf(0L, nextMonday.timeInMillis - now.timeInMillis)
    }

    fun formatDaysHoursCountdown(ms: Long): String {
        val totalMin = maxOf(0L, ms / 60_000L)
        val days = totalMin / (60L * 24L)
        val hours = (totalMin % (60L * 24L)) / 60L
        val mins = totalMin % 60L
        return when {
            days > 0L -> "${days}d ${hours}h"
            hours > 0L -> "${hours}h ${mins}m"
            else -> "${mins}m"
        }
    }

    fun dateKeyDaysAgo(daysAgo: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
        return formatter().format(cal.time)
    }

    fun shortDayLabel(dateKey: String): String = runCatching {
        val d = formatter().parse(dateKey) ?: return@runCatching "?"
        SimpleDateFormat("EEE", Locale.US).format(d)
    }.getOrDefault("?")

    fun isYesterday(previousDateKey: String, todayKey: String): Boolean = runCatching {
        val prev = formatter().parse(previousDateKey) ?: return@runCatching false
        val today = formatter().parse(todayKey) ?: return@runCatching false
        val cal = Calendar.getInstance().apply { time = prev; add(Calendar.DAY_OF_YEAR, 1) }
        formatter().format(cal.time) == formatter().format(today)
    }.getOrDefault(false)

    fun msUntilLocalMidnight(): Long {
        val now = Calendar.getInstance()
        val next = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return maxOf(0L, next.timeInMillis - now.timeInMillis)
    }

    fun formatDuration(ms: Long): String {
        val totalSec = ms / 1000L
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return String.format(Locale.US, "%02dh %02dm %02ds", h, m, s)
    }

    fun formatMinutesFromSeconds(sec: Long): String {
        val min = sec / 60L
        return if (min < 60L) "${min}m" else "${min / 60L}h ${min % 60L}m"
    }
}

fun toSafeFirestoreId(raw: String): String {
    val slug = raw.lowercase(Locale.US)
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')
        .take(40)
        .ifBlank { "node" }
    val digest = MessageDigest.getInstance("SHA-256")
        .digest(raw.toByteArray(Charsets.UTF_8))
        .take(6)
        .joinToString("") { "%02x".format(it) }
    return "${slug}_$digest"
}
