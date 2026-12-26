package com.example.game.data

import com.example.game.model.HiddenKeySpot
import com.example.game.model.InteriorRoom
import com.example.game.model.InventoryItem
import com.example.game.model.LockedDoorOrTrunk
import com.example.game.model.RegionId
import com.example.game.model.TileType
import com.example.game.model.VehicleWreck
import com.example.game.model.VehicleWreckType
import java.util.UUID

/**
 * Compact, denser 56x56 wasteland world map inspired by classic tactical 2D survival art:
 * - Wider cracked asphalt highways lined with twin-head rusted streetlamps & sagging power lines
 * - Larger multi-tile houses (10 total, 5 distinct interior styles, 2 connected rooms each)
 * - Strictly 1/5 of houses locked (2 of 10), each paired with its key hidden nearby
 */
object WorldMapData {

    const val MAP_W = 56
    const val MAP_H = 56

    const val CURRENT_MAP_VERSION = 3
    const val SPAWN_X = 12.0f
    const val SPAWN_Y = 11.5f
    const val MAX_HOUSE_DOOR_X = 17.5f
    const val MAX_HOUSE_DOOR_Y = 17.5f
    const val ROPE_LEDGE_ID = "ledge_30_45"

    /** 8 distinct abandoned/destroyed vehicles distributed by region — all directly lootable! */
    val vehicleWrecks: List<VehicleWreck> = listOf(
        VehicleWreck("w_carro", VehicleWreckType.CARRO_OXIDADO, 20, 11, 2, 1, "trunk_carro"),
        VehicleWreck("w_taxi", VehicleWreckType.TAXI, 28, 10, 2, 1, "trunk_taxi"),
        VehicleWreck("w_furgoneta", VehicleWreckType.FURGONETA, 35, 11, 2, 1, "trunk_furgoneta"),
        VehicleWreck("w_camion", VehicleWreckType.CAMION_CARGA, 47, 10, 3, 1, "trunk_camion"),
        VehicleWreck("w_heli_civil", VehicleWreckType.HELI_CIVIL, 26, 26, 3, 2, "trunk_heli_civil"),
        VehicleWreck("w_tanque", VehicleWreckType.TANQUE_MILITAR, 41, 34, 3, 1, "trunk_tanque"),
        VehicleWreck("w_blindado", VehicleWreckType.BLINDADO_CALCINADO, 49, 34, 2, 1, "trunk_blindado"),
        VehicleWreck("w_heli_militar", VehicleWreckType.HELI_MILITAR, 49, 44, 3, 2, "trunk_heli_militar"),
    )

    fun vehicleWreckAt(x: Int, y: Int): VehicleWreck? = vehicleWrecks.firstOrNull { w ->
        x in w.anchorX until (w.anchorX + w.footprintW) &&
            y in w.anchorY until (w.anchorY + w.footprintH)
    }

    private val cachedBuildingRooms by lazy { WorldInteriorsData.buildInteriors().values.toList() }

    fun buildingRoomAt(x: Int, y: Int): InteriorRoom? = cachedBuildingRooms.firstOrNull { r ->
        x in r.worldOriginX until (r.worldOriginX + r.worldFootprintW) &&
            y in r.worldOriginY until (r.worldOriginY + r.worldFootprintH)
    }

    fun cellKey(x: Int, y: Int): Int = y * MAP_W + x

    fun regionAt(x: Int, y: Int): RegionId {
        return when {
            x <= 24 && y <= 24 -> RegionId.PUEBLO
            x >= 25 && y <= 22 -> RegionId.CARRETERA
            x <= 24 && y >= 25 -> RegionId.GRANJAS
            x in 25..38 && y >= 23 -> RegionId.BOSQUE
            else -> RegionId.ZONA_ROJA
        }
    }

    fun item(id: String, qty: Int = 1, uses: Int? = null, waterMl: Int = 0): InventoryItem {
        val def = ItemCatalog.get(id)
        return InventoryItem(
            uid = UUID.randomUUID().toString(),
            itemId = id,
            quantity = qty,
            usesRemaining = uses ?: def.maxUses,
            waterLevelMl = waterMl,
        )
    }

