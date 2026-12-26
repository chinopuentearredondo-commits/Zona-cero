package com.example.game.model

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.game.audio.AudioSettings
import com.example.ui.theme.RarityBlue
import com.example.ui.theme.RarityGray
import com.example.ui.theme.RarityGreen
import com.example.ui.theme.RarityPurple
import com.example.ui.theme.RarityWhite
import com.example.ui.theme.ZoneRedColor
import com.example.ui.theme.ZoneSafeColor
import com.example.ui.theme.ZoneYellowColor

enum class Rarity(val label: String, val dot: String, val color: Color, val bgTint: Color) {
    MUY_COMUN("Muy común", "⚪", RarityWhite, Color(0xFF39434B)),
    COMUN("Común", "⚫", RarityGray, Color(0xFF2B343B)),
    POCO_COMUN("Poco común", "🟢", RarityGreen, Color(0xFF1F3824)),
    RARO("Raro", "🔵", RarityBlue, Color(0xFF1A3148)),
    MUY_RARO("Muy raro", "🟣", RarityPurple, Color(0xFF331E42)),
}

enum class ItemCategory(val label: String) {
    COMIDA_AGUA("Comida y Agua"),
    MEDICO("Médico"),
    EXPLORACION("Exploración"),
    ARMAS("Armas"),
    LLAVES("Llaves"),
}

enum class EquipSlot {
    WEAPON,
    MASK,
    SUIT,
    BACKPACK,
    BOOTS,
    FLASHLIGHT,
    GEIGER,
    COMPASS,
    CANTEEN,
}

enum class ZoneType(val label: String, val color: Color, val baseRadMicroSv: Float) {
    SEGURA("Zona Segura", ZoneSafeColor, 0.14f),
    AMARILLA("Zona Amarilla", ZoneYellowColor, 1.85f),
    ROJA("Zona Roja", ZoneRedColor, 9.4f),
}

enum class RegionId(val displayName: String, val zone: ZoneType) {
    PUEBLO("Pueblo inicial", ZoneType.SEGURA),
    CARRETERA("Carretera abandonada", ZoneType.AMARILLA),
    GRANJAS("Granjas", ZoneType.AMARILLA),
    BOSQUE("Bosque / Montaña", ZoneType.AMARILLA),
    ZONA_ROJA("Zona roja", ZoneType.ROJA),
}

enum class TileType(val walkable: Boolean = true, val isWater: Boolean = false) {
    GRASS(true),
    TALL_GRASS(true),
    DIRT_PATH(true),
    ASPHALT(true),
    MUD(true),
    CROP(true),
    TREE(false),
    ROCK(false),
    MOUNTAIN(false),
    LEDGE_ROPE(false),
    WATER_RIVER(false, true),
    WATER_LAKE(false, true),
    WATER_PUDDLE(true, true),
    WATER_WELL(false, true),
    WATER_FAUCET(false, true),
    WALL(false),
    ROOF(false),
    DOOR_OPEN(true),
    DOOR_LOCKED(false),
    CAR_TRUNK(false),
    CAR_BODY(false),
    BARREL_RAD(false),
    FENCE(false),
    POT(false),
    CAMP_TENT(false),
    RADIO_TOWER(false),
    BUS_LEFT(false),
    BUS_RIGHT(false),
    GAS_PUMP(false),
    POWER_POLE(false),
    STUMP(true),
    STALL(false),
    STREET_LIGHT(false),
    BERRY_BUSH(true),
    TRASH_DEBRIS(true),
}

enum class HouseStyle(val displayName: String) {
    RESIDENCIAL("Residencial"),
    RADIO_OFICINA("Oficina / Radio"),
    TIENDA_GASOLINERA("Tienda / Gasolinera"),
    CLINICA_GRANJA("Clínica / Granja"),
    ALMACEN_BUNKER("Almacén / Búnker"),
    COMISARIA("Comisaría"),
    TALLER_MECANICO("Taller mecánico"),
    FARMACIA("Farmacia"),
    CABANA_BOSQUE("Cabaña"),
}

enum class VehicleWreckType(
    val displayName: String,
    @DrawableRes val drawableRes: Int,
    val drawWidthTiles: Float,
    val drawHeightTiles: Float,
) {
    CARRO_OXIDADO("Carro oxidado", R.drawable.veh_carro_oxidado, 2.55f, 1.42f),
    TAXI("Taxi abandonado", R.drawable.veh_taxi, 2.55f, 1.50f),
    FURGONETA("Furgoneta borgoña", R.drawable.veh_furgoneta, 2.65f, 1.94f),
    CAMION_CARGA("Camión de carga", R.drawable.veh_camion_carga, 3.25f, 2.45f),
    TANQUE_MILITAR("Tanque militar", R.drawable.veh_tanque_militar, 3.45f, 2.52f),
    BLINDADO_CALCINADO("Blindado calcinado", R.drawable.veh_blindado_calcinado, 3.10f, 2.18f),
    HELI_MILITAR("Helicóptero militar", R.drawable.veh_heli_militar, 3.85f, 2.85f),
    HELI_CIVIL("Helicóptero de rescate", R.drawable.veh_heli_civil, 3.65f, 2.60f),
}

