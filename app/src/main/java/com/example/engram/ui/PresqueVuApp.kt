package com.example.engram.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.engram.model.NodeType
import com.example.engram.navigation.Screen
import com.example.engram.navigation.bottomNavigationItems
import com.example.engram.ui.components.AddMemoryDialog
import com.example.engram.ui.components.AuthRequiredDialog
import com.example.engram.ui.components.PalaceRoomFormDialog
import com.example.engram.ui.screens.AuthScreen
import com.example.engram.ui.screens.ChallengeScreen
import com.example.engram.ui.screens.ConstantDetailScreen
import com.example.engram.ui.screens.ConstantsVaultScreen
import com.example.engram.ui.screens.DashboardScreen
import com.example.engram.ui.screens.DiscoverScreen
import com.example.engram.ui.screens.LexiconDetailScreen
import com.example.engram.ui.screens.LexiconScreen
import com.example.engram.ui.screens.PalaceDetailScreen
import com.example.engram.ui.screens.PalacesScreen
import com.example.engram.ui.screens.ProfileScreen
import com.example.engram.ui.screens.ProgressHistoryScreen
import com.example.engram.viewmodel.AuthViewModel
import com.example.engram.viewmodel.PresqueVuViewModel

/**
 * Main application composable for Presque Vu.
 * Configures the MVVM Navigation architecture:
 * - Scaffold with Material 3 NavigationBar, SnackbarHost (with Undo), and 12-route NavHost.
 * - Collects Room-backed and Auth/Sync StateFlow state reactively via [collectAsStateWithLifecycle].
 * - Enforces Guest vs Authenticated role-based feature protection.
 */