    /** Generates the dense 56x56 tile grid connecting all 5 regions. */
    fun buildWorldGrid(): Array<Array<TileType>> {
        val grid = Array(MAP_H) { Array(MAP_W) { TileType.GRASS } }

        // Border mountains enclosing the 56x56 sector
        for (x in 0 until MAP_W) {
            grid[0][x] = TileType.MOUNTAIN
            grid[MAP_H - 1][x] = TileType.MOUNTAIN
        }
        for (y in 0 until MAP_H) {
            grid[y][0] = TileType.MOUNTAIN
            grid[y][MAP_W - 1] = TileType.MOUNTAIN
        }

        // Tall dry scrub patches & subtle berry bushes / trash debris across open wasteland
        for (y in 2 until MAP_H - 2) {
            for (x in 2 until MAP_W - 2) {
                val hash = (x * 31 + y * 17 + x * y) and 0x7FFFFFFF
                when {
                    hash % 17 == 0 -> grid[y][x] = TileType.TALL_GRASS
                    hash % 47 == 3 -> grid[y][x] = TileType.BERRY_BUSH
                    hash % 61 == 5 -> grid[y][x] = TileType.TRASH_DEBRIS
                    hash % 83 == 7 -> grid[y][x] = TileType.ROCK
                }
            }
        }

        // ==================== WIDE MAIN ROADS ====================
        // Pueblo horizontal main street (3 tiles wide, asphalt center + gravel feel)
        for (x in 3..24) {
            grid[10][x] = TileType.DIRT_PATH
            grid[11][x] = TileType.ASPHALT
            grid[12][x] = TileType.DIRT_PATH
        }
        // Main Highway across Carretera (wide 4-tile cracked asphalt road!)
        for (x in 25..53) {
            grid[9][x] = TileType.ASPHALT
            grid[10][x] = TileType.ASPHALT
            grid[11][x] = TileType.ASPHALT
            grid[12][x] = TileType.ASPHALT
        }
        // Pueblo vertical avenue connecting north plaza to Granjas
        for (y in 6..24) {
            grid[y][11] = TileType.DIRT_PATH
            grid[y][12] = TileType.DIRT_PATH
            grid[y][13] = TileType.DIRT_PATH
        }
        for (y in 25..44) {
            grid[y][11] = TileType.DIRT_PATH
            grid[y][12] = TileType.DIRT_PATH
        }
        // Secondary Pueblo lane south of town houses
        for (x in 4..20) grid[19][x] = TileType.DIRT_PATH

        // Granjas horizontal road -> Bosque trail -> Zona Roja wide asphalt road
        for (x in 4..24) {
            grid[34][x] = TileType.DIRT_PATH
            grid[35][x] = TileType.DIRT_PATH
        }
        for (x in 25..38) {
            grid[34][x] = TileType.DIRT_PATH
            grid[35][x] = TileType.DIRT_PATH
        }
        for (x in 39..52) {
            grid[33][x] = TileType.ASPHALT
            grid[34][x] = TileType.ASPHALT
            grid[35][x] = TileType.ASPHALT
            grid[36][x] = TileType.ASPHALT
        }
        // Zona Roja vertical asphalt avenue
        for (y in 24..48) {
            grid[y][45] = TileType.ASPHALT
            grid[y][46] = TileType.ASPHALT
            grid[y][47] = TileType.ASPHALT
        }
        // Bosque central trail
        for (y in 13..48) {
            grid[y][30] = TileType.DIRT_PATH
            grid[y][31] = TileType.DIRT_PATH
        }

        // ==================== PUEBLO INICIAL (0..24, 0..24) ====================
        // 1. Radio Station (5..10, 5..8) - unlocked
        placeBuilding(grid, 5, 5, 6, 4, doorX = 8, doorY = 8, locked = false)
        grid[4][4] = TileType.RADIO_TOWER
        // 2. Starter house (15..20, 5..8) - unlocked
        placeBuilding(grid, 15, 5, 6, 4, doorX = 17, doorY = 8, locked = false)
        // 3. Max's House (15..20, 14..17) - unlocked
        placeBuilding(grid, 15, 14, 6, 4, doorX = 17, doorY = 17, locked = false)
        // 4. Locked Pueblo House (4..9, 14..17) - LOCKED #1 (3/14 ≈ 1/5 houses)
        placeBuilding(grid, 4, 14, 6, 4, doorX = 7, doorY = 17, locked = true)
        grid[18][7] = TileType.DIRT_PATH
        // 11. Pueblo Police Station / Comisaría (14..19, 20..23) - LOCKED #3 (3/14 ≈ 1/5 houses)
        placeBuilding(grid, 14, 20, 6, 4, doorX = 17, doorY = 23, locked = true)
        for (x in 13..18) grid[24][x] = TileType.DIRT_PATH
        // Key #3 hiding spot STRICTLY near locked Comisaría (door 17,23 -> pot 20,22 = 3 tiles away!)
        grid[22][20] = TileType.POT

        // Town water faucet & decorative props
        grid[9][14] = TileType.WATER_FAUCET
        // Key #1 hiding spot STRICTLY near locked Pueblo house (door 7,17 -> pot 4,19 = 3 tiles away!)
        grid[19][4] = TileType.POT
        grid[9][6] = TileType.POT
        grid[9][20] = TileType.POT
        grid[18][21] = TileType.STALL
        grid[14][21] = TileType.CROP
        grid[14][22] = TileType.CROP
        grid[15][21] = TileType.CROP
        grid[15][22] = TileType.CROP
        grid[16][21] = TileType.CROP
        grid[16][22] = TileType.CROP

        // Starter river along southwest edge of town with wooden crossing
        for (x in 1..10) grid[22][x] = TileType.WATER_RIVER
        grid[22][5] = TileType.DIRT_PATH

        // Abandoned bus + twin street lights + utility poles along town road
        grid[12][4] = TileType.BUS_LEFT
        grid[12][5] = TileType.BUS_RIGHT
        listOf(9 to 9, 19 to 9).forEach { (x, y) -> grid[y][x] = TileType.STREET_LIGHT }
        listOf(3 to 13, 10 to 13, 22 to 13).forEach { (x, y) -> grid[y][x] = TileType.POWER_POLE }

        // Clustered trees & stumps framing Pueblo
        listOf(
            2 to 3, 3 to 3, 2 to 4, 22 to 3, 23 to 4, 23 to 5,
            2 to 16, 2 to 17, 3 to 18, 22 to 19, 23 to 20, 21 to 21,
            12 to 2, 13 to 3, 14 to 2, 16 to 2,
        ).forEach { (x, y) -> grid[y][x] = TileType.TREE }
        listOf(3 to 7, 14 to 6, 21 to 10, 8 to 20, 19 to 21, 2 to 20)
            .forEach { (x, y) -> grid[y][x] = TileType.STUMP }

        // ==================== CARRETERA ABANDONADA (25..55, 0..22) ====================
        // 5. Gas Station / Shop (30..36, 4..7) - unlocked
        placeBuilding(grid, 30, 4, 7, 4, doorX = 33, doorY = 7, locked = false)
        grid[8][33] = TileType.DIRT_PATH
        grid[8][31] = TileType.GAS_PUMP
        grid[8][35] = TileType.GAS_PUMP
        grid[7][37] = TileType.STALL

        // 6. Post / Radio Office (41..46, 4..7) - unlocked
        placeBuilding(grid, 41, 4, 6, 4, doorX = 44, doorY = 7, locked = false)
        grid[8][44] = TileType.DIRT_PATH

        // 7. Highway Warehouse (39..45, 14..17) - unlocked
        placeBuilding(grid, 39, 14, 7, 4, doorX = 42, doorY = 14, locked = false)
        grid[13][42] = TileType.DIRT_PATH
        // 12. Mechanic Workshop / Taller Mecánico (32..37, 15..18) - unlocked
        placeBuilding(grid, 32, 15, 6, 4, doorX = 34, doorY = 15, locked = false)
        grid[14][34] = TileType.DIRT_PATH
        grid[13][34] = TileType.DIRT_PATH

        // Buses parked on highway shoulders (the 8 VehicleWrecks are stamped right below!)
        grid[12][25] = TileType.BUS_LEFT
        grid[12][26] = TileType.BUS_RIGHT
        grid[12][50] = TileType.BUS_LEFT
        grid[12][51] = TileType.BUS_RIGHT

        // Twin street lights & utility poles along highway
        listOf(27 to 8, 38 to 8, 49 to 8).forEach { (x, y) -> grid[y][x] = TileType.STREET_LIGHT }
        listOf(29 to 13, 37 to 13, 47 to 13, 53 to 13).forEach { (x, y) -> grid[y][x] = TileType.POWER_POLE }

        // Wasteland road props & deadwood clusters
        grid[13][26] = TileType.BARREL_RAD
        grid[8][40] = TileType.BARREL_RAD
        grid[13][33] = TileType.WATER_PUDDLE
        listOf(26 to 4, 28 to 5, 38 to 4, 49 to 4, 51 to 5, 52 to 15, 51 to 16, 48 to 18)
            .forEach { (x, y) -> grid[y][x] = TileType.TREE }
        listOf(28 to 16, 35 to 17, 47 to 16, 52 to 7)
            .forEach { (x, y) -> grid[y][x] = TileType.STUMP }
        listOf(26 to 11, 32 to 10, 41 to 11, 45 to 12, 34 to 9)
            .forEach { (x, y) -> grid[y][x] = TileType.TRASH_DEBRIS }

        // ==================== GRANJAS (0..24, 25..55) ====================
        // Rich crop fields with wooden plank borders
        for (y in 27..32) {
            for (x in 3..9) grid[y][x] = TileType.CROP
        }
        for (y in 38..45) {
            for (x in 14..21) grid[y][x] = TileType.CROP
        }
        for (y in 39..44) {
            for (x in 3..8) grid[y][x] = TileType.CROP
        }

        // 8. Farm Barn / Clinic (14..20, 27..30) - unlocked
        placeBuilding(grid, 14, 27, 7, 4, doorX = 17, doorY = 30, locked = false)
        grid[31][17] = TileType.DIRT_PATH
        grid[32][17] = TileType.DIRT_PATH
        grid[33][17] = TileType.DIRT_PATH

        // Farm water well, stall, mud & fences
        grid[33][10] = TileType.WATER_WELL
        grid[37][9] = TileType.MUD
        grid[37][10] = TileType.MUD
        grid[36][8] = TileType.WATER_PUDDLE
        grid[30][22] = TileType.STALL
        for (x in 2..22) grid[48][x] = TileType.FENCE
        // 13. Crossroads Pharmacy / Farmacia del Cruce (4..10, 49..52) - unlocked
        placeBuilding(grid, 4, 49, 7, 4, doorX = 9, doorY = 49, locked = false)
        grid[48][9] = TileType.DIRT_PATH
        for (y in 36..47) grid[y][9] = TileType.DIRT_PATH
        listOf(2 to 26, 22 to 26, 23 to 27, 4 to 46, 21 to 46, 22 to 39)
            .forEach { (x, y) -> grid[y][x] = TileType.TREE }
        listOf(11 to 26, 22 to 32, 9 to 45, 18 to 36)
            .forEach { (x, y) -> grid[y][x] = TileType.STUMP }

        // ==================== BOSQUE / MONTAÑA (25..38, 23..55) ====================
        for (y in 23..52) {
            for (x in 25..38) {
                val n = (x * 13 + y * 29) and 0x7FFFFFFF
                if (n % 9 == 0 || n % 11 == 4) {
                    if (y !in 34..35 && x !in 30..31) {
                        grid[y][x] = TileType.TREE
                    }
                }
            }
        }
        // Mud patch along forest path (work boots prevent slow & cuts)
        for (x in 28..33) grid[40][x] = TileType.MUD
        grid[41][29] = TileType.MUD
        grid[41][30] = TileType.MUD

        // Forest Lake
        for (y in 25..29) {
            for (x in 32..36) grid[y][x] = TileType.WATER_LAKE
        }
        grid[30][34] = TileType.WATER_PUDDLE

        // Camp tents with survival gear & portable purifier
        grid[33][27] = TileType.CAMP_TENT
        grid[36][28] = TileType.CAMP_TENT

        // Mountain ledge requiring Rope at y=45
        for (x in 25..38) grid[45][x] = TileType.MOUNTAIN
        grid[45][30] = TileType.LEDGE_ROPE
        grid[46][30] = TileType.DIRT_PATH
        grid[47][30] = TileType.DIRT_PATH
        grid[47][29] = TileType.CAMP_TENT
        grid[47][32] = TileType.ROCK

        // ==================== ZONA ROJA (39..55, 23..55) ====================
        // Radiation barrels framing approaches & outpost
        listOf(
            40 to 32, 40 to 37, 41 to 29, 50 to 29,
            41 to 39, 50 to 41, 44 to 47, 48 to 47,
        ).forEach { (x, y) -> grid[y][x] = TileType.BARREL_RAD }

        // 9. Ruined Clinic (42..48, 26..29) - unlocked
        placeBuilding(grid, 42, 26, 7, 4, doorX = 45, doorY = 29, locked = false)
        grid[30][45] = TileType.ASPHALT
        grid[31][45] = TileType.ASPHALT
        grid[32][45] = TileType.ASPHALT

        // 10. Military Bunker (42..48, 39..42) - LOCKED #2 (2/10 = 1/5 houses!)
        placeBuilding(grid, 42, 39, 7, 4, doorX = 45, doorY = 39, locked = true)
        grid[38][45] = TileType.ASPHALT
        grid[37][45] = TileType.ASPHALT
        // Key #2 hiding spot STRICTLY near locked bunker (door 45,39 -> rock 49,38 = 4 tiles away!)
        grid[38][49] = TileType.ROCK

        // 14. Ranger Cabin / Cabaña Guardabosques (32..37, 37..40) - unlocked
        for (y in 36..41) for (x in 31..38) grid[y][x] = TileType.GRASS
        placeBuilding(grid, 32, 37, 6, 4, doorX = 34, doorY = 40, locked = false)
        for (x in 31..34) grid[41][x] = TileType.DIRT_PATH
        // Clear rescue helicopter landing clearing in Bosque
        for (y in 25..28) for (x in 25..29) grid[y][x] = TileType.GRASS

        // Street lights in Zona Roja
        grid[32][41] = TileType.STREET_LIGHT
        grid[37][49] = TileType.STREET_LIGHT

        // Dead twisted red-zone trees
        listOf(40 to 24, 51 to 25, 52 to 26, 52 to 32, 52 to 44, 41 to 46, 49 to 49)
            .forEach { (x, y) -> grid[y][x] = TileType.TREE }

        // Stamp collision & interactive loot tiles for all 8 distinct VehicleWrecks
        for (wreck in vehicleWrecks) {
            for (wy in wreck.anchorY until wreck.anchorY + wreck.footprintH) {
                for (wx in wreck.anchorX until wreck.anchorX + wreck.footprintW) {
                    val isPrimary = (wx == wreck.anchorX && wy == wreck.anchorY)
                    grid[wy][wx] = if (isPrimary) TileType.CAR_TRUNK else TileType.CAR_BODY
                }
            }
        }

        return grid
    }