data class VehicleWreck(
    val id: String,
    val type: VehicleWreckType,
    val anchorX: Int,
    val anchorY: Int,
    val footprintW: Int,
    val footprintH: Int,
    val lockableId: String,
)

enum class GameMode {
    TITLE,
    PLAYING_2D,
    PLAYING_INTERIOR,
    GAME_OVER,
}

enum class ActiveOverlay {
    NONE,
    GEIGER,
    INVENTORY,
    MAP,
    WATER_PURIFIER,
    LOOT_CONTAINER,
    SETTINGS,
    PLAYER_STATS,
}

enum class BuffType(val label: String) {
    ENERGY_BOOST("Energía alta"),
    ENERGY_CRASH("Bajón energía"),
    COLD_RESIST("Resistencia frío"),
    IODINE_RESIST("Yodo antirrad"),
    PAINKILLER("Sin cojera"),
    MORPHINE("Sin dolor"),
    STIM_SPEED("Velocidad +"),
}

enum class ConditionType(val label: String, val severe: Boolean = false) {
    LIGHT_BLEED("Sangrado leve", false),
    HEAVY_BLEED("Hemorragia grave", true),
    INFECTION("Infección", true),
    MINOR_FRACTURE("Fractura leve", true),
    LIMPING("Cojeando", false),
    COLD("Frío", false),
    WET_MATCHES("Cerillos mojados", false),
}

enum class PortraitType {
    PLAYER,
    MAX,
    DUO,
    RADIO,
}

data class DialogueLine(
    val speaker: String,
    val text: String,
    val portrait: PortraitType,
)

data class ItemDefinition(
    val id: String,
    val name: String,
    val category: ItemCategory,
    val rarity: Rarity,
    val description: String,
    val shortEffect: String,
    val spawnHint: String = "",
    @DrawableRes val imageRes: Int? = null,
    val vectorIcon: String = "",
    val maxUses: Int = 1,
    val equipSlot: EquipSlot? = null,
    val foodDelta: Float = 0f,
    val thirstDelta: Float = 0f,
    val energyDelta: Float = 0f,
    val healthDelta: Float = 0f,
    val radDelta: Float = 0f,
    val isCanned: Boolean = false,
    val isRadioactive: Boolean = false,
    val radProtectionPct: Int = 0,
    val extraSlots: Int = 0,
    val weaponDamage: Int = 0,
    val weaponKnockback: Boolean = false,
    val opensCan: Boolean = false,
    val cutsRope: Boolean = false,
    val scaresRats: Boolean = false,
)

data class InventoryItem(
    val uid: String,
    val itemId: String,
    val quantity: Int = 1,
    val usesRemaining: Int = 1,
    val waterLevelMl: Int = 0,
)

data class ActiveBuff(
    val type: BuffType,
    val remainingSec: Int,
)

data class InteriorContainer(
    val id: String,
    val label: String,
    val kind: String, // "shelf", "cabinet", "crate", "medkit", "table", "radio", "faucet"
    val x: Float,
    val y: Float,
    val looted: Boolean = false,
    val items: List<InventoryItem> = emptyList(),
    val isRadioactive: Boolean = false,
)

data class RatEnemy(
    val id: String,
    val x: Float,
    val y: Float,
    val hp: Int,
    val maxHp: Int,
    val scared: Boolean = false,
    val hitFlash: Float = 0f,
)

data class InteriorRoom(
    val id: String,
    val title: String,
    val region: RegionId,
    val width: Int,
    val height: Int,
    val wallColorHex: Long,
    val floorColorHex: Long,
    val exitX: Float,
    val exitY: Float,
    val exitWorldX: Int,
    val exitWorldY: Int,
    val isMaxHouse: Boolean = false,
    val isRadioStation: Boolean = false,
    val containers: List<InteriorContainer>,
    val rats: List<RatEnemy> = emptyList(),
    // 2D cutaway interior layout: 2 connected rooms + 5 distinct styles
    val style: HouseStyle = HouseStyle.RESIDENCIAL,
    val room1Label: String = "Sala principal",
    val room2Label: String = "Habitación",
    val dividerX: Float = 5.0f,
    val doorGapTop: Float = 2.6f,
    val doorGapBottom: Float = 4.3f,
    val floor2ColorHex: Long = 0xFF262320,
    val worldOriginX: Int = 0,
    val worldOriginY: Int = 0,
    val worldFootprintW: Int = 6,
    val worldFootprintH: Int = 4,
)

data class HiddenKeySpot(
    val id: String,
    val worldX: Int,
    val worldY: Int,
    val kind: String, // "piedra", "césped", "maceta", "escombros"
    val found: Boolean = false,
    val keyLabel: String = "Llave oxidada",
    val targetLockableId: String? = null,
)

