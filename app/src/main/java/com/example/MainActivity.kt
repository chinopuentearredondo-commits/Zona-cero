package com.example

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.game.GameViewModel
import com.example.game.model.ActiveOverlay
import com.example.game.model.GameMode
import com.example.game.update.GitHubUpdateChecker
import com.example.ui.components.AudioSettingsOverlay
import com.example.ui.components.BottomControlsOverlay
import com.example.ui.components.DialogueCard
import com.example.ui.components.GeigerOverlay
import com.example.ui.components.LootContainerOverlay
import com.example.ui.components.PlayerStatsOverlay
import com.example.ui.components.SurvivalBackpackOverlay
import com.example.ui.components.TacticalTopHud
import com.example.ui.components.WaterPurifierOverlay
import com.example.ui.components.World2DCanvas
import com.example.ui.components.WorldMapOverlay
import com.example.ui.screens.TitleScreen
import com.example.ui.theme.GeigerGreen
import com.example.ui.theme.GeigerRed
import com.example.ui.theme.TacticalBg
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TacticalText
import com.example.ui.theme.TacticalTextMuted
import com.example.ui.theme.ZonaCeroTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        enableImmersiveFullscreen()
        setContent {
            ZonaCeroTheme {
                ZonaCeroApp()
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            enableImmersiveFullscreen()
        }
    }

    private fun enableImmersiveFullscreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}

