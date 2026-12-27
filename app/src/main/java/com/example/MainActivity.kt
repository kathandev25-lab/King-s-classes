package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.AiSettingsStore
import com.example.core.AppUpdateInfo
import com.example.core.AppUpdateManager
import com.example.core.HapticFeedbackHelper
import com.example.core.ReminderManager
import com.example.core.UpdateCheckResult
import com.example.core.configureAppCheck
import com.example.core.signOutUser
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.QuestAvatar
import kotlinx.coroutines.launch
import java.io.File
import com.example.data.QuestAiRepository
import com.example.data.QuestRepository
import com.example.data.QuizMode
import com.example.data.ThemeMode
import com.example.ui.QuestOverlay
import com.example.ui.QuestViewModel
import com.example.ui.screens.AchievementsOverlay
import com.example.ui.screens.AiTutorOverlay
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.AvatarStudioOverlay
import com.example.ui.screens.DailyChestOverlay
import com.example.ui.screens.DailyQuestScreen
import com.example.ui.screens.FlashcardsOverlay
import com.example.ui.screens.FriendBattleScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LeaderboardOverlay
import com.example.ui.screens.LearnScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.MemoryRevivalOverlay
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.QuizAndBossScreen
import com.example.ui.screens.QuizResultScreen
import com.example.ui.screens.SkillTreeScreen
import com.example.ui.screens.StatsOverlay
import com.example.ui.screens.TopicPickerOverlay
import com.example.ui.screens.WinnerCrateOverlay
import com.example.ui.theme.QuestLearnTheme
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private data class NavTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val QUEST_TABS = listOf(
    NavTab("Home", Icons.Rounded.Home, Icons.Outlined.Home),
    NavTab("Learn", Icons.Rounded.School, Icons.Outlined.School),
    NavTab("Quest", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    NavTab("Tree", Icons.Rounded.AccountTree, Icons.Outlined.AccountTree),
    NavTab("Library", Icons.Rounded.MenuBook, Icons.Outlined.MenuBook),
    NavTab("Profile", Icons.Rounded.Person, Icons.Outlined.Person)
)

class MainActivity : ComponentActivity() {
    private var pendingBattleIntentId by mutableStateOf<String?>(null)
    private var pendingOpenUpdate by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure App Check with launch intent BEFORE Compose UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)
        pendingBattleIntentId = intent?.getStringExtra(ReminderManager.EXTRA_BATTLE_ID)
        pendingOpenUpdate = intent?.getBooleanExtra(ReminderManager.EXTRA_OPEN_UPDATE, false) == true

        enableEdgeToEdge()
        setContent {
            QuestLearnRoot(
                pendingBattleId = pendingBattleIntentId,
                onConsumeBattleIntent = { pendingBattleIntentId = null },
                pendingOpenUpdate = pendingOpenUpdate,
                onConsumeOpenUpdate = { pendingOpenUpdate = false }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureAppCheck(this, intent)
        val battleId = intent.getStringExtra(ReminderManager.EXTRA_BATTLE_ID)
        if (!battleId.isNullOrBlank()) {
            pendingBattleIntentId = battleId
        }
        if (intent.getBooleanExtra(ReminderManager.EXTRA_OPEN_UPDATE, false)) {
            pendingOpenUpdate = true
        }
    }
}

@Composable
private fun QuestLearnRoot(
    pendingBattleId: String?,
    onConsumeBattleIntent: () -> Unit,
    pendingOpenUpdate: Boolean,
    onConsumeOpenUpdate: () -> Unit
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (currentUser == null) {
        QuestLearnTheme {
            AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
        }
    } else {
        val user = currentUser!!
        val uid = user.uid
        val context = LocalContext.current
        key(uid) {
            val viewModel: QuestViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        QuestViewModel(
                            appContext = context.applicationContext,
                            repository = QuestRepository(context),
                            aiRepository = QuestAiRepository(
                                personalApiKeyProvider = {
                                    AiSettingsStore.getPersonalApiKey(context.applicationContext)
                                }
                            ),
                            displayName = user.displayName ?: "Quest Learner",
                            photoUrl = user.photoUrl?.toString().orEmpty()
                        )
                    }
                }
            )
            QuestLearnAuthenticatedApp(
                viewModel = viewModel,
                pendingBattleId = pendingBattleId,
                onConsumeBattleIntent = onConsumeBattleIntent,
                pendingOpenUpdate = pendingOpenUpdate,
                onConsumeOpenUpdate = onConsumeOpenUpdate
            )
        }
    }
}

