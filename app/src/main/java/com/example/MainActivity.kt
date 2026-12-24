package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import com.example.ui.components.AudioSettingsOverlay
import com.example.ui.components.BottomControlsOverlay
import com.example.ui.components.DialogueCard
import com.example.ui.components.GeigerOverlay
import com.example.ui.components.Interior3DCanvas
import com.example.ui.components.LootContainerOverlay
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
        setContent {
            ZonaCeroTheme {
                ZonaCeroApp()
            }
        }
    }
}

@Composable
private fun ZonaCeroApp(viewModel: GameViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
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

    // Proper back navigation for modals, 3D interiors, and sub-screens
    BackHandler(enabled = state.mode != GameMode.TITLE || state.activeOverlay != ActiveOverlay.NONE) {
        when {
            state.dialogueQueue.isNotEmpty() -> viewModel.advanceDialogue()
            state.activeOverlay != ActiveOverlay.NONE -> viewModel.closeOverlay()
            state.mode == GameMode.PLAYING_3D -> viewModel.exitInterior()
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

            GameMode.PLAYING_2D, GameMode.PLAYING_3D -> {
                // Full-bleed game world (2D pixel-art overworld OR decorated 3D first-person room)
                if (state.mode == GameMode.PLAYING_2D) {
                    World2DCanvas(
                        state = state,
                        worldGrid = viewModel.worldGrid,
                        onTapWorld = viewModel::triggerContextualAction,
                    )
                } else {
                    val room = state.interiorRooms[state.currentInteriorId]
                    if (room != null) {
                        Interior3DCanvas(
                            state = state,
                            room = room,
                            onDragTurn = viewModel::addTurnDelta,
                            onTapInteract = viewModel::triggerContextualAction,
                        )
                    }
                }

                // Top horizontal HUD (Radiation meter + vitals + zoom + / - + circular minimap radar)
                TacticalTopHud(
                    state = state,
                    worldGrid = viewModel.worldGrid,
                    onToggleSound = viewModel::toggleSound,
                    onOpenSettings = { viewModel.openOverlay(ActiveOverlay.SETTINGS) },
                    onReturnTitle = viewModel::returnToTitle,
                    onOpenMap = { viewModel.openOverlay(ActiveOverlay.MAP) },
                    onOpenGeiger = { viewModel.openOverlay(ActiveOverlay.GEIGER) },
                    onOpenInventory = { viewModel.openOverlay(ActiveOverlay.INVENTORY) },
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
                        onExit3D = viewModel::exitInterior,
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

        // Global audio settings modal (accessible from TitleScreen and in-game HUD)
        if (state.activeOverlay == ActiveOverlay.SETTINGS) {
            AudioSettingsOverlay(
                settings = state.audioSettings,
                onUpdateSettings = viewModel::updateAudioSettings,
                onResetDefaults = viewModel::resetAudioSettings,
                onPreviewSfx = viewModel::previewSfx,
                onPreviewGeiger = viewModel::previewGeiger,
                onDismiss = viewModel::closeOverlay,
            )
        }
    }
}