@Composable
fun PresqueVuApp(
    viewModel: PresqueVuViewModel,
    authViewModel: AuthViewModel = remember { AuthViewModel() },
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val authState by authViewModel.uiState.collectAsStateWithLifecycle()

    // Display palace/CRUD feedback messages (including one-tap Undo on deletions)
    val feedbackMessage = uiState.feedbackMessage
    LaunchedEffect(feedbackMessage?.id) {
        if (feedbackMessage != null) {
            val result = snackbarHostState.showSnackbar(
                message = feedbackMessage.message,
                actionLabel = feedbackMessage.actionLabel,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed && feedbackMessage.actionLabel == "Undo") {
                viewModel.undoLastDelete()
            }
            viewModel.clearFeedbackMessage()
        }
    }

    // Display auth, profile, sync & WorkManager feedback messages
    val authFeedbackMessage = authState.feedbackMessage
    LaunchedEffect(authFeedbackMessage?.id) {
        if (authFeedbackMessage != null) {
            snackbarHostState.showSnackbar(
                message = authFeedbackMessage.message,
                duration = SnackbarDuration.Short
            )
            authViewModel.clearFeedbackMessage()
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    // Modal Create/Edit Dialog states (survive screen rotation via rememberSaveable)
    var isNodeDialogOpen by rememberSaveable { mutableStateOf(false) }
    var initialDialogTab by rememberSaveable { mutableIntStateOf(0) }
    var editingConstantId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingLexiconId by rememberSaveable { mutableStateOf<String?>(null) }

    var isPalaceDialogOpen by rememberSaveable { mutableStateOf(false) }
    var editingPalaceRoomId by rememberSaveable { mutableStateOf<String?>(null) }

    // Role-protection dialog state when a Guest attempts an Authenticated-only feature
    var authGateTitle by rememberSaveable { mutableStateOf<String?>(null) }
    var authGateReason by rememberSaveable { mutableStateOf<String?>(null) }

    val showBottomBar = currentRoute in listOf(
        Screen.Dashboard.route,
        Screen.ConstantsVault.route,
        Screen.Lexicon.route,
        Screen.Palaces.route,
        Screen.Discover.route
    )

    fun navigateToTopLevel(route: String) {
        if (currentRoute != route) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            AnimatedVisibility(
                visible = showBottomBar,
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it })
            ) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ) {
                    bottomNavigationItems.forEach { item ->
                        val isSelected = currentRoute == item.route
                        NavigationBarItem(
                            selected = isSelected,
                            onClick = { navigateToTopLevel(item.route) },
                            icon = {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.contentDescription
                                )
                            },
                            label = { Text(item.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Dashboard.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            // 1. DashboardScreen (Home)
            composable(route = Screen.Dashboard.route) {
                DashboardScreen(
                    uiState = uiState,
                    authState = authState,
                    onStartRecallDrill = { isTimedMode ->
                        navController.navigate(Screen.Challenge.createRoute(isTimedMode))
                    },
                    onRefreshSpotlight = { viewModel.refreshSpotlightPhrase() },
                    onNavigateToVault = { navigateToTopLevel(Screen.ConstantsVault.route) },
                    onNavigateToLexicon = { navigateToTopLevel(Screen.Lexicon.route) },
                    onNavigateToPalaces = { navigateToTopLevel(Screen.Palaces.route) },
                    onNavigateToDiscover = { navigateToTopLevel(Screen.Discover.route) },
                    onNavigateToHistory = {
                        navController.navigate(Screen.ProgressHistory.route)
                    },
                    onNavigateToProfile = {
                        navController.navigate(Screen.Profile.route)
                    }
                )
            }

            // 2. ConstantsVaultScreen (List)
            composable(route = Screen.ConstantsVault.route) {
                ConstantsVaultScreen(
                    constants = uiState.filteredConstants,
                    selectedCategory = uiState.selectedConstantCategory,
                    searchQuery = uiState.constantsSearchQuery,
                    onSearchQueryChange = { viewModel.setConstantsSearchQuery(it) },
                    onCategorySelected = { viewModel.setConstantCategoryFilter(it) },
                    onIncrementMastery = { viewModel.incrementConstantMastery(it) },
                    onOpenDetail = { constantId ->
                        navController.navigate(Screen.ConstantDetail.createRoute(constantId))
                    },
                    onEditConstant = { item ->
                        editingConstantId = item.id
                        editingLexiconId = null
                        initialDialogTab = 0
                        isNodeDialogOpen = true
                    },
                    onDeleteConstant = { viewModel.deleteConstant(it) },
                    onOpenAddDialog = {
                        editingConstantId = null
                        editingLexiconId = null
                        initialDialogTab = 0
                        isNodeDialogOpen = true
                    }
                )
            }

            // 3. LexiconScreen (List)
            composable(route = Screen.Lexicon.route) {
                LexiconScreen(
                    lexicon = uiState.filteredLexicon,
                    selectedFilter = uiState.selectedLexiconFilter,
                    searchQuery = uiState.lexiconSearchQuery,
                    onSearchQueryChange = { viewModel.setLexiconSearchQuery(it) },
                    onFilterSelected = { viewModel.setLexiconFilter(it) },
                    onIncrementMastery = { viewModel.incrementLexiconMastery(it) },
                    onOpenDetail = { lexiconId ->
                        navController.navigate(Screen.LexiconDetail.createRoute(lexiconId))
                    },
                    onEditLexicon = { item ->
                        editingLexiconId = item.id
                        editingConstantId = null
                        initialDialogTab = 1
                        isNodeDialogOpen = true
                    },
                    onDeleteLexicon = { viewModel.deleteLexicon(it) },
                    onOpenAddDialog = {
                        editingConstantId = null
                        editingLexiconId = null
                        initialDialogTab = 1
                        isNodeDialogOpen = true
                    },
                    onOpenDiscover = { navigateToTopLevel(Screen.Discover.route) }
                )
            }

            // 4. PalacesScreen (Memory Palaces List — custom creation protected for Authenticated users)
            composable(route = Screen.Palaces.route) {
                PalacesScreen(
                    palaceSummaries = uiState.palaceSummaries,
                    totalSessionsCount = uiState.totalSessionsCount,
                    averageAccuracy = uiState.averageRecallAccuracy,
                    masteredPalacesCount = uiState.masteredPalacesCount,
                    onOpenRoomDetail = { roomId ->
                        navController.navigate(Screen.PalaceDetail.createRoute(roomId))
                    },
                    onOpenCreateRoom = {
                        if (authState.isAuthenticated) {
                            editingPalaceRoomId = null
                            isPalaceDialogOpen = true
                        } else {
                            authGateTitle = "Create Custom Memory Palace Rooms"
                            authGateReason = "Guest users can explore and drill starter Memory Palace rooms offline. Sign in or create an account to build custom Palace Rooms and sync them across devices."
                        }
                    },
                    onEditRoom = { room ->
                        if (authState.isAuthenticated) {
                            editingPalaceRoomId = room.id
                            isPalaceDialogOpen = true
                        } else {
                            authGateTitle = "Customize Memory Palace Rooms"
                            authGateReason = "Sign in to edit Palace Room architecture and back up your spatial loci to the cloud."
                        }
                    },
                    onDeleteRoom = { viewModel.deletePalaceRoom(it) },
                    onOpenProgressHistory = {
                        navController.navigate(Screen.ProgressHistory.route)
                    }
                )
            }

            // 5. DiscoverScreen (Retrofit REST API Quotes Feed + Room Offline Cache)
            composable(route = Screen.Discover.route) {
                DiscoverScreen(
                    discoverState = uiState.discoverQuotesState,
                    searchQuery = uiState.discoverSearchQuery,
                    savedPhrasesNormalized = uiState.savedLexiconPhrasesNormalized,
                    onEnsureLoaded = { viewModel.ensureDiscoverQuotesLoaded() },
                    onRefresh = { viewModel.loadDiscoverQuotes(preserveCacheOnError = true) },
                    onShuffle = { viewModel.shuffleDiscoverQuotes() },
                    onLoadMore = { viewModel.loadMoreDiscoverQuotes() },
                    onSearchQueryChange = { viewModel.setDiscoverSearchQuery(it) },
                    onSaveToLexicon = { viewModel.saveRemoteQuoteToLexicon(it) }
                )
            }

            // 6. ConstantDetailScreen (Detail)
            composable(
                route = Screen.ConstantDetail.route,
                arguments = listOf(navArgument("constantId") { type = NavType.StringType })
            ) { backStackEntry ->
                val constantId = backStackEntry.arguments?.getString("constantId").orEmpty()
                val item = uiState.getConstantById(constantId)
                val assignedRooms = uiState.getRoomsForNode(constantId, NodeType.CONSTANT)

                ConstantDetailScreen(
                    item = item,
                    assignedRooms = assignedRooms,
                    allRooms = uiState.palaceRooms,
                    onNavigateBack = { navController.popBackStack() },
                    onEdit = {
                        editingConstantId = constantId
                        editingLexiconId = null
                        initialDialogTab = 0
                        isNodeDialogOpen = true
                    },
                    onDeleteConfirmed = {
                        viewModel.deleteConstant(constantId)
                        navController.popBackStack()
                    },
                    onIncrementMastery = { viewModel.incrementConstantMastery(constantId) },
                    onRecordRecallResult = { isCorrect ->
                        viewModel.recordConstantRecallResult(constantId, isCorrect)
                    },
                    onToggleRoomMembership = { roomId, assign ->
                        if (assign) {
                            viewModel.assignNodeToRoom(roomId, constantId, NodeType.CONSTANT)
                        } else {
                            viewModel.removeNodeFromRoom(roomId, constantId, NodeType.CONSTANT)
                        }
                    },
                    onOpenPalaceRoom = { roomId ->
                        navController.navigate(Screen.PalaceDetail.createRoute(roomId))
                    }
                )
            }

            // 7. LexiconDetailScreen (Detail)
            composable(
                route = Screen.LexiconDetail.route,
                arguments = listOf(navArgument("lexiconId") { type = NavType.StringType })
            ) { backStackEntry ->
                val lexiconId = backStackEntry.arguments?.getString("lexiconId").orEmpty()
                val item = uiState.getLexiconById(lexiconId)
                val assignedRooms = uiState.getRoomsForNode(lexiconId, NodeType.LEXICON)

                LexiconDetailScreen(
                    item = item,
                    assignedRooms = assignedRooms,
                    allRooms = uiState.palaceRooms,
                    onNavigateBack = { navController.popBackStack() },
                    onEdit = {
                        editingLexiconId = lexiconId
                        editingConstantId = null
                        initialDialogTab = 1
                        isNodeDialogOpen = true
                    },
                    onDeleteConfirmed = {
                        viewModel.deleteLexicon(lexiconId)
                        navController.popBackStack()
                    },
                    onIncrementMastery = { viewModel.incrementLexiconMastery(lexiconId) },
                    onAddPracticeSentence = { sentence ->
                        viewModel.recordLexiconPracticeSentence(lexiconId, sentence)
                    },
                    onToggleRoomMembership = { roomId, assign ->
                        if (assign) {
                            viewModel.assignNodeToRoom(roomId, lexiconId, NodeType.LEXICON)
                        } else {
                            viewModel.removeNodeFromRoom(roomId, lexiconId, NodeType.LEXICON)
                        }
                    },
                    onOpenPalaceRoom = { roomId ->
                        navController.navigate(Screen.PalaceDetail.createRoute(roomId))
                    }
                )
            }

            // 8. PalaceDetailScreen (Mastery Trials protected for Authenticated users)
            composable(
                route = Screen.PalaceDetail.route,
                arguments = listOf(navArgument("roomId") { type = NavType.StringType })
            ) { backStackEntry ->
                val roomId = backStackEntry.arguments?.getString("roomId").orEmpty()
                val summary = uiState.getPalaceSummaryById(roomId)

                PalaceDetailScreen(
                    summary = summary,
                    allConstants = uiState.constants,
                    allLexicon = uiState.lexicon,
                    onNavigateBack = { navController.popBackStack() },
                    onEditRoom = {
                        if (authState.isAuthenticated) {
                            editingPalaceRoomId = roomId
                            isPalaceDialogOpen = true
                        } else {
                            authGateTitle = "Customize Memory Palace Rooms"
                            authGateReason = "Sign in to customize Palace Rooms and synchronize changes to your cloud account."
                        }
                    },
                    onDeleteRoomConfirmed = {
                        viewModel.deletePalaceRoom(roomId)
                        navController.popBackStack()
                    },
                    onStartRoomDrill = { isTimedTrial ->
                        if (isTimedTrial && !authState.isAuthenticated) {
                            authGateTitle = "Official Timed Palace Mastery Trials"
                            authGateReason = "Guest users can run untimed Room Drills and global 15s challenges offline. Sign in to take official Timed Mastery Trials and seal Palace Rooms on your profile."
                        } else {
                            navController.navigate(Screen.Challenge.createRoute(isTimedTrial, roomId))
                        }
                    },
                    onAssignNode = { nodeId, nodeType, cueNote ->
                        viewModel.assignNodeToRoom(roomId, nodeId, nodeType, cueNote)
                    },
                    onUpdateCue = { nodeId, nodeType, cueNote ->
                        viewModel.updateNodeLocusCue(roomId, nodeId, nodeType, cueNote)
                    },
                    onRemoveNode = { nodeId, nodeType ->
                        viewModel.removeNodeFromRoom(roomId, nodeId, nodeType)
                    },
                    onOpenConstantDetail = { constantId ->
                        navController.navigate(Screen.ConstantDetail.createRoute(constantId))
                    },
                    onOpenLexiconDetail = { lexiconId ->
                        navController.navigate(Screen.LexiconDetail.createRoute(lexiconId))
                    }
                )
            }

            // 9. ProgressHistoryScreen (Recall Statistics & History)
            composable(route = Screen.ProgressHistory.route) {
                ProgressHistoryScreen(
                    sessions = uiState.recallSessions,
                    averageAccuracy = uiState.averageRecallAccuracy,
                    bestAccuracy = uiState.bestSessionAccuracy,
                    totalSentencesWritten = uiState.totalPracticeSentencesWritten,
                    masteryDistribution = uiState.masteryDistribution,
                    totalItems = uiState.totalItems,
                    onNavigateBack = { navController.popBackStack() },
                    onStartTimedDrill = {
                        navController.navigate(Screen.Challenge.createRoute(isTimedMode = true))
                    },
                    onDeleteSession = { viewModel.deleteRecallSession(it) },
                    onClearHistory = { viewModel.clearRecallHistory() }
                )
            }

            // 10. ChallengeScreen (Interactive Quiz, 15s Timed Mode & Palace Mastery Trial)
            composable(
                route = Screen.Challenge.route,
                arguments = listOf(
                    navArgument("isTimedMode") {
                        type = NavType.BoolType
                        defaultValue = false
                    },
                    navArgument("roomId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) { backStackEntry ->
                val isTimedMode = backStackEntry.arguments?.getBoolean("isTimedMode") ?: false
                val roomId = backStackEntry.arguments?.getString("roomId")
                val roomSummary = roomId?.let { uiState.getPalaceSummaryById(it) }

                val constantsForDrill = roomSummary?.linkedConstants ?: uiState.constants
                val lexiconForDrill = roomSummary?.linkedLexicon ?: uiState.lexicon

                ChallengeScreen(
                    isTimedMode = isTimedMode,
                    constants = constantsForDrill,
                    lexicon = lexiconForDrill,
                    roomName = roomSummary?.room?.name,
                    onAnswerConstant = { id, isCorrect ->
                        viewModel.recordConstantRecallResult(id, isCorrect)
                    },
                    onRecordLexiconSentence = { id, sentence ->
                        viewModel.recordLexiconPracticeSentence(id, sentence)
                    },
                    onSessionCompleted = { totalCards, correctCount, sentencesWritten, durationSec ->
                        viewModel.recordCompletedSession(
                            isTimedMode = isTimedMode,
                            roomId = roomId,
                            totalCards = totalCards,
                            correctCount = correctCount,
                            sentencesWritten = sentencesWritten,
                            durationSeconds = durationSec
                        )
                    },
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            // 11. ProfileScreen (Remote User Profile, Role Overview, Cloud Sync & WorkManager)
            composable(route = Screen.Profile.route) {
                ProfileScreen(
                    authState = authState,
                    localConstantsCount = uiState.constants.size,
                    localLexiconCount = uiState.lexicon.size,
                    localPalacesCount = uiState.palaceRooms.size,
                    onRefreshProfile = { authViewModel.refreshRemoteProfile(force = true) },
                    onUpdateProfile = { name, bio, lang ->
                        authViewModel.updateRemoteProfile(name, bio, lang)
                    },
                    onSyncNow = { authViewModel.syncLocalToCloud() },
                    onRestoreFromCloud = { authViewModel.restoreFromCloud() },
                    onEnqueueBackgroundSync = { authViewModel.enqueueBackgroundCloudSync() },
                    onEnqueueRecallCheck = { authViewModel.enqueueImmediateRecallReminderCheck() },
                    onToggleAutoSync = { authViewModel.setAutoSyncEnabled(it) },
                    onToggleDailyReminder = { authViewModel.setDailyReminderEnabled(it) },
                    onUpdateServerUrl = { authViewModel.updateServerBaseUrl(it) },
                    onOpenSignIn = { navController.navigate(Screen.Auth.createRoute(startOnSignUp = false)) },
                    onOpenSignUp = { navController.navigate(Screen.Auth.createRoute(startOnSignUp = true)) },
                    onLogout = { authViewModel.logout() },
                    onNotifyFeedback = { authViewModel.emitFeedback(it) },
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            // 12. AuthScreen (Sign In & Sign Up)
            composable(
                route = Screen.Auth.route,
                arguments = listOf(
                    navArgument("startOnSignUp") {
                        type = NavType.BoolType
                        defaultValue = false
                    }
                )
            ) { backStackEntry ->
                val startOnSignUp = backStackEntry.arguments?.getBoolean("startOnSignUp") ?: false
                AuthScreen(
                    authState = authState,
                    initialSignUpMode = startOnSignUp,
                    onSignIn = { email, password -> authViewModel.signIn(email, password) },
                    onSignUp = { email, pass, confirm, name, bio, lang ->
                        authViewModel.signUp(email, pass, confirm, name, bio, lang)
                    },
                    onUpdateServerUrl = { authViewModel.updateServerBaseUrl(it) },
                    onClearError = { authViewModel.clearAuthError() },
                    onAuthCompleted = {
                        authViewModel.consumeAuthCompletedEvent()
                        navController.popBackStack()
                    },
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }
    }

    // Modal Create / Edit Memory Node Dialog (Survives rotation via rememberSaveable)
    if (isNodeDialogOpen) {
        val editingConstant = editingConstantId?.let { uiState.getConstantById(it) }
        val editingLexicon = editingLexiconId?.let { uiState.getLexiconById(it) }

        AddMemoryDialog(
            initialTab = initialDialogTab,
            editingConstant = editingConstant,
            editingLexicon = editingLexicon,
            onDismissRequest = {
                isNodeDialogOpen = false
                editingConstantId = null
                editingLexiconId = null
            },
            onAddConstant = { title, secretValue, category, hint, initialMastery, needsDaily ->
                viewModel.addConstant(title, secretValue, category, hint, initialMastery, needsDaily)
            },
            onUpdateConstant = { id, title, secretValue, category, hint, mastery, needsDaily ->
                viewModel.updateConstant(id, title, secretValue, category, hint, mastery, needsDaily)
            },
            onAddLexicon = { title, phrase, meaning, language, tag, sourceBook, initialMastery, inGoals ->
                viewModel.addLexicon(title, phrase, meaning, language, tag, sourceBook, initialMastery, inGoals)
            },
            onUpdateLexicon = { id, title, phrase, meaning, language, tag, sourceBook, mastery, inGoals ->
                viewModel.updateLexicon(id, title, phrase, meaning, language, tag, sourceBook, mastery, inGoals)
            }
        )
    }

    // Modal Create / Edit Memory Palace Room Dialog
    if (isPalaceDialogOpen) {
        val editingRoom = editingPalaceRoomId?.let { id -> uiState.palaceRooms.find { it.id == id } }

        PalaceRoomFormDialog(
            editingRoom = editingRoom,
            onDismissRequest = {
                isPalaceDialogOpen = false
                editingPalaceRoomId = null
            },
            onSave = { name, locusDesc, iconKey, targetMastery ->
                if (editingRoom != null) {
                    viewModel.updatePalaceRoom(editingRoom.id, name, locusDesc, iconKey, targetMastery)
                } else {
                    viewModel.createPalaceRoom(name, locusDesc, iconKey, targetMastery)
                }
            }
        )
    }

    // Role-Protection Dialog for Guest attempts at Authenticated-Only features
    val gateTitle = authGateTitle
    val gateReason = authGateReason
    if (gateTitle != null && gateReason != null) {
        AuthRequiredDialog(
            featureTitle = gateTitle,
            reason = gateReason,
            onSignInClick = {
                authGateTitle = null
                authGateReason = null
                navController.navigate(Screen.Auth.createRoute(startOnSignUp = false))
            },
            onCreateAccountClick = {
                authGateTitle = null
                authGateReason = null
                navController.navigate(Screen.Auth.createRoute(startOnSignUp = true))
            },
            onDismiss = {
                authGateTitle = null
                authGateReason = null
            }
        )
    }
}
