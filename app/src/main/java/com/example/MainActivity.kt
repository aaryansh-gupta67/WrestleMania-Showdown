package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.configureAppCheck
import com.example.auth.attemptAutoSignIn
import com.example.auth.signOut
import com.example.data.CareerRepository
import com.example.game.ScreenRoute
import com.example.game.WrestlingViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.MatchScreen
import com.example.ui.screens.MenuScreen
import com.example.ui.theme.WrestleManiaShowdownTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check with launch intent before any UI or ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            WrestleManiaShowdownTheme {
                AppContent()
            }
        }
    }
}

@Composable
private fun AppContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isCheckingAutoSignIn by remember { mutableStateOf(Firebase.auth.currentUser == null) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                isCheckingAutoSignIn = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                    isCheckingAutoSignIn = false
                },
                onUnauthenticated = {
                    isCheckingAutoSignIn = false
                },
            )
        } else {
            isCheckingAutoSignIn = false
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            isCheckingAutoSignIn = isCheckingAutoSignIn,
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
                isCheckingAutoSignIn = false
            },
        )
    } else {
        val uid = user.uid
        val displayName = user.displayName?.trim()?.takeIf { it.isNotEmpty() }
            ?: user.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
            ?: "Contender"
        val email = user.email

        key(uid) {
            AuthenticatedShowdownShell(
                uid = uid,
                displayName = displayName,
                email = email,
                onSignOut = {
                    signOut(
                        credentialManager = credentialManager,
                        scope = scope,
                    )
                },
            )
        }
    }
}

@Composable
private fun AuthenticatedShowdownShell(
    uid: String,
    displayName: String,
    email: String?,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val vm: WrestlingViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                WrestlingViewModel(
                    currentUserId = uid,
                    displayName = displayName,
                    careerRepository = CareerRepository(context.applicationContext),
                )
            }
        },
    )
    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val profileState by vm.careerProfileState.collectAsStateWithLifecycle()
    val matchesState by vm.recentMatchesState.collectAsStateWithLifecycle()
    val dualDbStats by vm.dualDbStats.collectAsStateWithLifecycle()
    val matchFilter by vm.matchFilter.collectAsStateWithLifecycle()

    Crossfade(
        targetState = uiState.screen,
        animationSpec = tween(durationMillis = 220),
        label = "screen_transition",
    ) { route ->
        when (route) {
            ScreenRoute.MENU -> MenuScreen(
                userDisplayName = displayName,
                userEmail = email,
                profileState = profileState,
                matchesState = matchesState,
                dualDbStats = dualDbStats,
                matchFilter = matchFilter,
                selectedPlayer = uiState.selectedPlayer,
                selectedOpponent = uiState.selectedOpponent,
                difficulty = uiState.difficulty,
                scoutState = uiState.scoutState,
                coachMessages = uiState.coachMessages,
                coachReplyState = uiState.coachReplyState,
                coachProvider = uiState.coachProvider,
                onSelectMatchFilter = vm::selectMatchFilter,
                onSyncPendingNow = vm::syncPendingRecordsNow,
                onSelectPlayer = vm::selectPlayer,
                onSelectOpponent = vm::selectOpponent,
                onSelectDifficulty = vm::selectDifficulty,
                onRequestScout = vm::requestMatchupScout,
                onAskCoach = vm::askCornerCoach,
                onSelectCoachProvider = vm::selectCoachProvider,
                onStartMatch = vm::startMatch,
                onSignOut = onSignOut,
            )
            ScreenRoute.MATCH -> MatchScreen(
                uiState = uiState,
                onTickFrame = vm::tickFrame,
                onMoveStick = vm::setVirtualStick,
                onKeyDirection = vm::setKeyDirection,
                onCombatAction = vm::onCombatAction,
                onTogglePause = vm::togglePause,
                onToggleMute = vm::toggleMute,
                onRequestPostMatchAi = vm::requestPostMatchAnalysis,
                onRetryCloudSave = vm::retryCloudMatchSave,
                onRematch = vm::startMatch,
                onBackToMenu = vm::returnToMenu,
            )
        }
    }
}
