package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.DateUtils
import com.example.data.GameCatalog
import com.example.data.QuizMode
import com.example.ui.QuestOverlay
import com.example.ui.QuestUiState
import com.example.ui.components.AnimatedXpBar
import com.example.ui.components.QuestAvatar
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.StatPill
import com.example.ui.components.WeeklyActivityChart
import com.example.ui.components.pulsingAccentBorder
import com.example.ui.theme.HeartCrimson
import com.example.ui.theme.StreakFlame

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    state: QuestUiState,
    onStartDailyQuest: () -> Unit,
    onStartBossBattle: () -> Unit,
    onNavigateTab: (Int) -> Unit,
    onOpenOverlay: (QuestOverlay) -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = state.profile
    val (xpInto, xpNeeded) = GameCatalog.xpProgressInCurrentLevel(profile.totalXp)
    val levelTitle = GameCatalog.levelTitle(profile.level)
    val today = DateUtils.todayKey()
    val dailyDone = profile.dailyQuestDate == today && profile.dailyQuestDone
    val chestReady = dailyDone && profile.dailyChestClaimedDate != today
    val heroPreviewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hero_academy)
    } else {
        null
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Greeting & Avatar Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                QuestAvatar(
                    skinId = profile.equippedSkin,
                    hairId = profile.equippedHair,
                    outfitId = profile.equippedOutfit,
                    accessoryId = profile.equippedAccessory,
                    backgroundId = profile.equippedBackground,
                    size = 60.dp,
                    modifier = Modifier
                        .clickable { onOpenOverlay(QuestOverlay.AvatarStudio) }
                        .testTag("home_avatar_button"),
                    gender = profile.avatarGender
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Welcome back, ${profile.displayName.substringBefore(' ')}",
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Lv.${profile.level} · $levelTitle",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // 2. Live Status Pills (Streak, Hearts, Coins)
        item {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatPill(Icons.Rounded.LocalFireDepartment, "${profile.currentStreak}d", StreakFlame)
                val maxHearts = if (profile.isMasterMode) GameCatalog.MASTER_MAX_HEARTS else GameCatalog.MAX_HEARTS
                StatPill(Icons.Rounded.Favorite, "${profile.hearts}/$maxHearts", HeartCrimson)
                StatPill(Icons.Rounded.MonetizationOn, GameCatalog.formatCompactCoins(profile.coins), MaterialTheme.colorScheme.tertiary)
                StatPill(Icons.Rounded.TrendingUp, "${profile.totalXp} XP", MaterialTheme.colorScheme.primary)
            }
        }

        // 3. XP Progress Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(20.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Level ${profile.level} Progress",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (profile.level >= GameCatalog.MAX_LEVEL) "MAX · King" else "$xpInto / $xpNeeded XP",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    AnimatedXpBar(current = xpInto, target = xpNeeded, height = 12.dp)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (profile.level >= GameCatalog.MAX_LEVEL) {
                            "Level 50 reached — You are the King!"
                        } else {
                            "${maxOf(0L, xpNeeded - xpInto)} XP to Lv.${profile.level + 1} · ${GameCatalog.levelTitle(profile.level + 1)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 4. Primary Hero CTA: START DAILY QUEST
        item {
            StaggeredEntrance(index = 1, offsetYPx = 18f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp))
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f),
                            shape = RoundedCornerShape(26.dp)
                        )
                ) {
                    AsyncImage(
                        model = R.drawable.img_hero_academy,
                        contentDescription = "Daily Quest Banner",
                        placeholder = heroPreviewPainter,
                        error = heroPreviewPainter,
                        modifier = Modifier.matchParentSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color(0xE8081C17), Color(0xBD0D2C24))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            if (dailyDone) Icons.Rounded.CheckCircle else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = Color(0xFFFBBF24),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (dailyDone) "DAILY QUEST COMPLETED" else "TODAY'S ADVENTURE",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFDE68A)
                        )
                    }
                    Text(
                        text = if (dailyDone) "Streak protected! Ready for bonus practice?"
                        else if (state.documents.isEmpty()) "Upload your first PDF to unlock AI quests."
                        else "${profile.dailyQuestionCount} personalized questions from ${state.selectedTopicsAcrossDocs.size} topics.",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White
                    )
                    Button(
                        onClick = {
                            if (state.documents.isEmpty()) onNavigateTab(4) else onStartDailyQuest()
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF10B981),
                            contentColor = Color(0xFF042218)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("start_daily_quest_button")
                    ) {
                        Icon(
                            if (state.documents.isEmpty()) Icons.Rounded.MenuBook else Icons.Rounded.PlayArrow,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when {
                                state.documents.isEmpty() -> "UPLOAD STUDY PDF"
                                dailyDone -> "RUN BONUS QUEST"
                                else -> "START DAILY QUEST"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    }
                }
            }
        }

        // 5. Mystery Treasure Chest Banner (highlights when ready!)
        item {
            StaggeredEntrance(index = 2, offsetYPx = 18f) {
                Surface(
                    color = if (chestReady) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(22.dp),
                    tonalElevation = if (chestReady) 3.dp else 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .pulsingAccentBorder(
                            active = chestReady,
                            color = MaterialTheme.colorScheme.tertiary,
                            cornerRadius = 22.dp
                        )
                        .clickable {
                            if (chestReady) onOpenOverlay(QuestOverlay.DailyChest)
                            else onNavigateTab(2)
                        }
                        .testTag("daily_chest_card")
                ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_treasure_chest),
                        contentDescription = "Mystery Treasure Chest",
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(14.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                chestReady -> "Mystery Chest Ready!"
                                profile.dailyChestClaimedDate == today -> "Chest Opened Today"
                                else -> "Daily Mystery Chest"
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = when {
                                chestReady -> "Tap to reveal bonus XP, coins & rare gear!"
                                profile.dailyChestClaimedDate == today -> "Complete tomorrow's Daily Quest for another chest."
                                else -> "Finish today's Daily Quest to unlock."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        Icons.Rounded.CardGiftcard,
                        contentDescription = null,
                        tint = if (chestReady) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            }
        }

        // 6. Quick Access Grid
        item {
            Text(
                text = "Quick Access",
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionTile(
                        title = "Skill Tree",
                        subtitle = "${state.masteredCount}/${state.topicMasteries.size} mastered",
                        icon = Icons.Rounded.AccountTree,
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = { onNavigateTab(3) },
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        title = "My Library",
                        subtitle = "${state.documents.size} PDFs",
                        icon = Icons.Rounded.MenuBook,
                        tint = MaterialTheme.colorScheme.secondary,
                        onClick = { onNavigateTab(4) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionTile(
                        title = "Memory Revival",
                        subtitle = "${state.dueForReviewTopics.size} due",
                        icon = Icons.Rounded.Psychology,
                        tint = Color(0xFF0EA5E9),
                        onClick = { onOpenOverlay(QuestOverlay.MemoryRevival) },
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        title = "Boss Battles",
                        subtitle = "${profile.bossesDefeated} defeated",
                        icon = Icons.Rounded.Shield,
                        tint = HeartCrimson,
                        onClick = onStartBossBattle,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionTile(
                        title = "Flashcards",
                        subtitle = if (state.flashcards.isEmpty()) "Create deck" else "${state.unmasteredFlashcardsCount} to review",
                        icon = Icons.Rounded.Style,
                        tint = Color(0xFF0D9488),
                        onClick = { onOpenOverlay(QuestOverlay.Flashcards) },
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        title = "Friend Battles",
                        subtitle = if (state.socialBadgeCount > 0) "${state.socialBadgeCount} new!" else "${state.acceptedFriends.size} friends · ±50 XP",
                        icon = Icons.Rounded.Bolt,
                        tint = Color(0xFFF59E0B),
                        onClick = {
                            QuestOverlay.Leaderboard.pendingTab = if (state.incomingBattleChallenges.isNotEmpty()) 2 else 1
                            onOpenOverlay(QuestOverlay.Leaderboard)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionTile(
                        title = "Kat AI",
                        subtitle = "Ask your PDFs",
                        icon = Icons.Rounded.AutoAwesome,
                        tint = Color(0xFF9333EA),
                        onClick = { onOpenOverlay(QuestOverlay.Tutor) },
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        title = "Avatar Studio",
                        subtitle = "${profile.ownedCosmetics.size} items",
                        icon = Icons.Rounded.Palette,
                        tint = MaterialTheme.colorScheme.tertiary,
                        onClick = { onOpenOverlay(QuestOverlay.AvatarStudio) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 7. Weekly Activity Chart
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(22.dp),
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenOverlay(QuestOverlay.Stats) }
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Weekly XP Activity",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "Full Stats",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    WeeklyActivityChart(activityList = state.weeklyActivity)
                }
            }
        }

        // 7b. Weekly Leaderboard Preview
        item {
            val topEntries = state.leaderboard.take(3)
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(22.dp),
                tonalElevation = 1.dp,
                border = if (state.eligibleWinnerCrateTier == null) {
                    BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                } else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .pulsingAccentBorder(
                        active = state.eligibleWinnerCrateTier != null,
                        color = MaterialTheme.colorScheme.tertiary,
                        cornerRadius = 22.dp
                    )
                    .clickable {
                        QuestOverlay.Leaderboard.pendingTab = 0
                        onOpenOverlay(QuestOverlay.Leaderboard)
                    }
                    .testTag("home_leaderboard_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Leaderboard,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                "Weekly Leaderboard",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = if (state.eligibleWinnerCrateTier != null) "Claim Crate!" else "View All",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (state.eligibleWinnerCrateTier != null) MaterialTheme.colorScheme.tertiary
                            else MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Text(
                        text = if (state.eligibleWinnerCrateTier != null) {
                            "Last week finished! Claim your #${state.eligibleWinnerCrateTier!!.rank} Winner Crate now."
                        } else {
                            "Resets Mondays · Top 3 earn a Winner Crate after the week ends!"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.eligibleWinnerCrateTier != null) MaterialTheme.colorScheme.tertiary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (topEntries.isEmpty()) {
                        Text(
                            text = "Rankings will appear here. Tap to view Leaderboard, add friends, or start 1v1 battles.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        topEntries.forEachIndexed { idx, entry ->
                            val rank = idx + 1
                            val targetUid = entry.userId.ifBlank { entry.id }
                            val isMe = targetUid == state.myUid
                            val rankTint = when (rank) {
                                1 -> Color(0xFFF59E0B)
                                2 -> Color(0xFF94A3B8)
                                else -> Color(0xFFB45309)
                            }
                            Surface(
                                color = if (isMe) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "#$rank",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = rankTint
                                    )
                                    QuestAvatar(
                                        outfitId = entry.equippedOutfit,
                                        accessoryId = entry.equippedAccessory,
                                        backgroundId = entry.equippedBackground,
                                        size = 34.dp,
                                        gender = entry.avatarGender
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isMe) "${entry.displayName} (You)" else entry.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Lv.${entry.level} · ${GameCatalog.levelTitle(entry.level)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "${entry.effectiveWeeklyXp(state.currentWeekKey)} XP",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 8. Achievements Preview
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(22.dp),
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenOverlay(QuestOverlay.Achievements) }
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(12.dp).size(26.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Achievements & Badges", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${profile.unlockedAchievements.size} of ${GameCatalog.ACHIEVEMENTS.size} unlocked",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        "View",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // 9. App Credit Footer
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "King's Classes",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "An App by Kathan Thakkar",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = tint.copy(alpha = 0.14f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.padding(8.dp).size(22.dp)
                )
            }
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}