    private fun placeBuilding(
        grid: Array<Array<TileType>>,
        startX: Int,
        startY: Int,
        w: Int,
        h: Int,
        doorX: Int,
        doorY: Int,
        locked: Boolean,
    ) {
        for (y in startY until startY + h) {
            for (x in startX until startX + w) {
                grid[y][x] = if (y == startY + h - 1 || y == startY) TileType.WALL else TileType.ROOF
            }
        }
        grid[doorY][doorX] = if (locked) TileType.DOOR_LOCKED else TileType.DOOR_OPEN
    }

    /**
     * Strictly 3 house keys total — one right next to each locked house (3/14 ≈ 1/5 houses locked!).
     * No random keys scattered across the map.
     */
    fun initialHiddenKeys(): List<HiddenKeySpot> = listOf(
        HiddenKeySpot(
            id = "key_pueblo_cerrada",
            worldX = 4, worldY = 19,
            kind = "maceta",
            keyLabel = "Llave de la casa cerrada",
            targetLockableId = "door_pueblo_cerrada",
        ),
        HiddenKeySpot(
            id = "key_comisaria",
            worldX = 20, worldY = 22,
            kind = "maceta",
            keyLabel = "Llave de la comisaría",
            targetLockableId = "door_comisaria",
        ),
        HiddenKeySpot(
            id = "key_bunker_militar",
            worldX = 49, worldY = 38,
            kind = "piedra",
            keyLabel = "Llave del búnker militar",
            targetLockableId = "door_militar",
        ),
    )

