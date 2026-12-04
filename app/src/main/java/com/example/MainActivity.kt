package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.game.ScreenRoute
import com.example.game.WrestlingViewModel
import com.example.ui.screens.MatchScreen
import com.example.ui.screens.MenuScreen
import com.example.ui.theme.WrestleManiaShowdownTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            WrestleManiaShowdownTheme {
                val vm: WrestlingViewModel = viewModel()
                val uiState by vm.uiState.collectAsStateWithLifecycle()

                Crossfade(
                    targetState = uiState.screen,
                    animationSpec = tween(durationMillis = 220),
                    label = "screen_transition",
                ) { route ->
                    when (route) {
                        ScreenRoute.MENU -> MenuScreen(
                            selectedPlayer = uiState.selectedPlayer,
                            selectedOpponent = uiState.selectedOpponent,
                            difficulty = uiState.difficulty,
                            onSelectPlayer = vm::selectPlayer,
                            onSelectOpponent = vm::selectOpponent,
                            onSelectDifficulty = vm::selectDifficulty,
                            onStartMatch = vm::startMatch,
                        )
                        ScreenRoute.MATCH -> MatchScreen(
                            uiState = uiState,
                            onTickFrame = vm::tickFrame,
                            onMoveStick = vm::setVirtualStick,
                            onKeyDirection = vm::setKeyDirection,
                            onCombatAction = vm::onCombatAction,
                            onTogglePause = vm::togglePause,
                            onToggleMute = vm::toggleMute,
                            onRematch = vm::startMatch,
                            onBackToMenu = vm::returnToMenu,
                        )
                    }
                }
            }
        }
    }
}
