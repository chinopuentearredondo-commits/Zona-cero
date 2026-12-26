package com.example.game

import android.app.Application
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.audio.AudioSettings
import com.example.game.audio.AudioSettingsStore
import com.example.game.audio.FootstepSurface
import com.example.game.audio.SoundEffect
import com.example.game.audio.ZonaCeroAudioEngine
import com.example.game.data.GameSaveRepository
import com.example.game.data.ItemCatalog
import com.example.game.data.SavedGameSnapshot
import com.example.game.data.WorldMapData
import com.example.game.data.toEquipSlotMap
import com.example.game.data.toRawMap
import com.example.game.model.ActiveBuff
import com.example.game.model.ActiveOverlay
import com.example.game.model.BuffType
import com.example.game.model.ConditionType
import com.example.game.model.ContextualAction
import com.example.game.model.DialogueLine
import com.example.game.model.EquipSlot
import com.example.game.model.GameMode
import com.example.game.model.GameUiState
import com.example.game.model.InteriorContainer
import com.example.game.model.InventoryItem
import com.example.game.model.MaxStatus
import com.example.game.model.PortraitType
import com.example.game.model.RegionId
import com.example.game.model.TileType
import com.example.game.update.GitHubUpdateChecker
import com.example.game.update.UpdateCheckState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val saveRepo = GameSaveRepository(application)
    private val audioStore = AudioSettingsStore(application)
    private val audioEngine = ZonaCeroAudioEngine(application)

    val worldGrid: Array<Array<TileType>> = WorldMapData.buildWorldGrid()

    private val _uiState = MutableStateFlow(
        audioStore.load().let { savedAudio ->
            GameUiState(soundEnabled = savedAudio.masterEnabled, audioSettings = savedAudio)
        }
    )
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private val _updateState = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Idle)
    val updateState: StateFlow<UpdateCheckState> = _updateState.asStateFlow()

    // Continuous input vectors from touch controls
    private var moveInputX = 0f
    private var moveInputY = 0f
    private var turnInput = 0f
    private var noticeTimer = 0f
    private var survivalTickAccum = 0f
    private var geigerTickAccum = 0f
    private var autosaveAccum = 0f
    private var footstepAccum = 0f
    private var rainCountdownSec = 85
    private var doorCooldownSec = 0f
    private var lastAnnouncedKeyId: String? = null

    init {
        audioEngine.updateSettings(_uiState.value.audioSettings)
        syncAmbience(_uiState.value)
        viewModelScope.launch {
            saveRepo.saveFlow.collect { saved ->
                _uiState.update { it.copy(hasSavedGame = saved != null) }
            }
        }
        startGameLoop()
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.release()
    }

    fun onAppPause() {
        audioEngine.pause()
    }

    fun onAppResume() {
        audioEngine.resume()
        syncAmbience(_uiState.value)
    }

    fun setMoveInput(x: Float, y: Float) {
        moveInputX = x.coerceIn(-1f, 1f)
        moveInputY = y.coerceIn(-1f, 1f)
    }

    fun setTurnInput(t: Float) {
        turnInput = t.coerceIn(-1f, 1f)
    }

    fun addTurnDelta(deltaRadians: Float) {
        // Legacy no-op kept safe after removing 3D interior mode
    }

    fun checkForUpdates() {
        if (_updateState.value is UpdateCheckState.Checking) return
        _updateState.value = UpdateCheckState.Checking
        viewModelScope.launch {
            _updateState.value = GitHubUpdateChecker.checkForUpdate()
        }
    }

    fun toggleSprint() {
        _uiState.update { it.copy(isSprinting = !it.isSprinting) }
        audioEngine.play(SoundEffect.UI_CLICK, volumeScale = 0.65f)
    }

    fun zoomIn2D() {
        _uiState.update { state ->
            val next = ZOOM_STEPS.firstOrNull { it > state.worldZoom + 0.01f } ?: ZOOM_STEPS.last()
            state.copy(worldZoom = next)
        }
        audioEngine.play(SoundEffect.UI_CLICK, volumeScale = 0.55f, pitchJitter = 0.02f)
    }

    fun zoomOut2D() {
        _uiState.update { state ->
            val prev = ZOOM_STEPS.lastOrNull { it < state.worldZoom - 0.01f } ?: ZOOM_STEPS.first()
            state.copy(worldZoom = prev)
        }
        audioEngine.play(SoundEffect.UI_CLICK, volumeScale = 0.55f, pitchJitter = 0.02f)
    }

    companion object {
        val ZOOM_STEPS = listOf(0.58f, 0.72f, 0.90f, 1.12f, 1.38f)
        val FREE_EQUIP_SLOTS = setOf(EquipSlot.WEAPON, EquipSlot.MASK, EquipSlot.SUIT, EquipSlot.BACKPACK)
    }

    fun toggleSound() {
        val next = _uiState.value.audioSettings.let { it.copy(masterEnabled = !it.masterEnabled) }
        updateAudioSettings(next)
    }

    fun updateAudioSettings(newSettings: AudioSettings) {
        audioStore.save(newSettings)
        audioEngine.updateSettings(newSettings)
        _uiState.update {
            it.copy(
                audioSettings = newSettings,
                soundEnabled = newSettings.masterEnabled,
            )
        }
        syncAmbience(_uiState.value)
    }

    fun resetAudioSettings() {
        updateAudioSettings(AudioSettings())
        audioEngine.play(SoundEffect.UI_CLICK, volumeScale = 0.85f)
    }

    fun previewSfx() {
        audioEngine.play(SoundEffect.LOOT_PICKUP, volumeScale = 0.95f)
    }

    fun previewGeiger() {
        audioEngine.tickGeiger(0.85f)
    }

    fun toggleFlashlight() {
        var clicked = false
        _uiState.update { state ->
            val flUid = state.equipped[EquipSlot.FLASHLIGHT]
            val flItem = state.inventory.find { it.uid == flUid }
            if (flItem == null) {
                showNoticeImmediate("Necesitas equipar una linterna en la mochila.", 0xFFF5A623)
                state
            } else if (flItem.usesRemaining <= 0 && !state.isFlashlightOn) {
                showNoticeImmediate("Sin pilas. Usa Pilas AA para recargar.", 0xFFE5484D)
                state
            } else {
                clicked = true
                state.copy(isFlashlightOn = !state.isFlashlightOn)
            }
        }
        if (clicked) audioEngine.play(SoundEffect.FLASHLIGHT_CLICK)
    }

    fun openOverlay(overlay: ActiveOverlay) {
        _uiState.update { it.copy(activeOverlay = overlay) }
        audioEngine.play(SoundEffect.UI_CLICK, volumeScale = 0.70f)
    }

    fun closeOverlay() {
        _uiState.update {
            it.copy(
                activeOverlay = ActiveOverlay.NONE,
                activeLootContainerId = null,
                activeLootTrunkId = null,
                activeLootItems = emptyList(),
            )
        }
        audioEngine.play(SoundEffect.UI_CLICK, volumeScale = 0.55f)
    }

    fun startNewGame() {
        val stick = WorldMapData.item("palo_madera", uses = 20)
        val bottle = WorldMapData.item("botella_vacia")
        val tuna = WorldMapData.item("atun")
        val bandage = WorldMapData.item("vendaje_gasa")
        val flashlight = WorldMapData.item("linterna_vieja", uses = 100)
        val matches = WorldMapData.item("cerillos", uses = 10)
        val initialInventory = listOf(stick, bottle, tuna, bandage, flashlight, matches)
        val equipped = mapOf(
            EquipSlot.WEAPON to stick.uid,
            EquipSlot.FLASHLIGHT to flashlight.uid,
        )
        val revealed = revealAround(emptySet(), WorldMapData.SPAWN_X.toInt(), WorldMapData.SPAWN_Y.toInt(), radius = 5)
        val initialRooms = WorldMapData.buildInteriors()
        val currentAudio = _uiState.value.audioSettings
        lastAnnouncedKeyId = null
        val state = GameUiState(
            mode = GameMode.PLAYING_2D,
            hasSavedGame = true,
            soundEnabled = currentAudio.masterEnabled,
            audioSettings = currentAudio,
            playerX = WorldMapData.SPAWN_X,
            playerY = WorldMapData.SPAWN_Y,
            maxX = WorldMapData.SPAWN_X - 1.1f,
            maxY = WorldMapData.SPAWN_Y,
            health = 100f,
            food = 85f,
            thirst = 80f,
            energy = 95f,
            radTotalMSv = 0.0f,
            currentRegion = RegionId.PUEBLO,
            inventory = initialInventory,
            equipped = equipped,
            maxSlots = 12,
            revealedCells = revealed,
            hiddenKeys = WorldMapData.initialHiddenKeys(),
            lockables = WorldMapData.initialLockables(),
            interiorRooms = initialRooms,
            tutorialStep = 0,
            missionText = "Entra a la estación de radio (al noroeste) para activar el contador Geiger.",
            dialogueQueue = listOf(
                DialogueLine(
                    speaker = "Tú",
                    text = "La alarma de radiación dejó de sonar... Hay una estación de radio justo arriba. Debo revisarla primero.",
                    portrait = PortraitType.PLAYER,
                ),
            ),
        )
        _uiState.value = recalcDerived(state)
        syncAmbience(_uiState.value)
        audioEngine.play(SoundEffect.UI_CLICK, volumeScale = 0.85f)
        persistSave()
    }

    fun continueSavedGame() {
        viewModelScope.launch {
            val snap = saveRepo.load() ?: run {
                startNewGame()
                return@launch
            }
            val currentAudio = _uiState.value.audioSettings
            val needsMapMigration = snap.mapVersion < WorldMapData.CURRENT_MAP_VERSION
            val px = if (needsMapMigration) WorldMapData.SPAWN_X else snap.playerX.coerceIn(1.5f, WorldMapData.MAP_W - 2f)
            val py = if (needsMapMigration) WorldMapData.SPAWN_Y else snap.playerY.coerceIn(1.5f, WorldMapData.MAP_H - 2f)
            val mx = if (needsMapMigration) WorldMapData.SPAWN_X - 1.1f else snap.maxX.coerceIn(1.5f, WorldMapData.MAP_W - 2f)
            val my = if (needsMapMigration) WorldMapData.SPAWN_Y else snap.maxY.coerceIn(1.5f, WorldMapData.MAP_H - 2f)
            val restored = GameUiState(
                mode = GameMode.PLAYING_2D,
                hasSavedGame = true,
                soundEnabled = currentAudio.masterEnabled,
                audioSettings = currentAudio,
                playerX = px,
                playerY = py,
                health = snap.health,
                food = snap.food,
                thirst = snap.thirst,
                energy = snap.energy,
                radTotalMSv = snap.radTotalMSv,
                currentRegion = if (needsMapMigration) RegionId.PUEBLO else snap.currentRegion,
                isRaining = snap.isRaining,
                conditions = snap.conditions.toSet(),
                buffs = snap.buffs,
                isFlashlightOn = snap.isFlashlightOn,
                maxStatus = snap.maxStatus,
                maxX = mx,
                maxY = my,
                heardPuppyCry = snap.heardPuppyCry,
                tutorialStep = snap.tutorialStep,
                missionText = snap.missionText,
                radioVisited = snap.radioVisited,
                geigerUnlocked = snap.geigerUnlocked,
                keysCount = snap.keysCount,
                ropeUsedLedges = snap.ropeUsedLedges.toSet(),
                inventory = snap.inventory,
                equipped = snap.equipped.toEquipSlotMap(),
                revealedCells = if (needsMapMigration) revealAround(emptySet(), px.toInt(), py.toInt(), 5) else snap.revealedCells.toSet(),
                hiddenKeys = if (needsMapMigration || snap.hiddenKeys.isEmpty()) WorldMapData.initialHiddenKeys() else snap.hiddenKeys,
                lockables = if (needsMapMigration || snap.lockables.isEmpty()) WorldMapData.initialLockables() else snap.lockables,
                interiorRooms = if (needsMapMigration || snap.interiorRooms.isEmpty()) WorldMapData.buildInteriors() else snap.interiorRooms,
                playTimeSec = snap.playTimeSec,
                ratsDefeated = snap.ratsDefeated,
                exploredHouseIds = snap.exploredHouseIds.toSet(),
                itemsLooted = snap.itemsLooted,
                distanceWalked = snap.distanceWalked,
            )
            _uiState.value = recalcDerived(restored)
            if (needsMapMigration) {
                showNoticeImmediate("Mapa ampliado a 56×56: tu equipo y progreso se conservaron.", 0xFF7CFF5A)
                persistSave()
            }
            syncAmbience(_uiState.value)
            audioEngine.play(SoundEffect.UI_CLICK, volumeScale = 0.85f)
        }
    }

    fun returnToTitle() {
        persistSave()
        _uiState.update { it.copy(mode = GameMode.TITLE, activeOverlay = ActiveOverlay.NONE) }
        syncAmbience(_uiState.value)
        audioEngine.play(SoundEffect.UI_CLICK, volumeScale = 0.65f)
    }

    fun advanceDialogue() {
        _uiState.update { state ->
            val rest = if (state.dialogueQueue.isNotEmpty()) state.dialogueQueue.drop(1) else emptyList()
            state.copy(dialogueQueue = rest)
        }
        audioEngine.play(SoundEffect.UI_CLICK, volumeScale = 0.50f)
    }

    private fun startGameLoop() {
        viewModelScope.launch {
            var lastNs = System.nanoTime()
            while (true) {
                delay(33L)
                val nowNs = System.nanoTime()
                val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0.01f, 0.1f)
                lastNs = nowNs

                val current = _uiState.value
                if (current.mode != GameMode.PLAYING_2D && current.mode != GameMode.PLAYING_INTERIOR) continue
                val pausedByModal = current.activeOverlay != ActiveOverlay.NONE || current.dialogueQueue.isNotEmpty()

                if (!pausedByModal) {
                    if (current.mode == GameMode.PLAYING_2D) {
                        stepWorld2D(dt)
                    } else {
                        stepInterior2D(dt)
                    }
                    survivalTickAccum += dt
                    if (survivalTickAccum >= 1f) {
                        survivalTickAccum -= 1f
                        stepSurvivalSecond()
                    }
                }

                // Visual animations decay smoothly
                if (current.attackSwingAnim > 0f || current.flashlightBurstAnim > 0f) {
                    _uiState.update {
                        it.copy(
                            attackSwingAnim = (it.attackSwingAnim - dt * 3.5f).coerceAtLeast(0f),
                            flashlightBurstAnim = (it.flashlightBurstAnim - dt * 1.8f).coerceAtLeast(0f),
                        )
                    }
                }

                // Notice toast decay
                if (noticeTimer > 0f) {
                    noticeTimer -= dt
                    if (noticeTimer <= 0f) {
                        _uiState.update { it.copy(noticeMessage = null) }
                    }
                }

                // Geiger click pulse frequency proportional to live µSv/h
                val s = _uiState.value
                syncAmbience(s)
                if (s.geigerUnlocked && s.currentRadMicroSv > 0.25f) {
                    val rate = (0.35f + s.currentRadMicroSv * 0.28f).coerceAtMost(4.5f)
                    geigerTickAccum += dt * rate
                    if (geigerTickAccum >= 1f) {
                        geigerTickAccum = 0f
                        audioEngine.tickGeiger((s.currentRadMicroSv / 10f).coerceIn(0.1f, 1f))
                    }
                }

                // Auto-save periodically every 15s
                autosaveAccum += dt
                if (autosaveAccum >= 15f) {
                    autosaveAccum = 0f
                    persistSave()
                }
            }
        }
    }

    private fun stepWorld2D(dt: Float) {
        _uiState.update { state ->
            if (doorCooldownSec > 0f) doorCooldownSec = (doorCooldownSec - dt).coerceAtLeast(0f)
            val speedBoost = if (state.hasBuff(BuffType.STIM_SPEED)) 1.45f else 1f
            val sprintMod = if (state.isSprinting) 1.5f else 1f
            val energyMod = when {
                state.hasBuff(BuffType.ENERGY_BOOST) -> 1.18f
                state.hasBuff(BuffType.ENERGY_CRASH) -> 0.72f
                else -> 1f
            }
            val limpMod = if (ConditionType.LIMPING in state.conditions && !state.hasBuff(BuffType.PAINKILLER)) 0.68f else 1f
            val tx = state.playerX.toInt().coerceIn(0, WorldMapData.MAP_W - 1)
            val ty = state.playerY.toInt().coerceIn(0, WorldMapData.MAP_H - 1)
            val onMud = worldGrid[ty][tx] == TileType.MUD
            val hasBoots = state.hasEquippedItem("botas_trabajo")
            val mudMod = if (onMud && !hasBoots) 0.58f else 1f
            val speed = 4.1f * speedBoost * sprintMod * energyMod * limpMod * mudMod

            val moving = abs(moveInputX) > 0.1f || abs(moveInputY) > 0.1f
            var nx = state.playerX
            var ny = state.playerY
            var fx = state.playerFacingX
            var fy = state.playerFacingY

            if (moving) {
                val len = hypot(moveInputX, moveInputY).coerceAtLeast(1f)
                val dx = (moveInputX / len) * speed * dt
                val dy = (moveInputY / len) * speed * dt
                fx = moveInputX / len
                fy = moveInputY / len
                val tryX = state.playerX + dx
                if (isWalkable2D(tryX, state.playerY, state)) nx = tryX
                val tryY = state.playerY + dy
                if (isWalkable2D(nx, tryY, state)) ny = tryY
            }

            val cellX = floor(nx).toInt().coerceIn(0, WorldMapData.MAP_W - 1)
            val cellY = floor(ny).toInt().coerceIn(0, WorldMapData.MAP_H - 1)
            val region = WorldMapData.regionAt(cellX, cellY)
            val hasCompass = state.hasEquippedItem("brujula")
            val revealRadius = if (hasCompass) 5 else 4
            val revealed = revealAround(state.revealedCells, cellX, cellY, revealRadius)

            // Smoothly follow player with Max
            var mx = state.maxX
            var my = state.maxY
            var maxAlert: String? = null
            var foundKeyPos: Pair<Int, Int>? = null
            var foundKeyLabel: String? = null
            var foundKeyDist = 0
            var foundKeyDir = ""
            if (state.maxStatus == MaxStatus.FOLLOWING) {
                val desiredX = nx - fx * 0.9f
                val desiredY = ny - fy * 0.5f + 0.35f
                val distMax = hypot(desiredX - mx, desiredY - my)
                if (distMax > 0.25f) {
                    val followSpeed = (distMax * 3.8f).coerceAtMost(5.2f)
                    mx += ((desiredX - mx) / distMax) * followSpeed * dt
                    my += ((desiredY - my) / distMax) * followSpeed * dt
                }
                // Max upgraded key-finder ability (10-tile sniff radius + cardinal direction + distance!)
                val nearKey = state.hiddenKeys
                    .filter { !it.found }
                    .map { it to hypot(it.worldX + 0.5f - nx, it.worldY + 0.5f - ny) }
                    .filter { (_, d) -> d <= 10.5f }
                    .minByOrNull { (_, d) -> d }
                if (nearKey != null) {
                    val (spot, distTiles) = nearKey
                    val distM = distTiles.toInt().coerceAtLeast(1)
                    val dir = cardinalDirection(spot.worldX + 0.5f - nx, spot.worldY + 0.5f - ny)
                    maxAlert = "¡Max halló llave! ${distM}m $dir (${spot.kind})"
                    if (lastAnnouncedKeyId != spot.id) {
                        lastAnnouncedKeyId = spot.id
                        showNoticeImmediate("¡Max olfatea ${spot.keyLabel}! ${distM}m al $dir bajo ${spot.kind}.", 0xFFFFD447)
                        audioEngine.play(SoundEffect.MAX_BARK, volumeScale = 0.72f)
                    }
                    foundKeyPos = spot.worldX to spot.worldY
                    foundKeyLabel = spot.keyLabel
                    foundKeyDist = distM
                    foundKeyDir = dir
                } else {
                    lastAnnouncedKeyId = null
                    if (region == RegionId.ZONA_ROJA) {
                        maxAlert = "Max gruñe: ¡radiación extrema!"
                    }
                }
            }

            // Story trigger: Hearing puppy crying near Max's house door
            var heardCry = state.heardPuppyCry
            var dialogue = state.dialogueQueue
            var mission = state.missionText
            var step = state.tutorialStep
            var maxStat = state.maxStatus
            if (!heardCry && hypot(nx - WorldMapData.MAX_HOUSE_DOOR_X, ny - WorldMapData.MAX_HOUSE_DOOR_Y) < 3.8f) {
                heardCry = true
                maxStat = MaxStatus.IN_DANGER
                if (step < 4) step = 4
                mission = "Entra a la casa donde llora el perrito."
                dialogue = dialogue + DialogueLine(
                    speaker = "Sonido adentro",
                    text = "*¡Giii... giii!* ... Se escucha un perrito llorando dentro de esta casa. ¡Y también unos chillidos extraños!",
                    portrait = PortraitType.MAX,
                )
                audioEngine.play(SoundEffect.MAX_WHIMPER, volumeScale = 0.85f)
            }

            val contextual = computeContextual2D(state.copy(playerX = nx, playerY = ny))
            val hasRadLoot = state.hasEquippedItem("geiger_mejorado") && hasNearbyRadioactiveLoot(nx, ny, state)
            val stepDist = hypot(nx - state.playerX, ny - state.playerY)

            // Surface-aware footsteps while walking/sprinting outdoors
            if (moving && stepDist > 0.001f) {
                val limpSlow = ConditionType.LIMPING in state.conditions && !state.hasBuff(BuffType.PAINKILLER)
                val cadence = when {
                    limpSlow -> 2.0f
                    state.isSprinting -> 3.65f
                    else -> 2.55f
                }
                footstepAccum += dt * cadence
                if (footstepAccum >= 1f) {
                    footstepAccum -= 1f
                    audioEngine.playFootstep(surfaceForTile(worldGrid[cellY][cellX]), state.isSprinting)
                }
            } else {
                footstepAccum = footstepAccum.coerceAtMost(0.75f)
            }

            // Auto-enter open house door smoothly when walking directly into it
            if (doorCooldownSec <= 0f && worldGrid[cellY][cellX] == TileType.DOOR_OPEN) {
                val autoInterior = WorldMapData.unlockedDoorEntrances[cellX to cellY]
                if (autoInterior != null) {
                    val room = state.interiorRooms[autoInterior]
                    if (room != null) {
                        doorCooldownSec = 1.4f
                        moveInputX = 0f
                        moveInputY = 0f
                        turnInput = 0f
                        footstepAccum = 0f
                        audioEngine.play(SoundEffect.DOOR_ENTER)
                        val isMaxIntro = room.isMaxHouse && state.maxStatus != MaxStatus.FOLLOWING && room.rats.isNotEmpty()
                        if (isMaxIntro) {
                            audioEngine.play(SoundEffect.MAX_WHIMPER, volumeScale = 0.80f)
                        }
                        val introDialogue = if (isMaxIntro) {
                            dialogue + DialogueLine(
                                speaker = "Tú",
                                text = "¡Ratas mutadas del tamaño de un gato adulto están rodeando a ese perrito! Debo ahuyentarlas o golpearlas.",
                                portrait = PortraitType.PLAYER,
                            )
                        } else dialogue
                        return@update recalcDerived(
                            state.copy(
                                mode = GameMode.PLAYING_INTERIOR,
                                currentInteriorId = autoInterior,
                                interiorX = room.exitX,
                                interiorY = room.height - 1.15f,
                                playerFacingX = 0f,
                                playerFacingY = -1f,
                                playerX = nx,
                                playerY = ny,
                                currentRegion = region,
                                revealedCells = revealed,
                                maxStatus = maxStat,
                                heardPuppyCry = heardCry,
                                tutorialStep = step,
                                missionText = mission,
                                dialogueQueue = introDialogue,
                                exploredHouseIds = state.exploredHouseIds + autoInterior,
                                distanceWalked = state.distanceWalked + stepDist,
                            )
                        )
                    }
                }
            }

            recalcDerived(
                state.copy(
                    playerX = nx,
                    playerY = ny,
                    playerFacingX = fx,
                    playerFacingY = fy,
                    playerMoving = moving,
                    walkAnimTime = if (moving) state.walkAnimTime + dt * (if (state.isSprinting) 12.5f else 9f) else state.walkAnimTime,
                    currentRegion = region,
                    revealedCells = revealed,
                    maxX = mx,
                    maxY = my,
                    maxAlertText = maxAlert,
                    maxFoundKeyPos = foundKeyPos,
                    maxFoundKeyLabel = foundKeyLabel,
                    maxFoundKeyDist = foundKeyDist,
                    maxFoundKeyDir = foundKeyDir,
                    maxStatus = maxStat,
                    heardPuppyCry = heardCry,
                    tutorialStep = step,
                    missionText = mission,
                    dialogueQueue = dialogue,
                    contextualAction = contextual,
                    hasRadLootNearby = hasRadLoot,
                    distanceWalked = state.distanceWalked + stepDist,
                )
            )
        }
    }

    private fun stepInterior2D(dt: Float) {
        _uiState.update { state ->
            if (doorCooldownSec > 0f) doorCooldownSec = (doorCooldownSec - dt).coerceAtLeast(0f)
            val room = state.interiorRooms[state.currentInteriorId] ?: return@update state
            val moveSpeed = 3.55f
            val moving = abs(moveInputX) > 0.1f || abs(moveInputY) > 0.1f

            var nx = state.interiorX
            var ny = state.interiorY
            var fx = state.playerFacingX
            var fy = state.playerFacingY

            if (moving) {
                val len = hypot(moveInputX, moveInputY).coerceAtLeast(1f)
                fx = moveInputX / len
                fy = moveInputY / len
                val dx = fx * moveSpeed * dt
                val dy = fy * moveSpeed * dt
                val marginX = 0.58f
                val marginTop = 1.05f
                val marginBot = room.height - 0.55f

                // X movement with solid dividing wall between Room 1 & Room 2 (doorway opening lets you walk straight through!)
                val tryX = (nx + dx).coerceIn(marginX, room.width - marginX)
                val inDoorGap = ny in room.doorGapTop..room.doorGapBottom
                val crossesWall = (nx < room.dividerX - 0.30f && tryX >= room.dividerX - 0.30f) ||
                    (nx > room.dividerX + 0.30f && tryX <= room.dividerX + 0.30f) ||
                    (abs(tryX - room.dividerX) < 0.30f)
                if (!crossesWall || inDoorGap) {
                    nx = tryX
                }

                // Y movement bounded by back wall & south exit
                val tryY = (ny + dy).coerceIn(marginTop, marginBot)
                val stillInWallX = abs(nx - room.dividerX) < 0.28f
                val enteringWallSegment = stillInWallX && tryY !in room.doorGapTop..room.doorGapBottom
                if (!enteringWallSegment) {
                    ny = tryY
                }

                if (nx != state.interiorX || ny != state.interiorY) {
                    footstepAccum += dt * 2.5f
                    if (footstepAccum >= 1f) {
                        footstepAccum -= 1f
                        audioEngine.playFootstep(FootstepSurface.WOOD, sprinting = false)
                    }
                }
            } else {
                footstepAccum = footstepAccum.coerceAtMost(0.70f)
            }

            // Auto-exit smoothly when walking down onto the green exit mat at the south doorway
            if (doorCooldownSec <= 0f && abs(nx - room.exitX) < 0.72f && ny >= room.height - 0.65f && moveInputY > 0.25f) {
                doorCooldownSec = 1.4f
                moveInputX = 0f
                moveInputY = 0f
                audioEngine.play(SoundEffect.DOOR_EXIT)
                return@update state.copy(
                    mode = GameMode.PLAYING_2D,
                    currentInteriorId = null,
                    playerX = room.exitWorldX + 0.5f,
                    playerY = room.exitWorldY + 0.65f,
                    activeOverlay = ActiveOverlay.NONE,
                )
            }

            // Slight flashlight battery drain while inside & on
            var inv = state.inventory
            if (state.isFlashlightOn && moving && Random.nextFloat() < 0.03f) {
                val flUid = state.equipped[EquipSlot.FLASHLIGHT]
                if (flUid != null) {
                    inv = inv.map {
                        if (it.uid == flUid && it.usesRemaining > 0) it.copy(usesRemaining = (it.usesRemaining - 1).coerceAtLeast(0)) else it
                    }
                }
            }

            val updatedRats = room.rats.map {
                if (it.hitFlash > 0f) it.copy(hitFlash = (it.hitFlash - dt * 4f).coerceAtLeast(0f)) else it
            }
            val updatedRoom = room.copy(rats = updatedRats)
            val rooms = state.interiorRooms + (room.id to updatedRoom)
            val contextual = computeContextualInterior(state.copy(interiorX = nx, interiorY = ny, interiorRooms = rooms))
            val stepDist = hypot(nx - state.interiorX, ny - state.interiorY)

            state.copy(
                interiorX = nx,
                interiorY = ny,
                playerFacingX = fx,
                playerFacingY = fy,
                playerMoving = moving,
                walkAnimTime = if (moving) state.walkAnimTime + dt * 9f else state.walkAnimTime,
                inventory = inv,
                interiorRooms = rooms,
                contextualAction = contextual,
                distanceWalked = state.distanceWalked + stepDist,
            )
        }
    }

    private fun stepSurvivalSecond() {
        _uiState.update { state ->
            // Weather cycle
            rainCountdownSec -= 1
            var raining = state.isRaining
            var conds = state.conditions.toMutableSet()
            if (rainCountdownSec <= 0) {
                raining = !raining
                rainCountdownSec = if (raining) Random.nextInt(45, 75) else Random.nextInt(70, 110)
                if (raining && state.inventory.any { it.itemId == "cerillos" }) {
                    conds.add(ConditionType.WET_MATCHES)
                    showNoticeImmediate("Empezó a llover. ¡Tus cerillos se mojaron!", 0xFF4FB3FF)
                } else if (!raining) {
                    conds.remove(ConditionType.WET_MATCHES)
                    showNoticeImmediate("Dejó de llover.", 0xFF7CFF5A)
                }
            }

            // Update buffs & trigger energy crash when ENERGY_BOOST finishes
            val nextBuffs = mutableListOf<ActiveBuff>()
            var triggerEnergyCrash = false
            for (b in state.buffs) {
                if (b.remainingSec <= 1) {
                    if (b.type == BuffType.ENERGY_BOOST) triggerEnergyCrash = true
                } else {
                    nextBuffs.add(b.copy(remainingSec = b.remainingSec - 1))
                }
            }
            if (triggerEnergyCrash) {
                nextBuffs.add(ActiveBuff(BuffType.ENERGY_CRASH, 90))
                showNoticeImmediate("Bajón de energía tras la bebida energética.", 0xFFF5A623)
            }

            // Compute radiation rate based on zone + nearby barrels + protection
            val rawRad = computeAmbientRadiation(state)
            val effectiveRad = (rawRad * (1f - state.radProtectionPct / 100f)).coerceAtLeast(0f)
            val nextRadTotal = (state.radTotalMSv + effectiveRad * 0.14f).coerceIn(0f, 999f)

            // Survival drains (gentle for exploration enjoyment)
            val food = (state.food - 0.08f).coerceIn(0f, 100f)
            val thirst = (state.thirst - 0.11f).coerceIn(0f, 100f)
            val energyDrain = if (state.playerMoving) 0.14f else 0.03f
            val energy = (state.energy - energyDrain).coerceIn(0f, 100f)

            var hpDelta = 0f
            val noPain = nextBuffs.any { it.type == BuffType.MORPHINE }
            if (!noPain) {
                if (ConditionType.LIGHT_BLEED in conds) hpDelta -= 0.45f
                if (ConditionType.HEAVY_BLEED in conds) hpDelta -= 1.25f
                if (ConditionType.INFECTION in conds) hpDelta -= 0.35f
                if (nextRadTotal > 180f) hpDelta -= 0.65f
                if (food <= 0f || thirst <= 0f) hpDelta -= 0.35f
            }

            // Walking on mud without work boots can rarely cause minor cut
            if (state.mode == GameMode.PLAYING_2D && state.playerMoving) {
                val tx = state.playerX.toInt().coerceIn(0, WorldMapData.MAP_W - 1)
                val ty = state.playerY.toInt().coerceIn(0, WorldMapData.MAP_H - 1)
                if (worldGrid[ty][tx] == TileType.MUD && !state.hasEquippedItem("botas_trabajo") && Random.nextFloat() < 0.015f) {
                    if (ConditionType.LIGHT_BLEED !in conds) {
                        conds.add(ConditionType.LIGHT_BLEED)
                        showNoticeImmediate("Te cortaste en el lodo. Usa botas de trabajo o vendaje.", 0xFFE5484D)
                    }
                }
            }

            // Cold during rain without chiles
            if (raining && state.mode == GameMode.PLAYING_2D && nextBuffs.none { it.type == BuffType.COLD_RESIST }) {
                conds.add(ConditionType.COLD)
            } else if (!raining || nextBuffs.any { it.type == BuffType.COLD_RESIST }) {
                conds.remove(ConditionType.COLD)
            }

            val nextHp = (state.health + hpDelta).coerceIn(0f, 100f)
            val nextMode = if (nextHp <= 0f) GameMode.GAME_OVER else state.mode

            state.copy(
                health = nextHp,
                food = food,
                thirst = thirst,
                energy = energy,
                radTotalMSv = nextRadTotal,
                currentRadMicroSv = effectiveRad,
                isRaining = raining,
                conditions = conds,
                buffs = nextBuffs,
                mode = nextMode,
                playTimeSec = state.playTimeSec + 1,
            )
        }
    }

    fun triggerContextualAction() {
        val state = _uiState.value
        val action = state.contextualAction ?: return
        when (action.actionType) {
            "OPEN_KEY_SPOT" -> collectHiddenKey(action.targetId)
            "ENTER_DOOR" -> enterInterior(action.targetId)
            "UNLOCK_DOOR_OR_TRUNK" -> unlockDoorOrTrunk(action.targetId)
            "LOOT_TRUNK" -> openTrunkLoot(action.targetId)
            "WATER_SOURCE" -> {
                val safe = action.targetId == "faucet"
                _uiState.update {
                    it.copy(
                        activeOverlay = ActiveOverlay.WATER_PURIFIER,
                        waterSourceLabel = action.label,
                        waterSourceIsSafe = safe,
                    )
                }
                audioEngine.play(SoundEffect.WATER_FILL, volumeScale = 0.45f)
            }
            "LOOT_CAMP" -> lootCampTent(action.worldX, action.worldY)
            "USE_ROPE_LEDGE" -> useRopeOnLedge(action.targetId)
            "EXIT_INTERIOR" -> exitInterior()
            "LOOT_CONTAINER" -> openInteriorContainer(action.targetId)
            "ATTACK_RAT" -> attackNearestRat()
            "SCARE_RATS_LIGHT" -> scareRatsWithFlashlight()
            "INSPECT_COLLAR" -> rescueMaxDialogue()
            "ACTIVATE_RADIO" -> activateRadioStation()
        }
    }

    private fun activateRadioStation() {
        _uiState.update { state ->
            val firstTime = !state.radioVisited
            val nextStep = if (state.tutorialStep < 2) 2 else state.tutorialStep
            val lines = listOf(
                DialogueLine(
                    speaker = "Estación de Radio",
                    text = "Transmisión automática: Zona Segura en el pueblo. Al este y sur: Zona Amarilla. Al sureste: Zona Roja letal sin traje militar.",
                    portrait = PortraitType.RADIO,
                ),
                DialogueLine(
                    speaker = "Estación de Radio",
                    text = "Tomaste el Contador Geiger. Pulsa el botón GEIGER en la pantalla para vigilar los niveles de radiación.",
                    portrait = PortraitType.PLAYER,
                ),
            )
            state.copy(
                radioVisited = true,
                geigerUnlocked = true,
                tutorialStep = nextStep,
                missionText = if (firstTime) "Busca una llave oculta (maceta, piedra o césped) y revisa la casa donde llora un perrito." else state.missionText,
                dialogueQueue = state.dialogueQueue + lines,
                activeOverlay = ActiveOverlay.GEIGER,
            )
        }
        audioEngine.play(SoundEffect.RADIO_STATIC)
        persistSave()
    }

    private fun collectHiddenKey(keySpotId: String) {
        var foundKey = false
        _uiState.update { state ->
            val spot = state.hiddenKeys.find { it.id == keySpotId && !it.found } ?: return@update state
            foundKey = true
            val updatedSpots = state.hiddenKeys.map { if (it.id == keySpotId) it.copy(found = true) else it }
            val newKeyItem = WorldMapData.item("llave_oxidada")
            val nextInv = state.inventory + newKeyItem
            val nextKeys = state.keysCount + 1
            showNoticeImmediate("¡Encontraste ${spot.keyLabel} bajo ${spot.kind}!", 0xFF7CFF5A)
            recalcDerived(
                state.copy(
                    hiddenKeys = updatedSpots,
                    inventory = nextInv,
                    keysCount = nextKeys,
                    tutorialStep = if (state.tutorialStep < 3) 3 else state.tutorialStep,
                    missionText = if (state.maxStatus == MaxStatus.UNFOUND) "Escucha cerca de las casas del pueblo; parece que hay un perrito atrapado." else state.missionText,
                )
            )
        }
        if (foundKey) audioEngine.play(SoundEffect.LOOT_METAL)
        persistSave()
    }

    private fun unlockDoorOrTrunk(id: String) {
        var unlockedNow = false
        var failedLocked = false
        _uiState.update { state ->
            val lockable = state.lockables[id] ?: return@update state
            if (lockable.unlocked) return@update state
            val keyIndex = state.inventory.indexOfFirst { it.itemId == "llave_oxidada" }
            if (keyIndex < 0) {
                failedLocked = true
                showNoticeImmediate("Necesitas una llave oculta (búscala en piedras, césped o macetas).", 0xFFF5A623)
                return@update state
            }
            unlockedNow = true
            val nextInv = state.inventory.toMutableList().apply { removeAt(keyIndex) }
            val updatedLock = lockable.copy(unlocked = true)
            showNoticeImmediate("¡${lockable.label} desbloqueado!", 0xFF7CFF5A)
            recalcDerived(
                state.copy(
                    inventory = nextInv,
                    keysCount = (state.keysCount - 1).coerceAtLeast(0),
                    lockables = state.lockables + (id to updatedLock),
                )
            )
        }
        if (unlockedNow) audioEngine.play(SoundEffect.DOOR_UNLOCK)
        else if (failedLocked) audioEngine.play(SoundEffect.DOOR_LOCKED)
        persistSave()
    }

    private fun openTrunkLoot(id: String) {
        val state = _uiState.value
        val trunk = state.lockables[id] ?: return
        if (trunk.trunkLooted || trunk.trunkLoot.isEmpty()) {
            showNoticeImmediate("El maletero ya está vacío.", 0xFF9EB0BC)
            return
        }
        _uiState.update {
            it.copy(
                activeOverlay = ActiveOverlay.LOOT_CONTAINER,
                activeLootTrunkId = id,
                activeLootContainerId = null,
                activeLootItems = trunk.trunkLoot,
                activeLootTitle = trunk.label,
            )
        }
        audioEngine.play(SoundEffect.CONTAINER_OPEN)
    }

    private fun lootCampTent(wx: Int, wy: Int) {
        val spot = WorldMapData.campLootSpots[wx to wy] ?: return
        var addedCount = 0
        _uiState.update { state ->
            var added = 0
            var used = state.usedSlots
            val nextInv = state.inventory.toMutableList()
            for (loot in spot.second) {
                if (nextInv.none { it.itemId == loot.itemId && it.usesRemaining == loot.usesRemaining } && used < state.maxSlots) {
                    nextInv.add(loot)
                    used++
                    added++
                }
            }
            addedCount = added
            if (added == 0) {
                showNoticeImmediate("Ya saqueaste ${spot.first} o no tienes espacio.", 0xFFF5A623)
                state
            } else {
                showNoticeImmediate("Saqueaste ${spot.first}: +$added objetos.", 0xFF7CFF5A)
                recalcDerived(state.copy(inventory = nextInv, itemsLooted = state.itemsLooted + added))
            }
        }
        if (addedCount > 0) audioEngine.play(SoundEffect.LOOT_PICKUP)
        persistSave()
    }

    private fun useRopeOnLedge(ledgeId: String) {
        var used = false
        _uiState.update { state ->
            val ropeIdx = state.inventory.indexOfFirst { it.itemId == "cuerda" && it.usesRemaining > 0 }
            if (ropeIdx < 0) {
                showNoticeImmediate("Necesitas una Cuerda para bajar/subir este saliente.", 0xFFF5A623)
                return@update state
            }
            used = true
            val nextInv = state.inventory.toMutableList()
            val rope = nextInv[ropeIdx]
            if (rope.usesRemaining <= 1) nextInv.removeAt(ropeIdx)
            else nextInv[ropeIdx] = rope.copy(usesRemaining = rope.usesRemaining - 1)
            showNoticeImmediate("Usaste la cuerda. ¡Ya puedes explorar el campamento de montaña!", 0xFF7CFF5A)
            recalcDerived(state.copy(inventory = nextInv, ropeUsedLedges = state.ropeUsedLedges + ledgeId))
        }
        if (used) audioEngine.play(SoundEffect.ROPE_USE)
        persistSave()
    }

    fun enterInterior(interiorId: String) {
        val room = _uiState.value.interiorRooms[interiorId] ?: return
        moveInputX = 0f
        moveInputY = 0f
        turnInput = 0f
        footstepAccum = 0f
        audioEngine.play(SoundEffect.DOOR_ENTER)
        val isMaxIntro = room.isMaxHouse && _uiState.value.maxStatus != MaxStatus.FOLLOWING && room.rats.isNotEmpty()
        if (isMaxIntro) audioEngine.play(SoundEffect.MAX_WHIMPER, volumeScale = 0.80f)
        _uiState.update { state ->
            val introDialogue = if (isMaxIntro) {
                listOf(
                    DialogueLine(
                        speaker = "Tú",
                        text = "¡Ratas mutadas del tamaño de un gato adulto están rodeando a ese perrito! Debo ahuyentarlas o golpearlas.",
                        portrait = PortraitType.PLAYER,
                    ),
                )
            } else emptyList()
            state.copy(
                mode = GameMode.PLAYING_INTERIOR,
                currentInteriorId = interiorId,
                interiorX = room.exitX,
                interiorY = room.height - 1.15f,
                playerFacingX = 0f,
                playerFacingY = -1f,
                exploredHouseIds = state.exploredHouseIds + interiorId,
                dialogueQueue = state.dialogueQueue + introDialogue,
            )
        }
        syncAmbience(_uiState.value)
    }

    fun exitInterior() {
        doorCooldownSec = 1.6f
        footstepAccum = 0f
        audioEngine.play(SoundEffect.DOOR_EXIT)
        _uiState.update { state ->
            val room = state.interiorRooms[state.currentInteriorId] ?: return@update state
            state.copy(
                mode = GameMode.PLAYING_2D,
                currentInteriorId = null,
                playerX = room.exitWorldX + 0.5f,
                playerY = room.exitWorldY + 0.65f,
                activeOverlay = ActiveOverlay.NONE,
            )
        }
        syncAmbience(_uiState.value)
        persistSave()
    }

    private fun openInteriorContainer(containerId: String) {
        val state = _uiState.value
        val room = state.interiorRooms[state.currentInteriorId] ?: return
        val container = room.containers.find { it.id == containerId } ?: return
        if (container.kind == "radio" && !state.radioVisited) {
            activateRadioStation()
        }
        if (container.looted || container.items.isEmpty()) {
            showNoticeImmediate("Este contenedor ya está vacío.", 0xFF9EB0BC)
            return
        }
        _uiState.update {
            it.copy(
                activeOverlay = ActiveOverlay.LOOT_CONTAINER,
                activeLootContainerId = containerId,
                activeLootTrunkId = null,
                activeLootItems = container.items,
                activeLootTitle = container.label,
            )
        }
        audioEngine.play(SoundEffect.CONTAINER_OPEN)
    }

    fun takeLootItem(itemUid: String) {
        var tookItemId: String? = null
        _uiState.update { state ->
            if (state.usedSlots >= state.maxSlots) {
                showNoticeImmediate("Mochila llena (${state.usedSlots}/${state.maxSlots}). Equipa una mochila más grande o tira algo.", 0xFFE5484D)
                return@update state
            }
            val target = state.activeLootItems.find { it.uid == itemUid } ?: return@update state
            tookItemId = target.itemId
            val remaining = state.activeLootItems.filterNot { it.uid == itemUid }
            val nextInv = state.inventory + target
            val def = ItemCatalog.get(target.itemId)

            var rooms = state.interiorRooms
            var locks = state.lockables
            if (state.activeLootContainerId != null && state.currentInteriorId != null) {
                val room = rooms[state.currentInteriorId]
                if (room != null) {
                    val updContainers = room.containers.map { c ->
                        if (c.id == state.activeLootContainerId) c.copy(items = remaining, looted = remaining.isEmpty()) else c
                    }
                    rooms = rooms + (room.id to room.copy(containers = updContainers))
                }
            } else if (state.activeLootTrunkId != null) {
                val tr = locks[state.activeLootTrunkId]
                if (tr != null) {
                    locks = locks + (tr.id to tr.copy(trunkLoot = remaining, trunkLooted = remaining.isEmpty()))
                }
            }

            showNoticeImmediate("+ ${def.name}", def.rarity.color.toArgb().toLong())
            recalcDerived(
                state.copy(
                    inventory = nextInv,
                    interiorRooms = rooms,
                    lockables = locks,
                    activeLootItems = remaining,
                    activeOverlay = if (remaining.isEmpty()) ActiveOverlay.NONE else state.activeOverlay,
                    itemsLooted = state.itemsLooted + 1,
                )
            )
        }
        tookItemId?.let { id ->
            val metallic = id.contains("llave") || id.contains("lata") || id.contains("atun") ||
                id.contains("cuchillo") || id.contains("navaja") || id.contains("pilas") ||
                id.contains("cantimplora") || id.contains("geiger")
            audioEngine.play(if (metallic) SoundEffect.LOOT_METAL else SoundEffect.LOOT_PICKUP)
        }
        persistSave()
    }

    fun takeAllLoot() {
        var tookCountOut = 0
        _uiState.update { state ->
            val nextInv = state.inventory.toMutableList()
            val leftover = mutableListOf<InventoryItem>()
            var tookCount = 0
            var used = state.usedSlots
            for (item in state.activeLootItems) {
                if (used < state.maxSlots) {
                    nextInv.add(item)
                    used++
                    tookCount++
                } else {
                    leftover.add(item)
                }
            }
            tookCountOut = tookCount
            var rooms = state.interiorRooms
            var locks = state.lockables
            if (state.activeLootContainerId != null && state.currentInteriorId != null) {
                val room = rooms[state.currentInteriorId]
                if (room != null) {
                    val updContainers = room.containers.map { c ->
                        if (c.id == state.activeLootContainerId) c.copy(items = leftover, looted = leftover.isEmpty()) else c
                    }
                    rooms = rooms + (room.id to room.copy(containers = updContainers))
                }
            } else if (state.activeLootTrunkId != null) {
                val tr = locks[state.activeLootTrunkId]
                if (tr != null) {
                    locks = locks + (tr.id to tr.copy(trunkLoot = leftover, trunkLooted = leftover.isEmpty()))
                }
            }
            if (tookCount > 0) showNoticeImmediate("Guardaste $tookCount objetos.", 0xFF7CFF5A)
            else showNoticeImmediate("Mochila llena.", 0xFFE5484D)
            recalcDerived(
                state.copy(
                    inventory = nextInv,
                    interiorRooms = rooms,
                    lockables = locks,
                    activeLootItems = leftover,
                    activeOverlay = if (leftover.isEmpty()) ActiveOverlay.NONE else state.activeOverlay,
                    itemsLooted = state.itemsLooted + tookCount,
                )
            )
        }
        if (tookCountOut > 0) audioEngine.play(SoundEffect.LOOT_PICKUP)
        persistSave()
    }

    fun attackNearestRat() {
        var attacked = false
        var brokeWeapon = false
        _uiState.update { state ->
            val room = state.interiorRooms[state.currentInteriorId] ?: return@update state
            if (room.rats.isEmpty()) return@update state
            attacked = true
            val weaponUid = state.equipped[EquipSlot.WEAPON]
            val weaponItem = state.inventory.find { it.uid == weaponUid }
            val weaponDef = weaponItem?.let { ItemCatalog.get(it.itemId) }
            val dmg = weaponDef?.weaponDamage ?: 1
            val knockback = weaponDef?.weaponKnockback == true

            val nearest = room.rats.minByOrNull { hypot(it.x - state.interiorX, it.y - state.interiorY) } ?: return@update state
            val nextRats = room.rats.mapNotNull { rat ->
                if (rat.id == nearest.id) {
                    val newHp = rat.hp - dmg
                    if (newHp <= 0) null
                    else rat.copy(
                        hp = newHp,
                        hitFlash = 1f,
                        y = if (knockback) (rat.y - 0.55f).coerceAtLeast(1.2f) else rat.y,
                    )
                } else rat
            }

            // Reduce weapon durability
            var nextInv = state.inventory
            var nextEquip = state.equipped
            if (weaponItem != null) {
                if (weaponItem.usesRemaining <= 1) {
                    brokeWeapon = true
                    nextInv = nextInv.filterNot { it.uid == weaponItem.uid }
                    nextEquip = nextEquip - EquipSlot.WEAPON
                    showNoticeImmediate("Se rompió tu ${weaponDef?.name}.", 0xFFE5484D)
                } else {
                    nextInv = nextInv.map {
                        if (it.uid == weaponItem.uid) it.copy(usesRemaining = it.usesRemaining - 1) else it
                    }
                }
            }

            val allCleared = nextRats.isEmpty()
            val defeatedNow = if (nextRats.size < room.rats.size) 1 else 0
            val updatedRoom = room.copy(rats = nextRats)
            showNoticeImmediate(
                if (allCleared) "¡Todas las ratas huyeron! Acércate a revisar el collar del perrito."
                else "Golpeaste a una rata mutada (-$dmg HP).",
                if (allCleared) 0xFF7CFF5A else 0xFFF5A623,
            )
            recalcDerived(
                state.copy(
                    attackSwingAnim = 1f,
                    inventory = nextInv,
                    equipped = nextEquip,
                    interiorRooms = state.interiorRooms + (room.id to updatedRoom),
                    ratsDefeated = state.ratsDefeated + defeatedNow,
                )
            )
        }
        if (attacked) {
            audioEngine.play(SoundEffect.ATTACK_SWING, volumeScale = 0.85f)
            audioEngine.play(SoundEffect.RAT_HIT, volumeScale = 0.95f)
            if (brokeWeapon) audioEngine.play(SoundEffect.WEAPON_BREAK, volumeScale = 0.95f)
        }
        syncAmbience(_uiState.value)
    }

    fun scareRatsWithFlashlight() {
        var scared = false
        _uiState.update { state ->
            val room = state.interiorRooms[state.currentInteriorId] ?: return@update state
            if (!state.hasEquippedItem("linterna_potente")) return@update state
            scared = true
            showNoticeImmediate("¡El haz potente espantó a las ratas mutadas!", 0xFF7CFF5A)
            state.copy(
                flashlightBurstAnim = 1f,
                interiorRooms = state.interiorRooms + (room.id to room.copy(rats = emptyList())),
            )
        }
        if (scared) audioEngine.play(SoundEffect.FLASHLIGHT_BURST)
        syncAmbience(_uiState.value)
    }

    private fun rescueMaxDialogue() {
        _uiState.update { state ->
            state.copy(
                maxStatus = MaxStatus.FOLLOWING,
                maxX = state.playerX + 0.8f,
                maxY = state.playerY + 0.3f,
                tutorialStep = 5,
                missionText = "Explora las 5 regiones junto a Max. Busca equipo para entrar a la Zona Roja.",
                dialogueQueue = state.dialogueQueue + listOf(
                    DialogueLine(
                        speaker = "Tú",
                        text = "A ver tu collar... Max. Así te llamas. Ya estás a salvo, Max. No te voy a dejar solo.",
                        portrait = PortraitType.DUO,
                    ),
                    DialogueLine(
                        speaker = "Max",
                        text = "*¡Guau!* Max mueve la cola y se pega a tu lado. Te ayudará a olfatear llaves ocultas y peligro radiactivo.",
                        portrait = PortraitType.MAX,
                    ),
                ),
            )
        }
        audioEngine.play(SoundEffect.MAX_BARK, volumeScale = 0.95f)
        persistSave()
    }

    // ==================== WATER & PURIFIER ====================
    fun fillEmptyBottle() {
        var filled = false
        _uiState.update { state ->
            val emptyIdx = state.inventory.indexOfFirst { it.itemId == "botella_vacia" }
            if (emptyIdx < 0) {
                showNoticeImmediate("No tienes botellas vacías en la mochila.", 0xFFF5A623)
                return@update state
            }
            filled = true
            val nextInv = state.inventory.toMutableList()
            val resultId = if (state.waterSourceIsSafe) "agua_purificada" else "agua_contaminada"
            nextInv[emptyIdx] = WorldMapData.item(resultId)
            showNoticeImmediate(
                if (state.waterSourceIsSafe) "Llenaste 1 Botella con agua purificada."
                else "Llenaste 1 Botella con agua contaminada. ¡Purifícala antes de beber!",
                if (state.waterSourceIsSafe) 0xFF4FB3FF else 0xFFF5A623,
            )
            recalcDerived(state.copy(inventory = nextInv))
        }
        if (filled) audioEngine.play(SoundEffect.WATER_FILL)
        persistSave()
    }

    fun purifyWithPortableFilter() {
        var purified = false
        _uiState.update { state ->
            val filterIdx = state.inventory.indexOfFirst { it.itemId == "purificador_portatil" && it.usesRemaining > 0 }
            if (filterIdx < 0) {
                showNoticeImmediate("Necesitas el Purificador de Agua Portátil (granjas, campamentos o tiendas).", 0xFFF5A623)
                return@update state
            }
            val bottleIdx = state.inventory.indexOfFirst { it.itemId == "botella_vacia" || it.itemId == "agua_contaminada" }
            if (bottleIdx < 0) {
                showNoticeImmediate("Necesitas una Botella Vacía o Agua Contaminada.", 0xFFF5A623)
                return@update state
            }
            purified = true
            val nextInv = state.inventory.toMutableList()
            nextInv[bottleIdx] = WorldMapData.item("agua_purificada")
            val filter = nextInv[filterIdx]
            val left = filter.usesRemaining - 1
            if (left <= 0) {
                nextInv.removeAt(filterIdx)
                showNoticeImmediate("Purificaste 1 botella. ¡Se agotó el filtro del purificador!", 0xFFF5A623)
            } else {
                nextInv[filterIdx] = filter.copy(usesRemaining = left)
                showNoticeImmediate("¡Agua purificada! Filtro restante: $left/5 usos.", 0xFF4FB3FF)
            }
            recalcDerived(state.copy(inventory = nextInv))
        }
        if (purified) audioEngine.play(SoundEffect.WATER_PURIFY)
        persistSave()
    }

    fun purifyWithTablet() {
        var fizzed = false
        _uiState.update { state ->
            val tabIdx = state.inventory.indexOfFirst { it.itemId == "tabletas_purificadoras" && it.usesRemaining > 0 }
            if (tabIdx < 0) {
                showNoticeImmediate("No tienes Tabletas Purificadoras.", 0xFFF5A623)
                return@update state
            }
            val dirtyIdx = state.inventory.indexOfFirst { it.itemId == "agua_contaminada" || it.itemId == "botella_vacia" }
            if (dirtyIdx < 0) {
                showNoticeImmediate("No hay agua para purificar.", 0xFFF5A623)
                return@update state
            }
            fizzed = true
            val nextInv = state.inventory.toMutableList()
            nextInv[dirtyIdx] = WorldMapData.item("agua_purificada")
            val tab = nextInv[tabIdx]
            if (tab.usesRemaining <= 1) nextInv.removeAt(tabIdx)
            else nextInv[tabIdx] = tab.copy(usesRemaining = tab.usesRemaining - 1)
            showNoticeImmediate("Tableta aplicada: ¡1 Agua Purificada lista!", 0xFF4FB3FF)
            recalcDerived(state.copy(inventory = nextInv))
        }
        if (fizzed) audioEngine.play(SoundEffect.WATER_FIZZ)
        persistSave()
    }

    fun refillMilitaryCanteen() {
        var refilled = false
        _uiState.update { state ->
            val idx = state.inventory.indexOfFirst { it.itemId == "cantimplora_militar" }
            if (idx < 0) {
                showNoticeImmediate("No llevas Cantimplora Militar.", 0xFFF5A623)
                return@update state
            }
            val hasFilter = state.inventory.any { it.itemId == "purificador_portatil" && it.usesRemaining > 0 }
            if (!state.waterSourceIsSafe && !hasFilter) {
                showNoticeImmediate("Usa el Purificador Portátil o una llave de agua para llenar la cantimplora limpia.", 0xFFF5A623)
                return@update state
            }
            refilled = true
            val nextInv = state.inventory.toMutableList()
            nextInv[idx] = nextInv[idx].copy(usesRemaining = 4, waterLevelMl = 2000)
            showNoticeImmediate("Cantimplora militar llena (2.0L agua segura).", 0xFF4FB3FF)
            recalcDerived(state.copy(inventory = nextInv))
        }
        if (refilled) audioEngine.play(SoundEffect.WATER_FILL)
        persistSave()
    }

    // ==================== INVENTORY USE / EQUIP / DROP ====================
    fun useOrEquipItem(uid: String) {
        var playedSfx: SoundEffect? = null
        _uiState.update { state ->
            val idx = state.inventory.indexOfFirst { it.uid == uid }
            if (idx < 0) return@update state
            val inst = state.inventory[idx]
            val def = ItemCatalog.get(inst.itemId)

            // Equipable gear (except canteen which can also be drunk!)
            if (def.equipSlot != null && def.id != "cantimplora_militar") {
                val already = state.equipped[def.equipSlot] == uid
                val nextEquip = if (already) state.equipped - def.equipSlot else state.equipped + (def.equipSlot to uid)
                playedSfx = SoundEffect.EQUIP_GEAR
                showNoticeImmediate(
                    if (already) "Desequipaste ${def.name}." else "Equipaste ${def.name}.",
                    0xFF7CFF5A,
                )
                return@update recalcDerived(state.copy(equipped = nextEquip))
            }

            val nextInv = state.inventory.toMutableList()
            val nextBuffs = state.buffs.toMutableList()
            val nextConds = state.conditions.toMutableSet()
            var nextRevealed = state.revealedCells
            var consume = true

            var foodD = def.foodDelta
            var thirstD = def.thirstDelta
            var energyD = def.energyDelta
            var hpD = def.healthDelta
            var radD = def.radDelta
            var msg = "Usaste ${def.name}."

            // Can opening rule: Navaja or Cuchillo de cocina preserves 100% nutrition!
            if (def.isCanned) {
                val hasOpener = state.inventory.any { ItemCatalog.get(it.itemId).opensCan }
                if (!hasOpener) {
                    foodD *= 0.75f
                    msg = "Abriste ${def.name} sin navaja/cuchillo (-25% comida)."
                } else {
                    msg = "Abriste ${def.name} perfectamente con tu herramienta."
                }
            }

            when (def.id) {
                "botella_vacia" -> {
                    showNoticeImmediate("Acércate a un río, pozo, lago, charco o llave para llenarla.", 0xFF4FB3FF)
                    return@update state
                }
                "llave_oxidada" -> {
                    showNoticeImmediate("Acércate a una casa cerrada o maletero de auto para usarla.", 0xFFF5A623)
                    return@update state
                }
                "cuerda" -> {
                    showNoticeImmediate("Úsala frente a un saliente alto en el Bosque / Montaña.", 0xFFF5A623)
                    return@update state
                }
                "purificador_portatil" -> {
                    showNoticeImmediate("Úsalo junto a pozos, ríos, lagos o charcos.", 0xFF4FB3FF)
                    return@update state
                }
                "bebida_energetica" -> nextBuffs.addOrReplace(BuffType.ENERGY_BOOST, 300)
                "chiles" -> {
                    nextBuffs.addOrReplace(BuffType.COLD_RESIST, 600)
                    nextConds.remove(ConditionType.COLD)
                }
                "yodo" -> nextBuffs.addOrReplace(BuffType.IODINE_RESIST, 900)
                "antibioticos" -> nextConds.remove(ConditionType.INFECTION)
                "analgesicas" -> {
                    nextBuffs.addOrReplace(BuffType.PAINKILLER, 600)
                    nextConds.remove(ConditionType.LIMPING)
                }
                "vendaje_gasa", "botiquin_normal" -> nextConds.remove(ConditionType.LIGHT_BLEED)
                "vendaje_compresivo" -> {
                    nextConds.remove(ConditionType.HEAVY_BLEED)
                    nextConds.remove(ConditionType.LIGHT_BLEED)
                }
                "morfina" -> nextBuffs.addOrReplace(BuffType.MORPHINE, 180)
                "autoinyector" -> nextBuffs.addOrReplace(BuffType.STIM_SPEED, 600)
                "botiquin_militar" -> {
                    nextConds.remove(ConditionType.LIGHT_BLEED)
                    nextConds.remove(ConditionType.HEAVY_BLEED)
                    nextConds.remove(ConditionType.INFECTION)
                    nextConds.remove(ConditionType.MINOR_FRACTURE)
                    nextConds.remove(ConditionType.LIMPING)
                }
                "cerillos" -> {
                    if (state.isRaining && state.mode == GameMode.PLAYING_2D) {
                        nextConds.add(ConditionType.WET_MATCHES)
                        showNoticeImmediate("Los cerillos están mojados por la lluvia. Busca refugio.", 0xFF4FB3FF)
                        return@update state.copy(conditions = nextConds)
                    } else {
                        nextConds.remove(ConditionType.COLD)
                        msg = "Encendiste una fogata cálida. (${inst.usesRemaining - 1} cerillos restantes)"
                        consume = false
                        val left = inst.usesRemaining - 1
                        if (left <= 0) nextInv.removeAt(idx) else nextInv[idx] = inst.copy(usesRemaining = left)
                    }
                }
                "pilas_aa" -> {
                    val flUid = state.equipped[EquipSlot.FLASHLIGHT]
                        ?: state.inventory.firstOrNull { ItemCatalog.get(it.itemId).equipSlot == EquipSlot.FLASHLIGHT }?.uid
                    if (flUid == null) {
                        showNoticeImmediate("Necesitas tener una linterna para recargar.", 0xFFF5A623)
                        return@update state
                    }
                    val fIdx = nextInv.indexOfFirst { it.uid == flUid }
                    if (fIdx >= 0) nextInv[fIdx] = nextInv[fIdx].copy(usesRemaining = 100)
                    msg = "Linterna recargada al 100%."
                }
                "cantimplora_militar" -> {
                    if (inst.usesRemaining <= 0) {
                        showNoticeImmediate("Cantimplora vacía. Rellénala en agua segura o con el purificador.", 0xFF4FB3FF)
                        return@update state
                    }
                    consume = false
                    nextInv[idx] = inst.copy(usesRemaining = inst.usesRemaining - 1, waterLevelMl = (inst.waterLevelMl - 500).coerceAtLeast(0))
                    thirstD = 45f
                    radD = -5f
                    msg = "Bebiste 500ml de la cantimplora (${(inst.usesRemaining - 1) * 500}ml restantes)."
                }
                "mapa_viejo" -> {
                    val targetRegion = RegionId.entries.firstOrNull { !isRegionMostlyRevealed(it, state.revealedCells) }
                        ?: state.currentRegion
                    nextRevealed = revealRegion(state.revealedCells, targetRegion)
                    msg = "¡Mapa viejo reveló ${targetRegion.displayName}!"
                }
                "agua_purificada" -> {
                    // Turn into empty bottle so player can reuse it!
                    consume = false
                    nextInv[idx] = WorldMapData.item("botella_vacia")
                    msg = "Bebiste Agua Purificada (-5 rad). Conservaste la botella vacía."
                }
                "agua_contaminada" -> {
                    consume = false
                    nextInv[idx] = WorldMapData.item("botella_vacia")
                    msg = "Bebiste agua contaminada (+12 rad). Conservaste la botella vacía."
                }
                "tabletas_purificadoras" -> {
                    val dirtyIdx = nextInv.indexOfFirst { it.itemId == "agua_contaminada" }
                    if (dirtyIdx >= 0) {
                        nextInv[dirtyIdx] = WorldMapData.item("agua_purificada")
                        msg = "Purificaste una botella de agua contaminada."
                    } else {
                        msg = "Tomaste media tableta preventiva (-15 rad)."
                    }
                    consume = false
                    val left = inst.usesRemaining - 1
                    if (left <= 0) nextInv.removeAt(idx) else nextInv[idx] = inst.copy(usesRemaining = left)
                }
            }

            if (consume) nextInv.removeAt(idx)
            playedSfx = when (def.id) {
                "agua_purificada", "agua_contaminada", "cantimplora_militar", "bebida_energetica" -> SoundEffect.USE_DRINK
                "tabletas_purificadoras" -> SoundEffect.WATER_FIZZ
                "cerillos" -> SoundEffect.MATCH_STRIKE
                "pilas_aa" -> SoundEffect.EQUIP_GEAR
                "mapa_viejo" -> SoundEffect.LOOT_PICKUP
                "vendaje_gasa", "vendaje_compresivo", "botiquin_normal", "botiquin_militar",
                "analgesicas", "antibioticos", "yodo", "morfina", "autoinyector" -> SoundEffect.USE_MED
                else -> if (foodD > 0f) SoundEffect.USE_EAT else SoundEffect.LOOT_PICKUP
            }
            showNoticeImmediate(msg, 0xFF7CFF5A)
            recalcDerived(
                state.copy(
                    inventory = nextInv,
                    buffs = nextBuffs,
                    conditions = nextConds,
                    revealedCells = nextRevealed,
                    health = (state.health + hpD).coerceIn(1f, 100f),
                    food = (state.food + foodD).coerceIn(0f, 100f),
                    thirst = (state.thirst + thirstD).coerceIn(0f, 100f),
                    energy = (state.energy + energyD).coerceIn(0f, 100f),
                    radTotalMSv = (state.radTotalMSv + radD).coerceIn(0f, 999f),
                )
            )
        }
        playedSfx?.let { audioEngine.play(it) }
        persistSave()
    }

    fun dropItem(uid: String) {
        _uiState.update { state ->
            val nextInv = state.inventory.filterNot { it.uid == uid }
            val nextEquip = state.equipped.filterValues { it != uid }
            showNoticeImmediate("Descartaste el objeto.", 0xFF9EB0BC)
            recalcDerived(state.copy(inventory = nextInv, equipped = nextEquip))
        }
        audioEngine.play(SoundEffect.DROP_ITEM)
        persistSave()
    }

    private fun syncAmbience(state: GameUiState) {
        val room = state.interiorRooms[state.currentInteriorId]
        val inCombat = state.mode == GameMode.PLAYING_INTERIOR && room != null && room.rats.isNotEmpty()
        audioEngine.updateAmbience(
            mode = state.mode,
            region = state.currentRegion,
            isRaining = state.isRaining,
            inCombat = inCombat,
        )
    }

    private fun surfaceForTile(tile: TileType): FootstepSurface = when (tile) {
        TileType.ASPHALT -> FootstepSurface.ASPHALT
        TileType.WATER_PUDDLE -> FootstepSurface.PUDDLE
        TileType.GRASS, TileType.TALL_GRASS -> FootstepSurface.GRASS
        TileType.DOOR_OPEN -> FootstepSurface.WOOD
        else -> FootstepSurface.DIRT
    }

    // ==================== HELPERS ====================
    private fun isWalkable2D(x: Float, y: Float, state: GameUiState): Boolean {
        val tx = floor(x).toInt()
        val ty = floor(y).toInt()
        if (tx !in 0 until WorldMapData.MAP_W || ty !in 0 until WorldMapData.MAP_H) return false
        val tile = worldGrid[ty][tx]
        if (tile == TileType.LEDGE_ROPE && WorldMapData.ROPE_LEDGE_ID in state.ropeUsedLedges) return true
        return tile.walkable
    }

    private fun computeContextual2D(state: GameUiState): ContextualAction? {
        val px = state.playerX
        val py = state.playerY
        val ptx = floor(px).toInt()
        val pty = floor(py).toInt()

        // 1. Check nearby hidden key spots
        for (spot in state.hiddenKeys) {
            if (!spot.found && hypot(spot.worldX + 0.5f - px, spot.worldY + 0.5f - py) < 2.25f) {
                return ContextualAction("Buscar en ${spot.kind}", "key", "OPEN_KEY_SPOT", spot.id, spot.worldX, spot.worldY)
            }
        }

        // 2. Check adjacent tiles (generous 2-tile range for effortless door/car entry!)
        for (dy in -2..2) {
            for (dx in -2..2) {
                val tx = ptx + dx
                val ty = pty + dy
                if (tx !in 0 until WorldMapData.MAP_W || ty !in 0 until WorldMapData.MAP_H) continue
                val dist = hypot(tx + 0.5f - px, ty + 0.5f - py)
                if (dist > 2.35f) continue
                val tile = worldGrid[ty][tx]

                if (tile == TileType.DOOR_OPEN) {
                    val intId = WorldMapData.unlockedDoorEntrances[tx to ty]
                    if (intId != null) {
                        val title = state.interiorRooms[intId]?.title ?: "Entrar"
                        return ContextualAction("Lootear: $title", "door", "ENTER_DOOR", intId, tx, ty)
                    }
                }
                if (tile == TileType.DOOR_LOCKED) {
                    val lock = state.lockables.values.find { it.worldX == tx && it.worldY == ty }
                    if (lock != null) {
                        return if (lock.unlocked && lock.interiorId != null) {
                            ContextualAction("Entrar: ${lock.label}", "door", "ENTER_DOOR", lock.interiorId, tx, ty)
                        } else {
                            ContextualAction("Abrir con llave", "lock", "UNLOCK_DOOR_OR_TRUNK", lock.id, tx, ty)
                        }
                    }
                }
                if (tile == TileType.CAR_TRUNK || tile == TileType.CAR_BODY) {
                    val wreck = WorldMapData.vehicleWreckAt(tx, ty)
                    val lock = if (wreck != null) {
                        state.lockables[wreck.lockableId]
                    } else {
                        state.lockables.values.find { it.worldX == tx && it.worldY == ty }
                    }
                    if (lock != null) {
                        return if (!lock.unlocked) {
                            ContextualAction("Abrir ${lock.label}", "lock", "UNLOCK_DOOR_OR_TRUNK", lock.id, lock.worldX, lock.worldY)
                        } else if (!lock.trunkLooted) {
                            ContextualAction("Registrar ${lock.label}", "loot", "LOOT_TRUNK", lock.id, lock.worldX, lock.worldY)
                        } else null
                    }
                }
                if (tile == TileType.CAMP_TENT) {
                    return ContextualAction("Revisar campamento", "loot", "LOOT_CAMP", "", tx, ty)
                }
                if (tile == TileType.LEDGE_ROPE && WorldMapData.ROPE_LEDGE_ID !in state.ropeUsedLedges) {
                    return ContextualAction("Usar cuerda", "rope", "USE_ROPE_LEDGE", WorldMapData.ROPE_LEDGE_ID, tx, ty)
                }
                if (tile.isWater) {
                    val label = when (tile) {
                        TileType.WATER_FAUCET -> "Llave de agua"
                        TileType.WATER_WELL -> "Pozo de agua"
                        TileType.WATER_LAKE -> "Lago del bosque"
                        TileType.WATER_RIVER -> "Río"
                        else -> "Charco"
                    }
                    val id = if (tile == TileType.WATER_FAUCET) "faucet" else "wild"
                    return ContextualAction("Agua: $label", "water", "WATER_SOURCE", id, tx, ty)
                }
            }
        }
        return null
    }

    private fun computeContextualInterior(state: GameUiState): ContextualAction? {
        val room = state.interiorRooms[state.currentInteriorId] ?: return null

        // Rats blocking Max rescue!
        if (room.rats.isNotEmpty()) {
            val nearRat = room.rats.minByOrNull { hypot(it.x - state.interiorX, it.y - state.interiorY) }
            if (nearRat != null && hypot(nearRat.x - state.interiorX, nearRat.y - state.interiorY) < 3.6f) {
                return if (state.hasEquippedItem("linterna_potente")) {
                    ContextualAction("Espantar ratas (Luz)", "light", "SCARE_RATS_LIGHT", nearRat.id)
                } else {
                    ContextualAction("Golpear rata", "weapon", "ATTACK_RAT", nearRat.id)
                }
            }
        }

        // Max collar inspection once rats are gone!
        if (room.isMaxHouse && room.rats.isEmpty() && state.maxStatus != MaxStatus.FOLLOWING) {
            if (hypot(7.5f - state.interiorX, 2.6f - state.interiorY) < 2.8f) {
                return ContextualAction("Ver collar de Max", "dog", "INSPECT_COLLAR")
            }
        }

        // Nearby loot containers
        val nearContainer = room.containers
            .filter { !it.looted || (it.kind == "radio" && !state.radioVisited) }
            .minByOrNull { hypot(it.x - state.interiorX, it.y - state.interiorY) }
        if (nearContainer != null && hypot(nearContainer.x - state.interiorX, nearContainer.y - state.interiorY) < 2.25f) {
            return if (nearContainer.kind == "radio" && !state.radioVisited) {
                ContextualAction("Encender radio / Geiger", "radio", "ACTIVATE_RADIO", nearContainer.id)
            } else {
                ContextualAction("Lootear: ${nearContainer.label}", "loot", "LOOT_CONTAINER", nearContainer.id)
            }
        }

        // Exit door at south edge
        if (hypot(room.exitX - state.interiorX, room.exitY - state.interiorY) < 1.35f) {
            return ContextualAction("Salir afuera", "exit", "EXIT_INTERIOR")
        }
        return null
    }

    private fun computeAmbientRadiation(state: GameUiState): Float {
        var rad = state.currentRegion.zone.baseRadMicroSv
        val px = state.playerX
        val py = state.playerY
        // Check radiation barrels nearby
        for (dy in -3..3) {
            for (dx in -3..3) {
                val tx = floor(px).toInt() + dx
                val ty = floor(py).toInt() + dy
                if (tx in 0 until WorldMapData.MAP_W && ty in 0 until WorldMapData.MAP_H) {
                    if (worldGrid[ty][tx] == TileType.BARREL_RAD) {
                        val d = hypot(tx + 0.5f - px, ty + 0.5f - py).coerceAtLeast(0.8f)
                        rad += (3.8f / (d * d)).coerceAtMost(4.5f)
                    }
                }
            }
        }
        return rad
    }

    private fun hasNearbyRadioactiveLoot(px: Float, py: Float, state: GameUiState): Boolean {
        for (dy in -6..6) {
            for (dx in -6..6) {
                val tx = floor(px).toInt() + dx
                val ty = floor(py).toInt() + dy
                if (tx in 0 until WorldMapData.MAP_W && ty in 0 until WorldMapData.MAP_H) {
                    if (worldGrid[ty][tx] == TileType.BARREL_RAD) return true
                }
            }
        }
        return false
    }

    private fun recalcDerived(state: GameUiState): GameUiState {
        val backpackBonus = state.equipped[EquipSlot.BACKPACK]
            ?.let { uid -> state.inventory.find { it.uid == uid } }
            ?.let { ItemCatalog.get(it.itemId).extraSlots } ?: 0
        val maskProt = state.equipped[EquipSlot.MASK]
            ?.let { uid -> state.inventory.find { it.uid == uid } }
            ?.let { ItemCatalog.get(it.itemId).radProtectionPct } ?: 0
        val suitProt = state.equipped[EquipSlot.SUIT]
            ?.let { uid -> state.inventory.find { it.uid == uid } }
            ?.let { ItemCatalog.get(it.itemId).radProtectionPct } ?: 0
        val iodineProt = if (state.buffs.any { it.type == BuffType.IODINE_RESIST }) 35 else 0
        val totalProt = (maskProt + suitProt + iodineProt).coerceIn(0, 95)
        // Only WEAPON, MASK, SUIT, and BACKPACK free backpack space when equipped!
        val freeEquippedUids = state.equipped
            .filterKeys { it in FREE_EQUIP_SLOTS }
            .values
            .toSet()
        val usedSlots = state.inventory.count { it.uid !in freeEquippedUids }
        return state.copy(
            maxSlots = state.baseSlots + backpackBonus,
            usedSlots = usedSlots,
            radProtectionPct = totalProt,
            keysCount = state.inventory.count { it.itemId == "llave_oxidada" },
        )
    }

    private fun cardinalDirection(dx: Float, dy: Float): String {
        val deg = ((Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble())) + 360.0) % 360.0)
        return when {
            deg < 22.5 || deg >= 337.5 -> "E"
            deg < 67.5 -> "SE"
            deg < 112.5 -> "S"
            deg < 157.5 -> "SO"
            deg < 202.5 -> "O"
            deg < 247.5 -> "NO"
            deg < 292.5 -> "N"
            else -> "NE"
        }
    }

    private fun revealAround(existing: Set<Int>, cx: Int, cy: Int, radius: Int): Set<Int> {
        val out = existing.toMutableSet()
        for (dy in -radius..radius) {
            for (dx in -radius..radius) {
                val nx = cx + dx
                val ny = cy + dy
                if (nx in 0 until WorldMapData.MAP_W && ny in 0 until WorldMapData.MAP_H && dx * dx + dy * dy <= radius * radius) {
                    out.add(WorldMapData.cellKey(nx, ny))
                }
            }
        }
        return out
    }

    private fun revealRegion(existing: Set<Int>, region: RegionId): Set<Int> {
        val out = existing.toMutableSet()
        for (y in 0 until WorldMapData.MAP_H) {
            for (x in 0 until WorldMapData.MAP_W) {
                if (WorldMapData.regionAt(x, y) == region) out.add(WorldMapData.cellKey(x, y))
            }
        }
        return out
    }

    private fun isRegionMostlyRevealed(region: RegionId, revealed: Set<Int>): Boolean {
        var total = 0
        var seen = 0
        for (y in 0 until WorldMapData.MAP_H) {
            for (x in 0 until WorldMapData.MAP_W) {
                if (WorldMapData.regionAt(x, y) == region) {
                    total++
                    if (WorldMapData.cellKey(x, y) in revealed) seen++
                }
            }
        }
        return total > 0 && seen.toFloat() / total > 0.7f
    }

    private fun showNoticeImmediate(text: String, colorHex: Long) {
        noticeTimer = 3.2f
        _uiState.update { it.copy(noticeMessage = text, noticeColorHex = colorHex) }
    }

    private fun persistSave() {
        val s = _uiState.value
        if (s.mode == GameMode.TITLE) return
        viewModelScope.launch {
            saveRepo.save(
                SavedGameSnapshot(
                    playerX = s.playerX,
                    playerY = s.playerY,
                    health = s.health,
                    food = s.food,
                    thirst = s.thirst,
                    energy = s.energy,
                    radTotalMSv = s.radTotalMSv,
                    currentRegion = s.currentRegion,
                    isRaining = s.isRaining,
                    conditions = s.conditions.toList(),
                    buffs = s.buffs,
                    isFlashlightOn = s.isFlashlightOn,
                    maxStatus = s.maxStatus,
                    maxX = s.maxX,
                    maxY = s.maxY,
                    heardPuppyCry = s.heardPuppyCry,
                    tutorialStep = s.tutorialStep,
                    missionText = s.missionText,
                    radioVisited = s.radioVisited,
                    geigerUnlocked = s.geigerUnlocked,
                    keysCount = s.keysCount,
                    ropeUsedLedges = s.ropeUsedLedges.toList(),
                    inventory = s.inventory,
                    equipped = s.equipped.toRawMap(),
                    revealedCells = s.revealedCells.toList(),
                    hiddenKeys = s.hiddenKeys,
                    lockables = s.lockables,
                    interiorRooms = s.interiorRooms,
                    mapVersion = WorldMapData.CURRENT_MAP_VERSION,
                    playTimeSec = s.playTimeSec,
                    ratsDefeated = s.ratsDefeated,
                    exploredHouseIds = s.exploredHouseIds.toList(),
                    itemsLooted = s.itemsLooted,
                    distanceWalked = s.distanceWalked,
                )
            )
        }
    }

    private fun GameUiState.hasBuff(type: BuffType): Boolean = buffs.any { it.type == type }
    private fun GameUiState.hasEquippedItem(itemId: String): Boolean =
        equipped.values.any { uid -> inventory.find { it.uid == uid }?.itemId == itemId }

    private fun MutableList<ActiveBuff>.addOrReplace(type: BuffType, sec: Int) {
        removeAll { it.type == type }
        add(ActiveBuff(type, sec))
    }
}
