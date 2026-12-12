package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ai.FirebaseAiStoryService
import com.example.audio.VoicePlayerManager
import com.example.data.KahaaniRepository
import com.example.data.StarterStories
import com.example.data.attemptAutoSignIn
import com.example.data.signOutUser
import com.example.firebase.ensureFirebaseInitialized
import com.example.model.UiState
import com.example.ui.screens.AuthOnboardingScreen
import com.example.ui.screens.ChatPlayerScreen
import com.example.ui.screens.CreatorStudioScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.PlayingSessionsScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.SearchStoriesScreen
import com.example.ui.screens.StoryDetailScreen
import com.example.ui.theme.KahaaniChatTheme
import com.example.ui.theme.KahaaniTheme
import com.example.viewmodel.ChatPlayerViewModel
import com.example.viewmodel.CreatorViewModel
import com.example.viewmodel.KahaaniViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

private data class TopLevelTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
    val isAccentGold: Boolean = false,
)

private val TOP_LEVEL_TABS = listOf(
    TopLevelTab("discover", "Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_discover"),
    TopLevelTab("search", "Search", Icons.Rounded.Search, Icons.Outlined.Search, "nav_search"),
    TopLevelTab("playing", "Chats", Icons.AutoMirrored.Rounded.Send, Icons.AutoMirrored.Outlined.Send, "nav_playing"),
    TopLevelTab("create", "Create", Icons.Rounded.Create, Icons.Outlined.Create, "nav_create", isAccentGold = true),
)

@Composable
fun KahaaniApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) {
        runCatching { CredentialManager.create(context) }.getOrNull()
    }
    val firebaseReady = remember(context) { ensureFirebaseInitialized(context) }
    val firebaseAuth = remember(firebaseReady) {
        if (firebaseReady) runCatching { Firebase.auth }.getOrNull() else null
    }

    var currentUser by remember(firebaseAuth) { mutableStateOf<FirebaseUser?>(firebaseAuth?.currentUser) }
    var ageConfirmedPending by remember { mutableStateOf(false) }

    DisposableEffect(firebaseAuth) {
        if (firebaseAuth == null) {
            onDispose { }
        } else {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                currentUser = auth.currentUser
            }
            firebaseAuth.addAuthStateListener(listener)
            onDispose { firebaseAuth.removeAuthStateListener(listener) }
        }
    }

    LaunchedEffect(firebaseAuth, credentialManager) {
        if (firebaseAuth != null && credentialManager != null && firebaseAuth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = firebaseAuth.currentUser },
                onUnauthenticated = {},
                scope = scope,
            )
        }
    }

    val user = currentUser
    if (user == null || firebaseAuth == null) {
        KahaaniChatTheme(themeMode = "dark") {
            AuthOnboardingScreen(
                firebaseConfigured = firebaseAuth != null,
                onAgeConfirmedAndSignedIn = { confirmed ->
                    ageConfirmedPending = confirmed
                    currentUser = firebaseAuth?.currentUser
                }
            )
        }
    } else {
        key(user.uid) {
            AuthenticatedKahaaniShell(
                user = user,
                ageConfirmedPending = ageConfirmedPending,
                credentialManager = credentialManager,
            )
        }
    }
}