    fun initialLockables(): Map<String, LockedDoorOrTrunk> = mapOf(
        "door_pueblo_cerrada" to LockedDoorOrTrunk(
            id = "door_pueblo_cerrada",
            worldX = 7, worldY = 17,
            label = "Casa cerrada del pueblo",
            isTrunk = false,
            interiorId = "pueblo_cerrada",
            unlocked = false,
        ),
        "door_comisaria" to LockedDoorOrTrunk(
            id = "door_comisaria",
            worldX = 17, worldY = 23,
            label = "Comisaría del Pueblo",
            isTrunk = false,
            interiorId = "comisaria_pueblo",
            unlocked = false,
        ),
        "door_militar" to LockedDoorOrTrunk(
            id = "door_militar",
            worldX = 45, worldY = 39,
            label = "Búnker militar (Zona Roja)",
            isTrunk = false,
            interiorId = "puesto_militar",
            unlocked = false,
        ),
        // All 8 sheet-2 abandoned/destroyed vehicles — unlocked for direct exploration & region-scaled loot!
        "trunk_carro" to LockedDoorOrTrunk(
            id = "trunk_carro",
            worldX = 20, worldY = 11,
            label = "Carro oxidado",
            isTrunk = true,
            unlocked = true,
            trunkLoot = listOf(item("atun", 1), item("botella_vacia", 1), item("cerillos", 1, uses = 10), item("vendaje_gasa", 1)),
        ),
        "trunk_taxi" to LockedDoorOrTrunk(
            id = "trunk_taxi",
            worldX = 28, worldY = 10,
            label = "Taxi abandonado",
            isTrunk = true,
            unlocked = true,
            trunkLoot = listOf(item("pilas_aa", 2), item("linterna_vieja", 1, uses = 100), item("bebida_energetica", 1)),
        ),
        "trunk_furgoneta" to LockedDoorOrTrunk(
            id = "trunk_furgoneta",
            worldX = 35, worldY = 11,
            label = "Furgoneta borgoña",
            isTrunk = true,
            unlocked = true,
            trunkLoot = listOf(item("frijoles", 1), item("agua_purificada", 2), item("navaja", 1), item("cuerda", 1, uses = 3)),
        ),
        "trunk_camion" to LockedDoorOrTrunk(
            id = "trunk_camion",
            worldX = 47, worldY = 10,
            label = "Camión de carga",
            isTrunk = true,
            unlocked = true,
            trunkLoot = listOf(item("mochila_grande", 1), item("bate_beisbol", 1, uses = 50), item("botas_trabajo", 1)),
        ),
        "trunk_heli_civil" to LockedDoorOrTrunk(
            id = "trunk_heli_civil",
            worldX = 26, worldY = 26,
            label = "Helicóptero de rescate",
            isTrunk = true,
            unlocked = true,
            trunkLoot = listOf(item("botiquin_normal", 1), item("morfina", 1), item("brujula", 1), item("linterna_potente", 1, uses = 100)),
        ),
        "trunk_tanque" to LockedDoorOrTrunk(
            id = "trunk_tanque",
            worldX = 41, worldY = 34,
            label = "Tanque militar",
            isTrunk = true,
            unlocked = true,
            trunkLoot = listOf(item("traje_militar", 1), item("botiquin_militar", 1), item("cantimplora_militar", 1, uses = 4, waterMl = 2000)),
        ),
        "trunk_blindado" to LockedDoorOrTrunk(
            id = "trunk_blindado",
            worldX = 49, worldY = 34,
            label = "Blindado calcinado",
            isTrunk = true,
            unlocked = true,
            trunkLoot = listOf(item("mascara_gas", 1), item("pastillas_antirrad", 2), item("autoinyector", 1)),
        ),
        "trunk_heli_militar" to LockedDoorOrTrunk(
            id = "trunk_heli_militar",
            worldX = 49, worldY = 44,
            label = "Helicóptero militar",
            isTrunk = true,
            unlocked = true,
            trunkLoot = listOf(item("geiger_mejorado", 1), item("mochila_militar", 1), item("yodo", 2)),
        ),
    )