data class LockedDoorOrTrunk(
    val id: String,
    val worldX: Int,
    val worldY: Int,
    val label: String,
    val isTrunk: Boolean,
    val interiorId: String? = null,
    val unlocked: Boolean = false,
    val trunkLoot: List<InventoryItem> = emptyList(),
    val trunkLooted: Boolean = false,
)

enum class MaxStatus {
    UNFOUND,
    IN_DANGER,
    FOLLOWING,
}

data class ContextualAction(
    val label: String,
    val icon: String,
    val actionType: String,
    val targetId: String = "",
    val worldX: Int = 0,
    val worldY: Int = 0,
    val enabled: Boolean = true,
)

data class GameUiState(
    val mode: GameMode = GameMode.TITLE,
    val hasSavedGame: Boolean = false,
    val activeOverlay: ActiveOverlay = ActiveOverlay.NONE,
    val soundEnabled: Boolean = true,
    val audioSettings: AudioSettings = AudioSettings(),

    // Player stats
    val playerX: Float = 7.5f,
    val playerY: Float = 8.5f,
    val playerFacingX: Float = 0f,
    val playerFacingY: Float = 1f,
    val playerMoving: Boolean = false,
    val isSprinting: Boolean = false,
    val walkAnimTime: Float = 0f,
    val worldZoom: Float = 0.90f,

    val health: Float = 100f,
    val food: Float = 85f,
    val thirst: Float = 80f,
    val energy: Float = 92f,
    val radTotalMSv: Float = 0.0f,
    val currentRadMicroSv: Float = 0.14f,
    val currentRegion: RegionId = RegionId.PUEBLO,
    val radProtectionPct: Int = 0,
    val isRaining: Boolean = false,
    val rainTimerSec: Int = 90,

    // Active conditions & timed buffs
    val conditions: Set<ConditionType> = emptySet(),
    val buffs: List<ActiveBuff> = emptyList(),
    val isFlashlightOn: Boolean = true,

    // Max companion & upgraded key-finder beacon
    val maxStatus: MaxStatus = MaxStatus.UNFOUND,
    val maxX: Float = 6.5f,
    val maxY: Float = 8.5f,
    val maxAlertText: String? = null,
    val maxFoundKeyPos: Pair<Int, Int>? = null,
    val maxFoundKeyLabel: String? = null,
    val maxFoundKeyDist: Int = 0,
    val maxFoundKeyDir: String = "",
    val heardPuppyCry: Boolean = false,

    // Player exploration statistics
    val playTimeSec: Int = 0,
    val ratsDefeated: Int = 0,
    val exploredHouseIds: Set<String> = emptySet(),
    val itemsLooted: Int = 0,
    val distanceWalked: Float = 0f,

    // Tutorial & story flags
    val tutorialStep: Int = 0, // 0 radio, 1 geiger, 2 key, 3 hear max, 4 rescue max, 5 free explore
    val missionText: String = "Ve a la estación de radio para activar el contador Geiger.",
    val radioVisited: Boolean = false,
    val geigerUnlocked: Boolean = false,
    val keysCount: Int = 0,
    val ropeUsedLedges: Set<String> = emptySet(),

    // Inventory & Equipment
    val inventory: List<InventoryItem> = emptyList(),
    val equipped: Map<EquipSlot, String> = emptyMap(), // EquipSlot -> item uid
    val baseSlots: Int = 12,
    val usedSlots: Int = 0,
    val maxSlots: Int = 12,

    // 3D Interior state
    val currentInteriorId: String? = null,
    val interiorX: Float = 3.5f,
    val interiorY: Float = 6.0f,
    val interiorAngle: Float = -Math.PI.toFloat() / 2f, // Facing north (-Y)
    val attackSwingAnim: Float = 0f,
    val flashlightBurstAnim: Float = 0f,
    val interiorRooms: Map<String, InteriorRoom> = emptyMap(),

    // World dynamic states
    val revealedCells: Set<Int> = emptySet(),
    val hiddenKeys: List<HiddenKeySpot> = emptyList(),
    val lockables: Map<String, LockedDoorOrTrunk> = emptyMap(),
    val waterSourceLabel: String = "",
    val waterSourceIsSafe: Boolean = false,
    val activeLootContainerId: String? = null,
    val activeLootTrunkId: String? = null,
    val activeLootItems: List<InventoryItem> = emptyList(),
    val activeLootTitle: String = "",

    // Dialogue & toast notices
    val dialogueQueue: List<DialogueLine> = emptyList(),
    val noticeMessage: String? = null,
    val noticeColorHex: Long = 0xFF7CFF5A,
    val contextualAction: ContextualAction? = null,
    val hasRadLootNearby: Boolean = false,
    val playerDistanceToRedZone: Int = 0,
)
