package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DifficultyLevel
import com.example.data.GameCatalog
import com.example.data.TopicMastery
import com.example.data.TopicStage
import com.example.ui.QuestUiState
import com.example.ui.theme.StageAdvanced
import com.example.ui.theme.StageLearning
import com.example.ui.theme.StageLocked
import com.example.ui.theme.StageMastered
import com.example.ui.theme.StagePracticing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkillTreeScreen(
    state: QuestUiState,
    onSelectDoc: (String) -> Unit,
    onStartTopicQuiz: (String, String, DifficultyLevel) -> Unit,
    onStartChapterBoss: (String) -> Unit,
    onOpenLibrary: () -> Unit,
    modifier: Modifier = Modifier
) {
    var inspectedNode by remember { mutableStateOf<Pair<String, TopicMastery?>?>(null) }

    val activeDoc = state.documents.firstOrNull { it.id == state.selectedTreeDocId } ?: state.documents.firstOrNull()
    val topics = activeDoc?.selectedTopics.orEmpty()
    val masteryMap = remember(state.topicMasteries, activeDoc?.id) {
        state.topicMasteries
            .filter { activeDoc == null || it.documentId == activeDoc.id }
            .associateBy { it.topicName.lowercase() }
    }

    if (state.documents.isEmpty()) {
        Column(
            modifier = modifier.fillMaxSize().padding(28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_library),
                contentDescription = "Empty Skill Tree",
                modifier = Modifier.size(180.dp).clip(RoundedCornerShape(28.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.height(18.dp))
            Text("No Skill Trees Yet", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(8.dp))
            Text(
                "Upload a PDF in your Library and King's Classes will map its topics into an interactive RPG progression tree.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
            Button(onClick = onOpenLibrary, shape = RoundedCornerShape(16.dp)) {
                Icon(Icons.Rounded.MenuBook, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Go to Library")
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text("Skill Tree", style = MaterialTheme.typography.headlineLarge)
                Text(
                    "Master nodes to unlock higher challenges and defeat the chapter boss.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Document switcher chips
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                state.documents.forEach { doc ->
                    FilterChip(
                        selected = activeDoc?.id == doc.id,
                        onClick = { onSelectDoc(doc.id) },
                        label = { Text(doc.title.take(22), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }
        }

        // Root Subject Crest
        item {
            val completedCount = topics.count { t ->
                val st = TopicStage.fromRaw(masteryMap[t.lowercase()]?.stage)
                st == TopicStage.ADVANCED || st == TopicStage.MASTERED
            }
            val pct = if (topics.isEmpty()) 0f else completedCount.toFloat() / topics.size.toFloat()
            Surface(
                color = MaterialTheme.colorScheme.secondary,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = activeDoc?.collectionName?.uppercase() ?: "SUBJECT",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFDE68A)
                    )
                    Text(
                        text = activeDoc?.title ?: "Skill Map",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { pct },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp)),
                        color = Color(0xFF34D399),
                        trackColor = Color.White.copy(alpha = 0.2f)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "$completedCount / ${topics.size} nodes advanced or mastered",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
            }
        }

        // Staggered RPG Nodes with curved connectors
        val lineColor = Color(0xFF334155)
        topics.forEachIndexed { idx, topic ->
            val mastery = masteryMap[topic.lowercase()]
            val stage = TopicStage.fromRaw(mastery?.stage)
            val prevMastery = if (idx > 0) masteryMap[topics[idx - 1].lowercase()] else null
            // First 2 nodes are always unlocked; later nodes unlock once previous has been attempted
            val unlocked = idx <= 1 || (prevMastery?.attempts ?: 0L) >= 1L
            val offsetDp = when (idx % 4) {
                0 -> 0.dp
                1 -> 44.dp
                2 -> 0.dp
                else -> (-44).dp
            }
            val nextOffsetDp = when ((idx + 1) % 4) {
                0 -> 0.dp
                1 -> 44.dp
                2 -> 0.dp
                else -> (-44).dp
            }
            val stageColor = when {
                !unlocked -> StageLocked
                stage == TopicStage.MASTERED -> StageMastered
                stage == TopicStage.ADVANCED -> StageAdvanced
                stage == TopicStage.PRACTICING -> StagePracticing
                stage == TopicStage.LEARNING -> StageLearning
                else -> Color(0xFF10B981)
            }

            item(key = "${activeDoc?.id}_$topic") {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .offset(x = offsetDp)
                            .width(184.dp)
                            .clickable { inspectedNode = topic to mastery }
                            .testTag("skill_node_$idx"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(84.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            listOf(
                                                stageColor.copy(alpha = if (unlocked) 0.95f else 0.45f),
                                                stageColor.copy(alpha = if (unlocked) 0.60f else 0.25f)
                                            )
                                        )
                                    )
                                    .border(
                                        width = if (stage == TopicStage.MASTERED) 4.dp else 3.dp,
                                        color = if (unlocked) Color.White.copy(alpha = 0.85f) else lineColor,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = when {
                                        !unlocked -> Icons.Rounded.Lock
                                        stage == TopicStage.MASTERED -> Icons.Rounded.Star
                                        stage == TopicStage.ADVANCED -> Icons.Rounded.Check
                                        else -> Icons.Rounded.AutoAwesome
                                    },
                                    contentDescription = topic,
                                    tint = Color.White,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(12.dp),
                                tonalElevation = 2.dp
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = topic,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = if (!unlocked) "Locked" else "${stage.label} · ${mastery?.masteryPercent ?: 0}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = stageColor,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Curved path connector to next node or boss
                    Canvas(modifier = Modifier.fillMaxWidth().height(42.dp)) {
                        val startX = size.width / 2f + offsetDp.toPx()
                        val endX = if (idx == topics.lastIndex) size.width / 2f else size.width / 2f + nextOffsetDp.toPx()
                        val path = Path().apply {
                            moveTo(startX, 0f)
                            cubicTo(startX, size.height * 0.55f, endX, size.height * 0.45f, endX, size.height)
                        }
                        drawPath(
                            path = path,
                            color = if (unlocked) stageColor.copy(alpha = 0.65f) else lineColor.copy(alpha = 0.35f),
                            style = Stroke(
                                width = 6f,
                                cap = StrokeCap.Round,
                                pathEffect = if (!unlocked) PathEffect.dashPathEffect(floatArrayOf(14f, 12f)) else null
                            )
                        )
                    }
                }
            }
        }

        // Chapter Boss Node
        item {
            val bossName = GameCatalog.bossNameForChapter(activeDoc?.title.orEmpty())
            val bossUnlocked = topics.size <= 1 || state.topicMasteries.any { it.documentId == activeDoc?.id && it.attempts > 0L }
            val bossDefeated = state.topicMasteries.any { it.documentId == activeDoc?.id && it.bossDefeated }

            Surface(
                color = Color(0xFF11162B),
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        2.dp,
                        if (bossDefeated) Color(0xFFFBBF24) else if (bossUnlocked) Color(0xFFE11D48) else Color(0xFF334155),
                        RoundedCornerShape(26.dp)
                    )
                    .clickable(enabled = bossUnlocked && activeDoc != null) {
                        onStartChapterBoss(activeDoc!!.id)
                    }
                    .testTag("skill_tree_boss_node")
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_boss_guardian),
                        contentDescription = bossName,
                        modifier = Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                            .border(3.dp, Color(0xFFFBBF24), CircleShape),
                        contentScale = ContentScale.Crop
                    )
                    Text(
                        text = if (bossDefeated) "BOSS DEFEATED" else if (bossUnlocked) "CHAPTER BOSS" else "BOSS LOCKED",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (bossDefeated) Color(0xFF34D399) else Color(0xFFFBBF24)
                    )
                    Text(
                        text = bossName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (bossUnlocked) "10-question comprehensive chapter challenge · +150 XP & royal gear"
                        else "Practice at least one node above to unlock the boss arena.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = { if (activeDoc != null) onStartChapterBoss(activeDoc.id) },
                        enabled = bossUnlocked && activeDoc != null,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48)),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Shield, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (bossDefeated) "Rematch Boss" else "Challenge Boss")
                    }
                }
            }
        }
    }

    // Node detail bottom sheet
    inspectedNode?.let { (topicName, mastery) ->
        val stage = TopicStage.fromRaw(mastery?.stage)
        ModalBottomSheet(onDismissRequest = { inspectedNode = null }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(topicName, style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Stage: ${stage.label} · Mastery: ${mastery?.masteryPercent ?: 0}% · Attempts: ${mastery?.attempts ?: 0}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LinearProgressIndicator(
                    progress = { ((mastery?.masteryPercent ?: 0L).toFloat() / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(999.dp))
                )
                val recommendedDiff = when (stage) {
                    TopicStage.NOT_STARTED, TopicStage.LEARNING -> DifficultyLevel.EASY
                    TopicStage.PRACTICING -> DifficultyLevel.MEDIUM
                    TopicStage.ADVANCED -> DifficultyLevel.HARD
                    TopicStage.MASTERED -> DifficultyLevel.EXPERT
                }
                Text(
                    "Recommended Challenge: ${recommendedDiff.label} (+10 XP per correct answer)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            inspectedNode = null
                            if (activeDoc != null) onStartTopicQuiz(activeDoc.id, topicName, recommendedDiff)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Start Quiz")
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}