@Composable
private fun QuestLearnAuthenticatedApp(
    viewModel: QuestViewModel,
    pendingBattleId: String?,
    onConsumeBattleIntent: () -> Unit,
    pendingOpenUpdate: Boolean,
    onConsumeOpenUpdate: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val themeMode = ThemeMode.fromRaw(state.profile.darkModePref)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    // GitHub Releases in-app update state
    var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var isCheckingUpdates by remember { mutableStateOf(false) }
    var isDownloadingUpdate by remember { mutableStateOf(false) }
    var updateDownloadProgress by remember { mutableStateOf(0f) }
    var downloadedApkFile by remember { mutableStateOf<File?>(null) }
    var updateErrorMsg by remember { mutableStateOf<String?>(null) }
    var needsInstallPermission by remember { mutableStateOf(false) }

    fun runUpdateCheck(manual: Boolean) {
        if (isCheckingUpdates) return
        isCheckingUpdates = true
        scope.launch {
            when (val res = AppUpdateManager.checkForUpdate()) {
                is UpdateCheckResult.UpdateAvailable -> {
                    availableUpdate = res.info
                    showUpdateDialog = true
                    updateErrorMsg = null
                    if (ReminderManager.getLastNotifiedUpdateTag(context) != res.info.tagName) {
                        ReminderManager.showAppUpdateNotification(
                            context = context,
                            tagName = res.info.tagName,
                            versionLabel = "v${res.info.versionName}",
                            notesPreview = res.info.releaseNotes
                        )
                    }
                }
                UpdateCheckResult.UpToDate -> {
                    if (manual) snackbarHostState.showSnackbar("You're on the latest version (v${BuildConfig.VERSION_NAME})!")
                }
                UpdateCheckResult.NoReleasesYet -> {
                    if (manual) snackbarHostState.showSnackbar("No GitHub releases published yet.")
                }
                is UpdateCheckResult.Error -> {
                    if (manual) snackbarHostState.showSnackbar(res.message)
                }
            }
            isCheckingUpdates = false
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Battle alerts stay on preference if denied; user can toggle in Profile anytime. */ }

    LaunchedEffect(pendingBattleId) {
        if (!pendingBattleId.isNullOrBlank()) {
            viewModel.handleNotificationBattleIntent(pendingBattleId)
            onConsumeBattleIntent()
        }
    }

    LaunchedEffect(pendingOpenUpdate) {
        if (pendingOpenUpdate) {
            runUpdateCheck(manual = true)
            onConsumeOpenUpdate()
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            state.battleAlertsEnabled &&
            !ReminderManager.wasNotificationPermissionPrompted(context)
        ) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            ReminderManager.markNotificationPermissionPrompted(context)
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        runUpdateCheck(manual = false)
    }

    LaunchedEffect(state.bannerError) {
        state.bannerError?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearBannerError()
        }
    }
    LaunchedEffect(state.bannerMessage) {
        state.bannerMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearBannerMessage()
        }
    }

    QuestLearnTheme(themeMode = themeMode) {
        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            when (val overlay = state.overlay) {
                is QuestOverlay.Quiz -> {
                    QuizAndBossScreen(
                        quiz = overlay.quiz,
                        hearts = state.profile.hearts,
                        onWrongAnswerHeartPenalty = viewModel::onWrongAnswerHeartPenalty,
                        onFinish = { answers -> viewModel.finishQuiz(overlay.quiz, answers) },
                        onExit = viewModel::closeOverlay
                    )
                }

                is QuestOverlay.Result -> {
                    QuizResultScreen(
                        summary = overlay.summary,
                        profile = state.profile,
                        onOpenChest = { viewModel.openOverlay(QuestOverlay.DailyChest) },
                        onDone = viewModel::closeOverlay
                    )
                }

                QuestOverlay.DailyChest -> {
                    DailyChestOverlay(
                        reward = state.chestReward,
                        isOpening = state.isOpeningChest,
                        onOpen = viewModel::openDailyChest,
                        onClose = viewModel::closeOverlay
                    )
                }

                QuestOverlay.LeaderboardCrate -> {
                    WinnerCrateOverlay(
                        tier = state.eligibleWinnerCrateTier,
                        reward = state.winnerCrateReward,
                        isOpening = state.isOpeningWinnerCrate,
                        onOpen = viewModel::openLeaderboardWinnerCrate,
                        onClose = viewModel::closeOverlay
                    )
                }

                QuestOverlay.Tutor -> {
                    AiTutorOverlay(
                        state = state,
                        onSend = viewModel::sendTutorMessage,
                        onClear = viewModel::clearTutorChat,
                        onClose = viewModel::closeOverlay
                    )
                }

                QuestOverlay.AvatarStudio -> {
                    AvatarStudioOverlay(
                        state = state,
                        onSave = viewModel::saveAvatarLoadout,
                        onPurchase = viewModel::purchaseCosmetic,
                        onClose = viewModel::closeOverlay
                    )
                }

                QuestOverlay.Achievements -> {
                    AchievementsOverlay(state = state, onClose = viewModel::closeOverlay)
                }

                QuestOverlay.Stats -> {
                    StatsOverlay(state = state, onClose = viewModel::closeOverlay)
                }

                QuestOverlay.Leaderboard -> {
                    LeaderboardOverlay(
                        state = state,
                        onSendFriendRequest = viewModel::sendFriendRequest,
                        onAcceptFriendRequest = viewModel::acceptFriendRequest,
                        onRemoveFriendship = viewModel::removeFriendship,
                        onChallengeFriend = viewModel::challengeFriendToBattle,
                        onOpenBattle = viewModel::acceptAndOpenBattle,
                        onDeclineBattle = viewModel::declineBattle,
                        onClaimWinnerCrate = viewModel::openWinnerCrateOverlay,
                        onClose = viewModel::closeOverlay
                    )
                }

                QuestOverlay.Flashcards -> {
                    FlashcardsOverlay(
                        flashcards = state.flashcards,
                        documents = state.documents,
                        isGenerating = state.isGeneratingFlashcards,
                        onGenerate = viewModel::generateFlashcards,
                        onMarkCard = viewModel::markFlashcard,
                        onDeleteCard = viewModel::deleteFlashcard,
                        onClose = viewModel::closeOverlay
                    )
                }

                is QuestOverlay.FriendBattleOverlay -> {
                    val battle = state.battles.firstOrNull { it.id == overlay.battleId }
                    FriendBattleScreen(
                        battle = battle,
                        myProfile = state.profile,
                        onGenerateGuide = viewModel::generateBattleGuideIfMissing,
                        onAskKatAi = viewModel::askKatAiAboutBattle,
                        onSetStudyChoice = viewModel::setBattleStudyChoice,
                        onSetReady = viewModel::setBattleReady,
                        onDecline = viewModel::declineBattle,
                        onSubmitAnswers = viewModel::submitBattleAnswers,
                        onClose = viewModel::closeOverlay
                    )
                }

                QuestOverlay.MemoryRevival -> {
                    MemoryRevivalOverlay(
                        state = state,
                        onStartRevival = {
                            viewModel.startQuiz(
                                mode = QuizMode.MEMORY_REVIVAL,
                                questionCount = 5,
                                loseHearts = false
                            )
                        },
                        onClose = viewModel::closeOverlay
                    )
                }

                is QuestOverlay.TopicPicker -> {
                    val doc = state.documents.firstOrNull { it.id == overlay.docId }
                    if (doc != null) {
                        TopicPickerOverlay(
                            doc = doc,
                            onSave = { detected, selected ->
                                viewModel.saveDocumentTopics(doc, detected, selected)
                            },
                            onClose = viewModel::closeOverlay
                        )
                    } else {
                        LaunchedEffect(Unit) { viewModel.closeOverlay() }
                    }
                }

                QuestOverlay.None -> {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val useRail = maxWidth >= 600.dp

                        Scaffold(
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            bottomBar = {
                                if (!useRail) {
                                    NavigationBar(
                                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                                    ) {
                                        QUEST_TABS.forEachIndexed { idx, tab ->
                                            val active = selectedTab == idx
                                            NavigationBarItem(
                                                selected = active,
                                                onClick = {
                                                    if (selectedTab != idx) HapticFeedbackHelper.tap(context)
                                                    selectedTab = idx
                                                },
                                                icon = {
                                                    Icon(
                                                        if (active) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = tab.label
                                                    )
                                                },
                                                label = { Text(tab.label, maxLines = 1) }
                                            )
                                        }
                                    }
                                }
                            }
                        ) { innerPadding ->
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                                    .statusBarsPadding()
                            ) {
                                if (useRail) {
                                    NavigationRail {
                                        Spacer(Modifier.height(12.dp))
                                        QUEST_TABS.forEachIndexed { idx, tab ->
                                            val active = selectedTab == idx
                                            NavigationRailItem(
                                                selected = active,
                                                onClick = {
                                                    if (selectedTab != idx) HapticFeedbackHelper.tap(context)
                                                    selectedTab = idx
                                                },
                                                icon = {
                                                    Icon(
                                                        if (active) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = tab.label
                                                    )
                                                },
                                                label = { Text(tab.label) }
                                            )
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier.weight(1f).fillMaxSize(),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    val contentMod = Modifier.widthIn(max = 720.dp)
                                    AnimatedContent(
                                        targetState = selectedTab,
                                        transitionSpec = {
                                            (fadeIn(tween(190)) + slideInVertically(tween(220)) { it / 28 }) togetherWith
                                                fadeOut(tween(120))
                                        },
                                        label = "main_tab_transition"
                                    ) { tabIdx ->
                                    when (tabIdx) {
                                        0 -> HomeScreen(
                                            state = state,
                                            onStartDailyQuest = { viewModel.startQuiz(mode = QuizMode.DAILY_QUEST) },
                                            onStartBossBattle = {
                                                if (state.documents.isEmpty()) selectedTab = 4
                                                else viewModel.startQuiz(
                                                    mode = QuizMode.BOSS_BATTLE,
                                                    targetDocId = state.documents.first().id
                                                )
                                            },
                                            onNavigateTab = { selectedTab = it },
                                            onOpenOverlay = viewModel::openOverlay,
                                            modifier = contentMod
                                        )

                                        1 -> LearnScreen(
                                            state = state,
                                            onStartPractice = { diff, count, docId, loseHearts ->
                                                viewModel.startQuiz(
                                                    mode = QuizMode.PRACTICE,
                                                    difficulty = diff,
                                                    questionCount = count,
                                                    targetDocId = docId,
                                                    loseHearts = loseHearts
                                                )
                                            },
                                            onStartBoss = { docId ->
                                                viewModel.startQuiz(
                                                    mode = QuizMode.BOSS_BATTLE,
                                                    targetDocId = docId
                                                )
                                            },
                                            onOpenOverlay = viewModel::openOverlay,
                                            onOpenLibrary = { selectedTab = 4 },
                                            modifier = contentMod
                                        )

                                        2 -> DailyQuestScreen(
                                            state = state,
                                            onStartDailyQuest = {
                                                if (state.documents.isEmpty()) selectedTab = 4
                                                else viewModel.startQuiz(mode = QuizMode.DAILY_QUEST)
                                            },
                                            onOpenChest = { viewModel.openOverlay(QuestOverlay.DailyChest) },
                                            onUpdateDailyCount = { viewModel.updateSettings(dailyCount = it) },
                                            modifier = contentMod
                                        )

                                        3 -> SkillTreeScreen(
                                            state = state,
                                            onSelectDoc = viewModel::selectTreeDocument,
                                            onStartTopicQuiz = { docId, topic, diff ->
                                                viewModel.startQuiz(
                                                    mode = QuizMode.PRACTICE,
                                                    difficulty = diff,
                                                    questionCount = 5,
                                                    targetDocId = docId,
                                                    overrideTopics = listOf(topic),
                                                    loseHearts = false
                                                )
                                            },
                                            onStartChapterBoss = { docId ->
                                                viewModel.startQuiz(
                                                    mode = QuizMode.BOSS_BATTLE,
                                                    targetDocId = docId
                                                )
                                            },
                                            onOpenLibrary = { selectedTab = 4 },
                                            modifier = contentMod
                                        )

                                        4 -> LibraryScreen(
                                            state = state,
                                            onUploadPdf = viewModel::uploadPdf,
                                            onRenameDoc = viewModel::renameDocument,
                                            onDeleteDoc = viewModel::deleteDocument,
                                            onOpenTopicPicker = { docId ->
                                                viewModel.openOverlay(QuestOverlay.TopicPicker(docId))
                                            },
                                            onPracticeDoc = { docId ->
                                                viewModel.startQuiz(
                                                    mode = QuizMode.PRACTICE,
                                                    targetDocId = docId,
                                                    questionCount = 5,
                                                    loseHearts = false
                                                )
                                            },
                                            modifier = contentMod
                                        )

                                        else -> ProfileScreen(
                                            state = state,
                                            onOpenOverlay = viewModel::openOverlay,
                                            onUpdateSettings = { name, diff, count, theme, pub ->
                                                viewModel.updateSettings(name, diff, count, theme, pub)
                                            },
                                            onSaveApiKey = viewModel::savePersonalApiKey,
                                            onClearApiKey = viewModel::clearPersonalApiKey,
                                            onBuyExtraCall = viewModel::buyExtraDailyAiCall,
                                            onUnlockMasterMode = viewModel::unlockMasterMode,
                                            onDisableMasterMode = viewModel::disableMasterMode,
                                            onToggleHaptics = viewModel::setHapticsEnabled,
                                            onToggleSoundEffects = viewModel::setSoundEffectsEnabled,
                                            onSetBattleAlerts = viewModel::setBattleAlertsEnabled,
                                            onSetDailyReminder = viewModel::setDailyReminder,
                                            onSendTestReminder = viewModel::sendTestReminder,
                                            onCheckForUpdates = { runUpdateCheck(manual = true) },
                                            isCheckingForUpdates = isCheckingUpdates,
                                            onSignOut = {
                                                signOutUser(credentialManager, scope)
                                            },
                                            modifier = contentMod
                                        )
                                    }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Full-screen translucent loading overlay during AI quiz generation
            if (state.isGeneratingQuiz) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xAA0C101E)),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(24.dp),
                        tonalElevation = 8.dp,
                        modifier = Modifier.padding(32.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 28.dp, vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(38.dp))
                            Text(
                                text = state.generatingLabel.ifBlank { "Generating quiz..." },
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Grounding every question in your study materials",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
            // In-app popup when a friend sends a battle challenge
            val popupBattle = state.popupBattleInvite
            if (popupBattle != null &&
                state.overlay !is QuestOverlay.Quiz &&
                state.overlay !is QuestOverlay.FriendBattleOverlay
            ) {
                AlertDialog(
                    onDismissRequest = { viewModel.dismissBattlePopup(popupBattle.id) },
                    icon = {
                        Icon(
                            Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(30.dp)
                        )
                    },
                    title = {
                        Text(
                            text = "Battle Challenge!",
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    },
                    text = {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            QuestAvatar(
                                outfitId = popupBattle.challengerOutfit,
                                accessoryId = popupBattle.challengerAccessory,
                                backgroundId = popupBattle.challengerBackground,
                                size = 68.dp,
                                borderColor = MaterialTheme.colorScheme.tertiary,
                                borderWidth = 3.dp,
                                gender = popupBattle.challengerGender
                            )
                            Text(
                                text = "${popupBattle.challengerName} challenged you to a 1v1 Battle!",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                            if (popupBattle.docTitle.isNotBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = popupBattle.docTitle,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Text(
                                text = "5 Questions · Speed Scoring (10 / 5 / 0 pts) · ±50 XP",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(2.dp))
                            Button(
                                onClick = { viewModel.acceptAndOpenBattle(popupBattle) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("popup_join_battle_button")
                            ) {
                                Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Join Lobby")
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { viewModel.declineBattle(popupBattle) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("popup_decline_battle_button")
                                ) {
                                    Text("Decline", color = MaterialTheme.colorScheme.error)
                                }
                                TextButton(
                                    onClick = { viewModel.dismissBattlePopup(popupBattle.id) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("popup_later_battle_button")
                                ) {
                                    Text("Later")
                                }
                            }
                        }
                    },
                    confirmButton = {}
                )
            }

            // In-app update popup backed by GitHub Releases
            val updateInfo = availableUpdate
            if (showUpdateDialog &&
                updateInfo != null &&
                state.overlay !is QuestOverlay.Quiz &&
                state.overlay !is QuestOverlay.FriendBattleOverlay
            ) {
                AppUpdateDialog(
                    updateInfo = updateInfo,
                    isDownloading = isDownloadingUpdate,
                    downloadProgress = updateDownloadProgress,
                    downloadedFile = downloadedApkFile,
                    errorMessage = updateErrorMsg,
                    needsInstallPermission = needsInstallPermission,
                    onDownload = {
                        if (isDownloadingUpdate) return@AppUpdateDialog
                        updateErrorMsg = null
                        isDownloadingUpdate = true
                        updateDownloadProgress = 0f
                        scope.launch {
                            AppUpdateManager.downloadApk(
                                context = context,
                                updateInfo = updateInfo,
                                onProgress = { updateDownloadProgress = it }
                            ).onSuccess { file ->
                                downloadedApkFile = file
                                isDownloadingUpdate = false
                                ReminderManager.cancelUpdateNotification(context)
                                if (AppUpdateManager.canInstallUnknownApps(context)) {
                                    needsInstallPermission = false
                                    AppUpdateManager.launchApkInstaller(context, file)
                                        .onFailure { updateErrorMsg = it.localizedMessage ?: "Could not launch installer." }
                                } else {
                                    needsInstallPermission = true
                                }
                            }.onFailure { err ->
                                isDownloadingUpdate = false
                                updateErrorMsg = err.localizedMessage ?: "Download failed. Try GitHub instead."
                            }
                        }
                    },
                    onInstall = { file ->
                        if (AppUpdateManager.canInstallUnknownApps(context)) {
                            needsInstallPermission = false
                            updateErrorMsg = null
                            AppUpdateManager.launchApkInstaller(context, file)
                                .onFailure { updateErrorMsg = it.localizedMessage ?: "Could not launch installer." }
                        } else {
                            needsInstallPermission = true
                            AppUpdateManager.openInstallUnknownAppsSettings(context)
                        }
                    },
                    onOpenPermissionSettings = {
                        AppUpdateManager.openInstallUnknownAppsSettings(context)
                    },
                    onOpenGitHub = {
                        AppUpdateManager.openReleasePage(context, updateInfo.releasePageUrl)
                    },
                    onDismiss = {
                        showUpdateDialog = false
                    }
                )
            }
        }
    }
}
