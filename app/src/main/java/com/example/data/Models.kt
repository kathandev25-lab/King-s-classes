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
    val totalQuizzesCompleted: Long = 0L,
    val totalQuestionsAnswered: Long = 0L,
    val totalCorrectAnswers: Long = 0L,
    val totalLearningSeconds: Long = 0L,
    val bossesDefeated: Long = 0L,
    val unlockedAchievements: List<String> = emptyList(),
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
    val level: Long = 1L,
    val currentStreak: Long = 0L,
    val equippedOutfit: String = "outfit_emerald",
    val equippedAccessory: String = "acc_none",
    val equippedBackground: String = "bg_twilight",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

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
    const val HEART_REFILL_MINUTES = 30L
    const val DAILY_AI_CALL_LIMIT = 10L
    const val EXTRA_CALL_COIN_COST = 150L
    val SPACED_REPETITION_DAYS = longArrayOf(1L, 3L, 7L, 14L, 30L)

    val STREAK_MILESTONES = listOf(
        StreakMilestone(3L, "First Steps", 30L),
        StreakMilestone(7L, "One Week Warrior", 75L),
        StreakMilestone(14L, "Consistent Learner", 150L),
        StreakMilestone(30L, "Dedicated Scholar", 300L),
        StreakMilestone(100L, "Learning Legend", 750L),
        StreakMilestone(365L, "Legendary Streak", 1500L)
    )

    fun levelTitle(level: Long): String = when {
        level <= 1L -> "Beginner"
        level == 2L -> "Curious Learner"
        level == 3L -> "Knowledge Seeker"
        level == 4L -> "Scholar"
        level == 5L -> "Expert"
        level == 6L -> "Master"
        level == 7L -> "Grandmaster"
        level == 8L -> "Legendary Scholar"
        level == 9L -> "Sage"
        else -> "Mythic Archmage"
    }

    /** Cumulative XP required to reach a given level (quadratic RPG curve). */
    fun xpForLevel(level: Long): Long {
        if (level <= 1L) return 0L
        var total = 0L
        for (l in 1L until level) {
            total += 120L + (l - 1L) * 80L
        }
        return total
    }

    fun computeLevel(totalXp: Long): Long {
        var lvl = 1L
        while (lvl < 99L && totalXp >= xpForLevel(lvl + 1L)) {
            lvl++
        }
        return lvl
    }

    fun xpProgressInCurrentLevel(totalXp: Long): Pair<Long, Long> {
        val lvl = computeLevel(totalXp)
        val floor = xpForLevel(lvl)
        val ceil = xpForLevel(lvl + 1L)
        return (totalXp - floor) to maxOf(1L, ceil - floor)
    }

    fun bossNameForChapter(@Suppress("UNUSED_PARAMETER") subject: String): String =
        "Kathan The King"

    val ACHIEVEMENTS = listOf(
        AchievementDef("first_quiz", "First Quest", "Complete your first quiz.", RewardRarity.COMMON, "flag", "1 quiz"),
        AchievementDef("perfect_score", "Flawless Mind", "Score 100% on any quiz.", RewardRarity.RARE, "stars", "100% score"),
        AchievementDef("streak_7", "Seven-Day Flame", "Study for 7 consecutive days.", RewardRarity.RARE, "flame", "7-day streak"),
        AchievementDef("bookworm", "Bookworm", "Upload 5 study PDFs.", RewardRarity.RARE, "book", "5 PDFs"),
        AchievementDef("explorer", "Topic Explorer", "Practice 5 different topics.", RewardRarity.COMMON, "compass", "5 topics"),
        AchievementDef("boss_slayer", "Boss Slayer", "Defeat your first chapter boss.", RewardRarity.EPIC, "shield", "1 boss"),
        AchievementDef("level_5", "Rising Expert", "Reach RPG Level 5.", RewardRarity.EPIC, "trophy", "Level 5"),
        AchievementDef("level_10", "Knowledge Master", "Reach RPG Level 10.", RewardRarity.LEGENDARY, "crown", "Level 10"),
        AchievementDef("dedicated_100", "Dedicated Learner", "Complete 100 quizzes.", RewardRarity.LEGENDARY, "medal", "100 quizzes"),
        AchievementDef("collector", "Grand Collector", "Own 15 avatar cosmetics.", RewardRarity.EPIC, "gem", "15 items")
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
        // Outfits
        AvatarCosmetic("outfit_emerald", CosmeticSlot.OUTFIT, "Ranger Cloak", RewardRarity.COMMON, 0L, "Starter", 0xFF0E9F6E, 0xFFF59E0B),
        AvatarCosmetic("outfit_indigo", CosmeticSlot.OUTFIT, "Academy Tunic", RewardRarity.COMMON, 0L, "Starter", 0xFF3949AB, 0xFF81D4FA),
        AvatarCosmetic("outfit_crimson", CosmeticSlot.OUTFIT, "Guardian Mantle", RewardRarity.RARE, 100L, "Chest or 100 coins", 0xFFBE123C, 0xFFFCD34D),
        AvatarCosmetic("outfit_royal", CosmeticSlot.OUTFIT, "Royal Archivist", RewardRarity.EPIC, 180L, "Boss or 180 coins", 0xFF5B21B6, 0xFFFBBF24),
        AvatarCosmetic("outfit_starlight", CosmeticSlot.OUTFIT, "Starlight Regalia", RewardRarity.LEGENDARY, 320L, "Chest or 320 coins", 0xFF0F172A, 0xFF34D399),
        AvatarCosmetic("outfit_emperor", CosmeticSlot.OUTFIT, "Emperor Silk", RewardRarity.LEGENDARY, 750L, "750 coins", 0xFF7F1D1D, 0xFFFBBF24),
        AvatarCosmetic("outfit_celestial", CosmeticSlot.OUTFIT, "Celestial Armor", RewardRarity.LEGENDARY, 1200L, "1,200 coins", 0xFF1E3A8A, 0xFF38BDF8),
        AvatarCosmetic("outfit_sovereign", CosmeticSlot.OUTFIT, "King's Imperial Robe", RewardRarity.LEGENDARY, 2000L, "2,000 coins", 0xFF18181B, 0xFFF59E0B),
        // Accessories
        AvatarCosmetic("acc_none", CosmeticSlot.ACCESSORY, "None", RewardRarity.COMMON, 0L, "Starter", 0xFF64748B),
        AvatarCosmetic("acc_glasses", CosmeticSlot.ACCESSORY, "Scholar Specs", RewardRarity.COMMON, 0L, "Starter", 0xFFF59E0B),
        AvatarCosmetic("acc_scarf", CosmeticSlot.ACCESSORY, "Amber Scarf", RewardRarity.RARE, 70L, "Chest or 70 coins", 0xFFF97316),
        AvatarCosmetic("acc_hat", CosmeticSlot.ACCESSORY, "Arcane Hat", RewardRarity.EPIC, 150L, "Chest or 150 coins", 0xFF312E81, 0xFFFBBF24),
        AvatarCosmetic("acc_laurel", CosmeticSlot.ACCESSORY, "Golden Laurel", RewardRarity.EPIC, 200L, "Streak or 200 coins", 0xFFF59E0B),
        AvatarCosmetic("acc_crown", CosmeticSlot.ACCESSORY, "Legend Crown", RewardRarity.LEGENDARY, 350L, "Boss or 350 coins", 0xFFFBBF24, 0xFF10B981),
        AvatarCosmetic("acc_halo", CosmeticSlot.ACCESSORY, "Radiant Halo", RewardRarity.EPIC, 500L, "500 coins", 0xFFFDE047, 0xFFF59E0B),
        AvatarCosmetic("acc_diamond_crown", CosmeticSlot.ACCESSORY, "Imperial Diamond Crown", RewardRarity.LEGENDARY, 1100L, "1,100 coins", 0xFF38BDF8, 0xFFE0F2FE),
        AvatarCosmetic("acc_kings_diadem", CosmeticSlot.ACCESSORY, "Kathan's Royal Diadem", RewardRarity.LEGENDARY, 2500L, "2,500 coins", 0xFFF59E0B, 0xFFEF4444),
        // Backgrounds
        AvatarCosmetic("bg_twilight", CosmeticSlot.BACKGROUND, "Twilight Spire", RewardRarity.COMMON, 0L, "Starter", 0xFF1E2547, 0xFF0F766E),
        AvatarCosmetic("bg_meadow", CosmeticSlot.BACKGROUND, "Jade Meadow", RewardRarity.COMMON, 0L, "Starter", 0xFF065F46, 0xFF34D399),
        AvatarCosmetic("bg_aurora", CosmeticSlot.BACKGROUND, "Aurora Veil", RewardRarity.RARE, 90L, "Chest or 90 coins", 0xFF1D4ED8, 0xFF2DD4BF),
        AvatarCosmetic("bg_ember", CosmeticSlot.BACKGROUND, "Lantern Dusk", RewardRarity.EPIC, 160L, "Chest or 160 coins", 0xFF7C2D12, 0xFFF59E0B),
        AvatarCosmetic("bg_cosmic", CosmeticSlot.BACKGROUND, "Nebula Atlas", RewardRarity.LEGENDARY, 280L, "Chest or 280 coins", 0xFF1E1B4B, 0xFFA855F7),
        AvatarCosmetic("bg_golden_hall", CosmeticSlot.BACKGROUND, "Golden Throne Hall", RewardRarity.EPIC, 650L, "650 coins", 0xFF78350F, 0xFFFBBF24),
        AvatarCosmetic("bg_eclipse", CosmeticSlot.BACKGROUND, "Royal Eclipse", RewardRarity.LEGENDARY, 1400L, "1,400 coins", 0xFF09090B, 0xFFDC2626),
        AvatarCosmetic("bg_astral_palace", CosmeticSlot.BACKGROUND, "Astral Citadel", RewardRarity.LEGENDARY, 2200L, "2,200 coins", 0xFF0F172A, 0xFF38BDF8)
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
