package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.chess.GameMode
import com.example.chess.PlaySideChoice
import com.example.ui.theme.BoardTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.chessPrefsStore by preferencesDataStore(name = "chesslab_settings")

data class ChessSettings(
    val boardTheme: BoardTheme = BoardTheme.CLASSIC_GREEN,
    val aiLevel: Int = 3,
    val gameMode: GameMode = GameMode.VS_ENGINE,
    val playSide: PlaySideChoice = PlaySideChoice.WHITE,
    val timeControlId: String = "10+0",
    val showCoordinates: Boolean = true,
    val showLegalHints: Boolean = true,
    val showBestMoveArrow: Boolean = true,
    val showEvalMeter: Boolean = true,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val preferStockfishIfAvailable: Boolean = true,
    val analysisTimeMs: Int = 700
)

class UserPreferences(private val context: Context) {
    private object Keys {
        val BOARD_THEME = stringPreferencesKey("board_theme")
        val AI_LEVEL = intPreferencesKey("ai_level")
        val GAME_MODE = stringPreferencesKey("game_mode")
        val PLAY_SIDE = stringPreferencesKey("play_side")
        val TIME_CONTROL = stringPreferencesKey("time_control")
        val SHOW_COORDS = booleanPreferencesKey("show_coords")
        val SHOW_LEGAL = booleanPreferencesKey("show_legal")
        val SHOW_ARROW = booleanPreferencesKey("show_arrow")
        val SHOW_EVAL = booleanPreferencesKey("show_eval")
        val SOUND = booleanPreferencesKey("sound")
        val HAPTICS = booleanPreferencesKey("haptics")
        val PREFER_STOCKFISH = booleanPreferencesKey("prefer_stockfish")
        val ANALYSIS_TIME_MS = intPreferencesKey("analysis_time_ms")
    }

    val settingsFlow: Flow<ChessSettings> = context.chessPrefsStore.data.map { p ->
        val theme = p[Keys.BOARD_THEME]?.let { name ->
            BoardTheme.entries.firstOrNull { it.name == name }
        } ?: BoardTheme.CLASSIC_GREEN
        val mode = p[Keys.GAME_MODE]?.let { name ->
            GameMode.entries.firstOrNull { it.name == name }
        } ?: GameMode.VS_ENGINE
        val side = p[Keys.PLAY_SIDE]?.let { name ->
            PlaySideChoice.entries.firstOrNull { it.name == name }
        } ?: PlaySideChoice.WHITE

        ChessSettings(
            boardTheme = theme,
            aiLevel = (p[Keys.AI_LEVEL] ?: 3).coerceIn(1, 5),
            gameMode = mode,
            playSide = side,
            timeControlId = p[Keys.TIME_CONTROL] ?: "10+0",
            showCoordinates = p[Keys.SHOW_COORDS] ?: true,
            showLegalHints = p[Keys.SHOW_LEGAL] ?: true,
            showBestMoveArrow = p[Keys.SHOW_ARROW] ?: true,
            showEvalMeter = p[Keys.SHOW_EVAL] ?: true,
            soundEnabled = p[Keys.SOUND] ?: true,
            hapticsEnabled = p[Keys.HAPTICS] ?: true,
            preferStockfishIfAvailable = p[Keys.PREFER_STOCKFISH] ?: true,
            analysisTimeMs = (p[Keys.ANALYSIS_TIME_MS] ?: 700).coerceIn(250, 2500)
        )
    }

    suspend fun update(transform: (ChessSettings) -> ChessSettings) {
        context.chessPrefsStore.edit { p ->
            val current = ChessSettings(
                boardTheme = p[Keys.BOARD_THEME]?.let { n -> BoardTheme.entries.firstOrNull { it.name == n } } ?: BoardTheme.CLASSIC_GREEN,
                aiLevel = p[Keys.AI_LEVEL] ?: 3,
                gameMode = p[Keys.GAME_MODE]?.let { n -> GameMode.entries.firstOrNull { it.name == n } } ?: GameMode.VS_ENGINE,
                playSide = p[Keys.PLAY_SIDE]?.let { n -> PlaySideChoice.entries.firstOrNull { it.name == n } } ?: PlaySideChoice.WHITE,
                timeControlId = p[Keys.TIME_CONTROL] ?: "10+0",
                showCoordinates = p[Keys.SHOW_COORDS] ?: true,
                showLegalHints = p[Keys.SHOW_LEGAL] ?: true,
                showBestMoveArrow = p[Keys.SHOW_ARROW] ?: true,
                showEvalMeter = p[Keys.SHOW_EVAL] ?: true,
                soundEnabled = p[Keys.SOUND] ?: true,
                hapticsEnabled = p[Keys.HAPTICS] ?: true,
                preferStockfishIfAvailable = p[Keys.PREFER_STOCKFISH] ?: true,
                analysisTimeMs = p[Keys.ANALYSIS_TIME_MS] ?: 700
            )
            val next = transform(current)
            p[Keys.BOARD_THEME] = next.boardTheme.name
            p[Keys.AI_LEVEL] = next.aiLevel
            p[Keys.GAME_MODE] = next.gameMode.name
            p[Keys.PLAY_SIDE] = next.playSide.name
            p[Keys.TIME_CONTROL] = next.timeControlId
            p[Keys.SHOW_COORDS] = next.showCoordinates
            p[Keys.SHOW_LEGAL] = next.showLegalHints
            p[Keys.SHOW_ARROW] = next.showBestMoveArrow
            p[Keys.SHOW_EVAL] = next.showEvalMeter
            p[Keys.SOUND] = next.soundEnabled
            p[Keys.HAPTICS] = next.hapticsEnabled
            p[Keys.PREFER_STOCKFISH] = next.preferStockfishIfAvailable
            p[Keys.ANALYSIS_TIME_MS] = next.analysisTimeMs
        }
    }
}