@Composable
private fun AuthenticatedKahaaniShell(
    user: FirebaseUser,
    ageConfirmedPending: Boolean,
    credentialManager: CredentialManager?,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appContext = context.applicationContext

    val repository = remember(user.uid) { KahaaniRepository(appContext) }
    val aiService = remember(user.uid) { FirebaseAiStoryService() }
    val voicePlayer = remember(user.uid) { VoicePlayerManager(appContext) }

    DisposableEffect(voicePlayer) {
        onDispose { voicePlayer.release() }
    }

    val kahaaniVm: KahaaniViewModel = viewModel(
        key = "kahaani_${user.uid}",
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return KahaaniViewModel(repository, user.uid) as T
            }
        }
    )

    val creatorVm: CreatorViewModel = viewModel(
        key = "creator_${user.uid}",
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return CreatorViewModel(repository, aiService, user.uid) as T
            }
        }
    )

    LaunchedEffect(user.uid, ageConfirmedPending) {
        kahaaniVm.ensureProfile(
            displayName = user.displayName.orEmpty(),
            avatarUrl = user.photoUrl?.toString(),
            ageConfirmed = ageConfirmedPending,
        )
    }

    val profileState by kahaaniVm.userProfile.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data
    val discoverStoriesState by kahaaniVm.discoverStories.collectAsStateWithLifecycle()
    val filteredStoriesState by kahaaniVm.filteredStories.collectAsStateWithLifecycle()
    val myStoriesState by kahaaniVm.myStories.collectAsStateWithLifecycle()
    val sessionsState by kahaaniVm.sessions.collectAsStateWithLifecycle()
    val bookmarkIds by kahaaniVm.bookmarkIds.collectAsStateWithLifecycle()
    val likeIds by kahaaniVm.likeIds.collectAsStateWithLifecycle()
    val userRatings by kahaaniVm.userRatings.collectAsStateWithLifecycle()
    val follows by kahaaniVm.follows.collectAsStateWithLifecycle()
    val searchQuery by kahaaniVm.searchQuery.collectAsStateWithLifecycle()
    val selectedGenre by kahaaniVm.selectedGenre.collectAsStateWithLifecycle()
    val statusBanner by kahaaniVm.statusBanner.collectAsStateWithLifecycle()

    val draft by creatorVm.draft.collectAsStateWithLifecycle()
    val isSaving by creatorVm.isSaving.collectAsStateWithLifecycle()
    val isGeneratingNpc by creatorVm.isGeneratingNpc.collectAsStateWithLifecycle()
    val isAuditing by creatorVm.isAuditing.collectAsStateWithLifecycle()
    val auditResult by creatorVm.auditResult.collectAsStateWithLifecycle()
    val creatorError by creatorVm.errorMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            kahaaniVm.clearBanner()
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isTopLevel = currentRoute in TOP_LEVEL_TABS.map { it.route }

    val navigateTopLevel: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    KahaaniChatTheme(themeMode = profile?.preferredTheme ?: "dark") {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                contentWindowInsets = if (isTopLevel) WindowInsets.safeDrawing else WindowInsets(0, 0, 0, 0),
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (isTopLevel && useNavRail) {
                            NavigationRail(modifier = Modifier.fillMaxHeight()) {
                                TOP_LEVEL_TABS.forEach { tab ->
                                    val selected = currentRoute == tab.route
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(tab.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label,
                                            )
                                        },
                                        label = { Text(tab.label) },
                                        modifier = Modifier.testTag(tab.testTag),
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            val contentModifier = if (isTopLevel) {
                                Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 840.dp)
                            } else {
                                Modifier.fillMaxSize()
                            }

                            NavHost(
                                navController = navController,
                                startDestination = "discover",
                                modifier = contentModifier,
                            ) {
                                composable("discover") {
                                    DiscoverScreen(
                                        storiesState = discoverStoriesState,
                                        sessionsState = sessionsState,
                                        profile = profile,
                                        userAvatarUrl = user.photoUrl?.toString(),
                                        bookmarkIds = bookmarkIds,
                                        onStoryClick = { story -> navController.navigate("story/${story.id}") },
                                        onChatNowClick = { story ->
                                            val existing = (sessionsState as? UiState.Success)?.data
                                                ?.firstOrNull { it.storyId == story.id && it.status == "active" }
                                            if (existing != null) {
                                                navController.navigate("chat/${existing.id}")
                                            } else {
                                                kahaaniVm.startNewSession(
                                                    story = story,
                                                    protagonistName = story.protagonist.defaultName,
                                                ) { sessionId ->
                                                    navController.navigate("chat/$sessionId")
                                                }
                                            }
                                        },
                                        onResumeSession = { sessionId -> navController.navigate("chat/$sessionId") },
                                        onToggleBookmark = kahaaniVm::toggleBookmark,
                                        onOpenProfile = { navController.navigate("profile") },
                                    )
                                }

                                composable("search") {
                                    SearchStoriesScreen(
                                        storiesState = filteredStoriesState,
                                        searchQuery = searchQuery,
                                        selectedGenre = selectedGenre,
                                        bookmarkIds = bookmarkIds,
                                        onSearchChange = kahaaniVm::setSearchQuery,
                                        onGenreSelect = kahaaniVm::setSelectedGenre,
                                        onStoryClick = { story -> navController.navigate("story/${story.id}") },
                                        onToggleBookmark = kahaaniVm::toggleBookmark,
                                    )
                                }

                                composable("playing") {
                                    val availableStories = remember(discoverStoriesState, myStoriesState) {
                                        val discover = (discoverStoriesState as? UiState.Success)?.data.orEmpty()
                                        val mine = (myStoriesState as? UiState.Success)?.data.orEmpty()
                                        (StarterStories.all + discover + mine).distinctBy { it.id }
                                    }
                                    PlayingSessionsScreen(
                                        sessionsState = sessionsState,
                                        stories = availableStories,
                                        onOpenSession = { sessionId -> navController.navigate("chat/$sessionId") },
                                        onDeleteSession = kahaaniVm::deleteSession,
                                        onExploreDiscover = { navigateTopLevel("discover") },
                                    )
                                }

                                composable("create") {
                                    CreatorStudioScreen(
                                        myStoriesState = myStoriesState,
                                        draft = draft,
                                        isSaving = isSaving,
                                        isGeneratingNpc = isGeneratingNpc,
                                        isAuditing = isAuditing,
                                        auditResult = auditResult,
                                        errorMessage = creatorError,
                                        onUpdateDraft = creatorVm::updateDraft,
                                        onEditExisting = creatorVm::loadExistingStory,
                                        onNewDraft = creatorVm::resetNewDraft,
                                        onGenerateNpc = { idea ->
                                            creatorVm.generateNpcFromIdea(idea) {}
                                        },
                                        onRunAudit = creatorVm::runConsistencyAudit,
                                        onSaveDraft = {
                                            creatorVm.saveStory(publish = false) {}
                                        },
                                        onPublish = {
                                            creatorVm.saveStory(publish = true) { savedId ->
                                                navController.navigate("story/$savedId")
                                            }
                                        },
                                        onTestPlay = { storyToPlay ->
                                            val isCurrentDraft = storyToPlay.id.isBlank() || storyToPlay == draft
                                            if (isCurrentDraft) {
                                                creatorVm.saveStory(publish = storyToPlay.status == "published") { savedId ->
                                                    val savedStory = creatorVm.draft.value.copy(id = savedId)
                                                    kahaaniVm.startNewSession(
                                                        story = savedStory,
                                                        protagonistName = savedStory.protagonist.defaultName,
                                                    ) { sessionId ->
                                                        navController.navigate("chat/$sessionId")
                                                    }
                                                }
                                            } else {
                                                kahaaniVm.startNewSession(
                                                    story = storyToPlay,
                                                    protagonistName = storyToPlay.protagonist.defaultName,
                                                ) { sessionId ->
                                                    navController.navigate("chat/$sessionId")
                                                }
                                            }
                                        },
                                        onDeleteStory = { storyId ->
                                            creatorVm.deleteStory(storyId) {}
                                        },
                                    )
                                }

                                composable("profile") {
                                    val allStories = (discoverStoriesState as? UiState.Success)?.data.orEmpty()
                                    val bookmarkedStories = remember(allStories, bookmarkIds) {
                                        allStories.filter { it.id in bookmarkIds }
                                    }
                                    val sessionsCount = (sessionsState as? UiState.Success)?.data?.size ?: 0
                                    ProfileSettingsScreen(
                                        profile = profile,
                                        userEmail = user.email,
                                        bookmarkedStories = bookmarkedStories,
                                        follows = follows,
                                        sessionsCount = sessionsCount,
                                        onBack = { navController.popBackStack() },
                                        onSelectTheme = { theme -> kahaaniVm.updatePreferences(preferredTheme = theme) },
                                        onSelectScript = { script -> kahaaniVm.updatePreferences(hinglishStyle = script) },
                                        onToggleHints = { enabled -> kahaaniVm.updatePreferences(showRelationshipHints = enabled) },
                                        onOpenStory = { story -> navController.navigate("story/${story.id}") },
                                        onSignOut = {
                                            signOutUser(credentialManager = credentialManager, scope = scope)
                                        },
                                        onDeleteMyData = {
                                            kahaaniVm.deleteAllUserData {
                                                signOutUser(credentialManager = credentialManager, scope = scope)
                                            }
                                        },
                                    )
                                }

                                composable(
                                    route = "story/{storyId}",
                                    arguments = listOf(navArgument("storyId") { type = NavType.StringType }),
                                ) { entry ->
                                    val storyId = entry.arguments?.getString("storyId").orEmpty()
                                    val allDiscover = (discoverStoriesState as? UiState.Success)?.data.orEmpty()
                                    val allMine = (myStoriesState as? UiState.Success)?.data.orEmpty()
                                    val story = StarterStories.byId(storyId)
                                        ?: allDiscover.firstOrNull { it.id == storyId }
                                        ?: allMine.firstOrNull { it.id == storyId }

                                    val existingSession = (sessionsState as? UiState.Success)?.data
                                        ?.firstOrNull { it.storyId == storyId && it.status == "active" }

                                    if (story != null) {
                                        StoryDetailScreen(
                                            story = story,
                                            existingSession = existingSession,
                                            isLiked = story.id in likeIds,
                                            isBookmarked = story.id in bookmarkIds,
                                            isFollowingCreator = follows.any { it.creatorId == story.creatorId },
                                            userRating = userRatings[story.id] ?: 0,
                                            onBack = { navController.popBackStack() },
                                            onPlayNew = { protagonistName ->
                                                kahaaniVm.startNewSession(story, protagonistName) { sessionId ->
                                                    navController.navigate("chat/$sessionId")
                                                }
                                            },
                                            onResumeExisting = { sessionId ->
                                                navController.navigate("chat/$sessionId")
                                            },
                                            onToggleLike = { kahaaniVm.toggleLike(story) },
                                            onToggleBookmark = { kahaaniVm.toggleBookmark(story.id) },
                                            onToggleFollow = { kahaaniVm.toggleFollow(story.creatorId, story.creatorName) },
                                            onRate = { stars -> kahaaniVm.rateStory(story, stars) },
                                            onReport = { reason, details ->
                                                kahaaniVm.submitReport("story", story.id, story.title, reason, details)
                                            },
                                        )
                                    }
                                }

                                composable(
                                    route = "chat/{sessionId}",
                                    arguments = listOf(navArgument("sessionId") { type = NavType.StringType }),
                                ) { entry ->
                                    val sessionId = entry.arguments?.getString("sessionId").orEmpty()
                                    val chatVm: ChatPlayerViewModel = viewModel(
                                        key = "chat_${user.uid}_$sessionId",
                                        factory = object : ViewModelProvider.Factory {
                                            @Suppress("UNCHECKED_CAST")
                                            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                                                return ChatPlayerViewModel(repository, aiService, voicePlayer, user.uid, sessionId) as T
                                            }
                                        }
                                    )

                                    val sessionState by chatVm.sessionState.collectAsStateWithLifecycle()
                                    val activeStory by chatVm.story.collectAsStateWithLifecycle()
                                    val messages by chatVm.messages.collectAsStateWithLifecycle()
                                    val memories by chatVm.memories.collectAsStateWithLifecycle()
                                    val isGenerating by chatVm.isGenerating.collectAsStateWithLifecycle()
                                    val typingNpcName by chatVm.typingNpcName.collectAsStateWithLifecycle()
                                    val turnError by chatVm.turnError.collectAsStateWithLifecycle()
                                    val distressAlertVisible by chatVm.distressAlertVisible.collectAsStateWithLifecycle()
                                    val playingMessageId by chatVm.playingMessageId.collectAsStateWithLifecycle()
                                    val loadingAudioMessageId by chatVm.loadingAudioMessageId.collectAsStateWithLifecycle()
                                    val voiceError by chatVm.voiceError.collectAsStateWithLifecycle()
                                    val customSuggestions by chatVm.customSuggestions.collectAsStateWithLifecycle()
                                    val isLoadingSuggestions by chatVm.isLoadingSuggestions.collectAsStateWithLifecycle()

                                    LaunchedEffect(voiceError) {
                                        val err = voiceError
                                        if (!err.isNullOrBlank()) {
                                            snackbarHostState.showSnackbar(err)
                                            chatVm.clearVoiceError()
                                        }
                                    }

                                    val showHints = profile?.showRelationshipHints ?: true
                                    val languagePref = profile?.hinglishStyle ?: "hinglish"

                                    ChatPlayerScreen(
                                        sessionState = sessionState,
                                        story = activeStory,
                                        messages = messages,
                                        memories = memories,
                                        isGenerating = isGenerating,
                                        typingNpcName = typingNpcName,
                                        turnError = turnError,
                                        distressAlertVisible = distressAlertVisible,
                                        showRelationshipHints = showHints,
                                        playingMessageId = playingMessageId,
                                        loadingAudioMessageId = loadingAudioMessageId,
                                        customSuggestions = customSuggestions,
                                        isLoadingSuggestions = isLoadingSuggestions,
                                        onBack = {
                                            chatVm.stopAudio()
                                            navController.popBackStack()
                                        },
                                        onSendTurn = { text, choiceId ->
                                            chatVm.sendTurn(text, choiceId, languagePref)
                                        },
                                        onContinueScene = {
                                            chatVm.continueScene(languagePref)
                                        },
                                        onRetryTurn = { chatVm.retryLastTurn(languagePref) },
                                        onDismissError = chatVm::dismissError,
                                        onDismissDistress = chatVm::dismissDistressAlert,
                                        onToggleHints = { enabled ->
                                            kahaaniVm.updatePreferences(showRelationshipHints = enabled)
                                        },
                                        onReplay = chatVm::replayStory,
                                        onReport = { reason, details ->
                                            val s = (sessionState as? UiState.Success)?.data
                                            kahaaniVm.submitReport(
                                                targetType = "message",
                                                storyId = s?.storyId.orEmpty(),
                                                storyTitle = s?.storyTitle.orEmpty(),
                                                reason = reason,
                                                details = details,
                                            )
                                        },
                                        onToggleListen = chatVm::toggleListen,
                                        onDeleteMessage = chatVm::deleteMessage,
                                        onRefreshSuggestions = {
                                            chatVm.refreshSuggestions(languagePref)
                                        },
                                    )
                                }
                            }
                        }
                    }

                    // Floating Centered Pill Bottom Navigation Bar (Matches Photos 1 & 3)
                    if (isTopLevel && !useNavRail) {
                        FloatingPillNavigationBar(
                            tabs = TOP_LEVEL_TABS,
                            currentRoute = currentRoute,
                            onSelectTab = navigateTopLevel,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(horizontal = 28.dp, vertical = 12.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingPillNavigationBar(
    tabs: List<TopLevelTab>,
    currentRoute: String?,
    onSelectTab: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth().widthIn(max = 360.dp),
        shape = RoundedCornerShape(36.dp),
        color = KahaaniTheme.colors.floatingNavBg.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
        shadowElevation = 12.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                val selected = currentRoute == tab.route
                val tint = when {
                    tab.isAccentGold -> KahaaniTheme.colors.goldCoin
                    selected -> Color.White
                    else -> Color(0xFF8C8E96)
                }
                val labelColor = if (selected) Color.White else Color(0xFF8C8E96)

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectTab(tab.route) }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag(tab.testTag),
                ) {
                    Icon(
                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = tab.label,
                        tint = tint,
                        modifier = Modifier.size(23.dp),
                    )
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                        color = labelColor,
                    )
                }
            }
        }
    }
}