    /** Doors mapping (worldX, worldY) -> interiorId for all 11 unlocked entrances. */
    val unlockedDoorEntrances: Map<Pair<Int, Int>, String> = mapOf(
        (8 to 8) to "radio_station",
        (17 to 8) to "casa_inicial",
        (17 to 17) to "casa_max",
        (33 to 7) to "tienda_carretera",
        (44 to 7) to "oficina_carretera",
        (42 to 14) to "almacen_carretera",
        (34 to 15) to "taller_mecanico",
        (17 to 30) to "granero",
        (9 to 49) to "farmacia_cruce",
        (34 to 40) to "cabana_guardabosques",
        (45 to 29) to "hospital_ruinas",
    )

    /** Camp tents & mountain stash quick loot. */
    val campLootSpots: Map<Pair<Int, Int>, Pair<String, List<InventoryItem>>> = mapOf(
        (27 to 33) to ("Campamento del bosque" to listOf(
            item("purificador_portatil", 1, uses = 5),
            item("cuerda", 1, uses = 3),
            item("cerillos", 1, uses = 10),
        )),
        (28 to 36) to ("Tienda de supervivencia" to listOf(
            item("mochila_grande", 1),
            item("botas_trabajo", 1),
            item("mapa_viejo", 1),
        )),
        (29 to 47) to ("Campamento de montaña" to listOf(
            item("brujula", 1),
            item("cantimplora_militar", 1, uses = 4, waterMl = 2000),
            item("linterna_potente", 1, uses = 100),
            item("traje_ligero", 1),
        )),
    )

    fun buildInteriors(): Map<String, InteriorRoom> = WorldInteriorsData.buildInteriors()
}
