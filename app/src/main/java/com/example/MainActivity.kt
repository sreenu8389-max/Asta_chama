package com.example

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.StarRate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.billing.PremiumBillingManager
import com.example.billing.PremiumBillingState
import com.example.data.OnlineRepository
import com.example.data.PlayerPreferencesRepository
import com.example.data.RememberedPreferences
import com.example.data.attemptAutoSignIn
import com.example.data.launchInteractiveGoogleSignIn
import com.example.data.performGoogleSignOut
import com.example.data.safeAuthStateFlow
import com.example.data.safeFirebaseAuth
import com.example.guide.GuideLanguage
import com.example.model.BoardStyle
import com.example.model.CoinStyle
import com.example.model.GameLevel
import com.example.model.JiggyAppTheme
import com.example.model.JiggyUiState
import com.example.model.MatchMode
import com.example.model.OnlineMatchRoom
import com.example.model.OnlineMatchStatus
import com.example.model.ParsedInviteLink
import com.example.model.ThemeModePreference
import com.example.ads.InterstitialAdManager
import com.example.notifications.AppNotificationHelper
import com.example.notifications.NotificationCategory
import com.example.notifications.NotificationFeedItem
import com.example.notifications.buildNotificationFeed
import com.example.notifications.openAppNotificationSettings
import com.example.ui.components.AppearanceDialog
import com.example.ui.components.DecisionPopupKind
import com.example.ui.components.HardLevelComingSoonDialog
import com.example.ui.components.HowToPlayGuideDialog
import com.example.ui.components.LegalPoliciesDialog
import com.example.ui.components.LegalPolicyTab
import com.example.ui.components.NotificationsDialog
import com.example.ui.components.OnlineHubContent
import com.example.ui.components.OnlineSignInGateCard
import com.example.ui.components.PostLoginNamePopup
import com.example.ui.components.PremiumSubscriptionDialog
import com.example.ui.components.ProfileAndRankingsDialog
import com.example.ui.components.RequestDecisionPopup
import com.example.ui.screens.JiggyGameScreen
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.CenterGoalGreen
import com.example.ui.theme.JiggyTheme
import com.example.ui.theme.StatusOnlineGreen
import com.example.viewmodel.JiggyViewModel
import com.example.viewmodel.OnlineHubViewModel
import com.example.viewmodel.OnlineStreamState
import com.google.firebase.firestore.FirebaseFirestore

private enum class AppTab {
    LOCAL_TABLE,
    ONLINE_PLAY
}

class MainActivity : ComponentActivity() {

    private var pendingInviteLink by mutableStateOf<ParsedInviteLink?>(null)
    private var openNotificationsFromIntent by mutableStateOf(false)
    private val interstitialAdManager by lazy { InterstitialAdManager() }
    private lateinit var prefsRepository: PlayerPreferencesRepository
    private lateinit var billingManager: PremiumBillingManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AppNotificationHelper.ensureChannels(applicationContext)
        prefsRepository = PlayerPreferencesRepository(applicationContext)
        billingManager = PremiumBillingManager(applicationContext, prefsRepository)
        pendingInviteLink = extractInviteLink(intent?.data)
        if (intent?.getBooleanExtra(AppNotificationHelper.EXTRA_OPEN_NOTIFICATIONS, false) == true) {
            openNotificationsFromIntent = true
        }

        lifecycleScope.launch(Dispatchers.IO) {
            interstitialAdManager.initializeAndPreload(applicationContext)
        }

