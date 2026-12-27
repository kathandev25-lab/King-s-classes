package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DateUtils
import com.example.data.DifficultyLevel
import com.example.data.GameCatalog
import com.example.data.QuizMode
import com.example.ui.QuestOverlay
import com.example.ui.QuestUiState
import com.example.ui.theme.HeartCrimson
import com.example.ui.theme.StreakFlame
import kotlinx.coroutines.delay

@Composable
fun LearnScreen(
    state: QuestUiState,
    onStartPractice: (DifficultyLevel, Int, String, Boolean) -> Unit,
    onStartBoss: (String) -> Unit,
    onOpenOverlay: (QuestOverlay) -> Unit,
    onOpenLibrary: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedDiff by remember {
        mutableStateOf(DifficultyLevel.fromRaw(state.profile.difficultyPref))
    }
    var questionCount by remember { mutableFloatStateOf(6f) }
    var selectedDocId by remember { mutableStateOf("") }
    var safePracticeMode by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("Learn & Practice", style = MaterialTheme.typography.headlineLarge)
            Text(
                "Build custom AI quizzes from your uploaded study PDFs.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Practice Quiz Builder
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(24.dp),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Custom Practice Quiz", style = MaterialTheme.typography.titleLarge)
                    }

                    Text("Difficulty", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DifficultyLevel.entries.forEach { diff ->
                            FilterChip(
                                selected = selectedDiff == diff,
                                onClick = { selectedDiff = diff },
                                label = { Text(diff.label) }
                            )
                        }
                    }

                    if (state.documents.isNotEmpty()) {
                        Text("Source Material", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedDocId.isBlank(),
                                onClick = { selectedDocId = "" },
                                label = { Text("All PDFs") }
                            )
                            state.documents.forEach { doc ->
                                FilterChip(
                                    selected = selectedDocId == doc.id,
                                    onClick = { selectedDocId = doc.id },
                                    label = { Text(doc.title.take(20)) }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Questions",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "${questionCount.toInt()} questions",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Slider(
                        value = questionCount,
                        onValueChange = { questionCount = it },
                        valueRange = 3f..15f,
                        steps = 11
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Zero-Heart-Loss Mode", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Study freely without consuming hearts.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = safePracticeMode, onCheckedChange = { safePracticeMode = it })
                    }

                    Button(
                        onClick = {
                            if (state.documents.isEmpty()) onOpenLibrary()
                            else onStartPractice(selectedDiff, questionCount.toInt(), selectedDocId, !safePracticeMode)
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("start_practice_quiz_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (state.documents.isEmpty()) "Upload PDF First" else "Generate Practice Quiz",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }

        // Boss Battle Card
        item {
            Surface(
                color = Color(0xFF11162B),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (state.documents.isEmpty()) onOpenLibrary()
                        else onStartBoss(selectedDocId.ifBlank { state.documents.first().id })
                    }
                    .testTag("launch_boss_battle_card")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_boss_guardian),
                        contentDescription = "Chapter Boss Guardian",
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(18.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "CHAPTER BOSS BATTLE",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFBBF24)
                        )
                        Text(
                            state.documents.firstOrNull()?.let { GameCatalog.bossNameForChapter(it.title) }
                                ?: "Kathan The King",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                        Text(
                            "10-question gauntlet · +150 bonus XP & rare crown/mantle rewards!",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                }
            }
        }

        // Memory Revival & Kat AI cards
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenOverlay(QuestOverlay.MemoryRevival) }
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            Icons.Rounded.Psychology,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(28.dp)
                        )
                        Text("Memory Revival", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${state.dueForReviewTopics.size} due · restores +1 heart",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenOverlay(QuestOverlay.Tutor) }
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(28.dp)
                        )
                        Text("Kat AI", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Ask questions & get PDF citations",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        }

        // Flashcards & 1v1 Friend Battles cards
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenOverlay(QuestOverlay.Flashcards) }
                        .testTag("learn_flashcards_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            Icons.Rounded.Style,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(28.dp)
                        )
                        Text("Flashcards", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (state.flashcards.isEmpty()) "AI exam flip cards"
                            else "${state.unmasteredFlashcardsCount} cards to review",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            QuestOverlay.Leaderboard.pendingTab = 2
                            onOpenOverlay(QuestOverlay.Leaderboard)
                        }
                        .testTag("learn_friend_battles_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(28.dp)
                        )
                        Text("1v1 Battles", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "5 timed Qs · ±50 XP vs friends",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DailyQuestScreen(
    state: QuestUiState,
    onStartDailyQuest: () -> Unit,
    onOpenChest: () -> Unit,
    onUpdateDailyCount: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = state.profile
    val today = DateUtils.todayKey()
    val dailyDone = profile.dailyQuestDate == today && profile.dailyQuestDone
    val chestReady = dailyDone && profile.dailyChestClaimedDate != today
    var remainingMs by remember { mutableStateOf(DateUtils.msUntilLocalMidnight()) }

    LaunchedEffect(Unit) {
        while (true) {
            remainingMs = DateUtils.msUntilLocalMidnight()
            delay(1000L)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("Daily Quest & Streak", style = MaterialTheme.typography.headlineLarge)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = "Next quest refresh in ${DateUtils.formatDuration(remainingMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Streak Hero
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(24.dp),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(Brush.radialGradient(listOf(Color(0xFFFBBF24), StreakFlame))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.LocalFireDepartment, contentDescription = "Streak flame", tint = Color.White, modifier = Modifier.size(34.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${profile.currentStreak} Day Streak", style = MaterialTheme.typography.headlineSmall)
                            Text(
                                "Longest streak: ${profile.longestStreak} days",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // 14-day Streak Calendar Grid
                    Text("Last 14 Days", style = MaterialTheme.typography.labelLarge)
                    val last14 = (13 downTo 0).map { DateUtils.dateKeyDaysAgo(it) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        last14.take(7).forEach { key ->
                            CalendarDot(key, key in profile.streakHistory, key == today)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        last14.drop(7).forEach { key ->
                            CalendarDot(key, key in profile.streakHistory, key == today)
                        }
                    }
                }
            }
        }

        // Daily Quest Action Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            if (dailyDone) Icons.Rounded.CheckCircle else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            if (dailyDone) "Quest Complete!" else "Daily Personalized Mix",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Text(
                        "Mixes your active PDF topics with spaced-repetition revision questions. Awards +50 bonus XP & unlocks today's treasure chest.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                    Text(
                        "Daily quest length: ${profile.dailyQuestionCount} questions",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5L, 7L, 10L).forEach { count ->
                            FilterChip(
                                selected = profile.dailyQuestionCount == count,
                                onClick = { onUpdateDailyCount(count) },
                                label = { Text("$count Qs") }
                            )
                        }
                    }
                    Button(
                        onClick = onStartDailyQuest,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) {
                        Text(
                            if (dailyDone) "Practice Extra Daily Quest" else "Start Daily Quest",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }

        // Daily Mystery Chest Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(24.dp),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_treasure_chest),
                        contentDescription = "Treasure Chest",
                        modifier = Modifier.size(72.dp).clip(RoundedCornerShape(16.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Daily Mystery Chest", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Transparent odds: Common 55% · Rare 28% · Epic 13% · Legendary 4%. Duplicates convert to coins.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onOpenChest,
                            enabled = chestReady,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.tertiary
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.CardGiftcard, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                when {
                                    chestReady -> "Open Chest"
                                    profile.dailyChestClaimedDate == today -> "Opened"
                                    else -> "Complete Quest"
                                }
                            )
                        }
                    }
                }
            }
        }

        // Streak Milestones
        item {
            Text("Streak Milestones", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GameCatalog.STREAK_MILESTONES.forEach { m ->
                    val reached = profile.longestStreak >= m.days
                    Surface(
                        color = if (reached) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                if (reached) Icons.Rounded.CheckCircle else Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = if (reached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(m.title, style = MaterialTheme.typography.titleSmall)
                                Text("${m.days} consecutive days", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("+${m.bonusCoins} coins", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDot(dateKey: String, completed: Boolean, isToday: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(
                    when {
                        completed -> StreakFlame
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    }
                )
                .then(
                    if (isToday) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            if (completed) {
                Icon(Icons.Rounded.Check, contentDescription = "Completed", tint = Color.White, modifier = Modifier.size(18.dp))
            } else {
                Text(dateKey.takeLast(2), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(
            DateUtils.shortDayLabel(dateKey).take(1),
            style = MaterialTheme.typography.labelSmall,
            color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
