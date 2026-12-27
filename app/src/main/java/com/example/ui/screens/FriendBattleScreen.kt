package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.SentimentDissatisfied
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.HapticFeedbackHelper
import com.example.data.BattleAnswerEntry
import com.example.data.BattleQuestion
import com.example.data.BattleQuestionBreakdown
import com.example.data.FriendBattle
import com.example.data.QuestionType
import com.example.data.UserProfile
import com.example.ui.components.ConfettiBurstOverlay
import com.example.ui.components.CountUpText
import com.example.ui.components.QuestAvatar
import com.example.ui.components.RadiantBurstAura
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.VictoryPopIn
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendBattleScreen(
    battle: FriendBattle?,
    myProfile: UserProfile,
    onGenerateGuide: (FriendBattle, (Boolean) -> Unit) -> Unit,
    onAskKatAi: (FriendBattle, String, (Result<String>) -> Unit) -> Unit,
    onSetStudyChoice: (battleId: String, choice: String) -> Unit,
    onSetReady: (battleId: String, ready: Boolean, studyChoice: String) -> Unit,
    onDecline: (FriendBattle) -> Unit,
    onSubmitAnswers: (battleId: String, answers: List<BattleAnswerEntry>) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val myUid = myProfile.userId

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "1v1 Friend Battle",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Fast +10 · Second +5 · Wrong 0 · Winner +50 XP",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("battle_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Leave battle")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            when {
                battle == null -> {
                    Column(
                        modifier = Modifier.padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator()
                        Text("Loading battle...", style = MaterialTheme.typography.bodyMedium)
                    }
                }

                battle.status == "DECLINED" -> {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 520.dp)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(52.dp)
                        )
                        Text("Battle Closed", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "This battle was declined or canceled. No XP was changed.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(onClick = onClose, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Text("Back")
                        }
                    }
                }

                battle.status == "COMPLETED" -> {
                    BattleResultView(battle = battle, myProfile = myProfile, onClose = onClose)
                }

                battle.status == "LOBBY" || battle.status == "CHALLENGED" -> {
                    BattleLobbyView(
                        battle = battle,
                        myProfile = myProfile,
                        onGenerateGuide = onGenerateGuide,
                        onAskKatAi = onAskKatAi,
                        onSetStudyChoice = onSetStudyChoice,
                        onSetReady = onSetReady,
                        onDecline = onDecline
                    )
                }

                battle.myFinished(myUid) -> {
                    BattleWaitingView(battle = battle, myProfile = myProfile, onClose = onClose)
                }

                else -> {
                    val questions = remember(battle.id, battle.questions) { battle.parsedQuestions() }
                    if (questions.isEmpty()) {
                        Text("No questions found for this battle.", modifier = Modifier.padding(24.dp))
                    } else {
                        BattleGameplayView(
                            battle = battle,
                            myProfile = myProfile,
                            questions = questions,
                            onFinished = { answers ->
                                onSubmitAnswers(battle.id, answers)
                            },
                            onFeedback = { correct ->
                                if (correct) HapticFeedbackHelper.success(context)
                                else HapticFeedbackHelper.error(context)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BattleVsHeader(
    battle: FriendBattle,
    myProfile: UserProfile,
    myLiveCorrect: Long
) {
    val myUid = myProfile.userId
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                QuestAvatar(
                    skinId = myProfile.equippedSkin,
                    hairId = myProfile.equippedHair,
                    outfitId = myProfile.equippedOutfit,
                    accessoryId = myProfile.equippedAccessory,
                    backgroundId = myProfile.equippedBackground,
                    size = 44.dp,
                    gender = myProfile.avatarGender
                )
                Column {
                    Text(
                        text = "You",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        text = "$myLiveCorrect/5 right",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Rounded.Bolt,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Text(
                        text = "VS",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                modifier = Modifier.weight(1f)
            ) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = battle.rivalName(myUid),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (battle.rivalFinished(myUid)) "Finished" else "Playing...",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold
                    )
                }
                QuestAvatar(
                    outfitId = battle.rivalOutfit(myUid),
                    accessoryId = battle.rivalAccessory(myUid),
                    backgroundId = battle.rivalBackground(myUid),
                    size = 44.dp,
                    gender = battle.rivalGender(myUid)
                )
            }
        }
    }
}

@Composable
private fun BattleGameplayView(
    battle: FriendBattle,
    myProfile: UserProfile,
    questions: List<BattleQuestion>,
    onFinished: (List<BattleAnswerEntry>) -> Unit,
    onFeedback: (Boolean) -> Unit
) {
    var currentIndex by remember { mutableIntStateOf(0) }
    var correctCount by remember { mutableIntStateOf(0) }
    var lastAnswerTimeMs by remember { mutableLongStateOf(0L) }
    var questionStartMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var remainingMs by remember { mutableLongStateOf(questions.first().timeLimitSeconds * 1000L) }
    var answered by remember { mutableStateOf(false) }
    var wasCorrect by remember { mutableStateOf(false) }
    var timedOut by remember { mutableStateOf(false) }
    var selectedOption by remember { mutableStateOf("") }
    var typedAnswer by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }
    val recordedAnswers = remember(battle.id) { mutableStateListOf<BattleAnswerEntry>() }

    val question = questions[currentIndex]
    val limitMs = question.timeLimitSeconds * 1000L

    fun lockAnswer(userText: String, isTimeout: Boolean = false) {
        if (answered) return
        val elapsed = if (isTimeout) limitMs else (System.currentTimeMillis() - questionStartMs).coerceIn(100L, limitMs)
        val correct = if (isTimeout) false else evaluateBattleAnswer(question, userText)
        answered = true
        wasCorrect = correct
        timedOut = isTimeout
        lastAnswerTimeMs = elapsed
        selectedOption = userText
        recordedAnswers.add(BattleAnswerEntry(correct = correct, timeMs = elapsed))
        if (correct) correctCount++
        onFeedback(correct)
    }

    LaunchedEffect(currentIndex) {
        answered = false
        wasCorrect = false
        timedOut = false
        selectedOption = ""
        typedAnswer = ""
        questionStartMs = System.currentTimeMillis()
        remainingMs = limitMs
    }

    LaunchedEffect(currentIndex, answered) {
        if (answered) return@LaunchedEffect
        while (remainingMs > 0L) {
            delay(100L)
            val elapsed = System.currentTimeMillis() - questionStartMs
            remainingMs = (limitMs - elapsed).coerceAtLeast(0L)
            if (remainingMs <= 0L) {
                lockAnswer("", isTimeout = true)
                break
            }
        }
    }

    val secondsLeft = ((remainingMs + 999L) / 1000L).toInt().coerceAtLeast(0)
    val timerFraction = (remainingMs.toFloat() / limitMs.toFloat()).coerceIn(0f, 1f)
    val isLowTime = secondsLeft <= 5 && !answered

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 620.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        BattleVsHeader(battle = battle, myProfile = myProfile, myLiveCorrect = correctCount.toLong())

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Question ${currentIndex + 1} of ${questions.size} · ${question.difficulty.label}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Surface(
                color = if (isLowTime) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Rounded.Timer,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = if (isLowTime) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${secondsLeft}s / ${question.timeLimitSeconds}s",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (isLowTime) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        LinearProgressIndicator(
            progress = { timerFraction },
            color = if (isLowTime) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
        )

        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = question.topic.ifBlank { "Exam Concept" },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Text(
                    text = question.prompt,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        when (question.type) {
            QuestionType.MULTIPLE_CHOICE, QuestionType.TRUE_FALSE -> {
                val options = if (question.type == QuestionType.TRUE_FALSE && question.options.isEmpty()) {
                    listOf("True", "False")
                } else question.options
                options.forEach { opt ->
                    val isSelected = selectedOption == opt
                    val isCorrectOption = opt.equals(question.correctAnswer, ignoreCase = true)
                    val borderColor = when {
                        answered && isCorrectOption -> MaterialTheme.colorScheme.primary
                        answered && isSelected && !wasCorrect -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                    }
                    val containerColor = when {
                        answered && isCorrectOption -> MaterialTheme.colorScheme.primaryContainer
                        answered && isSelected && !wasCorrect -> MaterialTheme.colorScheme.errorContainer
                        else -> MaterialTheme.colorScheme.surface
                    }
                    OutlinedButton(
                        onClick = { lockAnswer(opt) },
                        enabled = !answered,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.5.dp, borderColor),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = containerColor,
                            disabledContainerColor = containerColor,
                            disabledContentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                    ) {
                        Text(
                            text = opt,
                            modifier = Modifier.fillMaxWidth(),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isSelected || (answered && isCorrectOption)) FontWeight.SemiBold else FontWeight.Normal,
                            textAlign = TextAlign.Start
                        )
                    }
                }
            }

            else -> {
                OutlinedTextField(
                    value = typedAnswer,
                    onValueChange = { if (!answered) typedAnswer = it },
                    label = { Text(if (question.type == QuestionType.FILL_BLANK) "Fill in the blank" else "Your answer") },
                    enabled = !answered,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("battle_text_answer_input"),
                    singleLine = question.type == QuestionType.FILL_BLANK
                )
                if (!answered) {
                    Button(
                        onClick = { lockAnswer(typedAnswer) },
                        enabled = typedAnswer.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("battle_submit_answer_button")
                    ) {
                        Text("Lock Answer")
                    }
                }
            }
        }

        if (answered) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (wasCorrect) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer
                ),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            if (wasCorrect) Icons.Rounded.CheckCircle else Icons.Rounded.Close,
                            contentDescription = null,
                            tint = if (wasCorrect) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = when {
                                wasCorrect -> "Correct in ${formatBattleTime(lastAnswerTimeMs)}! (10 pts if faster, 5 if second)"
                                timedOut -> "Time's up! (0 pts)"
                                else -> "Wrong answer (0 pts)"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (!wasCorrect) {
                        Text(
                            text = "Correct answer: ${question.correctAnswer}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (question.explanation.isNotBlank()) {
                        Text(
                            text = question.explanation,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            Button(
                onClick = {
                    if (currentIndex < questions.lastIndex) {
                        currentIndex++
                    } else if (!submitted) {
                        submitted = true
                        onFinished(recordedAnswers.toList())
                    }
                },
                enabled = !submitted,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("battle_next_button")
            ) {
                Text(
                    if (currentIndex < questions.lastIndex) "Next Question" else "Finish & Submit Answers"
                )
            }
        }
    }
}

@Composable
private fun BattleWaitingView(
    battle: FriendBattle,
    myProfile: UserProfile,
    onClose: () -> Unit
) {
    val myUid = myProfile.userId
    Column(
        modifier = Modifier
            .widthIn(max = 520.dp)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        BattleVsHeader(
            battle = battle,
            myProfile = myProfile,
            myLiveCorrect = battle.myScore(myUid)
        )
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    Icons.Rounded.HourglassTop,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    text = "You got ${battle.myScore(myUid)}/5 right!",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Total time: ${formatBattleTime(battle.myTimeMs(myUid))}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                Text(
                    text = "Waiting for ${battle.rivalName(myUid)} to finish. Speed points (10 / 5 / 0 per question) will be calculated automatically once both finish!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
        Button(
            onClick = onClose,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
        ) {
            Text("Done (Updates Automatically)")
        }
    }
}

@Composable
private fun BattleResultView(
    battle: FriendBattle,
    myProfile: UserProfile,
    onClose: () -> Unit
) {
    val myUid = myProfile.userId
    val isDraw = battle.winnerId == "DRAW"
    val didWin = battle.winnerId == myUid
    val breakdown = remember(battle) { battle.computeBreakdown(myUid) }
    val hasSpeedData = battle.challengerAnswers.isNotEmpty() || battle.opponentAnswers.isNotEmpty()
    val myPoints = if (hasSpeedData) battle.myPoints(myUid) else battle.myScore(myUid) * 10L
    val rivalPoints = if (hasSpeedData) battle.rivalPoints(myUid) else battle.rivalScore(myUid) * 10L

    val xpLabel = when {
        isDraw -> "0 XP"
        didWin -> "+${battle.xpStake} XP"
        else -> "-${battle.xpStake} XP"
    }
    val icon = when {
        isDraw -> Icons.Rounded.Handshake
        didWin -> Icons.Rounded.EmojiEvents
        else -> Icons.Rounded.SentimentDissatisfied
    }
    val headline = when {
        isDraw -> "It's a Draw!"
        didWin -> "Victory!"
        else -> "Defeat"
    }
    val bannerColor = when {
        isDraw -> MaterialTheme.colorScheme.secondaryContainer
        didWin -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.errorContainer
    }
    val contentColor = when {
        isDraw -> MaterialTheme.colorScheme.onSecondaryContainer
        didWin -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onErrorContainer
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        if (didWin) {
            ConfettiBurstOverlay(
                triggerKey = "battle_win_${battle.id}",
                particleCount = 80,
                originYFraction = 0.24f,
                modifier = Modifier.fillMaxSize()
            )
        }

        Column(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            VictoryPopIn(triggerKey = "battle_banner_${battle.id}") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = bannerColor),
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        if (didWin) {
                            RadiantBurstAura(
                                color = MaterialTheme.colorScheme.primary,
                                active = true,
                                modifier = Modifier.size(220.dp)
                            )
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            VictoryPopIn(triggerKey = "battle_icon_${battle.id}", delayMs = 80) {
                                Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(56.dp))
                            }
                            Text(headline, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = contentColor)
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                if (isDraw) {
                                    Text(
                                        text = xpLabel,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                } else {
                                    CountUpText(
                                        target = battle.xpStake,
                                        prefix = if (didWin) "+" else "-",
                                        suffix = " XP",
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (didWin) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            if (battle.docTitle.isNotBlank()) {
                                Text(
                                    text = battle.docTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = contentColor.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }
            }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ScoreSummaryCard(
                label = "You",
                points = myPoints,
                correctCount = battle.myScore(myUid),
                timeMs = battle.myTimeMs(myUid),
                outfit = myProfile.equippedOutfit,
                accessory = myProfile.equippedAccessory,
                background = myProfile.equippedBackground,
                highlighted = didWin,
                gender = myProfile.avatarGender,
                modifier = Modifier.weight(1f)
            )
            ScoreSummaryCard(
                label = battle.rivalName(myUid),
                points = rivalPoints,
                correctCount = battle.rivalScore(myUid),
                timeMs = battle.rivalTimeMs(myUid),
                outfit = battle.rivalOutfit(myUid),
                accessory = battle.rivalAccessory(myUid),
                background = battle.rivalBackground(myUid),
                highlighted = !didWin && !isDraw,
                gender = battle.rivalGender(myUid),
                modifier = Modifier.weight(1f)
            )
        }

        if (hasSpeedData && breakdown.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Question-by-Question Speed Scorecard",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Both right: faster gets 10 pts, slower gets 5 pts · Wrong: 0 pts",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider()
                    breakdown.forEach { row ->
                        SpeedBreakdownRow(row = row, rivalName = battle.rivalName(myUid))
                    }
                }
            }
        }

        StaggeredEntrance(index = 2, offsetYPx = 22f) {
            Button(
                onClick = onClose,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("battle_done_button")
            ) {
                Text("Back to King's Classes")
            }
        }
        }
    }
}

@Composable
private fun SpeedBreakdownRow(
    row: BattleQuestionBreakdown,
    rivalName: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(8.dp)
        ) {
            Text(
                text = "Q${row.questionIndex + 1}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        Column(horizontalAlignment = Alignment.Start, modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
            val myMark = if (row.myCorrect) "✓" else "✗"
            Text(
                text = "You: $myMark ${formatBattleTime(row.myTimeMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = if (row.myCorrect) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
            Text(
                text = "+${row.myPoints} pts",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
        }

        Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
            val rMark = if (row.rivalCorrect) "✓" else "✗"
            Text(
                text = "${rivalName.substringBefore(' ')}: $rMark ${formatBattleTime(row.rivalTimeMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = if (row.rivalCorrect) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "+${row.rivalPoints} pts",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ScoreSummaryCard(
    label: String,
    points: Long,
    correctCount: Long,
    timeMs: Long,
    outfit: String,
    accessory: String,
    background: String,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
    gender: String = "BOY"
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = if (highlighted) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            QuestAvatar(
                outfitId = outfit,
                accessoryId = accessory,
                backgroundId = background,
                size = 54.dp,
                gender = gender
            )
            Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("$points pts", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
            Text("$correctCount/5 right · ${formatBattleTime(timeMs)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun formatBattleTime(ms: Long): String {
    val sec = ms / 1000.0
    return String.format(Locale.US, "%.1fs", sec)
}

private fun evaluateBattleAnswer(question: BattleQuestion, rawAnswer: String): Boolean {
    val userNorm = rawAnswer.trim().lowercase().replace(Regex("\\s+"), " ")
    val targetNorm = question.correctAnswer.trim().lowercase().replace(Regex("\\s+"), " ")
    if (userNorm.isBlank()) return false
    return when (question.type) {
        QuestionType.MULTIPLE_CHOICE, QuestionType.TRUE_FALSE -> userNorm == targetNorm
        QuestionType.FILL_BLANK -> userNorm == targetNorm || targetNorm.contains(userNorm) && userNorm.length >= 3
        else -> {
            if (userNorm == targetNorm || userNorm.contains(targetNorm)) return true
            val targetWords = targetNorm.split(Regex("[^a-z0-9]+")).filter { it.length >= 4 }.toSet()
            if (targetWords.isEmpty()) return userNorm.length >= 4
            val userWords = userNorm.split(Regex("[^a-z0-9]+")).toSet()
            val hits = targetWords.count { it in userWords }
            hits.toFloat() / targetWords.size.toFloat() >= 0.5f
        }
    }
}
