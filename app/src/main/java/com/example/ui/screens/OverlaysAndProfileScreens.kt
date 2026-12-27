package com.example.ui.screens

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.core.ReminderManager
import com.example.data.AvatarCosmetic
import com.example.data.ChestReward
import com.example.data.CosmeticSlot
import com.example.data.DateUtils
import com.example.data.DifficultyLevel
import com.example.data.GameCatalog
import com.example.data.ThemeMode
import com.example.ui.QuestOverlay
import com.example.ui.QuestUiState
import com.example.ui.components.AccuracyRing
import com.example.ui.components.ConfettiBurstOverlay
import com.example.ui.components.CountUpText
import com.example.ui.components.CrateAnimationContainer
import com.example.ui.components.QuestAvatar
import com.example.ui.components.RadiantBurstAura
import com.example.ui.components.VictoryPopIn
import com.example.ui.components.WeeklyActivityChart

@Composable
fun ProfileScreen(
    state: QuestUiState,
    onOpenOverlay: (QuestOverlay) -> Unit,
    onUpdateSettings: (String?, DifficultyLevel?, Long?, ThemeMode?, Boolean?) -> Unit,
    onSaveApiKey: (String) -> Unit,
    onClearApiKey: () -> Unit,
    onBuyExtraCall: () -> Unit,
    onUnlockMasterMode: (String) -> Unit,
    onDisableMasterMode: () -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleSoundEffects: (Boolean) -> Unit,
    onSetBattleAlerts: (Boolean) -> Unit,
    onSetDailyReminder: (enabled: Boolean, hour: Int, minute: Int) -> Unit,
    onSendTestReminder: () -> Unit,
    onCheckForUpdates: () -> Unit,
    isCheckingForUpdates: Boolean = false,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val p = state.profile
    var editName by remember(p.displayName) { mutableStateOf(p.displayName) }
    var apiKeyInput by remember { mutableStateOf("") }
    var showApiKey by remember { mutableStateOf(false) }
    var masterPasswordInput by remember { mutableStateOf("") }
    var showMasterPassword by remember { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onSetDailyReminder(true, state.reminderHour, state.reminderMinute)
        } else {
            onSetDailyReminder(false, state.reminderHour, state.reminderMinute)
        }
    }
    val battleAlertPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onSetBattleAlerts(granted)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(24.dp),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuestAvatar(
                        skinId = p.equippedSkin,
                        hairId = p.equippedHair,
                        outfitId = p.equippedOutfit,
                        accessoryId = p.equippedAccessory,
                        backgroundId = p.equippedBackground,
                        size = 96.dp,
                        gender = p.avatarGender
                    )
                    Text(p.displayName, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Level ${p.level} · ${GameCatalog.levelTitle(p.level)} · ${p.totalXp} XP",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { onOpenOverlay(QuestOverlay.AvatarStudio) }, shape = RoundedCornerShape(14.dp)) {
                            Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Customize")
                        }
                        OutlinedButton(
                            onClick = {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "I reached Level ${p.level} (${GameCatalog.levelTitle(p.level)}) with a ${p.currentStreak}-day streak and ${p.totalXp} XP on King's Classes!"
                                    )
                                }
                                context.startActivity(Intent.createChooser(send, "Share progress"))
                            },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share")
                        }
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ProfileTile("Achievements", "${p.unlockedAchievements.size}/${GameCatalog.ACHIEVEMENTS.size}", Icons.Rounded.EmojiEvents, Modifier.weight(1f)) {
                    onOpenOverlay(QuestOverlay.Achievements)
                }
                ProfileTile("Statistics", "${p.totalQuizzesCompleted} quizzes", Icons.Rounded.QueryStats, Modifier.weight(1f)) {
                    onOpenOverlay(QuestOverlay.Stats)
                }
                ProfileTile("Leaderboard", "Weekly XP", Icons.Rounded.Leaderboard, Modifier.weight(1f)) {
                    onOpenOverlay(QuestOverlay.Leaderboard)
                }
            }
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Settings & Preferences", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it.take(40) },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onUpdateSettings(editName, null, null, null, null) },
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Save Name") }

                    Text("Theme", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = ThemeMode.fromRaw(p.darkModePref) == mode,
                                onClick = { onUpdateSettings(null, null, null, mode, null) },
                                label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }

                    Text("Default Difficulty", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DifficultyLevel.entries.forEach { diff ->
                            FilterChip(
                                selected = DifficultyLevel.fromRaw(p.difficultyPref) == diff,
                                onClick = { onUpdateSettings(null, diff, null, null, null) },
                                label = { Text(diff.label) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Public Weekly Leaderboard", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Share only your display name, level, XP & avatar.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = p.profilePublic,
                            onCheckedChange = { onUpdateSettings(null, null, null, null, it) }
                        )
                    }

                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out")
                    }
                }
            }
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                "AI Access & Quota",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            color = if (state.hasUnlimitedAi) Color(0xFF10B981).copy(alpha = 0.16f)
                            else MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = when {
                                    p.isMasterMode -> "MASTER · ∞"
                                    state.hasPersonalApiKey -> "OWN KEY · ∞"
                                    else -> "${state.remainingAiCallsToday}/${state.effectiveDailyAiLimit} left"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false,
                                color = if (state.hasUnlimitedAi) Color(0xFF047857)
                                else MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = when {
                            p.isMasterMode -> "Master Mode active: Unlimited AI · 500 hearts/day · 10M coins (restores on exit)."
                            state.hasPersonalApiKey -> "Using your personal Gemini API key (${state.personalApiKeyMasked}). King's Classes daily limits don't apply."
                            else -> "Model: Gemini 3.5 Flash-Lite · Resets daily at midnight Pacific Time (PT)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (!state.hasUnlimitedAi) {
                        LinearProgressIndicator(
                            progress = {
                                (state.remainingAiCallsToday.toFloat() / maxOf(1L, state.effectiveDailyAiLimit).toFloat())
                                    .coerceIn(0f, 1f)
                            },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp))
                        )
                        Button(
                            onClick = onBuyExtraCall,
                            enabled = !state.hasBoughtExtraCallToday && !state.isBuyingExtraCall && p.coins >= GameCatalog.EXTRA_CALL_COIN_COST,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("buy_extra_call_button")
                        ) {
                            Icon(Icons.Rounded.MonetizationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when {
                                    state.hasBoughtExtraCallToday -> "Extra Call Claimed Today (1/1)"
                                    state.isBuyingExtraCall -> "Purchasing..."
                                    else -> "Buy +1 Extra Call (${GameCatalog.EXTRA_CALL_COIN_COST} coins)"
                                }
                            )
                        }
                        if (!state.hasBoughtExtraCallToday && p.coins < GameCatalog.EXTRA_CALL_COIN_COST) {
                            Text(
                                text = "You have ${p.coins} coins. Earn ${GameCatalog.EXTRA_CALL_COIN_COST - p.coins} more to unlock today's bonus call (max 1/day).",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Personal Gemini API Key (BYOK)
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Key, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                        Text("Personal Gemini API Key (Optional)", style = MaterialTheme.typography.titleSmall)
                    }
                    Text(
                        text = "Saved privately on this device only. Uses your own Gemini account quota instead of King's Classes limits.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        label = {
                            Text(if (state.hasPersonalApiKey) "Replace key (${state.personalApiKeyMasked})" else "Paste Gemini API key")
                        },
                        singleLine = true,
                        visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showApiKey = !showApiKey }) {
                                Icon(
                                    if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showApiKey) "Hide API key" else "Show API key"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("personal_api_key_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                onSaveApiKey(apiKeyInput)
                                if (apiKeyInput.isNotBlank()) apiKeyInput = ""
                            },
                            enabled = apiKeyInput.isNotBlank(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("save_api_key_button")
                        ) { Text("Save Key") }
                        if (state.hasPersonalApiKey) {
                            OutlinedButton(
                                onClick = onClearApiKey,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("clear_api_key_button")
                            ) { Text("Remove Key") }
                        }
                    }

                    // Master Mode Unlock
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                        Text("Master Mode", style = MaterialTheme.typography.titleSmall)
                    }
                    if (p.isMasterMode) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Master Mode Active",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    Text(
                                        "Unlimited AI · 500 hearts/day · 10M coins",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
                                    )
                                }
                                OutlinedButton(
                                    onClick = onDisableMasterMode,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.height(48.dp)
                                ) { Text("Turn Off") }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = masterPasswordInput,
                                onValueChange = { masterPasswordInput = it.take(24) },
                                label = { Text("Enter password") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                visualTransformation = if (showMasterPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showMasterPassword = !showMasterPassword }) {
                                        Icon(
                                            if (showMasterPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = if (showMasterPassword) "Hide password" else "Show password"
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f).testTag("master_password_input")
                            )
                            Button(
                                onClick = {
                                    onUnlockMasterMode(masterPasswordInput)
                                    masterPasswordInput = ""
                                },
                                enabled = masterPasswordInput.isNotBlank(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(52.dp).testTag("unlock_master_button")
                            ) { Text("Unlock") }
                        }
                    }
                }
            }
        }

        // Reminders & Haptic Feedback Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(22.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Reminders & Feedback", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.SportsEsports,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text("Battle Challenge Alerts", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Notify and pop up when a friend challenges you (ON by default).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = state.battleAlertsEnabled,
                            onCheckedChange = { wantOn ->
                                if (wantOn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        onSetBattleAlerts(true)
                                    } else {
                                        battleAlertPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                } else {
                                    onSetBattleAlerts(wantOn)
                                }
                            },
                            modifier = Modifier.testTag("battle_alerts_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Daily Study Reminder", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Reminds you what to do each day (Quest, Memory Revival & flashcards).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.reminderEnabled,
                            onCheckedChange = { wantOn ->
                                if (wantOn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        onSetDailyReminder(true, state.reminderHour, state.reminderMinute)
                                    } else {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                } else {
                                    onSetDailyReminder(wantOn, state.reminderHour, state.reminderMinute)
                                }
                            },
                            modifier = Modifier.testTag("daily_reminder_switch")
                        )
                    }

                    if (state.reminderEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    TimePickerDialog(
                                        context,
                                        { _, h, m -> onSetDailyReminder(true, h, m) },
                                        state.reminderHour,
                                        state.reminderMinute,
                                        false
                                    ).show()
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("reminder_time_button")
                            ) {
                                Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(ReminderManager.formatTime(state.reminderHour, state.reminderMinute))
                            }
                            OutlinedButton(
                                onClick = onSendTestReminder,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("test_reminder_button")
                            ) {
                                Text("Test")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Vibration, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                            Column {
                                Text("Subtle Vibrations", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Light touch feedback for taps, flips, and answers.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = state.hapticsEnabled,
                            onCheckedChange = onToggleHaptics,
                            modifier = Modifier.testTag("haptics_switch")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                            Column {
                                Text("Sound Effects", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Chimes & fanfares for rewards, crates, and boss wins.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = state.soundEffectsEnabled,
                            onCheckedChange = onToggleSoundEffects,
                            modifier = Modifier.testTag("sound_effects_switch")
                        )
                    }
                }
            }
        }

        // App Updates Card (GitHub Releases)
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(22.dp),
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "App Updates",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Version ${BuildConfig.VERSION_NAME} · Auto-checks GitHub Releases",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onCheckForUpdates,
                        enabled = !isCheckingForUpdates,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("check_updates_button")
                    ) {
                        if (isCheckingForUpdates) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Text("Check")
                        }
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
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
private fun ProfileTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 1.dp,
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(title, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AvatarStudioOverlay(
    state: QuestUiState,
    onSave: (String, String, String, String, String, String) -> Unit,
    onPurchase: (AvatarCosmetic) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val p = state.profile
    var gender by remember(p.avatarGender) { mutableStateOf(if (p.avatarGender.equals("GIRL", ignoreCase = true)) "GIRL" else "BOY") }
    var skin by remember(p.equippedSkin) { mutableStateOf(p.equippedSkin) }
    var hair by remember(p.equippedHair) { mutableStateOf(p.equippedHair) }
    var outfit by remember(p.equippedOutfit) { mutableStateOf(p.equippedOutfit) }
    var accessory by remember(p.equippedAccessory) { mutableStateOf(p.equippedAccessory) }
    var background by remember(p.equippedBackground) { mutableStateOf(p.equippedBackground) }
    var activeSlot by remember { mutableStateOf(CosmeticSlot.OUTFIT) }

    val itemsInSlot = GameCatalog.COSMETICS.filter { it.slot == activeSlot }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Avatar Studio") },
                navigationIcon = {
                    IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    Row(modifier = Modifier.padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                        Text(GameCatalog.formatCompactCoins(p.coins), style = MaterialTheme.typography.labelLarge)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            QuestAvatar(
                skinId = skin,
                hairId = hair,
                outfitId = outfit,
                accessoryId = accessory,
                backgroundId = background,
                size = 148.dp,
                borderWidth = 4.dp,
                gender = gender
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = gender == "BOY",
                    onClick = { gender = "BOY" },
                    label = { Text("Boy") },
                    leadingIcon = if (gender == "BOY") {
                        { Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    } else null,
                    modifier = Modifier.testTag("gender_boy_button")
                )
                FilterChip(
                    selected = gender == "GIRL",
                    onClick = { gender = "GIRL" },
                    label = { Text("Girl") },
                    leadingIcon = if (gender == "GIRL") {
                        { Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    } else null,
                    modifier = Modifier.testTag("gender_girl_button")
                )
            }
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CosmeticSlot.entries.forEach { slot ->
                    FilterChip(selected = activeSlot == slot, onClick = { activeSlot = slot }, label = { Text(slot.label) })
                }
            }
            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(itemsInSlot, key = { it.id }) { item ->
                    val owned = item.id in p.ownedCosmetics || item.coinPrice == 0L
                    val equipped = when (item.slot) {
                        CosmeticSlot.SKIN -> skin == item.id
                        CosmeticSlot.HAIR -> hair == item.id
                        CosmeticSlot.OUTFIT -> outfit == item.id
                        CosmeticSlot.ACCESSORY -> accessory == item.id
                        CosmeticSlot.BACKGROUND -> background == item.id
                    }
                    Surface(
                        color = if (equipped) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().clickable {
                            if (owned) {
                                when (item.slot) {
                                    CosmeticSlot.SKIN -> skin = item.id
                                    CosmeticSlot.HAIR -> hair = item.id
                                    CosmeticSlot.OUTFIT -> outfit = item.id
                                    CosmeticSlot.ACCESSORY -> accessory = item.id
                                    CosmeticSlot.BACKGROUND -> background = item.id
                                }
                            } else {
                                onPurchase(item)
                            }
                        }
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(modifier = Modifier.size(36.dp).clip(CircleShape).background(Color(item.primaryHex)).border(2.dp, Color(item.accentHex), CircleShape))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${item.rarity.label} · ${if (owned) "Owned" else item.unlockHint}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(item.rarity.colorHex)
                                )
                            }
                            if (equipped) Icon(Icons.Rounded.CheckCircle, contentDescription = "Equipped", tint = MaterialTheme.colorScheme.primary)
                            else if (!owned) Text("${item.coinPrice}c", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
                        }
                    }
                }
            }
            Button(
                onClick = { onSave(gender, skin, hair, outfit, accessory, background); onClose() },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_avatar_button")
            ) { Text("Save Avatar", style = MaterialTheme.typography.titleMedium) }
        }
    }
}

