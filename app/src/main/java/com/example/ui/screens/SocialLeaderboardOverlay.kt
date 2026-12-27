package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.DateUtils
import com.example.data.FriendBattle
import com.example.data.Friendship
import com.example.data.GameCatalog
import com.example.data.LeaderboardEntry
import com.example.ui.QuestOverlay
import com.example.ui.QuestUiState
import com.example.ui.components.QuestAvatar
import kotlinx.coroutines.delay

private data class BattleTarget(
    val uid: String,
    val name: String,
    val gender: String = "BOY",
    val outfit: String,
    val accessory: String,
    val background: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaderboardOverlay(
    state: QuestUiState,
    onSendFriendRequest: (LeaderboardEntry) -> Unit,
    onAcceptFriendRequest: (Friendship) -> Unit,
    onRemoveFriendship: (Friendship) -> Unit,
    onChallengeFriend: (uid: String, name: String, gender: String, outfit: String, accessory: String, background: String, docId: String) -> Unit,
    onOpenBattle: (FriendBattle) -> Unit,
    onDeclineBattle: (FriendBattle) -> Unit,
    onClaimWinnerCrate: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(QuestOverlay.Leaderboard.pendingTab) }
    var battleTarget by remember { mutableStateOf<BattleTarget?>(null) }

    LaunchedEffect(Unit) {
        selectedTab = QuestOverlay.Leaderboard.pendingTab
        QuestOverlay.Leaderboard.pendingTab = 0
    }

    val myUid = state.myUid
    val friendshipByOtherUid = remember(state.friendships, myUid) {
        state.friendships.associateBy { it.otherUserId(myUid) }
    }

    if (battleTarget != null) {
        val target = battleTarget!!
        AlertDialog(
            onDismissRequest = { battleTarget = null },
            icon = { Icon(Icons.Rounded.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary) },
            title = { Text("Battle ${target.name}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "5 exam-oriented questions with Kat AI pre-battle study lobby. Both right: faster +10 pts, second +5 pts, wrong 0 pts. Winner +50 XP, loser -50 XP!",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (state.documents.isEmpty()) {
                        Text(
                            "Upload a study PDF in Library first to start a battle.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        Text(
                            "Choose a study PDF:",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    battleTarget = null
                                    onChallengeFriend(
                                        target.uid, target.name, target.gender, target.outfit, target.accessory, target.background, ""
                                    )
                                }
                        ) {
                            Text(
                                "All Uploaded PDFs (Mixed)",
                                modifier = Modifier.padding(14.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        state.documents.take(4).forEach { doc ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        battleTarget = null
                                        onChallengeFriend(
                                            target.uid, target.name, target.gender, target.outfit, target.accessory, target.background, doc.id
                                        )
                                    }
                            ) {
                                Text(
                                    doc.title,
                                    modifier = Modifier.padding(14.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { battleTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Leaderboard & Friends") },
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("leaderboard_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = {
                        HapticFeedbackHelper.tap(context)
                        selectedTab = 0
                    },
                    text = { Text("Rankings") },
                    icon = { Icon(Icons.Rounded.Leaderboard, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("leaderboard_tab_rankings")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = {
                        HapticFeedbackHelper.tap(context)
                        selectedTab = 1
                    },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Friends")
                            if (state.incomingFriendRequests.isNotEmpty()) {
                                Badge { Text("${state.incomingFriendRequests.size}") }
                            }
                        }
                    },
                    icon = { Icon(Icons.Rounded.People, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("leaderboard_tab_friends")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = {
                        HapticFeedbackHelper.tap(context)
                        selectedTab = 2
                    },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Battles")
                            if (state.incomingBattleChallenges.isNotEmpty()) {
                                Badge { Text("${state.incomingBattleChallenges.size}") }
                            }
                        }
                    },
                    icon = { Icon(Icons.Rounded.SportsEsports, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("leaderboard_tab_battles")
                )
            }

            if (state.isCreatingBattle) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(
                            "Preparing 5 timed exam battle questions...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            when (selectedTab) {
                0 -> RankingsTabContent(
                    state = state,
                    friendshipByOtherUid = friendshipByOtherUid,
                    onSendFriendRequest = onSendFriendRequest,
                    onAcceptFriendRequest = onAcceptFriendRequest,
                    onClaimWinnerCrate = onClaimWinnerCrate,
                    onBattleClick = { entry ->
                        battleTarget = BattleTarget(
                            uid = entry.userId.ifBlank { entry.id },
                            name = entry.displayName,
                            gender = entry.avatarGender,
                            outfit = entry.equippedOutfit,
                            accessory = entry.equippedAccessory,
                            background = entry.equippedBackground
                        )
                    }
                )

                1 -> FriendsTabContent(
                    state = state,
                    onAcceptFriendRequest = onAcceptFriendRequest,
                    onRemoveFriendship = onRemoveFriendship,
                    onBattleClick = { friendship ->
                        battleTarget = BattleTarget(
                            uid = friendship.otherUserId(myUid),
                            name = friendship.otherName(myUid),
                            gender = friendship.otherGender(myUid),
                            outfit = friendship.otherOutfit(myUid),
                            accessory = friendship.otherAccessory(myUid),
                            background = friendship.otherBackground(myUid)
                        )
                    }
                )

                else -> BattlesTabContent(
                    state = state,
                    onOpenBattle = onOpenBattle,
                    onDeclineBattle = onDeclineBattle
                )
            }
        }
    }
}

@Composable
private fun RankingsTabContent(
    state: QuestUiState,
    friendshipByOtherUid: Map<String, Friendship>,
    onSendFriendRequest: (LeaderboardEntry) -> Unit,
    onAcceptFriendRequest: (Friendship) -> Unit,
    onClaimWinnerCrate: () -> Unit,
    onBattleClick: (LeaderboardEntry) -> Unit
) {
    val myUid = state.myUid
    val currentWeekKey = state.currentWeekKey
    val previousWeekKey = state.previousWeekKey
    val eligibleTier = state.eligibleWinnerCrateTier
    val myRank = state.myLeaderboardRank
    val myLastWeekRank = state.myLastWeekRank
    val alreadyClaimedLastWeek = myLastWeekRank in 1..3 && state.myLastWeekXp > 0L && state.profile.lastLeaderboardRewardWeek == previousWeekKey
    var resetCountdownMs by remember { mutableStateOf(DateUtils.msUntilNextWeekReset()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            resetCountdownMs = DateUtils.msUntilNextWeekReset()
        }
    }
    val rankedEntries = remember(state.leaderboard, currentWeekKey) {
        state.leaderboard.sortedWith(
            compareByDescending<LeaderboardEntry> { it.effectiveWeeklyXp(currentWeekKey) }
                .thenByDescending { it.level }
                .thenByDescending { it.currentStreak }
        )
    }

    if (state.leaderboard.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                Icons.Rounded.Leaderboard,
                contentDescription = null,
                modifier = Modifier.size(56.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(10.dp))
            Text("Be the first scholar on the board!", style = MaterialTheme.typography.titleLarge)
            Text(
                "Top 3 win XP, coins, and a Winner Crate every week! Enable \"Public Weekly Leaderboard\" in Profile Settings to join.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (eligibleTier != null) MaterialTheme.colorScheme.tertiaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.CardGiftcard,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                            Text(
                                text = "${DateUtils.currentWeekShortLabel()} Rewards",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        modifier = Modifier.size(13.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Resets in ${DateUtils.formatDaysHoursCountdown(resetCountdownMs)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                        Text(
                            text = "Ranks restart at 0 XP every Monday at 12:00 AM PT. Crates are awarded after the week ends based on final Top-3 ranks!",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            GameCatalog.LEADERBOARD_REWARD_TIERS.forEach { tier ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "#${tier.rank} ${tier.title}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "+${tier.bonusXp} XP · +${tier.bonusCoins}c",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${tier.crateRarity.label} Crate",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                        if (eligibleTier != null) {
                            Button(
                                onClick = onClaimWinnerCrate,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("claim_winner_crate_button")
                            ) {
                                Icon(Icons.Rounded.CardGiftcard, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Claim ${DateUtils.previousWeekShortLabel()} #${eligibleTier.rank} ${eligibleTier.crateName}!")
                            }
                        } else if (alreadyClaimedLastWeek) {
                            Text(
                                text = "Last week's Winner Crate claimed! Hold Top 3 until Monday to win another.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else if (myRank in 1..3 && state.myWeeklyXp > 0L) {
                            Text(
                                text = "You're #$myRank this week! Keep your spot until Monday to unlock your crate.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
            items(rankedEntries.mapIndexed { i, e -> i + 1 to e }, key = { it.second.userId.ifBlank { it.second.id } }) { (rank, entry) ->
                val targetUid = entry.userId.ifBlank { entry.id }
                val isMe = targetUid == myUid
                val rel = friendshipByOtherUid[targetUid]

                Surface(
                    color = if (isMe) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = if (isMe) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "#$rank",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            color = if (rank <= 3) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        QuestAvatar(
                            outfitId = entry.equippedOutfit,
                            accessoryId = entry.equippedAccessory,
                            backgroundId = entry.equippedBackground,
                            size = 42.dp,
                            gender = entry.avatarGender
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isMe) "${entry.displayName} (You)" else entry.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${entry.effectiveWeeklyXp(currentWeekKey)} XP this week · Lv.${entry.level} · ${entry.currentStreak}d",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!isMe) {
                            when {
                                rel == null -> {
                                    FilledTonalButton(
                                        onClick = { onSendFriendRequest(entry) },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("add_friend_$targetUid")
                                    ) {
                                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Add", style = MaterialTheme.typography.labelMedium)
                                    }
                                }

                                rel.status == "PENDING" && rel.recipientId == myUid -> {
                                    Button(
                                        onClick = { onAcceptFriendRequest(rel) },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Accept", style = MaterialTheme.typography.labelMedium)
                                    }
                                }

                                rel.status == "PENDING" -> {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Text("Sent", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }

                                else -> {
                                    FilledTonalButton(
                                        onClick = { onBattleClick(entry) },
                                        enabled = !state.isCreatingBattle,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Battle", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FriendsTabContent(
    state: QuestUiState,
    onAcceptFriendRequest: (Friendship) -> Unit,
    onRemoveFriendship: (Friendship) -> Unit,
    onBattleClick: (Friendship) -> Unit
) {
    val myUid = state.myUid
    if (state.acceptedFriends.isEmpty() && state.incomingFriendRequests.isEmpty() && state.pendingSentRequests.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                Icons.Rounded.People,
                contentDescription = null,
                modifier = Modifier.size(56.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(10.dp))
            Text("No friends yet", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "Open the Rankings tab and tap Add next to any scholar to connect and start 1v1 XP battles!",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state.incomingFriendRequests.isNotEmpty()) {
            item {
                Text(
                    "Friend Requests (${state.incomingFriendRequests.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            items(state.incomingFriendRequests, key = { "in_${it.id}" }) { req ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuestAvatar(
                            outfitId = req.requesterOutfit,
                            accessoryId = req.requesterAccessory,
                            backgroundId = req.requesterBackground,
                            size = 42.dp,
                            gender = req.requesterGender
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(req.requesterName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("Lv.${req.requesterLevel} wants to be friends", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onRemoveFriendship(req) }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Decline request", tint = MaterialTheme.colorScheme.error)
                        }
                        Button(
                            onClick = { onAcceptFriendRequest(req) },
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Accept")
                        }
                    }
                }
            }
        }

        if (state.acceptedFriends.isNotEmpty()) {
            item {
                Text(
                    "Friends (${state.acceptedFriends.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            items(state.acceptedFriends, key = { "fr_${it.id}" }) { friend ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuestAvatar(
                            outfitId = friend.otherOutfit(myUid),
                            accessoryId = friend.otherAccessory(myUid),
                            backgroundId = friend.otherBackground(myUid),
                            size = 44.dp,
                            gender = friend.otherGender(myUid)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(friend.otherName(myUid), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Lv.${friend.otherLevel(myUid)} · 5 Qs · ±50 XP", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onRemoveFriendship(friend) }) {
                            Icon(Icons.Rounded.PersonRemove, contentDescription = "Remove friend", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(
                            onClick = { onBattleClick(friend) },
                            enabled = !state.isCreatingBattle,
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Battle")
                        }
                    }
                }
            }
        }

        if (state.pendingSentRequests.isNotEmpty()) {
            item {
                Text(
                    "Sent Requests (${state.pendingSentRequests.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(state.pendingSentRequests, key = { "out_${it.id}" }) { req ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuestAvatar(
                            outfitId = req.recipientOutfit,
                            accessoryId = req.recipientAccessory,
                            backgroundId = req.recipientBackground,
                            size = 38.dp,
                            gender = req.recipientGender
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(req.recipientName, style = MaterialTheme.typography.titleSmall)
                            Text("Awaiting response", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { onRemoveFriendship(req) }) {
                            Text("Cancel")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BattlesTabContent(
    state: QuestUiState,
    onOpenBattle: (FriendBattle) -> Unit,
    onDeclineBattle: (FriendBattle) -> Unit
) {
    val myUid = state.myUid
    if (state.battles.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                Icons.Rounded.SportsEsports,
                contentDescription = null,
                modifier = Modifier.size(56.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(10.dp))
            Text("No battles yet", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "Challenge any friend to a 5-question timed battle! Review the PDF with Kat AI in the lobby or skip to start. Winner +50 XP, loser -50 XP.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(state.battles, key = { it.id }) { battle ->
            val isLobby = battle.status == "LOBBY" || battle.status == "CHALLENGED"
            val isIncoming = isLobby && battle.opponentId == myUid && !battle.opponentReady
            val isCompleted = battle.status == "COMPLETED"
            val isDeclined = battle.status == "DECLINED"
            val didWin = battle.winnerId == myUid
            val isDraw = battle.winnerId == "DRAW"
            val myDone = battle.myFinished(myUid)
            val myReady = battle.myReady(myUid)
            val rivalReady = battle.rivalReady(myUid)
            val hasSpeedData = battle.challengerAnswers.isNotEmpty() || battle.opponentAnswers.isNotEmpty()

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = when {
                        isIncoming -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                        isCompleted && didWin -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                        else -> MaterialTheme.colorScheme.surface
                    }
                ),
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
                    QuestAvatar(
                        outfitId = battle.rivalOutfit(myUid),
                        accessoryId = battle.rivalAccessory(myUid),
                        backgroundId = battle.rivalBackground(myUid),
                        size = 44.dp,
                        gender = battle.rivalGender(myUid)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "vs ${battle.rivalName(myUid)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitle = when {
                            isDeclined -> "Declined"
                            isCompleted -> {
                                val resLabel = when {
                                    isDraw -> "Draw (0 XP)"
                                    didWin -> "Won +50 XP"
                                    else -> "Lost -50 XP"
                                }
                                val scoreStr = if (hasSpeedData) {
                                    "${battle.myPoints(myUid)}–${battle.rivalPoints(myUid)} pts"
                                } else {
                                    "${battle.myScore(myUid)}–${battle.rivalScore(myUid)}"
                                }
                                "$scoreStr · $resLabel"
                            }
                            isIncoming -> "Invited you · Kat AI lobby · ±50 XP"
                            isLobby && myReady && !rivalReady -> "Ready! Waiting for ${battle.rivalName(myUid)}"
                            isLobby -> "Lobby · Learn with Kat AI or skip"
                            myDone -> "You: ${battle.myScore(myUid)}/5 · Waiting..."
                            else -> "In progress · 5 Qs · 10/5/0 pts"
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                isCompleted && didWin -> MaterialTheme.colorScheme.primary
                                isCompleted && !isDraw -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    when {
                        isIncoming -> {
                            IconButton(onClick = { onDeclineBattle(battle) }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Decline battle", tint = MaterialTheme.colorScheme.error)
                            }
                            Button(
                                onClick = { onOpenBattle(battle) },
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Lobby")
                            }
                        }
                        isLobby -> {
                            FilledTonalButton(
                                onClick = { onOpenBattle(battle) },
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(if (myReady) "Lobby" else "Join")
                            }
                        }
                        isCompleted -> {
                            FilledTonalButton(
                                onClick = { onOpenBattle(battle) },
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    when {
                                        isDraw -> Icons.Rounded.Handshake
                                        didWin -> Icons.Rounded.EmojiEvents
                                        else -> Icons.Rounded.SportsEsports
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("View")
                            }
                        }
                        isDeclined -> {
                            Text("Closed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        myDone -> {
                            OutlinedButton(
                                onClick = { onOpenBattle(battle) },
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.HourglassTop, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Wait")
                            }
                        }
                        else -> {
                            Button(
                                onClick = { onOpenBattle(battle) },
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Play")
                            }
                        }
                    }
                }
            }
        }
    }
}