@Composable
private fun ZonaCeroApp(viewModel: GameViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Pause wind/battle music & SFX when the app moves to background
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> viewModel.onAppPause()
                Lifecycle.Event.ON_RESUME -> viewModel.onAppResume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Proper back navigation for modals, 2D cutaway interiors, and sub-screens
    BackHandler(enabled = state.mode != GameMode.TITLE || state.activeOverlay != ActiveOverlay.NONE) {
        when {
            state.dialogueQueue.isNotEmpty() -> viewModel.advanceDialogue()
            state.activeOverlay != ActiveOverlay.NONE -> viewModel.closeOverlay()
            state.mode == GameMode.PLAYING_INTERIOR -> viewModel.exitInterior()
            else -> viewModel.returnToTitle()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(TacticalBg)) {
        when (state.mode) {
            GameMode.TITLE -> TitleScreen(
                hasSavedGame = state.hasSavedGame,
                onNewGame = viewModel::startNewGame,
                onContinue = viewModel::continueSavedGame,
                onOpenSettings = { viewModel.openOverlay(ActiveOverlay.SETTINGS) },
            )

            GameMode.PLAYING_2D, GameMode.PLAYING_INTERIOR -> {
                // Unified 2D pixel-art world + embedded cutaway 2-room interior with smooth auto-zoom
                World2DCanvas(
                    state = state,
                    worldGrid = viewModel.worldGrid,
                    onTapWorld = viewModel::triggerContextualAction,
                )

                // Top horizontal HUD (Portrait->Stats + Radiation meter + vitals + zoom + / - + circular minimap radar)
                TacticalTopHud(
                    state = state,
                    worldGrid = viewModel.worldGrid,
                    onToggleSound = viewModel::toggleSound,
                    onOpenSettings = { viewModel.openOverlay(ActiveOverlay.SETTINGS) },
                    onReturnTitle = viewModel::returnToTitle,
                    onOpenMap = { viewModel.openOverlay(ActiveOverlay.MAP) },
                    onOpenGeiger = { viewModel.openOverlay(ActiveOverlay.GEIGER) },
                    onOpenStats = { viewModel.openOverlay(ActiveOverlay.PLAYER_STATS) },
                    onZoomIn = viewModel::zoomIn2D,
                    onZoomOut = viewModel::zoomOut2D,
                    modifier = Modifier.align(Alignment.TopCenter),
                )

                // Bottom horizontal controls (Circular joystick, Max card, 1-6 hotbar, action buttons) OR dialogue
                if (state.dialogueQueue.isNotEmpty()) {
                    DialogueCard(
                        line = state.dialogueQueue.first(),
                        onNext = viewModel::advanceDialogue,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 14.dp),
                    )
                } else {
                    BottomControlsOverlay(
                        state = state,
                        onMoveInput = viewModel::setMoveInput,
                        onActionClick = viewModel::triggerContextualAction,
                        onOpenOverlay = viewModel::openOverlay,
                        onToggleFlashlight = viewModel::toggleFlashlight,
                        onToggleSprint = viewModel::toggleSprint,
                        onHotbarClick = viewModel::useOrEquipItem,
                        onExitInterior = viewModel::exitInterior,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }

                // Modal Overlays
                when (state.activeOverlay) {
                    ActiveOverlay.GEIGER -> GeigerOverlay(
                        state = state,
                        onDismiss = viewModel::closeOverlay,
                    )
                    ActiveOverlay.WATER_PURIFIER -> WaterPurifierOverlay(
                        state = state,
                        onFillBottle = viewModel::fillEmptyBottle,
                        onPurifyPortable = viewModel::purifyWithPortableFilter,
                        onPurifyTablet = viewModel::purifyWithTablet,
                        onRefillCanteen = viewModel::refillMilitaryCanteen,
                        onDismiss = viewModel::closeOverlay,
                    )
                    ActiveOverlay.INVENTORY -> SurvivalBackpackOverlay(
                        state = state,
                        onUseOrEquip = viewModel::useOrEquipItem,
                        onDrop = viewModel::dropItem,
                        onDismiss = viewModel::closeOverlay,
                    )
                    ActiveOverlay.MAP -> WorldMapOverlay(
                        state = state,
                        worldGrid = viewModel.worldGrid,
                        onDismiss = viewModel::closeOverlay,
                    )
                    ActiveOverlay.LOOT_CONTAINER -> LootContainerOverlay(
                        state = state,
                        onTakeItem = viewModel::takeLootItem,
                        onTakeAll = viewModel::takeAllLoot,
                        onDismiss = viewModel::closeOverlay,
                    )
                    ActiveOverlay.PLAYER_STATS -> PlayerStatsOverlay(
                        state = state,
                        onOpenInventory = { viewModel.openOverlay(ActiveOverlay.INVENTORY) },
                        onDismiss = viewModel::closeOverlay,
                    )
                    ActiveOverlay.SETTINGS -> Unit // Rendered globally below so it works from Title too
                    ActiveOverlay.NONE -> Unit
                }
            }

            GameMode.GAME_OVER -> {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color(0xDD101417)).padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        color = TacticalSurface,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 380.dp)
                            .border(1.5.dp, GeigerRed, RoundedCornerShape(14.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text("CAÍSTE EN LA ZONA", style = MaterialTheme.typography.headlineMedium, color = GeigerRed)
                            Text(
                                "La radiación o las heridas fueron demasiado fuertes. Recuerda protegerte antes de entrar en la Zona Roja.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TacticalTextMuted,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(4.dp))
                            Button(
                                onClick = viewModel::startNewGame,
                                colors = ButtonDefaults.buttonColors(containerColor = GeigerGreen, contentColor = TacticalBg),
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("retry_game_button"),
                            ) {
                                Text("Reintentar", fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = viewModel::returnToTitle,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF28343D), contentColor = TacticalText),
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                            ) {
                                Text("Menú principal")
                            }
                        }
                    }
                }
            }
        }

        // Global audio & updates settings modal (accessible from TitleScreen and in-game HUD)
        if (state.activeOverlay == ActiveOverlay.SETTINGS) {
            AudioSettingsOverlay(
                settings = state.audioSettings,
                updateState = updateState,
                onUpdateSettings = viewModel::updateAudioSettings,
                onResetDefaults = viewModel::resetAudioSettings,
                onPreviewSfx = viewModel::previewSfx,
                onPreviewGeiger = viewModel::previewGeiger,
                onCheckUpdate = viewModel::checkForUpdates,
                onOpenDownloadUrl = { rawUrl ->
                    val safe = GitHubUpdateChecker.safeGitHubUrl(rawUrl)
                    if (safe != null) {
                        runCatching {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safe)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        }
                    }
                },
                onDismiss = viewModel::closeOverlay,
            )
        }
    }
}
