package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DateUtils
import com.example.data.LeaderboardRewardTier
import com.example.data.WinnerCrateReward
import com.example.ui.components.ConfettiBurstOverlay
import com.example.ui.components.CountUpText
import com.example.ui.components.CrateAnimationContainer
import com.example.ui.components.RadiantBurstAura
import com.example.ui.components.VictoryPopIn

@Composable
fun WinnerCrateOverlay(
    tier: LeaderboardRewardTier?,
    reward: WinnerCrateReward?,
    isOpening: Boolean,
    onOpen: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val rankTint = when (reward?.rank ?: tier?.rank) {
        1 -> Color(0xFFF59E0B)
        2 -> Color(0xFF94A3B8)
        else -> Color(0xFFCD7F32)
    }
    val rarityColor = reward?.let { Color(it.rarity.colorHex) } ?: rankTint

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xF50B1120), Color(0xF51A1636))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        // Confetti burst layer when crate opens
        ConfettiBurstOverlay(
            triggerKey = reward,
            colors = listOf(
                rankTint,
                rarityColor,
                Color(0xFFFDE68A),
                Color(0xFF10B981),
                Color(0xFF34D399),
                Color.White
            ),
            particleCount = 80,
            originYFraction = 0.36f,
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            VictoryPopIn(triggerKey = "tier_${reward?.rank ?: tier?.rank}") {
                Surface(
                    color = rankTint.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, rankTint.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = rankTint,
                            modifier = Modifier.size(18.dp)
                        )
                        val labelRank = reward?.rank ?: tier?.rank ?: 1
                        val labelTitle = reward?.tierTitle ?: tier?.title ?: "Champion"
                        Text(
                            text = "${DateUtils.previousWeekShortLabel()} · #$labelRank $labelTitle",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = rankTint
                        )
                    }
                }
            }

            // Radiant sunburst + animated crate
            Box(
                modifier = Modifier.size(260.dp),
                contentAlignment = Alignment.Center
            ) {
                RadiantBurstAura(
                    color = if (reward != null) rarityColor else rankTint,
                    active = true,
                    modifier = Modifier.fillMaxSize()
                )
                CrateAnimationContainer(
                    isOpening = isOpening,
                    isOpened = reward != null
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_treasure_chest),
                        contentDescription = "Leaderboard Winner Crate",
                        modifier = Modifier
                            .size(188.dp)
                            .clip(RoundedCornerShape(30.dp)),
                        contentScale = ContentScale.Crop
                    )
                }
            }

            AnimatedContent(
                targetState = reward,
                transitionSpec = {
                    (fadeIn(tween(260)) + scaleIn(initialScale = 0.88f, animationSpec = tween(260))) togetherWith
                        fadeOut(tween(180))
                },
                label = "winner_crate_content"
            ) { activeReward ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (activeReward == null) {
                        Text(
                            text = tier?.crateName ?: "Winner Crate",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (tier != null) {
                                "+${tier.bonusXp} XP  ·  +${tier.bonusCoins} Coins  ·  Guaranteed ${tier.crateRarity.label}+ cosmetic"
                            } else {
                                "Weekly Top-3 reward crate!"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFFDE68A),
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = onOpen,
                            enabled = !isOpening && tier != null,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFF59E0B),
                                contentColor = Color(0xFF1C1917)
                            ),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("open_winner_crate_button")
                        ) {
                            if (isOpening) {
                                CircularProgressIndicator(Modifier.size(22.dp), color = Color(0xFF1C1917))
                            } else {
                                Icon(Icons.Rounded.CardGiftcard, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Open Winner Crate!", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                        OutlinedButton(
                            onClick = onClose,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Maybe Later", color = Color.White)
                        }
                    } else {
                        VictoryPopIn(triggerKey = activeReward.rarity.name, delayMs = 80) {
                            Surface(color = rarityColor, shape = RoundedCornerShape(999.dp)) {
                                Text(
                                    text = activeReward.rarity.label.uppercase(),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                )
                            }
                        }
                        Text(
                            text = "Winner Crate Opened!",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CountUpText(
                                target = activeReward.bonusXp,
                                prefix = "+",
                                suffix = " XP",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF34D399)
                            )
                            Text("·", style = MaterialTheme.typography.titleLarge, color = Color.White.copy(alpha = 0.5f))
                            CountUpText(
                                target = activeReward.coins,
                                prefix = "+",
                                suffix = " Coins",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFFBBF24)
                            )
                        }
                        activeReward.cosmetic?.let { item ->
                            VictoryPopIn(triggerKey = item.id, delayMs = 220) {
                                Surface(
                                    color = Color.White.copy(alpha = 0.08f),
                                    border = BorderStroke(1.dp, rarityColor.copy(alpha = 0.55f)),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (activeReward.convertedDuplicate) {
                                            "Already owned ${item.name} — converted to bonus coins!"
                                        } else {
                                            "Unlocked: ${item.name} (${item.slot.label})"
                                        },
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White.copy(alpha = 0.95f),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = onClose,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("collect_winner_crate_button")
                        ) {
                            Text("Awesome!", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
