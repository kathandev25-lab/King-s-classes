package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.platform.LocalContext
import com.example.core.HapticFeedbackHelper
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ActiveQuiz
import com.example.data.GameCatalog
import com.example.data.QuestionType
import com.example.data.QuizMode
import com.example.data.QuizResultSummary
import com.example.data.UserProfile
import com.example.ui.components.AccuracyRing
import com.example.ui.components.ConfettiBurstOverlay
import com.example.ui.components.CountUpText
import com.example.ui.components.QuestAvatar
import com.example.ui.components.RadiantBurstAura
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.VictoryPopIn
import com.example.ui.theme.HeartCrimson
import com.example.ui.theme.StreakFlame

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuizAndBossScreen(
    quiz: ActiveQuiz,
    hearts: Long,
    onWrongAnswerHeartPenalty: () -> Unit,
    onFinish: (Map<String, Boolean>) -> Unit,
    onExit: () -> Unit
) {
    BackHandler(onBack = onExit)
    val context = LocalContext.current
    var index by remember(quiz.sessionId) { mutableIntStateOf(0) }
    var selectedOption by remember(index) { mutableStateOf("") }
    var typedAnswer by remember(index) { mutableStateOf("") }
    var showHint by remember(index) { mutableStateOf(false) }
    var submitted by remember(index) { mutableStateOf(false) }
    var isLastCorrect by remember(index) { mutableStateOf(false) }
    var localHearts by remember(quiz.sessionId) { mutableIntStateOf(hearts.toInt()) }
    val results = remember(quiz.sessionId) { mutableStateMapOf<String, Boolean>() }

    // Matching question state (keyed strictly by pair index so identical text never collides)
    val q = quiz.questions[index]
    val shuffledRightIndices = remember(q.id) { q.matchPairs.indices.toList().shuffled() }
    var activeLeftIndex by remember(q.id) { mutableStateOf<Int?>(if (q.matchPairs.isNotEmpty()) 0 else null) }
    val matchedMap = remember(q.id) { mutableStateMapOf<Int, Int>() } // leftIndex -> rightIndex

    val isBoss = quiz.mode == QuizMode.BOSS_BATTLE
    val correctSoFar = results.values.count { it }
    val bossHpFraction by animateFloatAsState(
        targetValue = (1f - (correctSoFar.toFloat() / maxOf(1, quiz.questions.size).toFloat())).coerceIn(0f, 1f),
        label = "boss_hp"
    )
    val progress = ((index + if (submitted) 1 else 0).toFloat() / quiz.questions.size.toFloat()).coerceIn(0f, 1f)

    val canSubmit = when (q.type) {
        QuestionType.MULTIPLE_CHOICE, QuestionType.TRUE_FALSE -> selectedOption.isNotBlank()
        QuestionType.FILL_BLANK, QuestionType.SHORT_ANSWER -> typedAnswer.isNotBlank()
        QuestionType.MATCHING -> matchedMap.size == q.matchPairs.size
    }

    fun evaluateAnswer(): Boolean = when (q.type) {
        QuestionType.MULTIPLE_CHOICE, QuestionType.TRUE_FALSE ->
            selectedOption.equals(q.correctAnswer, ignoreCase = true)
        QuestionType.FILL_BLANK -> {
            val userNorm = typedAnswer.trim().lowercase()
            val ansNorm = q.correctAnswer.trim().lowercase()
            userNorm == ansNorm || ansNorm.contains(userNorm) && userNorm.length >= 3 || userNorm.contains(ansNorm)
        }
        QuestionType.SHORT_ANSWER -> {
            val userWords = typedAnswer.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length >= 3 }.toSet()
            val keyWords = q.correctAnswer.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length >= 3 }.toSet()
            if (keyWords.isEmpty()) typedAnswer.trim().length >= 3
            else userWords.intersect(keyWords).size >= maxOf(1, (keyWords.size + 1) / 3)
        }
        QuestionType.MATCHING -> q.matchPairs.indices.all { leftIdx ->
            val pickedRightIdx = matchedMap[leftIdx] ?: return@all false
            val pickedText = q.matchPairs.getOrNull(pickedRightIdx)?.right?.trim().orEmpty()
            val expectedText = q.matchPairs.getOrNull(leftIdx)?.right?.trim().orEmpty()
            pickedRightIdx == leftIdx || (expectedText.isNotEmpty() && pickedText.equals(expectedText, ignoreCase = true))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isBoss) Color(0xFF0E1326) else MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Header Bar
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onExit) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Exit quiz",
                    tint = if (isBoss) Color.White else MaterialTheme.colorScheme.onSurface
                )
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(999.dp)),
                color = if (isBoss) Color(0xFFFBBF24) else MaterialTheme.colorScheme.primary
            )
            Surface(
                color = HeartCrimson.copy(alpha = 0.16f),
                shape = RoundedCornerShape(999.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.Favorite, contentDescription = "Hearts", tint = HeartCrimson, modifier = Modifier.size(16.dp))
                    Text(
                        text = if (quiz.loseHeartsOnWrong) "$localHearts" else "∞",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isBoss) Color.White else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Boss Arena Header
            if (isBoss) {
                Surface(
                    color = Color(0xFF171E3A),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_boss_guardian),
                            contentDescription = quiz.bossName,
                            modifier = Modifier.size(64.dp).clip(CircleShape).border(2.dp, Color(0xFFFBBF24), CircleShape),
                            contentScale = ContentScale.Crop
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                quiz.bossName,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            LinearProgressIndicator(
                                progress = { bossHpFraction },
                                modifier = Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(999.dp)),
                                color = Color(0xFFE11D48),
                                trackColor = Color.White.copy(alpha = 0.16f)
                            )
                            Text(
                                "HP ${(bossHpFraction * 100).toInt()}% · Strike with correct answers!",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFDE68A)
                            )
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = index,
                transitionSpec = {
                    (fadeIn(tween(210)) + slideInHorizontally(tween(240)) { it / 5 }) togetherWith
                        (fadeOut(tween(140)) + slideOutHorizontally(tween(180)) { -it / 6 })
                },
                label = "quiz_question_transition"
            ) { _ ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Question meta chips
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(999.dp)) {
                            Text(
                                "Q${index + 1}/${quiz.questions.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(999.dp)) {
                            Text(
                                q.difficulty.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = RoundedCornerShape(999.dp)) {
                            Text(
                                q.type.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = q.topic,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isBoss) Color(0xFF34D399) else MaterialTheme.colorScheme.primary
                    )

                    Text(
                        text = q.prompt,
                        style = MaterialTheme.typography.headlineSmall,
                        color = if (isBoss) Color.White else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Answer Controls by Question Type
            when (q.type) {
                QuestionType.MULTIPLE_CHOICE, QuestionType.TRUE_FALSE -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        q.options.forEach { opt ->
                            val isSelected = selectedOption == opt
                            val isRightOpt = submitted && opt.equals(q.correctAnswer, ignoreCase = true)
                            val isWrongPicked = submitted && isSelected && !isRightOpt
                            val bgColor = when {
                                isRightOpt -> Color(0xFF059669).copy(alpha = 0.2f)
                                isWrongPicked -> HeartCrimson.copy(alpha = 0.2f)
                                isSelected -> MaterialTheme.colorScheme.primaryContainer
                                isBoss -> Color(0xFF1A2242)
                                else -> MaterialTheme.colorScheme.surface
                            }
                            val borderColor = when {
                                isRightOpt -> Color(0xFF10B981)
                                isWrongPicked -> HeartCrimson
                                isSelected -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                            }
                            Surface(
                                color = bgColor,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(2.dp, borderColor, RoundedCornerShape(16.dp))
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(enabled = !submitted) { selectedOption = opt }
                                    .testTag("quiz_option")
                            ) {
                                Text(
                                    text = opt,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (isSelected || isRightOpt) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isBoss) Color.White else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }
                }

                QuestionType.FILL_BLANK, QuestionType.SHORT_ANSWER -> {
                    OutlinedTextField(
                        value = typedAnswer,
                        onValueChange = { if (!submitted) typedAnswer = it },
                        label = { Text(if (q.type == QuestionType.FILL_BLANK) "Missing word or phrase" else "Your short answer") },
                        enabled = !submitted,
                        minLines = if (q.type == QuestionType.SHORT_ANSWER) 3 else 1,
                        modifier = Modifier.fillMaxWidth().testTag("quiz_text_input")
                    )
                }

                QuestionType.MATCHING -> {
                    Text(
                        "Tap a term, then pick its matching answer below. Tap a matched term again to clear it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isBoss) Color.White.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        q.matchPairs.forEachIndexed { leftIdx, pair ->
                            val isActive = !submitted && activeLeftIndex == leftIdx
                            val pairedRightIdx = matchedMap[leftIdx]
                            val pairedRightText = pairedRightIdx?.let { q.matchPairs.getOrNull(it)?.right }
                            val pairCorrect = submitted && pairedRightIdx != null && (
                                pairedRightIdx == leftIdx ||
                                    pairedRightText?.trim().equals(pair.right.trim(), ignoreCase = true)
                                )
                            val rowBg = when {
                                submitted && pairCorrect -> Color(0xFF059669).copy(alpha = 0.18f)
                                submitted && !pairCorrect -> HeartCrimson.copy(alpha = 0.18f)
                                isActive -> MaterialTheme.colorScheme.primaryContainer
                                isBoss -> Color(0xFF1A2242)
                                else -> MaterialTheme.colorScheme.surface
                            }
                            val rowBorder = when {
                                submitted && pairCorrect -> Color(0xFF10B981)
                                submitted && !pairCorrect -> HeartCrimson
                                isActive -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                            }
                            Surface(
                                color = rowBg,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.5.dp, rowBorder, RoundedCornerShape(14.dp))
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(enabled = !submitted) {
                                        if (activeLeftIndex == leftIdx && pairedRightIdx != null) {
                                            matchedMap.remove(leftIdx)
                                        }
                                        activeLeftIndex = leftIdx
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        pair.left,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isBoss) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (pairedRightText != null) {
                                        Text(
                                            "→ $pairedRightText",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = when {
                                                submitted && pairCorrect -> Color(0xFF10B981)
                                                submitted && !pairCorrect -> HeartCrimson
                                                else -> MaterialTheme.colorScheme.primary
                                            }
                                        )
                                    }
                                    if (submitted && !pairCorrect) {
                                        Text(
                                            "Correct: ${pair.right}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF10B981)
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        FlowOptionsRow(
                            items = shuffledRightIndices.map { rightIdx -> rightIdx to q.matchPairs[rightIdx].right },
                            usedIds = matchedMap.values.toSet(),
                            enabled = !submitted && activeLeftIndex != null,
                            onPick = { chosenRightIdx ->
                                activeLeftIndex?.let { leftIdx ->
                                    matchedMap[leftIdx] = chosenRightIdx
                                    activeLeftIndex = q.matchPairs.indices.firstOrNull { it !in matchedMap }
                                }
                            }
                        )
                    }
                }
            }

            // Optional Hint
            if (q.hint.isNotBlank() && !submitted) {
                TextButton(onClick = { showHint = !showHint }) {
                    Icon(Icons.Rounded.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (showHint) "Hide Hint" else "Need a Hint?")
                }
                AnimatedVisibility(visible = showHint) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            q.hint,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // Feedback Panel after Submit
            AnimatedVisibility(visible = submitted) {
                Surface(
                    color = if (isLastCorrect) Color(0xFF059669).copy(alpha = 0.16f) else HeartCrimson.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.5.dp,
                            if (isLastCorrect) Color(0xFF10B981) else HeartCrimson,
                            RoundedCornerShape(18.dp)
                        )
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (isLastCorrect) "Correct! +10 XP" else "Not quite — let's learn it",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isLastCorrect) Color(0xFF10B981) else HeartCrimson
                        )
                        if (!isLastCorrect && q.type != QuestionType.MATCHING) {
                            Text(
                                "Answer: ${q.correctAnswer}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isBoss) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            q.explanation,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isBoss) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurface
                        )
                        if (q.sourceRef.isNotBlank()) {
                            Text(
                                "Source: ${q.sourceRef}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isBoss) Color(0xFFFDE68A) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Bottom Submit / Next Bar
        Surface(
            color = if (isBoss) Color(0xFF141A33) else MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(modifier = Modifier.padding(16.dp)) {
                if (!submitted) {
                    Button(
                        onClick = {
                            val ok = evaluateAnswer()
                            isLastCorrect = ok
                            submitted = true
                            results[q.id] = ok
                            if (ok) HapticFeedbackHelper.success(context) else HapticFeedbackHelper.error(context)
                            if (!ok && quiz.loseHeartsOnWrong) {
                                localHearts = maxOf(0, localHearts - 1)
                                onWrongAnswerHeartPenalty()
                            }
                        },
                        enabled = canSubmit,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().height(54.dp).testTag("quiz_submit_button")
                    ) {
                        Text("Check Answer", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                } else {
                    val isLast = index == quiz.questions.lastIndex
                    Button(
                        onClick = {
                            if (isLast) onFinish(results.toMap()) else index++
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLastCorrect) Color(0xFF0D946E) else MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.fillMaxWidth().height(54.dp).testTag("quiz_next_button")
                    ) {
                        Text(
                            if (isLast) "Finish & Claim XP" else "Continue",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowOptionsRow(
    items: List<Pair<Int, String>>,
    usedIds: Set<Int>,
    enabled: Boolean,
    onPick: (Int) -> Unit
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (id, label) ->
            val used = id in usedIds
            Surface(
                color = if (used) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f) else MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = enabled && !used) { onPick(id) }
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (used) {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
fun QuizResultScreen(
    summary: QuizResultSummary,
    profile: UserProfile,
    onOpenChest: () -> Unit,
    onDone: () -> Unit
) {
    BackHandler(onBack = onDone)
    val accuracy = if (summary.totalQuestions == 0) 0 else (summary.correctCount * 100) / summary.totalQuestions
    val leveledUp = summary.newLevel > summary.previousLevel
    val celebrate = leveledUp || summary.bossDefeated || accuracy >= 70

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (celebrate) {
            ConfettiBurstOverlay(
                triggerKey = "${summary.title}_${summary.correctCount}_${summary.xpEarned}",
                particleCount = if (summary.bossDefeated || leveledUp || accuracy == 100) 80 else 52,
                originYFraction = 0.25f,
                modifier = Modifier.fillMaxSize()
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier.size(164.dp),
                contentAlignment = Alignment.Center
            ) {
                RadiantBurstAura(
                    color = if (leveledUp || summary.bossDefeated) Color(0xFFFBBF24) else MaterialTheme.colorScheme.primary,
                    active = celebrate,
                    modifier = Modifier.fillMaxSize()
                )
                VictoryPopIn(triggerKey = "${summary.title}_${summary.newLevel}") {
                    QuestAvatar(
                        skinId = profile.equippedSkin,
                        hairId = profile.equippedHair,
                        outfitId = profile.equippedOutfit,
                        accessoryId = profile.equippedAccessory,
                        backgroundId = profile.equippedBackground,
                        size = 96.dp,
                        borderColor = if (leveledUp || summary.bossDefeated) Color(0xFFFBBF24) else MaterialTheme.colorScheme.primary,
                        borderWidth = 4.dp,
                        gender = profile.avatarGender
                    )
                }
            }

            VictoryPopIn(triggerKey = "headline_${summary.correctCount}", delayMs = 100) {
                Text(
                    text = when {
                        summary.mode == QuizMode.BOSS_BATTLE && summary.bossDefeated -> "Boss Defeated!"
                        summary.mode == QuizMode.BOSS_BATTLE -> "Keep Training!"
                        leveledUp -> "Level Up! Lv.${summary.newLevel}"
                        accuracy == 100 -> "Flawless Run!"
                        else -> "Quest Complete!"
                    },
                    style = MaterialTheme.typography.displaySmall,
                    textAlign = TextAlign.Center
                )
            }

            Text(
                text = summary.title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            StaggeredEntrance(index = 1, offsetYPx = 22f) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(24.dp),
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        AccuracyRing(accuracyPercent = accuracy, size = 86.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Score: ${summary.correctCount} / ${summary.totalQuestions}", style = MaterialTheme.typography.titleMedium)
                            CountUpText(
                                target = summary.xpEarned,
                                prefix = "+",
                                suffix = " XP",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            CountUpText(
                                target = summary.coinsEarned,
                                prefix = "+",
                                suffix = " Coins",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            if (summary.streakUpdatedTo > 0L) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = StreakFlame, modifier = Modifier.size(16.dp))
                                    Text("${summary.streakUpdatedTo}d streak", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                            if (summary.heartsRestored > 0) {
                                Text("+${summary.heartsRestored} Heart Restored!", style = MaterialTheme.typography.labelLarge, color = HeartCrimson)
                            }
                        }
                    }
                }
            }

        if (summary.newAchievements.isNotEmpty()) {
            VictoryPopIn(triggerKey = "ach_${summary.newAchievements.size}", delayMs = 220) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                            Text("New Achievements!", style = MaterialTheme.typography.titleMedium)
                        }
                        summary.newAchievements.forEach { a ->
                            Text("• ${a.title} — ${a.description}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        if (summary.strongTopics.isNotEmpty()) {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Strong Topics", style = MaterialTheme.typography.titleSmall)
                    Text(summary.strongTopics.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (summary.weakTopics.isNotEmpty()) {
            Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Scheduled for Memory Revival", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onErrorContainer)
                    Text(summary.weakTopics.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
        }

        if (summary.dailyChestUnlocked) {
            Button(
                onClick = onOpenChest,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(54.dp)
            ) {
                Icon(Icons.Rounded.CardGiftcard, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Open Daily Mystery Chest!", style = MaterialTheme.typography.titleMedium)
            }
        }

        Button(
            onClick = onDone,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(54.dp).testTag("result_done_button")
        ) {
            Text("Back to King's Classes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        }
    }
}