        setContent {
            val rememberedPrefs by remember(prefsRepository) { prefsRepository.preferencesFlow }
                .collectAsStateWithLifecycle(initialValue = RememberedPreferences())

            JiggyTheme(
                appTheme = rememberedPrefs.appTheme,
                themeMode = rememberedPrefs.themeMode
            ) {
                JiggyRootApp(
                    prefsRepository = prefsRepository,
                    rememberedPrefs = rememberedPrefs,
                    billingManager = billingManager,
                    interstitialAdManager = interstitialAdManager,
                    pendingInviteLink = pendingInviteLink,
                    onConsumePendingInvite = { pendingInviteLink = null },
                    openNotificationsFromIntent = openNotificationsFromIntent,
                    onConsumeOpenNotifications = { openNotificationsFromIntent = false }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val extracted = extractInviteLink(intent.data)
        if (extracted != null) {
            pendingInviteLink = extracted
        }
        if (intent.getBooleanExtra(AppNotificationHelper.EXTRA_OPEN_NOTIFICATIONS, false)) {
            openNotificationsFromIntent = true
        }
    }

    override fun onDestroy() {
        if (::billingManager.isInitialized) {
            billingManager.release()
        }
        super.onDestroy()
    }

    private fun extractInviteLink(uri: Uri?): ParsedInviteLink? {
        if (uri == null) return null
        return OnlineMatchRoom.parseInviteLink(
            scheme = uri.scheme,
            host = uri.host,
            path = uri.path,
            matchQueryParam = uri.getQueryParameter("match"),
            codeQueryParam = uri.getQueryParameter("code")
        )
    }
}

@Composable
private fun JiggyRootApp(
    prefsRepository: PlayerPreferencesRepository,
    rememberedPrefs: RememberedPreferences,
    billingManager: PremiumBillingManager,
    interstitialAdManager: InterstitialAdManager,
    pendingInviteLink: ParsedInviteLink?,
    onConsumePendingInvite: () -> Unit,
    openNotificationsFromIntent: Boolean,
    onConsumeOpenNotifications: () -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val coroutineScope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val billingState by billingManager.state.collectAsStateWithLifecycle()

    val currentUser by remember { safeAuthStateFlow() }
        .collectAsStateWithLifecycle(initialValue = safeFirebaseAuth()?.currentUser)

    var selectedTab by remember {
        mutableStateOf(if (pendingInviteLink != null) AppTab.ONLINE_PLAY else AppTab.LOCAL_TABLE)
    }
    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var showExitConfirmDialog by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var forcedLogoutNoticeMessage by remember { mutableStateOf<String?>(null) }
    var hasNotificationPermission by remember {
        mutableStateOf(AppNotificationHelper.hasNotificationPermission(appContext))
    }
    var permissionDeniedPreviously by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
        if (!granted) {
            permissionDeniedPreviously = true
        }
    }

    val requestOsNotificationPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            openAppNotificationSettings(context)
        }
    }

    val rootLifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(rootLifecycleOwner, appContext) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) {
                hasNotificationPermission = AppNotificationHelper.hasNotificationPermission(appContext)
            }
        }
        rootLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { rootLifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(openNotificationsFromIntent) {
        if (openNotificationsFromIntent) {
            showNotificationsDialog = true
            onConsumeOpenNotifications()
        }
    }

    LaunchedEffect(
        rememberedPrefs.notificationsEnabled,
        rememberedPrefs.notifyUpdates,
        rememberedPrefs.notifyAnnouncements
    ) {
        AppNotificationHelper.syncTopicSubscriptions(rememberedPrefs)
    }

    val onShareAppAction: () -> Unit = { launchShareApp(context) }
    val onRateAppAction: () -> Unit = { launchRateApp(context) }

    BackHandler(enabled = !showProfileDialog && !showExitConfirmDialog && !showNotificationsDialog) {
        if (selectedTab == AppTab.ONLINE_PLAY) {
            selectedTab = AppTab.LOCAL_TABLE
        } else {
            showExitConfirmDialog = true
        }
    }

    val triggerGoogleSignIn: () -> Unit = {
        isSigningIn = true
        authError = null
        launchInteractiveGoogleSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = coroutineScope,
            onAuthSuccess = {
                isSigningIn = false
                authError = null
            },
            onAuthError = { err ->
                isSigningIn = false
                authError = err
            },
            onAuthCancelled = {
                isSigningIn = false
            }
        )
    }

    LaunchedEffect(pendingInviteLink) {
        if (pendingInviteLink != null) {
            selectedTab = AppTab.ONLINE_PLAY
        }
    }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = coroutineScope,
            onAuthSuccess = { authError = null },
            onUnauthenticated = { /* Stay ready for local play or manual Google sign-in */ }
        )
    }

    val bgBrush = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            MaterialTheme.colorScheme.background
        )
    )

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = Color.Transparent,
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
    ) { innerPadding ->
        val user = currentUser
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (user == null) {
                val localViewModel: JiggyViewModel = viewModel(
                    key = "local_guest",
                    factory = viewModelFactory {
                        initializer {
                            JiggyViewModel(
                                prefsRepository = prefsRepository,
                                onlineRepository = null
                            )
                        }
                    }
                )
                LaunchedEffect(billingState.isPremiumActive) {
                    localViewModel.updatePremiumEntitlement(billingState.isPremiumActive)
                }
                val guestLifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(guestLifecycleOwner, billingManager) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_START) {
                            billingManager.refreshAll()
                        }
                    }
                    guestLifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { guestLifecycleOwner.lifecycle.removeObserver(observer) }
                }
                ObserveAdMilestones(
                    viewModel = localViewModel,
                    interstitialAdManager = interstitialAdManager,
                    isAdFree = billingState.isPremiumActive
                )
                val localUiState by localViewModel.uiState.collectAsStateWithLifecycle()
                var guestAnnouncements by remember { mutableStateOf<List<com.example.notifications.AppAnnouncement>>(emptyList()) }
                var guestAnnouncementsLoaded by remember { mutableStateOf(false) }
                LaunchedEffect(showNotificationsDialog) {
                    if (showNotificationsDialog && !guestAnnouncementsLoaded) {
                        guestAnnouncementsLoaded = true
                        guestAnnouncements = runCatching {
                            val dbId = appContext.getString(R.string.firestore_database_id)
                            OnlineRepository(FirebaseFirestore.getInstance(dbId)).fetchAnnouncementsOnce(10)
                        }.getOrDefault(emptyList())
                    }
                }
                val guestFeedItems = remember(guestAnnouncements, rememberedPrefs.readNotificationIds) {
                    buildNotificationFeed(
                        announcements = guestAnnouncements,
                        incomingInvites = emptyList(),
                        incomingFriendRequests = emptyList(),
                        readIds = rememberedPrefs.readNotificationIds
                    )
                }
                ObserveAndNotifyNewItems(
                    feedItems = guestFeedItems,
                    preferences = rememberedPrefs
                )
                val isOnLocalBoard = selectedTab == AppTab.LOCAL_TABLE

                RootScaffoldLayout(
                    selectedTab = selectedTab,
                    isSignedIn = false,
                    uiState = localUiState,
                    billingState = billingState,
                    isOnGameBoard = isOnLocalBoard,
                    isOnLocalTable = isOnLocalBoard,
                    unreadNotificationCount = guestFeedItems.count { it.isUnread },
                    onOpenNotifications = { showNotificationsDialog = true },
                    onSelectTab = { selectedTab = it },
                    onOpenProfile = { showProfileDialog = true },
                    onOpenPremium = { localViewModel.setShowPremiumDialog(true) },
                    onDismissPremium = {
                        localViewModel.setShowPremiumDialog(false)
                        billingManager.clearStatusMessage()
                    },
                    onSubscribe = { productId ->
                        context.findActivity()?.let { act ->
                            billingManager.launchSubscriptionPurchase(act, productId)
                        }
                    },
                    onRestorePurchases = { billingManager.restorePurchases() },
                    onManageSubscription = { launchSubscriptionManagement(context) },
                    onApplyDiscountCode = { code -> billingManager.applyDiscountCode(code) },
                    onClearDiscountCode = { billingManager.clearDiscountCode() },
                    onDismissHardLevelComingSoon = { localViewModel.setShowHardLevelComingSoonDialog(false) },
                    onOpenGuide = { localViewModel.setShowRulesDialog(true) },
                    onDismissGuide = { localViewModel.setShowRulesDialog(false) },
                    onSelectGuideLanguage = localViewModel::setGuideLanguage,
                    onOpenAppearance = { localViewModel.setShowAppearanceDialog(true) },
                    onDismissAppearance = { localViewModel.setShowAppearanceDialog(false) },
                    onSelectTheme = localViewModel::setAppTheme,
                    onSelectThemeMode = localViewModel::setThemeMode,
                    onSelectBoardStyle = localViewModel::setBoardStyle,
                    onSelectCoinStyle = localViewModel::setCoinStyle,
                    onOpenHistory = { localViewModel.setShowHistorySheet(true) },
                    onOpenSetup = { localViewModel.setShowSetupDialog(true) },
                    onToggleVsBot = localViewModel::toggleVsBot,
                    onResetMatch = localViewModel::resetCurrentMatch,
                    onToggleSound = localViewModel::toggleSoundEnabled,
                    onShareApp = onShareAppAction,
                    onRateApp = onRateAppAction
                ) {
                    if (selectedTab == AppTab.LOCAL_TABLE) {
                        JiggyGameScreen(
                            uiState = localUiState,
                            localUserUid = null,
                            existingFriendUids = emptySet(),
                            onRollDice = localViewModel::rollDice,
                            onSelectDiceMode = localViewModel::selectDiceMode,
                            onSelectPendingScore = localViewModel::selectPendingScore,
                            onSelectRollChoice = localViewModel::onSelectRollChoice,
                            onSelectHardBoardFinish = localViewModel::setHardBoardFinish,
                            onBoardCellClick = localViewModel::onBoardCellTapped,
                            onPieceClick = localViewModel::onPieceTapped,
                            onOpenSetup = localViewModel::setShowSetupDialog,
                            onOpenRules = localViewModel::setShowRulesDialog,
                            onOpenHistory = localViewModel::setShowHistorySheet,
                            onStartNewMatch = localViewModel::startNewMatch,
                            onSwitchMatchMode = localViewModel::switchLocalMatchMode,
                            onSwitchGameLevel = localViewModel::switchLocalGameLevel,
                            onToggleVsBot = localViewModel::toggleVsBot,
                            onResetMatch = localViewModel::resetCurrentMatch,
                            onStartWaitingEarly = {},
                            onBackToOnlineLobby = { selectedTab = AppTab.ONLINE_PLAY },
                            onCloseVictoryToHome = localViewModel::resetCurrentMatch,
                            onSendEmoji = localViewModel::sendEmojiReaction,
                            onRateApp = onRateAppAction,
                            onOpenHardLevelComingSoon = { localViewModel.setShowHardLevelComingSoonDialog(true) },
                            onOpenPremium = { localViewModel.setShowPremiumDialog(true) }
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            OnlineSignInGateCard(
                                isLoading = isSigningIn,
                                authError = authError,
                                hasPendingInviteLink = pendingInviteLink != null,
                                onSignInClick = triggerGoogleSignIn,
                                onPlayLocalClick = { selectedTab = AppTab.LOCAL_TABLE },
                                modifier = Modifier.widthIn(max = 520.dp)
                            )
                        }
                    }
                }

                if (showProfileDialog) {
                    ProfileAndRankingsDialog(
                        isSignedIn = false,
                        currentUserId = null,
                        profileState = null,
                        rankingsState = null,
                        displayNameInput = "",
                        isNameLocked = false,
                        isBusy = isSigningIn,
                        errorMessage = authError,
                        onNameChange = {},
                        onSaveName = {},
                        onUnlockEdit = {},
                        onRequestSignIn = {
                            showProfileDialog = false
                            selectedTab = AppTab.ONLINE_PLAY
                            triggerGoogleSignIn()
                        },
                        onDismiss = { showProfileDialog = false }
                    )
                }

                if (showNotificationsDialog) {
                    NotificationsDialog(
                        feedItems = guestFeedItems,
                        preferences = rememberedPrefs,
                        hasOsPermission = hasNotificationPermission,
                        permissionDeniedPreviously = permissionDeniedPreviously,
                        onRequestPermission = requestOsNotificationPermission,
                        onOpenAppSettings = { openAppNotificationSettings(context) },
                        onMarkAllRead = {
                            val ids = guestFeedItems.map { it.id }
                            coroutineScope.launch { prefsRepository.markNotificationsRead(ids) }
                        },
                        onClickItem = { item ->
                            coroutineScope.launch { prefsRepository.markNotificationsRead(listOf(item.id)) }
                            showNotificationsDialog = false
                            handleNotificationItemTap(
                                context = context,
                                item = item,
                                onOpenOnline = { selectedTab = AppTab.ONLINE_PLAY },
                                onJoinMatch = null
                            )
                        },
                        onToggleMaster = { enabled ->
                            coroutineScope.launch { prefsRepository.saveNotificationPreference(masterEnabled = enabled) }
                        },
                        onToggleCategory = { category, enabled ->
                            coroutineScope.launch {
                                when (category) {
                                    NotificationCategory.UPDATES -> prefsRepository.saveNotificationPreference(updates = enabled)
                                    NotificationCategory.FRIEND_REQUESTS -> prefsRepository.saveNotificationPreference(friendRequests = enabled)
                                    NotificationCategory.CHALLENGES -> prefsRepository.saveNotificationPreference(challenges = enabled)
                                    NotificationCategory.ANNOUNCEMENTS -> prefsRepository.saveNotificationPreference(announcements = enabled)
                                }
                            }
                        },
                        onDismiss = { showNotificationsDialog = false }
                    )
                }
            } else {
                key(user.uid) {
                    val onlineRepo = remember(user.uid) {
                        val dbId = appContext.getString(R.string.firestore_database_id)
                        OnlineRepository(FirebaseFirestore.getInstance(dbId))
                    }
                    val hubViewModel: OnlineHubViewModel = viewModel(
                        key = "hub_${user.uid}",
                        factory = viewModelFactory {
                            initializer {
                                OnlineHubViewModel(
                                    onlineRepository = onlineRepo,
                                    prefsRepository = prefsRepository,
                                    currentUserId = user.uid,
                                    initialGoogleName = user.displayName
                                )
                            }
                        }
                    )
                    val gameViewModel: JiggyViewModel = viewModel(
                        key = "game_${user.uid}",
                        factory = viewModelFactory {
                            initializer {
                                JiggyViewModel(
                                    prefsRepository = prefsRepository,
                                    onlineRepository = onlineRepo,
                                    appContext = appContext
                                )
                            }
                        }
                    )
                    LaunchedEffect(billingState.isPremiumActive) {
                        gameViewModel.updatePremiumEntitlement(billingState.isPremiumActive)
                    }
                    val signedInLifecycleOwner = LocalLifecycleOwner.current
                    DisposableEffect(signedInLifecycleOwner, gameViewModel, billingManager) {
                        val observer = LifecycleEventObserver { _, event ->
                            when (event) {
                                Lifecycle.Event.ON_STOP -> gameViewModel.onAppBackgroundedDuringOnlineMatch()
                                Lifecycle.Event.ON_START -> {
                                    gameViewModel.onAppForegroundedDuringOnlineMatch()
                                    billingManager.refreshAll()
                                }
                                else -> Unit
                            }
                        }
                        signedInLifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { signedInLifecycleOwner.lifecycle.removeObserver(observer) }
                    }
                    ObserveAdMilestones(
                        viewModel = gameViewModel,
                        interstitialAdManager = interstitialAdManager,
                        isAdFree = billingState.isPremiumActive
                    )

                    val uiState by gameViewModel.uiState.collectAsStateWithLifecycle()
                    val actionState by hubViewModel.actionState.collectAsStateWithLifecycle()
                    val announcements by hubViewModel.announcements.collectAsStateWithLifecycle()
                    val isOnlineSurfaceActive = selectedTab == AppTab.ONLINE_PLAY ||
                        actionState.activeRoomId != null ||
                        pendingInviteLink != null
                    val shouldLoadNotifications = isOnlineSurfaceActive || showNotificationsDialog

                    LaunchedEffect(isOnlineSurfaceActive, showProfileDialog, showNotificationsDialog, hubViewModel) {
                        if (isOnlineSurfaceActive || showProfileDialog || showNotificationsDialog) {
                            hubViewModel.activateOnlineSession()
                        }
                    }

                    LaunchedEffect(showNotificationsDialog, hubViewModel) {
                        if (showNotificationsDialog) {
                            hubViewModel.loadAnnouncementsIfNeeded()
                        }
                    }

                    val friendsState by remember(hubViewModel, isOnlineSurfaceActive) {
                        if (isOnlineSurfaceActive) {
                            hubViewModel.friends
                        } else {
                            kotlinx.coroutines.flow.flowOf(OnlineStreamState.Success(emptyList()))
                        }
                    }.collectAsStateWithLifecycle(initialValue = OnlineStreamState.Loading)

                    val matchesState by remember(hubViewModel, selectedTab) {
                        if (selectedTab == AppTab.ONLINE_PLAY) {
                            hubViewModel.myMatches
                        } else {
                            kotlinx.coroutines.flow.flowOf(OnlineStreamState.Success(emptyList()))
                        }
                    }.collectAsStateWithLifecycle(initialValue = OnlineStreamState.Loading)

                    val incomingInvitesState by remember(hubViewModel, shouldLoadNotifications) {
                        if (shouldLoadNotifications) {
                            hubViewModel.incomingInvites
                        } else {
                            kotlinx.coroutines.flow.flowOf(OnlineStreamState.Success(emptyList()))
                        }
                    }.collectAsStateWithLifecycle(initialValue = OnlineStreamState.Success(emptyList()))

                    val incomingFriendRequests by remember(hubViewModel, shouldLoadNotifications) {
                        if (shouldLoadNotifications) {
                            hubViewModel.incomingFriendRequests
                        } else {
                            kotlinx.coroutines.flow.flowOf(emptyList())
                        }
                    }.collectAsStateWithLifecycle(initialValue = emptyList())

                    var pendingLeaveOnlineAction by remember { mutableStateOf<(() -> Unit)?>(null) }

                    LaunchedEffect(user.uid, isOnlineSurfaceActive, showNotificationsDialog, hubViewModel) {
                        if (isOnlineSurfaceActive || showNotificationsDialog) {
                            hubViewModel.registerFcmToken(AppNotificationHelper.buildDeviceId(appContext))
                        }
                    }

                    LaunchedEffect(billingState.isPremiumActive, billingState.activePlanId, hubViewModel) {
                        hubViewModel.syncPremiumStatusToSession(
                            isPremium = billingState.isPremiumActive,
                            planId = billingState.activePlanId
                        )
                    }

                    LaunchedEffect(actionState.cancelSessionSignOutEvent) {
                        if (actionState.cancelSessionSignOutEvent != null) {
                            performGoogleSignOut(
                                credentialManager = credentialManager,
                                scope = coroutineScope,
                                onBeforeAuthSignOut = {
                                    gameViewModel.leaveOnlineMatchBoard()
                                }
                            )
                        }
                    }

                    LaunchedEffect(actionState.forcedLogoutMessage) {
                        val msg = actionState.forcedLogoutMessage ?: return@LaunchedEffect
                        forcedLogoutNoticeMessage = msg
                        performGoogleSignOut(
                            credentialManager = credentialManager,
                            scope = coroutineScope,
                            onBeforeAuthSignOut = {
                                gameViewModel.leaveOnlineMatchBoard()
                            }
                        )
                    }

                    val incomingInvitesList = (incomingInvitesState as? OnlineStreamState.Success)?.data ?: emptyList()
                    val notificationFeedItems = remember(
                        announcements,
                        incomingInvitesList,
                        incomingFriendRequests,
                        rememberedPrefs.readNotificationIds
                    ) {
                        buildNotificationFeed(
                            announcements = announcements,
                            incomingInvites = incomingInvitesList,
                            incomingFriendRequests = incomingFriendRequests,
                            readIds = rememberedPrefs.readNotificationIds
                        )
                    }
                    ObserveAndNotifyNewItems(
                        feedItems = notificationFeedItems,
                        preferences = rememberedPrefs
                    )

                    val requestLeaveOnlineOrRun: (() -> Unit) -> Unit = { action ->
                        if (uiState.isOnlineMatch &&
                            uiState.onlineMatchStatus == OnlineMatchStatus.ACTIVE &&
                            uiState.matchWinner == null
                        ) {
                            pendingLeaveOnlineAction = action
                        } else {
                            action()
                        }
                    }

                    val existingFriendUids = remember(friendsState) {
                        ((friendsState as? OnlineStreamState.Success)?.data ?: emptyList())
                            .map { it.entry.friendUid }
                            .toSet()
                    }

                    // Keep board paused whenever a 10s Replay or Friend Request covering popup is visible
                    val hasActiveDecisionPopup = actionState.activeIncomingReplay != null ||
                        actionState.pendingOutgoingReplay != null ||
                        actionState.activeIncomingFriendRequest != null ||
                        actionState.pendingOutgoingFriendRequest != null

                    LaunchedEffect(hasActiveDecisionPopup) {
                        gameViewModel.setDecisionPopupShowing(hasActiveDecisionPopup)
                    }

                    // Return to home board automatically on replay rejection or 10s deemed rejection timeout
                    LaunchedEffect(actionState.returnToHomeBoardEvent) {
                        if (actionState.returnToHomeBoardEvent != null) {
                            gameViewModel.leaveOnlineMatchBoard()
                            hubViewModel.closeActiveRoom()
                            selectedTab = AppTab.LOCAL_TABLE
                            hubViewModel.consumeReturnToHomeBoardEvent()
                        }
                    }

                    LaunchedEffect(pendingInviteLink) {
                        val invite = pendingInviteLink ?: return@LaunchedEffect
                        selectedTab = AppTab.ONLINE_PLAY
                        val targetMatchId = invite.matchId
                        val targetCode = invite.inviteCode
                        when {
                            !targetMatchId.isNullOrBlank() ->
                                hubViewModel.joinByMatchId(targetMatchId, uiState.preferredDiceMode)
                            !targetCode.isNullOrBlank() ->
                                hubViewModel.joinByInviteCode(targetCode, uiState.preferredDiceMode)
                        }
                        onConsumePendingInvite()
                    }

                    LaunchedEffect(selectedTab, actionState.activeRoomId, user.uid) {
                        val roomId = actionState.activeRoomId
                        if (selectedTab == AppTab.ONLINE_PLAY && roomId != null) {
                            gameViewModel.bindOnlineMatch(roomId, user.uid)
                        } else if (selectedTab == AppTab.LOCAL_TABLE && uiState.isOnlineMatch) {
                            gameViewModel.leaveOnlineMatchBoard()
                            hubViewModel.closeActiveRoom()
                        }
                    }

                    val onlineRoomId = if (selectedTab == AppTab.ONLINE_PLAY) actionState.activeRoomId else null
                    val isOnLocalTable = selectedTab == AppTab.LOCAL_TABLE

                    RootScaffoldLayout(
                        selectedTab = selectedTab,
                        isSignedIn = true,
                        uiState = uiState,
                        billingState = billingState,
                        isOnGameBoard = isOnLocalTable || onlineRoomId != null,
                        isOnLocalTable = isOnLocalTable,
                        unreadNotificationCount = notificationFeedItems.count { it.isUnread },
                        onOpenNotifications = { showNotificationsDialog = true },
                        onSelectTab = { targetTab ->
                            if (targetTab == AppTab.LOCAL_TABLE && selectedTab == AppTab.ONLINE_PLAY && onlineRoomId != null) {
                                requestLeaveOnlineOrRun {
                                    selectedTab = AppTab.LOCAL_TABLE
                                }
                            } else {
                                selectedTab = targetTab
                            }
                        },
                        onOpenProfile = { showProfileDialog = true },
                        onOpenPremium = { gameViewModel.setShowPremiumDialog(true) },
                        onDismissPremium = {
                            gameViewModel.setShowPremiumDialog(false)
                            billingManager.clearStatusMessage()
                        },
                        onSubscribe = { productId ->
                            context.findActivity()?.let { act ->
                                billingManager.launchSubscriptionPurchase(act, productId)
                            }
                        },
                        onRestorePurchases = { billingManager.restorePurchases() },
                        onManageSubscription = { launchSubscriptionManagement(context) },
                        onApplyDiscountCode = { code -> billingManager.applyDiscountCode(code) },
                        onClearDiscountCode = { billingManager.clearDiscountCode() },
                        onDismissHardLevelComingSoon = { gameViewModel.setShowHardLevelComingSoonDialog(false) },
                        onOpenGuide = { gameViewModel.setShowRulesDialog(true) },
                        onDismissGuide = { gameViewModel.setShowRulesDialog(false) },
                        onSelectGuideLanguage = gameViewModel::setGuideLanguage,
                        onOpenAppearance = { gameViewModel.setShowAppearanceDialog(true) },
                        onDismissAppearance = { gameViewModel.setShowAppearanceDialog(false) },
                        onSelectTheme = gameViewModel::setAppTheme,
                        onSelectThemeMode = gameViewModel::setThemeMode,
                        onSelectBoardStyle = gameViewModel::setBoardStyle,
                        onSelectCoinStyle = gameViewModel::setCoinStyle,
                        onOpenHistory = { gameViewModel.setShowHistorySheet(true) },
                        onOpenSetup = { gameViewModel.setShowSetupDialog(true) },
                        onToggleVsBot = gameViewModel::toggleVsBot,
                        onResetMatch = gameViewModel::resetCurrentMatch,
                        onToggleSound = gameViewModel::toggleSoundEnabled,
                        onShareApp = onShareAppAction,
                        onRateApp = onRateAppAction
                    ) {
                        if (onlineRoomId != null) {
                            JiggyGameScreen(
                                uiState = uiState,
                                localUserUid = user.uid,
                                existingFriendUids = existingFriendUids,
                                onRollDice = gameViewModel::rollDice,
                                onSelectDiceMode = gameViewModel::selectDiceMode,
                                onSelectPendingScore = gameViewModel::selectPendingScore,
                                onSelectRollChoice = gameViewModel::onSelectRollChoice,
                                onSelectHardBoardFinish = gameViewModel::setHardBoardFinish,
                                onBoardCellClick = gameViewModel::onBoardCellTapped,
                                onPieceClick = gameViewModel::onPieceTapped,
                                onOpenSetup = gameViewModel::setShowSetupDialog,
                                onOpenRules = gameViewModel::setShowRulesDialog,
                                onOpenHistory = gameViewModel::setShowHistorySheet,
                                onStartNewMatch = gameViewModel::startNewMatch,
                                onSwitchMatchMode = gameViewModel::switchLocalMatchMode,
                                onSwitchGameLevel = gameViewModel::switchLocalGameLevel,
                                onResetMatch = gameViewModel::resetCurrentMatch,
                                onSendInGameFriendRequest = { uid, name, activeMatchId ->
                                    hubViewModel.sendInGameFriendRequest(uid, name, activeMatchId)
                                },
                                onRequestOnlineReplay = { uid, name ->
                                    hubViewModel.requestReplayWithPlayer(
                                        recipientUid = uid,
                                        recipientName = name,
                                        matchMode = uiState.matchMode,
                                        diceMode = uiState.diceModeFor(uiState.localControlledSeat ?: uiState.currentTurn),
                                        bonusTurnOnSpecial = uiState.bonusTurnOnSpecial,
                                        sourceMatchId = uiState.onlineMatchId,
                                        gameLevel = uiState.gameLevel
                                    )
                                },
                                onStartWaitingEarly = hubViewModel::startWaitingMatchEarly,
                                onBackToOnlineLobby = {
                                    requestLeaveOnlineOrRun {
                                        gameViewModel.leaveOnlineMatchBoard()
                                        hubViewModel.closeActiveRoom()
                                    }
                                },
                                onCloseVictoryToHome = {
                                    gameViewModel.leaveOnlineMatchBoard()
                                    hubViewModel.closeActiveRoom()
                                    selectedTab = AppTab.LOCAL_TABLE
                                },
                                onSendEmoji = gameViewModel::sendEmojiReaction,
                                onToggleMic = gameViewModel::toggleMicMuted,
                                onToggleSpeaker = gameViewModel::toggleSpeakerMuted,
                                onToggleLoudspeaker = gameViewModel::toggleLoudspeaker,
                                onOpenChat = gameViewModel::setShowChatSheet,
                                onSendChatMessage = gameViewModel::sendMatchChatMessage,
                                onRateApp = onRateAppAction,
                                onRespondTeammateBotOffer = gameViewModel::respondToTeammateBotOffer,
                                onOpenHardLevelComingSoon = { gameViewModel.setShowHardLevelComingSoonDialog(true) },
                                onOpenPremium = { gameViewModel.setShowPremiumDialog(true) }
                            )
                        } else if (selectedTab == AppTab.ONLINE_PLAY) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                OnlineHubContent(
                                    currentUserId = user.uid,
                                    actionState = actionState,
                                    defaultDiceMode = uiState.preferredDiceMode,
                                    defaultGameLevel = uiState.gameLevel,
                                    friendsState = friendsState,
                                    matchesState = matchesState,
                                    onPlayRandomMatch = { mode, level, dice, bonus ->
                                        hubViewModel.playRandomMatch(mode, dice, bonus, level)
                                    },
                                    onCreateInviteLinkRoom = { mode, level, dice, bonus ->
                                        hubViewModel.createInviteLinkRoom(mode, dice, bonus, level)
                                    },
                                    onConsumeSharePrompt = hubViewModel::consumeSharePromptRoom,
                                    onRequestFriendReplay = { friend, mode, level, dice ->
                                        hubViewModel.requestReplayWithPlayer(
                                            recipientUid = friend.entry.friendUid,
                                            recipientName = friend.liveDisplayName,
                                            matchMode = mode,
                                            diceMode = dice,
                                            bonusTurnOnSpecial = true,
                                            gameLevel = level
                                        )
                                    },
                                    onJoinByCode = hubViewModel::joinByInviteCode,
                                    onOpenRoom = hubViewModel::openExistingRoom,
                                    onStartWaitingEarly = hubViewModel::startWaitingMatchEarly,
                                    onCancelWaitingRoom = hubViewModel::cancelWaitingMatch,
                                    onRemoveFriend = hubViewModel::removeFriend,
                                    onSignOut = {
                                        performGoogleSignOut(
                                            credentialManager = credentialManager,
                                            scope = coroutineScope,
                                            onBeforeAuthSignOut = {
                                                gameViewModel.leaveOnlineMatchBoard()
                                                hubViewModel.prepareSignOutPresence()
                                            }
                                        )
                                    },
                                    isPremiumSubscribed = billingState.isPremiumActive,
                                    onOpenHardLevelComingSoon = { gameViewModel.setShowHardLevelComingSoonDialog(true) },
                                    modifier = Modifier.widthIn(max = 640.dp)
                                )
                            }
                        } else {
                            JiggyGameScreen(
                                uiState = uiState,
                                localUserUid = user.uid,
                                existingFriendUids = existingFriendUids,
                                onRollDice = gameViewModel::rollDice,
                                onSelectDiceMode = gameViewModel::selectDiceMode,
                                onSelectPendingScore = gameViewModel::selectPendingScore,
                                onSelectRollChoice = gameViewModel::onSelectRollChoice,
                                onSelectHardBoardFinish = gameViewModel::setHardBoardFinish,
                                onBoardCellClick = gameViewModel::onBoardCellTapped,
                                onPieceClick = gameViewModel::onPieceTapped,
                                onOpenSetup = gameViewModel::setShowSetupDialog,
                                onOpenRules = gameViewModel::setShowRulesDialog,
                                onOpenHistory = gameViewModel::setShowHistorySheet,
                                onStartNewMatch = gameViewModel::startNewMatch,
                                onSwitchMatchMode = gameViewModel::switchLocalMatchMode,
                                onSwitchGameLevel = gameViewModel::switchLocalGameLevel,
                                onToggleVsBot = gameViewModel::toggleVsBot,
                                onResetMatch = gameViewModel::resetCurrentMatch,
                                onStartWaitingEarly = hubViewModel::startWaitingMatchEarly,
                                onBackToOnlineLobby = { selectedTab = AppTab.ONLINE_PLAY },
                                onCloseVictoryToHome = gameViewModel::resetCurrentMatch,
                                onSendEmoji = gameViewModel::sendEmojiReaction,
                                onRateApp = onRateAppAction,
                                onOpenHardLevelComingSoon = { gameViewModel.setShowHardLevelComingSoonDialog(true) },
                                onOpenPremium = { gameViewModel.setShowPremiumDialog(true) }
                            )
                        }
                    }

                    // Confirm before leaving an ACTIVE online match (starts 60s seat hold)
                    val leaveAction = pendingLeaveOnlineAction
                    if (leaveAction != null) {
                        AlertDialog(
                            onDismissRequest = { pendingLeaveOnlineAction = null },
                            title = {
                                Text(
                                    text = stringResource(R.string.leave_online_match_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            text = {
                                Text(
                                    text = stringResource(R.string.leave_online_match_body),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            },
                            confirmButton = {
                                OutlinedButton(
                                    onClick = {
                                        val act = leaveAction
                                        pendingLeaveOnlineAction = null
                                        gameViewModel.leaveActiveOnlineMatchWithGracePeriod()
                                        hubViewModel.closeActiveRoom()
                                        act()
                                    },
                                    modifier = Modifier.testTag("leave_online_confirm_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.leave_online_match_confirm),
                                        color = MaterialTheme.colorScheme.error,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            },
                            dismissButton = {
                                Button(
                                    onClick = { pendingLeaveOnlineAction = null },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CenterGoalGreen,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier.testTag("leave_online_stay_button")
                                ) {
                                    Text(stringResource(R.string.leave_online_match_stay), fontWeight = FontWeight.Bold)
                                }
                            },
                            modifier = Modifier.testTag("leave_online_match_dialog")
                        )
                    }

                    // 1. Post-Login Player Profile Name Popup (enter -> save -> locked with Edit option)
                    if (actionState.showPostLoginNamePopup) {
                        PostLoginNamePopup(
                            displayNameInput = actionState.displayNameInput,
                            isNameLocked = actionState.isNameFieldLocked,
                            isNameConfirmed = actionState.isNameConfirmed,
                            isBusy = actionState.isBusy,
                            errorMessage = actionState.errorMessage,
                            onNameChange = hubViewModel::updateDisplayNameInput,
                            onSaveName = { hubViewModel.savePlayerName(closePopupAfterSave = false) },
                            onUnlockEdit = hubViewModel::unlockNameForEdit,
                            onContinue = hubViewModel::dismissPostLoginNamePopup
                        )
                    }

                    // 2. Menu -> Profile & Online Rankings Dialog (only subscribe while dialog is open)
                    if (showProfileDialog) {
                        val myProfileState by hubViewModel.myProfile.collectAsStateWithLifecycle()
                        val leaderboardState by hubViewModel.leaderboardRankings.collectAsStateWithLifecycle()
                        ProfileAndRankingsDialog(
                            isSignedIn = true,
                            currentUserId = user.uid,
                            profileState = myProfileState,
                            rankingsState = leaderboardState,
                            displayNameInput = actionState.displayNameInput,
                            isNameLocked = actionState.isNameFieldLocked,
                            isBusy = actionState.isBusy,
                            errorMessage = actionState.errorMessage,
                            onNameChange = hubViewModel::updateDisplayNameInput,
                            onSaveName = { hubViewModel.savePlayerName(closePopupAfterSave = false) },
                            onUnlockEdit = hubViewModel::unlockNameForEdit,
                            onRequestSignIn = {},
                            onDismiss = { showProfileDialog = false }
                        )
                    }

                    // 3. Covering 10-Second Replay & Friend Request Popups (pauses board, mutual auto-accept)
                    val incomingReplay = actionState.activeIncomingReplay
                    val outgoingReplay = actionState.pendingOutgoingReplay
                    val incomingFriendReq = actionState.activeIncomingFriendRequest
                    val outgoingFriendReq = actionState.pendingOutgoingFriendRequest

                    when {
                        incomingReplay != null -> {
                            val myDiceMode = uiState.diceModeFor(uiState.localControlledSeat ?: uiState.currentTurn)
                            RequestDecisionPopup(
                                requestKey = "in_replay_${incomingReplay.id}",
                                kind = DecisionPopupKind.INCOMING_REPLAY,
                                title = "Replay Request",
                                subtitle = "${incomingReplay.senderName} invited you to a ${GameLevel.fromKey(incomingReplay.gameLevel).title} • ${incomingReplay.matchMode} online match.",
                                timeoutSeconds = 10,
                                onAccept = {
                                    selectedTab = AppTab.ONLINE_PLAY
                                    hubViewModel.acceptIncomingReplay(incomingReplay, myDiceMode)
                                },
                                onReject = { hubViewModel.rejectOrExpireIncomingReplay(incomingReplay, timedOut = false) },
                                onTimeout = { hubViewModel.rejectOrExpireIncomingReplay(incomingReplay, timedOut = true) }
                            )
                        }
                        outgoingReplay != null -> {
                            RequestDecisionPopup(
                                requestKey = "out_replay_${outgoingReplay.inviteId}",
                                kind = DecisionPopupKind.OUTGOING_REPLAY,
                                title = "Waiting for ${outgoingReplay.recipientName}",
                                subtitle = "Replay request sent for ${outgoingReplay.gameLevel.title} • ${outgoingReplay.matchMode.title}. Starts automatically if both players request!",
                                timeoutSeconds = 10,
                                onAccept = null,
                                onReject = { hubViewModel.cancelOrExpireOutgoingReplay(timedOut = false) },
                                onTimeout = { hubViewModel.cancelOrExpireOutgoingReplay(timedOut = true) }
                            )
                        }
                        incomingFriendReq != null -> {
                            RequestDecisionPopup(
                                requestKey = "in_friend_${incomingFriendReq.id}",
                                kind = DecisionPopupKind.INCOMING_FRIEND_REQUEST,
                                title = "Friend Request",
                                subtitle = "${incomingFriendReq.senderName} wants to add you as a Friend.",
                                timeoutSeconds = 10,
                                onAccept = { hubViewModel.acceptIncomingFriendRequest(incomingFriendReq) },
                                onReject = { hubViewModel.rejectOrExpireIncomingFriendRequest(incomingFriendReq, timedOut = false) },
                                onTimeout = { hubViewModel.rejectOrExpireIncomingFriendRequest(incomingFriendReq, timedOut = true) }
                            )
                        }
                        outgoingFriendReq != null -> {
                            RequestDecisionPopup(
                                requestKey = "out_friend_${outgoingFriendReq.requestId}",
                                kind = DecisionPopupKind.OUTGOING_FRIEND_REQUEST,
                                title = "Friend Request Sent",
                                subtitle = "Waiting for ${outgoingFriendReq.recipientName} to accept within 10 seconds.",
                                timeoutSeconds = 10,
                                onAccept = null,
                                onReject = { hubViewModel.cancelOrExpireOutgoingFriendRequest(timedOut = false) },
                                onTimeout = { hubViewModel.cancelOrExpireOutgoingFriendRequest(timedOut = true) }
                            )
                        }
                    }

                    if (showNotificationsDialog) {
                        NotificationsDialog(
                            feedItems = notificationFeedItems,
                            preferences = rememberedPrefs,
                            hasOsPermission = hasNotificationPermission,
                            permissionDeniedPreviously = permissionDeniedPreviously,
                            onRequestPermission = requestOsNotificationPermission,
                            onOpenAppSettings = { openAppNotificationSettings(context) },
                            onMarkAllRead = {
                                val ids = notificationFeedItems.map { it.id }
                                coroutineScope.launch { prefsRepository.markNotificationsRead(ids) }
                            },
                            onClickItem = { item ->
                                coroutineScope.launch { prefsRepository.markNotificationsRead(listOf(item.id)) }
                                showNotificationsDialog = false
                                handleNotificationItemTap(
                                    context = context,
                                    item = item,
                                    onOpenOnline = { selectedTab = AppTab.ONLINE_PLAY },
                                    onJoinMatch = { matchId, inviteCode ->
                                        selectedTab = AppTab.ONLINE_PLAY
                                        when {
                                            !matchId.isNullOrBlank() ->
                                                hubViewModel.joinByMatchId(matchId, uiState.preferredDiceMode)
                                            !inviteCode.isNullOrBlank() ->
                                                hubViewModel.joinByInviteCode(inviteCode, uiState.preferredDiceMode)
                                        }
                                    }
                                )
                            },
                            onToggleMaster = { enabled ->
                                coroutineScope.launch { prefsRepository.saveNotificationPreference(masterEnabled = enabled) }
                            },
                            onToggleCategory = { category, enabled ->
                                coroutineScope.launch {
                                    when (category) {
                                        NotificationCategory.UPDATES -> prefsRepository.saveNotificationPreference(updates = enabled)
                                        NotificationCategory.FRIEND_REQUESTS -> prefsRepository.saveNotificationPreference(friendRequests = enabled)
                                        NotificationCategory.CHALLENGES -> prefsRepository.saveNotificationPreference(challenges = enabled)
                                        NotificationCategory.ANNOUNCEMENTS -> prefsRepository.saveNotificationPreference(announcements = enabled)
                                    }
                                }
                            },
                            onDismiss = { showNotificationsDialog = false }
                        )
                    }

                    val pendingTakeover = actionState.pendingSessionTakeover
                    if (pendingTakeover != null) {
                        AlertDialog(
                            onDismissRequest = { hubViewModel.cancelSessionTakeover() },
                            title = {
                                Text(
                                    text = stringResource(R.string.session_takeover_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            text = {
                                Text(
                                    text = stringResource(
                                        R.string.session_takeover_body,
                                        pendingTakeover.deviceName,
                                        pendingTakeover.platform
                                    ),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            },
                            confirmButton = {
                                Button(
                                    onClick = { hubViewModel.confirmSessionTakeover() },
                                    modifier = Modifier.testTag("session_takeover_confirm_button")
                                ) {
                                    Text(stringResource(R.string.session_takeover_confirm))
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    onClick = { hubViewModel.cancelSessionTakeover() },
                                    modifier = Modifier.testTag("session_takeover_cancel_button")
                                ) {
                                    Text(stringResource(R.string.session_takeover_cancel))
                                }
                            },
                            modifier = Modifier.testTag("session_takeover_dialog")
                        )
                    }
                }
            }

            val logoutNotice = forcedLogoutNoticeMessage
            if (logoutNotice != null) {
                AlertDialog(
                    onDismissRequest = { forcedLogoutNoticeMessage = null },
                    title = {
                        Text(
                            text = stringResource(R.string.session_forced_logout_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    text = {
                        Text(
                            text = logoutNotice,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = { forcedLogoutNoticeMessage = null },
                            modifier = Modifier.testTag("session_forced_logout_ok_button")
                        ) {
                            Text(stringResource(R.string.session_forced_logout_ok))
                        }
                    },
                    modifier = Modifier.testTag("session_forced_logout_dialog")
                )
            }

            if (showExitConfirmDialog) {
                AlertDialog(
                    onDismissRequest = { showExitConfirmDialog = false },
                    title = {
                        Text(
                            text = stringResource(R.string.exit_dialog_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    text = {
                        Text(
                            text = stringResource(R.string.exit_dialog_message),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                showExitConfirmDialog = false
                                context.findActivity()?.finish()
                            },
                            modifier = Modifier.testTag("exit_confirm_button")
                        ) {
                            Text(stringResource(R.string.exit_dialog_exit))
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = { showExitConfirmDialog = false },
                            modifier = Modifier.testTag("exit_cancel_button")
                        ) {
                            Text(stringResource(R.string.exit_dialog_stay))
                        }
                    },
                    modifier = Modifier.testTag("exit_confirm_dialog")
                )
            }
        }
    }
}

@Composable
private fun RootScaffoldLayout(
    selectedTab: AppTab,
    isSignedIn: Boolean,
    uiState: JiggyUiState,
    billingState: PremiumBillingState,
    isOnGameBoard: Boolean,
    isOnLocalTable: Boolean,
    unreadNotificationCount: Int,
    onOpenNotifications: () -> Unit,
    onSelectTab: (AppTab) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenPremium: () -> Unit,
    onDismissPremium: () -> Unit,
    onSubscribe: (String) -> Unit,
    onRestorePurchases: () -> Unit,
    onManageSubscription: () -> Unit,
    onApplyDiscountCode: (String) -> Unit,
    onClearDiscountCode: () -> Unit,
    onDismissHardLevelComingSoon: () -> Unit,
    onOpenGuide: () -> Unit,
    onDismissGuide: () -> Unit,
    onSelectGuideLanguage: (GuideLanguage) -> Unit,
    onOpenAppearance: () -> Unit,
    onDismissAppearance: () -> Unit,
    onSelectTheme: (JiggyAppTheme) -> Unit,
    onSelectThemeMode: (ThemeModePreference) -> Unit,
    onSelectBoardStyle: (BoardStyle) -> Unit,
    onSelectCoinStyle: (CoinStyle) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSetup: () -> Unit,
    onToggleVsBot: () -> Unit,
    onResetMatch: () -> Unit,
    onToggleSound: () -> Unit,
    onShareApp: () -> Unit,
    onRateApp: () -> Unit,
    content: @Composable () -> Unit
) {
    val isPlayInProgress = isOnGameBoard && (
        uiState.turnCounter > 1 ||
            uiState.turnHistory.isNotEmpty() ||
            uiState.pendingScores.isNotEmpty() ||
            uiState.startedPlayers.isNotEmpty() ||
            uiState.isRolling ||
            (uiState.isOnlineMatch && uiState.onlineMatchStatus == OnlineMatchStatus.ACTIVE)
        )

    var isTopBarCollapsed by rememberSaveable { mutableStateOf(false) }
    var activeLegalTab by remember { mutableStateOf<LegalPolicyTab?>(null) }
    val scaffoldContext = LocalContext.current

    LaunchedEffect(isPlayInProgress) {
        if (!isPlayInProgress) {
            isTopBarCollapsed = false
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = !(isPlayInProgress && isTopBarCollapsed),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            ModeSwitcherBar(
                selectedTab = selectedTab,
                isSignedIn = isSignedIn,
                isPremiumSubscribed = billingState.isPremiumActive,
                isOnGameBoard = isOnGameBoard,
                isOnLocalTable = isOnLocalTable,
                isPlayInProgress = isPlayInProgress,
                matchMode = uiState.matchMode,
                gameLevel = uiState.gameLevel,
                vsBotEnabled = uiState.botPlayers.isNotEmpty(),
                soundEnabled = uiState.soundEnabled,
                activeThemeTitle = "${uiState.appTheme.title} • ${uiState.themeMode.label}",
                unreadNotificationCount = unreadNotificationCount,
                onSelectTab = onSelectTab,
                onCollapseTopBar = { isTopBarCollapsed = true },
                onOpenNotifications = onOpenNotifications,
                onOpenProfile = onOpenProfile,
                onOpenPremium = onOpenPremium,
                onOpenGuide = onOpenGuide,
                onOpenAppearance = onOpenAppearance,
                onOpenHistory = onOpenHistory,
                onOpenSetup = onOpenSetup,
                onToggleVsBot = onToggleVsBot,
                onResetMatch = onResetMatch,
                onToggleSound = onToggleSound,
                onShareApp = onShareApp,
                onRateApp = onRateApp,
                onOpenLegalPolicies = { activeLegalTab = LegalPolicyTab.PRIVACY_POLICY }
            )
        }

        AnimatedVisibility(
            visible = isPlayInProgress && isTopBarCollapsed,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 1.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    onClick = { isTopBarCollapsed = false },
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    tonalElevation = 3.dp,
                    modifier = Modifier.testTag("expand_top_bar_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = if (selectedTab == AppTab.ONLINE_PLAY) "Online • Menu" else "Offline • Menu",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Expand Offline, Online and Menu bar",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            content()
        }
    }

    if (uiState.showRulesDialog) {
        HowToPlayGuideDialog(
            selectedLanguage = uiState.preferredGuideLanguage,
            onSelectLanguage = onSelectGuideLanguage,
            onDismiss = onDismissGuide
        )
    }

    if (uiState.showAppearanceDialog) {
        AppearanceDialog(
            selectedTheme = uiState.appTheme,
            selectedThemeMode = uiState.themeMode,
            selectedBoardStyle = uiState.boardStyle,
            selectedCoinStyle = uiState.coinStyle,
            isPremiumSubscribed = billingState.isPremiumActive,
            onOpenPremium = {
                onDismissAppearance()
                onOpenPremium()
            },
            onSelectTheme = onSelectTheme,
            onSelectThemeMode = onSelectThemeMode,
            onSelectBoardStyle = onSelectBoardStyle,
            onSelectCoinStyle = onSelectCoinStyle,
            onDismiss = onDismissAppearance
        )
    }

    if (uiState.showHardLevelComingSoonDialog) {
        HardLevelComingSoonDialog(
            isPremiumSubscribed = billingState.isPremiumActive,
            onOpenPremium = {
                onDismissHardLevelComingSoon()
                onOpenPremium()
            },
            onDismiss = onDismissHardLevelComingSoon
        )
    }

    if (uiState.showPremiumDialog) {
        PremiumSubscriptionDialog(
            billingState = billingState,
            onSubscribe = onSubscribe,
            onRestorePurchases = onRestorePurchases,
            onManageSubscription = onManageSubscription,
            onApplyDiscountCode = onApplyDiscountCode,
            onClearDiscountCode = onClearDiscountCode,
            onOpenLegalPolicy = { tab -> activeLegalTab = tab },
            onDismiss = onDismissPremium
        )
    }

    activeLegalTab?.let { legalTab ->
        LegalPoliciesDialog(
            initialTab = legalTab,
            onManageSubscription = onManageSubscription,
            onRequestDataDeletion = { launchDataDeletionEmail(scaffoldContext) },
            onOpenWebPolicy = { launchWebPrivacyPolicy(scaffoldContext) },
            onDismiss = { activeLegalTab = null }
        )
    }
}

@Composable
private fun ModeSwitcherBar(
    selectedTab: AppTab,
    isSignedIn: Boolean,
    isPremiumSubscribed: Boolean,
    isOnGameBoard: Boolean,
    isOnLocalTable: Boolean,
    isPlayInProgress: Boolean,
    matchMode: MatchMode,
    gameLevel: GameLevel = GameLevel.EASY,
    vsBotEnabled: Boolean,
    soundEnabled: Boolean,
    activeThemeTitle: String,
    unreadNotificationCount: Int,
    onSelectTab: (AppTab) -> Unit,
    onCollapseTopBar: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenPremium: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSetup: () -> Unit,
    onToggleVsBot: () -> Unit,
    onResetMatch: () -> Unit,
    onToggleSound: () -> Unit,
    onShareApp: () -> Unit,
    onRateApp: () -> Unit,
    onOpenLegalPolicies: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var tabSwitcherExpanded by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = if (isPlayInProgress) 2.dp else 4.dp),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isPlayInProgress) {
                // Collapsed gameplay top bar: brand + level/mode pills + collapsible Offline/Online switcher + Guide + Menu
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "ASTA CHAMMA",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (gameLevel == GameLevel.MEDIUM) {
                        Surface(
                            color = Color(0xFFB45309),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "MED",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = matchMode.shortBadge.uppercase(),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (isOnLocalTable && vsBotEnabled) {
                        Surface(
                            color = CenterGoalGreen.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "BOT",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = CenterGoalGreen,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Box {
                    Surface(
                        onClick = { tabSwitcherExpanded = true },
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                        modifier = Modifier
                            .height(48.dp)
                            .padding(vertical = 6.dp)
                            .testTag("collapsed_mode_switcher")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 9.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = if (selectedTab == AppTab.LOCAL_TABLE) Icons.Rounded.Groups else Icons.Rounded.Public,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (selectedTab == AppTab.LOCAL_TABLE) "Offline" else "Online",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Icon(
                                imageVector = Icons.Rounded.ArrowDropDown,
                                contentDescription = "Switch Offline or Online mode",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = tabSwitcherExpanded,
                        onDismissRequest = { tabSwitcherExpanded = false },
                        modifier = Modifier.testTag("collapsed_mode_dropdown")
                    ) {
                        DropdownMenuItem(
                            text = { Text("Offline (Local Table)", fontWeight = if (selectedTab == AppTab.LOCAL_TABLE) FontWeight.Bold else FontWeight.Normal) },
                            leadingIcon = { Icon(Icons.Rounded.Groups, contentDescription = null) },
                            onClick = {
                                tabSwitcherExpanded = false
                                onSelectTab(AppTab.LOCAL_TABLE)
                            },
                            modifier = Modifier.testTag("tab_local_table")
                        )
                        DropdownMenuItem(
                            text = { Text("Online Multiplayer", fontWeight = if (selectedTab == AppTab.ONLINE_PLAY) FontWeight.Bold else FontWeight.Normal) },
                            leadingIcon = { Icon(Icons.Rounded.Public, contentDescription = null) },
                            onClick = {
                                tabSwitcherExpanded = false
                                onSelectTab(AppTab.ONLINE_PLAY)
                            },
                            modifier = Modifier.testTag("tab_online_play")
                        )
                    }
                }

                IconButton(
                    onClick = onOpenGuide,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("rules_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                        contentDescription = "How to Play Asta Chamma Guide",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = onCollapseTopBar,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("collapse_top_bar_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowUp,
                        contentDescription = "Collapse Offline, Online and Menu bar",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            } else {
                val localSelected = selectedTab == AppTab.LOCAL_TABLE
                FilledTonalButton(
                    onClick = { onSelectTab(AppTab.LOCAL_TABLE) },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (localSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                        contentColor = if (localSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("tab_local_table")
                ) {
                    Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Offline",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val onlineSelected = selectedTab == AppTab.ONLINE_PLAY
                FilledTonalButton(
                    onClick = { onSelectTab(AppTab.ONLINE_PLAY) },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (onlineSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                        contentColor = if (onlineSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("tab_online_play")
                ) {
                    Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Online",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isSignedIn) {
                        Spacer(Modifier.width(5.dp))
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(
                                    if (onlineSelected) MaterialTheme.colorScheme.onPrimary else StatusOnlineGreen,
                                    CircleShape
                                )
                        )
                    }
                }
            }

            if (!isPlayInProgress) {
                IconButton(
                    onClick = onOpenNotifications,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("notifications_bell_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (unreadNotificationCount > 0) {
                                Icons.Rounded.NotificationsActive
                            } else {
                                Icons.Rounded.Notifications
                            },
                            contentDescription = stringResource(R.string.notifications_cd_bell),
                            tint = if (unreadNotificationCount > 0) BurnishedGold else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                        if (unreadNotificationCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(8.dp)
                                    .background(BurnishedGold, CircleShape)
                            )
                        }
                    }
                }
            }

            Box {
                if (isPlayInProgress) {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("app_menu_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Menu,
                                contentDescription = "Open game menu",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp)
                            )
                            if (unreadNotificationCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(7.dp)
                                        .background(BurnishedGold, CircleShape)
                                )
                            }
                        }
                    }
                } else {
                    FilledTonalButton(
                        onClick = { menuExpanded = true },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("app_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Menu,
                            contentDescription = "Open game menu",
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Menu",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    modifier = Modifier.testTag("app_dropdown_menu")
                ) {
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(
                                    text = stringResource(R.string.menu_premium_title),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = BurnishedGold
                                )
                                Text(
                                    text = if (isPremiumSubscribed) {
                                        stringResource(R.string.menu_premium_active_subtitle)
                                    } else {
                                        stringResource(R.string.menu_premium_subtitle)
                                    },
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = null,
                                tint = BurnishedGold
                            )
                        },
                        trailingIcon = {
                            MenuStatusBadge(
                                label = if (isPremiumSubscribed) "PRO ✓" else "7D FREE",
                                active = isPremiumSubscribed
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onOpenPremium()
                        },
                        modifier = Modifier.testTag("menu_premium")
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                    DropdownMenuItem(
                        text = {
                            Column {
                                Text("Profile & Online Rankings", fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Online stats, Throne, Crown, Scepter, Crest & Medal",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onOpenProfile()
                        },
                        modifier = Modifier.testTag("menu_profile")
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(
                                    text = stringResource(R.string.menu_notifications_title),
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = stringResource(R.string.menu_notifications_subtitle),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (unreadNotificationCount > 0) {
                                    Icons.Rounded.NotificationsActive
                                } else {
                                    Icons.Rounded.Notifications
                                },
                                contentDescription = null,
                                tint = if (unreadNotificationCount > 0) BurnishedGold else MaterialTheme.colorScheme.primary
                            )
                        },
                        trailingIcon = if (unreadNotificationCount > 0) {
                            {
                                MenuStatusBadge(
                                    label = "$unreadNotificationCount NEW",
                                    active = true
                                )
                            }
                        } else {
                            null
                        },
                        onClick = {
                            menuExpanded = false
                            onOpenNotifications()
                        },
                        modifier = Modifier.testTag("menu_notifications")
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                    DropdownMenuItem(
                        text = {
                            Column {
                                Text("How to Play Guide", fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Illustrated rules & PDF (9 languages)",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onOpenGuide()
                        },
                        modifier = Modifier.testTag("menu_how_to_play")
                    )

                    DropdownMenuItem(
                        text = {
                            Column {
                                Text("Themes, Boards & Coins", fontWeight = FontWeight.Bold)
                                Text(
                                    text = activeThemeTitle,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onOpenAppearance()
                        },
                        modifier = Modifier.testTag("menu_appearance")
                    )

                    if (isOnGameBoard) {
                        DropdownMenuItem(
                            text = { Text("Scoreboard & Turn History", fontWeight = FontWeight.Medium) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onOpenHistory()
                            },
                            modifier = Modifier.testTag("menu_history")
                        )
                    }

                    if (isOnLocalTable) {
                        DropdownMenuItem(
                            text = { Text("Match Setup & Player Names", fontWeight = FontWeight.Medium) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onOpenSetup()
                            },
                            modifier = Modifier.testTag("menu_setup")
                        )
                        DropdownMenuItem(
                            text = { Text("Play vs Fair Bot", fontWeight = FontWeight.Medium) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.SmartToy,
                                    contentDescription = null,
                                    tint = if (vsBotEnabled) CenterGoalGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            trailingIcon = {
                                MenuStatusBadge(
                                    label = if (vsBotEnabled) "ON" else "OFF",
                                    active = vsBotEnabled
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onToggleVsBot()
                            },
                            modifier = Modifier.testTag("menu_vs_bot")
                        )
                        DropdownMenuItem(
                            text = { Text("Reset Current Match", fontWeight = FontWeight.Medium) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onResetMatch()
                            },
                            modifier = Modifier.testTag("menu_reset_match")
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    DropdownMenuItem(
                        text = { Text("Game Sounds", fontWeight = FontWeight.Medium) },
                        leadingIcon = {
                            Icon(
                                imageVector = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                                contentDescription = null,
                                tint = if (soundEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingIcon = {
                            MenuStatusBadge(
                                label = if (soundEnabled) "ON" else "OFF",
                                active = soundEnabled
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onToggleSound()
                        },
                        modifier = Modifier.testTag("menu_sound_toggle")
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(
                                    text = stringResource(R.string.menu_share_app),
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = stringResource(R.string.menu_share_app_subtitle),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onShareApp()
                        },
                        modifier = Modifier.testTag("menu_share_app")
                    )

                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(
                                    text = stringResource(R.string.menu_rate_app),
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = stringResource(R.string.menu_rate_app_subtitle),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.StarRate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onRateApp()
                        },
                        modifier = Modifier.testTag("menu_rate_app")
                    )

                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(
                                    text = stringResource(R.string.menu_privacy_terms),
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = stringResource(R.string.menu_privacy_terms_subtitle),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.PrivacyTip,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onOpenLegalPolicies()
                        },
                        modifier = Modifier.testTag("menu_privacy_terms")
                    )
                }
            }
        }
    }
}

@Composable
private fun ObserveAdMilestones(
    viewModel: JiggyViewModel,
    interstitialAdManager: InterstitialAdManager,
    isAdFree: Boolean = false
) {
    val context = LocalContext.current
    LaunchedEffect(viewModel, interstitialAdManager, isAdFree) {
        viewModel.milestoneEvents.collect { milestone ->
            if (isAdFree) return@collect
            interstitialAdManager.showForMilestone(
                context = context,
                milestone = milestone,
                onAdVisibilityChanged = { visible ->
                    viewModel.setAdShowing(visible)
                }
            )
        }
    }
}

@Composable
private fun MenuStatusBadge(label: String, active: Boolean) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (active) CenterGoalGreen.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (active) CenterGoalGreen else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

private fun launchShareApp(context: Context) {
    val shareMessage = context.getString(R.string.share_app_message)
    val chooserTitle = context.getString(R.string.share_app_chooser_title)
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.app_name))
        putExtra(Intent.EXTRA_TEXT, shareMessage)
    }
    try {
        context.startActivity(Intent.createChooser(shareIntent, chooserTitle))
    } catch (_: ActivityNotFoundException) {
        // Ignore gracefully if no share target exists
    }
}

private fun launchRateApp(context: Context) {
    val marketUri = Uri.parse(context.getString(R.string.play_store_market_url))
    val webUri = Uri.parse(context.getString(R.string.play_store_package_url))
    val marketIntent = Intent(Intent.ACTION_VIEW, marketUri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY or Intent.FLAG_ACTIVITY_NEW_DOCUMENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
    }
    try {
        context.startActivity(marketIntent)
    } catch (_: ActivityNotFoundException) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
        } catch (_: ActivityNotFoundException) {
            // Ignore gracefully if neither Play Store nor browser is available
        }
    }
}

private fun launchSubscriptionManagement(context: Context) {
    val uri = Uri.parse(PremiumBillingState.SUBSCRIPTION_MANAGEMENT_URL)
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    } catch (_: ActivityNotFoundException) {
        // Ignore gracefully if neither Play Store nor browser is available
    }
}

private fun launchWebPrivacyPolicy(context: Context) {
    val uri = Uri.parse(context.getString(R.string.privacy_policy_web_url))
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    } catch (_: ActivityNotFoundException) {
        // Ignore gracefully if no browser is available
    }
}

private fun launchDataDeletionEmail(context: Context) {
    val email = context.getString(R.string.board_ad_contact_email)
    val subject = context.getString(R.string.data_deletion_email_subject)
    val intent = Intent(Intent.ACTION_SENDTO).apply {
        data = Uri.parse("mailto:$email")
        putExtra(Intent.EXTRA_SUBJECT, subject)
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // Ignore gracefully if no email app is installed
    }
}

@Composable
private fun ObserveAndNotifyNewItems(
    feedItems: List<NotificationFeedItem>,
    preferences: RememberedPreferences
) {
    val appContext = LocalContext.current.applicationContext
    val sessionStartMs = remember { System.currentTimeMillis() }
    val seenIds = remember { mutableSetOf<String>() }
    var isPrimed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(1500L)
        isPrimed = true
    }

    LaunchedEffect(
        feedItems,
        isPrimed,
        preferences.notificationsEnabled,
        preferences.notifyUpdates,
        preferences.notifyFriendRequests,
        preferences.notifyChallenges,
        preferences.notifyAnnouncements
    ) {
        feedItems.forEach { item ->
            if (!seenIds.add(item.id)) return@forEach
            val isFresh = item.timestampMs >= (sessionStartMs - 10_000L) ||
                (isPrimed && item.timestampMs == 0L)
            if (isFresh && item.isUnread && AppNotificationHelper.isCategoryEnabled(preferences, item.category)) {
                AppNotificationHelper.postNotification(
                    context = appContext,
                    notificationKey = item.id,
                    category = item.category,
                    title = item.title,
                    body = item.body,
                    matchId = item.deepLinkMatchId,
                    inviteCode = item.deepLinkInviteCode,
                    actionUrl = item.actionUrl
                )
            }
        }
    }
}

private fun handleNotificationItemTap(
    context: Context,
    item: NotificationFeedItem,
    onOpenOnline: () -> Unit,
    onJoinMatch: ((matchId: String?, inviteCode: String?) -> Unit)?
) {
    when {
        !item.deepLinkMatchId.isNullOrBlank() || !item.deepLinkInviteCode.isNullOrBlank() -> {
            if (onJoinMatch != null) {
                onJoinMatch(item.deepLinkMatchId, item.deepLinkInviteCode)
            } else {
                onOpenOnline()
            }
        }
        item.category == NotificationCategory.FRIEND_REQUESTS -> onOpenOnline()
        !item.actionUrl.isNullOrBlank() && item.actionUrl.startsWith("https://") -> {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.actionUrl)))
            } catch (_: ActivityNotFoundException) {
                // Ignore gracefully if no browser is available
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