@Composable
fun DailyChestOverlay(
    reward: ChestReward?,
    isOpening: Boolean,
    onOpen: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val accentColor = reward?.let { Color(it.rarity.colorHex) } ?: Color(0xFFF59E0B)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF50B1120)),
        contentAlignment = Alignment.Center
    ) {
        ConfettiBurstOverlay(
            triggerKey = reward,
            colors = listOf(
                accentColor,
                Color(0xFFF59E0B),
                Color(0xFF10B981),
                Color(0xFF34D399),
                Color(0xFFFDE68A),
                Color.White
            ),
            particleCount = 72,
            originYFraction = 0.36f,
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier.size(250.dp),
                contentAlignment = Alignment.Center
            ) {
                RadiantBurstAura(
                    color = accentColor,
                    active = true,
                    modifier = Modifier.fillMaxSize()
                )
                CrateAnimationContainer(
                    isOpening = isOpening,
                    isOpened = reward != null
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_treasure_chest),
                        contentDescription = "Mystery Chest",
                        modifier = Modifier.size(186.dp).clip(RoundedCornerShape(30.dp)),
                        contentScale = ContentScale.Crop
                    )
                }
            }
            if (reward == null) {
                Text("Daily Mystery Chest", style = MaterialTheme.typography.displaySmall, color = Color.White, textAlign = TextAlign.Center)
                Text(
                    "Common 55% · Rare 28% · Epic 13% · Legendary 4%",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFDE68A),
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onOpen,
                    enabled = !isOpening,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B), contentColor = Color(0xFF1C1917)),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().height(56.dp)
                ) {
                    if (isOpening) CircularProgressIndicator(Modifier.size(22.dp), color = Color(0xFF1C1917))
                    else {
                        Icon(Icons.Rounded.CardGiftcard, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Tap to Open Chest!", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                VictoryPopIn(triggerKey = reward.rarity.name, delayMs = 60) {
                    Surface(color = Color(reward.rarity.colorHex), shape = RoundedCornerShape(999.dp)) {
                        Text(reward.rarity.label.uppercase(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                    }
                }
                Text("Reward Unlocked!", style = MaterialTheme.typography.displaySmall, color = Color.White, textAlign = TextAlign.Center)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CountUpText(
                        target = reward.bonusXp,
                        prefix = "+",
                        suffix = " XP",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF34D399)
                    )
                    Text("·", style = MaterialTheme.typography.titleLarge, color = Color.White.copy(alpha = 0.5f))
                    CountUpText(
                        target = reward.coins,
                        prefix = "+",
                        suffix = " Coins",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFFFBBF24)
                    )
                }
                reward.cosmetic?.let { item ->
                    VictoryPopIn(triggerKey = item.id, delayMs = 200) {
                        Text(
                            if (reward.convertedDuplicate) "Duplicate ${item.name} converted to bonus coins!"
                            else "New Cosmetic: ${item.name} (${item.slot.label})",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White.copy(alpha = 0.92f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
                Button(onClick = onClose, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text("Collect Reward", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
            if (reward == null) {
                OutlinedButton(onClick = onClose, shape = RoundedCornerShape(14.dp)) {
                    Text("Close", color = Color.White)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AchievementsOverlay(state: QuestUiState, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    var filterMode by remember { mutableStateOf("ALL") }
    val unlockedSet = state.profile.unlockedAchievements.toSet()
    val totalCount = GameCatalog.ACHIEVEMENTS.size
    val unlockedCount = GameCatalog.ACHIEVEMENTS.count { it.id in unlockedSet }
    val filtered = remember(filterMode, unlockedSet) {
        when (filterMode) {
            "UNLOCKED" -> GameCatalog.ACHIEVEMENTS.filter { it.id in unlockedSet }
            "LOCKED" -> GameCatalog.ACHIEVEMENTS.filter { it.id !in unlockedSet }
            else -> GameCatalog.ACHIEVEMENTS
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Achievements ($unlockedCount/$totalCount)") },
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Mastery Progress",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "${if (totalCount == 0) 0 else (unlockedCount * 100) / totalCount}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (unlockedCount.toFloat() / maxOf(1, totalCount).toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp))
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = filterMode == "ALL",
                            onClick = { filterMode = "ALL" },
                            label = { Text("All ($totalCount)", maxLines = 1, softWrap = false) }
                        )
                        FilterChip(
                            selected = filterMode == "UNLOCKED",
                            onClick = { filterMode = "UNLOCKED" },
                            label = { Text("Unlocked ($unlockedCount)", maxLines = 1, softWrap = false) }
                        )
                        FilterChip(
                            selected = filterMode == "LOCKED",
                            onClick = { filterMode = "LOCKED" },
                            label = { Text("Locked (${totalCount - unlockedCount})", maxLines = 1, softWrap = false) }
                        )
                    }
                }
            }
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { a ->
                    val unlocked = a.id in unlockedSet
                    Surface(
                        color = if (unlocked) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Icon(
                                if (unlocked) Icons.Rounded.EmojiEvents else Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = if (unlocked) Color(a.rarity.colorHex) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(30.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(a.title, style = MaterialTheme.typography.titleMedium)
                                Text(a.description, style = MaterialTheme.typography.bodySmall)
                                Text("${a.rarity.label} · ${a.targetLabel}", style = MaterialTheme.typography.labelSmall, color = Color(a.rarity.colorHex))
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsOverlay(state: QuestUiState, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val p = state.profile
    val accuracy = if (p.totalQuestionsAnswered == 0L) 0 else ((p.totalCorrectAnswers * 100L) / p.totalQuestionsAnswered).toInt()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Learning Analytics") },
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } }
            )
        }
    ) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
                        AccuracyRing(accuracyPercent = accuracy, size = 94.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Questions: ${p.totalQuestionsAnswered}", style = MaterialTheme.typography.titleSmall)
                            Text("Quizzes: ${p.totalQuizzesCompleted}", style = MaterialTheme.typography.titleSmall)
                            Text("Bosses Defeated: ${p.bossesDefeated}", style = MaterialTheme.typography.titleSmall)
                            Text("Time: ${DateUtils.formatMinutesFromSeconds(p.totalLearningSeconds)}", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }
            item {
                Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Weekly XP", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(12.dp))
                        WeeklyActivityChart(state.weeklyActivity)
                    }
                }
            }
            item {
                Text("Topic Mastery Breakdown", style = MaterialTheme.typography.titleLarge)
            }
            items(state.topicMasteries.sortedByDescending { it.masteryPercent }, key = { it.id }) { m ->
                Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = m.topicName,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = "${m.masteryPercent}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                        }
                        LinearProgressIndicator(
                            progress = { (m.masteryPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp))
                        )
                        Text("${m.stage} · ${m.correctCount}/${m.attempts} correct", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemoryRevivalOverlay(
    state: QuestUiState,
    onStartRevival: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val due = state.dueForReviewTopics
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Memory Revival") },
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(28.dp))
                    Text("Spaced Repetition Engine", style = MaterialTheme.typography.titleLarge)
                    Text("Review schedule: 1 → 3 → 7 → 14 → 30 days. Completing a Memory Revival quiz awards +20 XP and restores +1 heart!", style = MaterialTheme.typography.bodySmall)
                }
            }
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (due.isEmpty()) {
                    item {
                        Text(
                            "All caught up! Complete a few quizzes and King's Classes will schedule smart reviews automatically.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(due, key = { it.id }) { m ->
                        Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = m.topicName,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "Interval step ${m.repetitionStep + 1}/5 · ${m.masteryPercent}% mastery",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    "Due",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.error,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
            Button(
                onClick = { onStartRevival() },
                enabled = due.isNotEmpty() || state.documents.isNotEmpty(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text("Start Revival Session", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiTutorOverlay(
    state: QuestUiState,
    onSend: (String, String) -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    var input by remember { mutableStateOf("") }
    var docFilterId by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Kat AI") },
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } },
                actions = {
                    IconButton(onClick = onClear) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear Kat AI history")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).imePadding()) {
            if (state.documents.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(selected = docFilterId.isBlank(), onClick = { docFilterId = "" }, label = { Text("All PDFs") })
                    state.documents.forEach { d ->
                        FilterChip(selected = docFilterId == d.id, onClick = { docFilterId = d.id }, label = { Text(d.title.take(18)) })
                    }
                }
            }
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.tutorMessages.isEmpty() && !state.isTutorStreaming) {
                    item {
                        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(18.dp)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text("Ask anything about your study PDFs!", style = MaterialTheme.typography.titleMedium)
                                Text("Try: \"Summarize Chapter 1 in 5 bullets\" or \"Explain my weakest topic with an analogy.\"", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                items(state.tutorMessages, key = { it.id }) { msg ->
                    val isUser = msg.role == "user"
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start) {
                        Surface(
                            color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth(0.86f)
                        ) {
                            Text(
                                msg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
                if (state.isTutorStreaming) {
                    item {
                        Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth(0.86f)) {
                            Text(
                                state.streamingTutorText.ifBlank { "Thinking..." },
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("Ask Kat AI about your PDFs...") },
                    maxLines = 3,
                    modifier = Modifier.weight(1f).testTag("tutor_input")
                )
                Button(
                    onClick = {
                        onSend(input, docFilterId)
                        input = ""
                    },
                    enabled = input.isNotBlank() && !state.isTutorStreaming,
                    shape = CircleShape,
                    modifier = Modifier.size(52.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send message")
                }
            }
        }
    }
}
