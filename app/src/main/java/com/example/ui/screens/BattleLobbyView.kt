package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FriendBattle
import com.example.data.UserProfile
import com.example.ui.components.QuestAvatar

@Composable
fun BattleLobbyView(
    battle: FriendBattle,
    myProfile: UserProfile,
    onGenerateGuide: (FriendBattle, (Boolean) -> Unit) -> Unit,
    onAskKatAi: (FriendBattle, String, (Result<String>) -> Unit) -> Unit,
    onSetStudyChoice: (battleId: String, choice: String) -> Unit,
    onSetReady: (battleId: String, ready: Boolean, studyChoice: String) -> Unit,
    onDecline: (FriendBattle) -> Unit
) {
    val myUid = myProfile.userId
    val myReady = battle.myReady(myUid)
    val rivalReady = battle.rivalReady(myUid)
    val myChoice = battle.myStudyChoice(myUid)
    val rivalChoice = battle.rivalStudyChoice(myUid)
    val rivalName = battle.rivalName(myUid)

    var showStudyPanel by remember(battle.id) { mutableStateOf(myChoice == "LEARN") }
    var isGeneratingGuide by remember(battle.id) { mutableStateOf(false) }
    var questionInput by remember(battle.id) { mutableStateOf("") }
    var isAskingAi by remember(battle.id) { mutableStateOf(false) }
    var qaMessages by remember(battle.id) { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var qaError by remember(battle.id) { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 620.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // VS Readiness Header
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = if (battle.docTitle.isNotBlank()) "PRE-BATTLE LOBBY · ${battle.docTitle}" else "PRE-BATTLE LOBBY",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    LobbyPlayerChip(
                        name = "You",
                        outfit = myProfile.equippedOutfit,
                        accessory = myProfile.equippedAccessory,
                        background = myProfile.equippedBackground,
                        ready = myReady,
                        studyChoice = myChoice,
                        skin = myProfile.equippedSkin,
                        hair = myProfile.equippedHair,
                        gender = myProfile.avatarGender,
                        modifier = Modifier.weight(1f)
                    )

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

                    LobbyPlayerChip(
                        name = rivalName,
                        outfit = battle.rivalOutfit(myUid),
                        accessory = battle.rivalAccessory(myUid),
                        background = battle.rivalBackground(myUid),
                        ready = rivalReady,
                        studyChoice = rivalChoice,
                        gender = battle.rivalGender(myUid),
                        modifier = Modifier.weight(1f)
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "5 Qs · Both Right: Fast +10 pts / Slow +5 pts · Wrong 0 pts · Winner +50 XP / Loser -50 XP",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Action Choices Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Study with Kat AI before battle?",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "Both players can review the selected PDF with Kat AI first, or deny studying. The battle starts automatically as soon as both players are ready.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            showStudyPanel = true
                            onSetStudyChoice(battle.id, "LEARN")
                            if (battle.studyGuide.isBlank() && !isGeneratingGuide) {
                                isGeneratingGuide = true
                                onGenerateGuide(battle) { isGeneratingGuide = false }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("battle_learn_kat_ai_button")
                    ) {
                        Icon(Icons.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Learn (Kat AI)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    OutlinedButton(
                        onClick = {
                            showStudyPanel = false
                            onSetReady(battle.id, true, "SKIP")
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("battle_skip_study_button")
                    ) {
                        Icon(Icons.Rounded.FastForward, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Skip & Ready", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Expandable Kat AI Study Guide & Q&A
        if (showStudyPanel) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Kat AI Study Guide",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    when {
                        isGeneratingGuide -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Text(
                                    "Kat AI is summarizing key exam points from the PDF...",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }

                        battle.studyGuide.isBlank() -> {
                            Text(
                                text = "No study guide is attached yet. Ask Kat AI below or generate one now.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = {
                                    isGeneratingGuide = true
                                    onGenerateGuide(battle) { isGeneratingGuide = false }
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Generate Study Guide")
                            }
                        }

                        else -> {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = battle.studyGuide,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }

                    // Follow-up Kat AI Q&A
                    if (qaMessages.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            qaMessages.forEach { (role, text) ->
                                Surface(
                                    color = if (role == "user") MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = if (role == "user") "You" else "Kat AI",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (role == "user") MaterialTheme.colorScheme.onPrimaryContainer
                                            else MaterialTheme.colorScheme.primary
                                        )
                                        Text(text = text, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                    qaError?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = questionInput,
                            onValueChange = { questionInput = it.take(300) },
                            label = { Text("Ask Kat AI a question...") },
                            singleLine = true,
                            enabled = !isAskingAi,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("battle_kat_ai_input")
                        )
                        IconButton(
                            onClick = {
                                val q = questionInput.trim()
                                if (q.isEmpty() || isAskingAi) return@IconButton
                                questionInput = ""
                                qaError = null
                                isAskingAi = true
                                qaMessages = qaMessages + ("user" to q)
                                onAskKatAi(battle, q) { res ->
                                    isAskingAi = false
                                    res.onSuccess { reply ->
                                        qaMessages = qaMessages + ("ai" to reply)
                                    }.onFailure { err ->
                                        qaError = err.localizedMessage ?: "Kat AI could not answer right now."
                                    }
                                }
                            },
                            enabled = questionInput.isNotBlank() && !isAskingAi,
                            modifier = Modifier.testTag("battle_kat_ai_send")
                        ) {
                            if (isAskingAi) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Ask Kat AI")
                            }
                        }
                    }

                    if (!myReady) {
                        Button(
                            onClick = { onSetReady(battle.id, true, "LEARN") },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("battle_ready_after_study_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("I'm Ready to Battle!", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Current Readiness Status Banner
        Surface(
            color = if (myReady) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    if (myReady) Icons.Rounded.HourglassTop else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = if (myReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            myReady && !rivalReady -> "You're ready! Waiting for $rivalName..."
                            !myReady && rivalReady -> "$rivalName is ready and waiting for you!"
                            else -> "Waiting for both players to ready up."
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = when {
                            myReady && rivalReady -> "Starting battle now..."
                            rivalChoice == "LEARN" && !rivalReady -> "$rivalName is learning with Kat AI."
                            rivalChoice == "SKIP" -> "$rivalName skipped study."
                            else -> "Battle starts the moment both are ready."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (myReady) {
                    OutlinedButton(
                        onClick = { onSetReady(battle.id, false, myChoice.ifBlank { "PENDING" }) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Pause")
                    }
                }
            }
        }

        OutlinedButton(
            onClick = { onDecline(battle) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("battle_lobby_decline_button")
        ) {
            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
            Spacer(Modifier.width(6.dp))
            Text("Decline / Cancel Battle", color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun LobbyPlayerChip(
    name: String,
    outfit: String,
    accessory: String,
    background: String,
    ready: Boolean,
    studyChoice: String,
    modifier: Modifier = Modifier,
    skin: String = "skin_warm",
    hair: String = "hair_scout",
    gender: String = "BOY"
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        QuestAvatar(
            skinId = skin,
            hairId = hair,
            outfitId = outfit,
            accessoryId = accessory,
            backgroundId = background,
            size = 52.dp,
            gender = gender
        )
        Text(
            text = name,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        val badgeText = when {
            ready && studyChoice == "SKIP" -> "Ready (Skipped)"
            ready -> "Ready!"
            studyChoice == "LEARN" -> "Studying..."
            else -> "Choosing..."
        }
        Surface(
            color = if (ready) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(999.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (ready) {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(12.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (ready) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}
