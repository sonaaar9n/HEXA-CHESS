package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.screens.AnalyzeScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.PlayScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ChessGreen
import com.example.ui.theme.ChessGreenContainer
import com.example.ui.theme.ChessLabTheme
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SubtleAsh
import com.example.ui.theme.WarmWhite
import com.example.viewmodel.AppTab
import com.example.viewmodel.ChessViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: ChessViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            ChessLabTheme {
                ChessLabApp(viewModel)
            }
        }
    }
}

@Composable
private fun ChessLabApp(viewModel: ChessViewModel) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val playState by viewModel.playState.collectAsStateWithLifecycle()
    val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
    val savedGames by viewModel.savedGames.collectAsStateWithLifecycle()
    val toastMsg by viewModel.toastMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(toastMsg) {
        val msg = toastMsg
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    // Back button returns from secondary tabs to Play
    BackHandler(enabled = selectedTab != AppTab.PLAY) {
        viewModel.selectTab(AppTab.PLAY)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = CharcoalSurface,
                        tonalElevation = 4.dp,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        AppTab.entries.forEach { tab ->
                            val active = selectedTab == tab
                            NavigationBarItem(
                                selected = active,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, active),
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ChessGreen,
                                    selectedTextColor = ChessGreen,
                                    indicatorColor = ChessGreenContainer,
                                    unselectedIconColor = SubtleAsh,
                                    unselectedTextColor = SubtleAsh
                                ),
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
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
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = CharcoalSurface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        AppTab.entries.forEach { tab ->
                            val active = selectedTab == tab
                            NavigationRailItem(
                                selected = active,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, active),
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ChessGreen,
                                    selectedTextColor = ChessGreen,
                                    indicatorColor = ChessGreenContainer,
                                    unselectedIconColor = SubtleAsh,
                                    unselectedTextColor = SubtleAsh
                                ),
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (selectedTab) {
                        AppTab.PLAY -> PlayScreen(
                            state = playState,
                            settings = settings,
                            onSquareClick = viewModel::onPlaySquareClick,
                            onConfirmPromotion = viewModel::confirmPromotion,
                            onCancelPromotion = viewModel::cancelPromotion,
                            onUndo = viewModel::undoMove,
                            onHint = viewModel::requestHint,
                            onFlip = viewModel::flipBoard,
                            onResign = viewModel::resignGame,
                            onNewGame = { viewModel.startNewGame() },
                            onAnalyzeGame = { viewModel.openCurrentGameInAnalyze(runReviewNow = true) },
                            onDismissGameOver = viewModel::dismissGameOverDialog
                        )

                        AppTab.ANALYZE -> AnalyzeScreen(
                            state = analysisState,
                            settings = settings,
                            onStep = viewModel::stepAnalysis,
                            onJumpToPly = viewModel::setAnalysisPly,
                            onToggleAutoPlay = viewModel::toggleAutoPlay,
                            onFlip = viewModel::toggleAnalysisFlip,
                            onRunReview = viewModel::runFullGameReview,
                            onSyncLiveGame = { viewModel.syncLiveGameToAnalysis(autoReview = false) },
                            onCopyPgn = viewModel::copyCurrentAnalysisPgn,
                            onCopyFen = viewModel::copyCurrentAnalysisFen
                        )

                        AppTab.HISTORY -> HistoryScreen(
                            games = savedGames,
                            onReviewGame = viewModel::loadSavedGameForReview,
                            onCopyPgn = viewModel::copyPgn,
                            onDeleteGame = viewModel::deleteSavedGame
                        )

                        AppTab.SETTINGS -> SettingsScreen(
                            settings = settings,
                            stockfishBinaryDetected = playState.stockfishBinaryDetected,
                            activeEngineName = playState.activeEngineName,
                            onUpdateSettings = viewModel::updateSettings,
                            onStartNewGame = {
                                viewModel.startNewGame()
                                viewModel.selectTab(AppTab.PLAY)
                            }
                        )
                    }
                }
            }
        }
    }
}

private fun tabIcon(tab: AppTab, active: Boolean) = when (tab) {
    AppTab.PLAY -> if (active) Icons.Rounded.SportsEsports else Icons.Outlined.SportsEsports
    AppTab.ANALYZE -> if (active) Icons.Rounded.Analytics else Icons.Outlined.Analytics
    AppTab.HISTORY -> if (active) Icons.Rounded.History else Icons.Outlined.History
    AppTab.SETTINGS -> if (active) Icons.Rounded.Settings else Icons.Outlined.Settings
}
