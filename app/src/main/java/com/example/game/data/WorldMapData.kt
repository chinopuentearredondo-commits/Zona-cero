package com.example.game.data

import com.example.game.model.HiddenKeySpot
import com.example.game.model.InteriorContainer
import com.example.game.model.InteriorRoom
import com.example.game.model.InventoryItem
import com.example.game.model.LockedDoorOrTrunk
import com.example.game.model.RatEnemy
import com.example.game.model.RegionId
import com.example.game.model.TileType
import java.util.UUID

object WorldMapData {

    const val MAP_W = 40
    const val MAP_H = 40

    fun cellKey(x: Int, y: Int): Int = y * MAP_W + x

    fun regionAt(x: Int, y: Int): RegionId {
        return when {
            x <= 18 && y <= 17 -> RegionId.PUEBLO
            x >= 19 && y <= 16 -> RegionId.CARRETERA
            x <= 18 && y >= 18 -> RegionId.GRANJAS
            x in 19..28 && y >= 17 -> RegionId.BOSQUE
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

    /** Generates the base 40x40 tile grid connecting all 5 regions. */
    fun buildWorldGrid(): Array<Array<TileType>> {
        val grid = Array(MAP_H) { Array(MAP_W) { TileType.GRASS } }

        // Border mountains & fences
        for (x in 0 until MAP_W) {
            grid[0][x] = TileType.MOUNTAIN
            grid[MAP_H - 1][x] = TileType.MOUNTAIN
        }
        for (y in 0 until MAP_H) {
            grid[y][0] = TileType.MOUNTAIN
            grid[y][MAP_W - 1] = TileType.MOUNTAIN
        }

        // Tall grass patches across map
        for (y in 2 until MAP_H - 2) {
            for (x in 2 until MAP_W - 2) {
                val hash = (x * 31 + y * 17) % 19
                if (hash == 0 || hash == 7) grid[y][x] = TileType.TALL_GRASS
            }
        }

        // --- PUEBLO INICIAL (0..18, 0..17) ---
        // Dirt paths
        for (x in 3..18) grid[8][x] = TileType.DIRT_PATH
        for (y in 4..18) grid[y][8] = TileType.DIRT_PATH
        for (x in 5..14) grid[13][x] = TileType.DIRT_PATH

        // Radio Station (4..7, 3..5) - Door at (6, 5)
        placeBuilding(grid, 4, 3, 4, 3, doorX = 6, doorY = 5, locked = false)
        grid[2][5] = TileType.RADIO_TOWER

        // Starter unlocked house (11..14, 3..5) - Door at (12, 5)
        placeBuilding(grid, 11, 3, 4, 3, doorX = 12, doorY = 5, locked = false)

        // Max's House (10..14, 10..12) - Locked door? Unlocked entry to rescue Max!
        placeBuilding(grid, 10, 10, 5, 3, doorX = 12, doorY = 12, locked = false)

        // Locked Pueblo house (3..6, 11..13) - Door at (5, 13) requires hidden key!
        placeBuilding(grid, 3, 11, 4, 3, doorX = 5, doorY = 13, locked = true)

        // Water faucet in town plaza
        grid[7][10] = TileType.WATER_FAUCET

        // Decorative flowerpots & rocks (some hide keys!)
        grid[6][4] = TileType.POT
        grid[6][14] = TileType.POT
        grid[14][11] = TileType.POT
        grid[9][15] = TileType.ROCK
        grid[4][9] = TileType.ROCK

        // Small starter stream along south edge of pueblo
        for (x in 1..6) grid[16][x] = TileType.WATER_RIVER
        grid[16][3] = TileType.DIRT_PATH // Wooden bridge crossing to farms

        // Trees around town edge
        listOf(2 to 2, 3 to 2, 9 to 2, 16 to 2, 17 to 3, 2 to 9, 17 to 14, 16 to 15)
            .forEach { (x, y) -> grid[y][x] = TileType.TREE }

        // MiniDayZ-style town props: fenced kitchen garden, roadside supply stall, abandoned bus, stumps, utility poles
        grid[11][15] = TileType.STALL
        grid[12][15] = TileType.CROP
        grid[12][16] = TileType.CROP
        grid[13][15] = TileType.CROP
        grid[13][16] = TileType.CROP
        grid[9][3] = TileType.BUS_LEFT
        grid[9][4] = TileType.BUS_RIGHT
        // Small utility poles lining the southern edge of the town road
        listOf(1 to 10, 7 to 10, 17 to 10).forEach { (x, y) -> grid[y][x] = TileType.POWER_POLE }
        // Scattered cut tree stumps for lived-in wasteland ground
        listOf(2 to 5, 10 to 6, 16 to 6, 3 to 15, 14 to 15, 17 to 12)
            .forEach { (x, y) -> grid[y][x] = TileType.STUMP }

        // --- CARRETERA ABANDONADA (19..39, 0..16) ---
        for (x in 19..38) {
            grid[7][x] = TileType.ASPHALT
            grid[8][x] = TileType.ASPHALT
            grid[9][x] = TileType.ASPHALT
        }
        // Abandoned cars with locked trunks!
        grid[7][22] = TileType.CAR_BODY
        grid[7][23] = TileType.CAR_TRUNK
        grid[9][28] = TileType.CAR_BODY
        grid[9][29] = TileType.CAR_TRUNK
        grid[7][34] = TileType.CAR_BODY
        grid[7][35] = TileType.CAR_TRUNK

        // Gas Station / Survival Shop (24..28, 3..5) - Door at (26, 5)
        placeBuilding(grid, 24, 3, 5, 3, doorX = 26, doorY = 5, locked = false)
        // Side path to shop flanked by twin fuel pumps!
        for (y in 5..7) grid[y][26] = TileType.DIRT_PATH
        grid[6][25] = TileType.GAS_PUMP
        grid[6][27] = TileType.GAS_PUMP
        grid[6][28] = TileType.STALL

        // Abandoned red/cream buses along highway lane y=9 (leaving y=7 & y=8 clear)
        grid[9][19] = TileType.BUS_LEFT
        grid[9][20] = TileType.BUS_RIGHT
        grid[9][36] = TileType.BUS_LEFT
        grid[9][37] = TileType.BUS_RIGHT

        // Utility poles stretching along the highway shoulder
        listOf(24 to 10, 30 to 10, 37 to 10).forEach { (x, y) -> grid[y][x] = TileType.POWER_POLE }

        // Locked warehouse on highway (32..36, 11..13) - Door at (34, 11)
        placeBuilding(grid, 32, 11, 5, 3, doorX = 34, doorY = 11, locked = true)
        grid[10][34] = TileType.DIRT_PATH

        // Rocks, stumps & radiation barrels
        grid[10][21] = TileType.BARREL_RAD
        grid[6][31] = TileType.BARREL_RAD
        grid[12][25] = TileType.ROCK
        grid[4][30] = TileType.POT
        grid[10][27] = TileType.WATER_PUDDLE
        listOf(20 to 4, 23 to 12, 30 to 14, 36 to 5)
            .forEach { (x, y) -> grid[y][x] = TileType.STUMP }

        // --- GRANJAS (0..18, 18..39) ---
        for (y in 18..30) grid[y][8] = TileType.DIRT_PATH
        for (x in 4..18) grid[25][x] = TileType.DIRT_PATH

        // Crop fields
        for (y in 20..24) {
            for (x in 2..6) grid[y][x] = TileType.CROP
        }
        for (y in 27..32) {
            for (x in 11..16) grid[y][x] = TileType.CROP
        }

        // Farm Barn (10..15, 20..23) - Door at (12, 23)
        placeBuilding(grid, 10, 20, 6, 4, doorX = 12, doorY = 23, locked = false)

        // Farmhouse locked (3..7, 29..32) - Door at (5, 29)
        placeBuilding(grid, 3, 29, 5, 4, doorX = 5, doorY = 29, locked = true)

        // Water well for Portable Purifier!
        grid[26][9] = TileType.WATER_WELL
        grid[28][7] = TileType.MUD
        grid[29][7] = TileType.MUD
        grid[21][17] = TileType.ROCK
        grid[33][5] = TileType.ROCK
        grid[35][10] = TileType.WATER_PUDDLE
        grid[22][7] = TileType.STALL
        listOf(3 to 19, 16 to 24, 9 to 31, 14 to 35).forEach { (x, y) -> grid[y][x] = TileType.STUMP }
        for (x in 2..17) grid[37][x] = TileType.FENCE

        // --- BOSQUE / MONTAÑA (19..28, 17..39) ---
        for (y in 17..37) {
            for (x in 19..28) {
                val n = (x * 13 + y * 29) % 11
                if (n == 0 || n == 4 || n == 8) grid[y][x] = TileType.TREE
            }
        }
        // Clear trail through forest
        for (x in 18..29) grid[25][x] = TileType.DIRT_PATH
        for (y in 17..34) grid[y][23] = TileType.DIRT_PATH

        // Mud patch (work boots prevent slow & cuts)
        for (x in 21..25) grid[29][x] = TileType.MUD
        grid[30][22] = TileType.MUD
        grid[30][23] = TileType.MUD

        // Forest Lake (rivers/lakes/puddles)
        for (y in 19..22) {
            for (x in 24..27) grid[y][x] = TileType.WATER_LAKE
        }
        grid[23][24] = TileType.WATER_PUDDLE

        // Camp tents (spawn Portable Purifier!)
        grid[24][20] = TileType.CAMP_TENT
        grid[26][21] = TileType.CAMP_TENT

        // Mountain ledge needing Rope (cuerda) at y=33!
        for (x in 19..28) grid[33][x] = TileType.MOUNTAIN
        grid[33][23] = TileType.LEDGE_ROPE
        grid[34][23] = TileType.DIRT_PATH
        grid[35][23] = TileType.DIRT_PATH
        grid[35][22] = TileType.CAMP_TENT // High mountain camp reward!
        grid[35][24] = TileType.ROCK

        // --- ZONA ROJA (29..39, 17..39) ---
        // Caution road leading in
        for (x in 29..36) grid[25][x] = TileType.ASPHALT
        for (y in 20..32) grid[y][33] = TileType.ASPHALT

        // Radiation barrels framing entrance & outpost
        listOf(
            30 to 24, 30 to 26, 31 to 21, 35 to 21,
            30 to 30, 36 to 29, 34 to 35, 31 to 34
        ).forEach { (x, y) -> grid[y][x] = TileType.BARREL_RAD }

        // Hospital / Ambulance ruin (31..35, 19..22) - Door at (33, 22)
        placeBuilding(grid, 31, 19, 5, 4, doorX = 33, doorY = 22, locked = false)

        // Military Outpost (31..36, 28..31) - Door at (33, 28) locked!
        placeBuilding(grid, 31, 28, 6, 4, doorX = 33, doorY = 28, locked = true)

        // Abandoned military truck trunk
        grid[25][36] = TileType.CAR_BODY
        grid[25][37] = TileType.CAR_TRUNK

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

    fun initialHiddenKeys(): List<HiddenKeySpot> = listOf(
        HiddenKeySpot("key_pot_town", 14, 6, "maceta", keyLabel = "Llave del pueblo"),
        HiddenKeySpot("key_rock_town", 9, 4, "piedra", keyLabel = "Llave bajo piedra"),
        HiddenKeySpot("key_grass_town", 15, 7, "césped", keyLabel = "Llave en el césped"),
        HiddenKeySpot("key_rock_road", 25, 12, "piedra", keyLabel = "Llave de carretera"),
        HiddenKeySpot("key_pot_shop", 30, 4, "maceta", keyLabel = "Llave de tienda"),
        HiddenKeySpot("key_rock_farm", 17, 21, "piedra", keyLabel = "Llave de granja"),
        HiddenKeySpot("key_rock_mountain", 24, 35, "piedra", keyLabel = "Llave militar"),
    )

    fun initialLockables(): Map<String, LockedDoorOrTrunk> = mapOf(
        "door_pueblo_cerrada" to LockedDoorOrTrunk(
            id = "door_pueblo_cerrada",
            worldX = 5, worldY = 13,
            label = "Casa cerrada del pueblo",
            isTrunk = false,
            interiorId = "pueblo_cerrada",
        ),
        "door_almacen" to LockedDoorOrTrunk(
            id = "door_almacen",
            worldX = 34, worldY = 11,
            label = "Almacén de carretera",
            isTrunk = false,
            interiorId = "almacen_carretera",
        ),
        "door_granja_cerrada" to LockedDoorOrTrunk(
            id = "door_granja_cerrada",
            worldX = 5, worldY = 29,
            label = "Casa de la granja",
            isTrunk = false,
            interiorId = "casa_granja",
        ),
        "door_militar" to LockedDoorOrTrunk(
            id = "door_militar",
            worldX = 33, worldY = 28,
            label = "Puesto militar (Zona Roja)",
            isTrunk = false,
            interiorId = "puesto_militar",
        ),
        "trunk_1" to LockedDoorOrTrunk(
            id = "trunk_1",
            worldX = 23, worldY = 7,
            label = "Maletero de sedán gris",
            isTrunk = true,
            trunkLoot = listOf(item("atun", 1), item("bebida_energetica", 1), item("vendaje_gasa", 1), item("pilas_aa", 1)),
        ),
        "trunk_2" to LockedDoorOrTrunk(
            id = "trunk_2",
            worldX = 29, worldY = 9,
            label = "Maletero de patrulla",
            isTrunk = true,
            trunkLoot = listOf(item("mascara_gas", 1), item("bate_beisbol", 1), item("pastillas_antirrad", 1)),
        ),
        "trunk_3" to LockedDoorOrTrunk(
            id = "trunk_3",
            worldX = 35, worldY = 7,
            label = "Maletero blindado",
            isTrunk = true,
            trunkLoot = listOf(item("traje_ligero", 1), item("autoinyector", 1), item("botiquin_normal", 1)),
        ),
        "trunk_4" to LockedDoorOrTrunk(
            id = "trunk_4",
            worldX = 37, worldY = 25,
            label = "Camión militar",
            isTrunk = true,
            trunkLoot = listOf(item("traje_militar", 1), item("geiger_mejorado", 1), item("mochila_militar", 1)),
        ),
    )

    /** Doors mapping (worldX, worldY) -> interiorId for unlocked entrances. */
    val unlockedDoorEntrances: Map<Pair<Int, Int>, String> = mapOf(
        (6 to 5) to "radio_station",
        (12 to 5) to "casa_inicial",
        (12 to 12) to "casa_max",
        (26 to 5) to "tienda_carretera",
        (12 to 23) to "granero",
        (33 to 22) to "hospital_ruinas",
    )

    /** Camp tents & mountain stash quick loot. */
    val campLootSpots: Map<Pair<Int, Int>, Pair<String, List<InventoryItem>>> = mapOf(
        (20 to 24) to ("Campamento del bosque" to listOf(
            item("purificador_portatil", 1, uses = 5),
            item("cuerda", 1, uses = 3),
            item("cerillos", 1, uses = 10),
        )),
        (21 to 26) to ("Tienda de supervivencia" to listOf(
            item("mochila_grande", 1),
            item("botas_trabajo", 1),
            item("mapa_viejo", 1),
        )),
        (22 to 35) to ("Campamento de montaña" to listOf(
            item("brujula", 1),
            item("cantimplora_militar", 1, uses = 4, waterMl = 2000),
            item("linterna_potente", 1, uses = 100),
            item("traje_ligero", 1),
        )),
    )

    /** All 3D Interior Rooms with containers & Max rescue battle. */
    fun buildInteriors(): Map<String, InteriorRoom> = mapOf(
        "radio_station" to InteriorRoom(
            id = "radio_station",
            title = "Estación de Radio",
            region = RegionId.PUEBLO,
            width = 7, height = 7,
            wallColorHex = 0xFF3A443E,
            floorColorHex = 0xFF282E2A,
            exitX = 3.5f, exitY = 6.2f,
            exitWorldX = 6, exitWorldY = 6,
            isRadioStation = true,
            containers = listOf(
                InteriorContainer(
                    id = "radio_console",
                    label = "Consola de radio y Geiger",
                    kind = "radio",
                    x = 3.5f, y = 1.6f,
                    items = listOf(item("mapa_viejo", 1), item("pilas_aa", 1)),
                ),
                InteriorContainer(
                    id = "radio_shelf",
                    label = "Estante de emergencia",
                    kind = "shelf",
                    x = 1.4f, y = 2.6f,
                    items = listOf(
                        item("agua_purificada", 2),
                        item("palo_madera", 1, uses = 20),
                        item("botella_vacia", 2),
                    ),
                ),
                InteriorContainer(
                    id = "radio_table",
                    label = "Mesa del operador",
                    kind = "table",
                    x = 5.6f, y = 3.1f,
                    items = listOf(
                        item("linterna_vieja", 1, uses = 100),
                        item("cerillos", 1, uses = 10),
                    ),
                ),
            ),
        ),
        "casa_inicial" to InteriorRoom(
            id = "casa_inicial",
            title = "Casa del Pueblo",
            region = RegionId.PUEBLO,
            width = 7, height = 7,
            wallColorHex = 0xFF4F463B,
            floorColorHex = 0xFF342D24,
            exitX = 3.5f, exitY = 6.2f,
            exitWorldX = 12, exitWorldY = 6,
            containers = listOf(
                InteriorContainer(
                    id = "ci_kitchen",
                    label = "Alacena de cocina",
                    kind = "cabinet",
                    x = 1.5f, y = 1.7f,
                    items = listOf(item("atun", 1), item("frijoles", 1), item("cuchillo_cocina", 1, uses = 30)),
                ),
                InteriorContainer(
                    id = "ci_med",
                    label = "Botiquín del baño",
                    kind = "medkit",
                    x = 5.5f, y = 1.8f,
                    items = listOf(item("vendaje_gasa", 1), item("analgesicas", 1), item("yodo", 1)),
                ),
                InteriorContainer(
                    id = "ci_table",
                    label = "Mesa del comedor",
                    kind = "table",
                    x = 3.5f, y = 3.6f,
                    items = listOf(item("botella_vacia", 1), item("verduras", 1), item("mochila_chica", 1)),
                ),
            ),
        ),
        "casa_max" to InteriorRoom(
            id = "casa_max",
            title = "Casa del Perrito",
            region = RegionId.PUEBLO,
            width = 7, height = 7,
            wallColorHex = 0xFF463B36,
            floorColorHex = 0xFF2E2622,
            exitX = 3.5f, exitY = 6.2f,
            exitWorldX = 12, exitWorldY = 13,
            isMaxHouse = true,
            rats = listOf(
                RatEnemy("rat_1", 2.4f, 2.5f, hp = 4, maxHp = 4),
                RatEnemy("rat_2", 4.6f, 2.6f, hp = 4, maxHp = 4),
                RatEnemy("rat_3", 3.5f, 3.4f, hp = 4, maxHp = 4),
            ),
            containers = listOf(
                InteriorContainer(
                    id = "max_shelf",
                    label = "Estante polvoriento",
                    kind = "shelf",
                    x = 1.4f, y = 1.8f,
                    items = listOf(item("sardinas", 1), item("navaja", 1), item("mascara_polvo", 1)),
                ),
                InteriorContainer(
                    id = "max_crate",
                    label = "Caja junto a la puerta",
                    kind = "crate",
                    x = 5.6f, y = 2.0f,
                    items = listOf(item("agua_purificada", 1), item("chiles", 1), item("botiquin_normal", 1)),
                ),
            ),
        ),
        "pueblo_cerrada" to InteriorRoom(
            id = "pueblo_cerrada",
            title = "Casa Cerrada",
            region = RegionId.PUEBLO,
            width = 7, height = 7,
            wallColorHex = 0xFF3E454C,
            floorColorHex = 0xFF282D32,
            exitX = 3.5f, exitY = 6.2f,
            exitWorldX = 5, exitWorldY = 14,
            containers = listOf(
                InteriorContainer(
                    id = "pc_crate",
                    label = "Baúl cerrado",
                    kind = "crate",
                    x = 3.5f, y = 1.6f,
                    items = listOf(item("linterna_potente", 1, uses = 100), item("mochila_grande", 1), item("bate_beisbol", 1, uses = 50)),
                ),
                InteriorContainer(
                    id = "pc_med",
                    label = "Gabinete médico",
                    kind = "medkit",
                    x = 1.5f, y = 3.2f,
                    items = listOf(item("antibioticos", 1), item("vendaje_compresivo", 1), item("tabletas_purificadoras", 1, uses = 4)),
                ),
            ),
        ),
        "tienda_carretera" to InteriorRoom(
            id = "tienda_carretera",
            title = "Tienda de Carretera",
            region = RegionId.CARRETERA,
            width = 7, height = 7,
            wallColorHex = 0xFF4F4A38,
            floorColorHex = 0xFF333128,
            exitX = 3.5f, exitY = 6.2f,
            exitWorldX = 26, exitWorldY = 6,
            containers = listOf(
                InteriorContainer(
                    id = "tc_shelf",
                    label = "Góndola de bebidas",
                    kind = "shelf",
                    x = 1.5f, y = 2.0f,
                    items = listOf(item("bebida_energetica", 2), item("agua_purificada", 1), item("purificador_portatil", 1, uses = 5)),
                ),
                InteriorContainer(
                    id = "tc_cabinet",
                    label = "Mostrador saqueado",
                    kind = "cabinet",
                    x = 5.4f, y = 2.2f,
                    items = listOf(item("chiles", 1), item("maiz", 1), item("pilas_aa", 2)),
                ),
            ),
        ),
        "almacen_carretera" to InteriorRoom(
            id = "almacen_carretera",
            title = "Almacén de Carretera",
            region = RegionId.CARRETERA,
            width = 7, height = 7,
            wallColorHex = 0xFF3B3F42,
            floorColorHex = 0xFF25282A,
            exitX = 3.5f, exitY = 6.2f,
            exitWorldX = 34, exitWorldY = 10,
            containers = listOf(
                InteriorContainer(
                    id = "ac_crate",
                    label = "Caja de suministros",
                    kind = "crate",
                    x = 3.5f, y = 1.8f,
                    items = listOf(item("mascara_gas", 1), item("traje_ligero", 1), item("pastillas_antirrad", 1)),
                    isRadioactive = true,
                ),
            ),
        ),
        "granero" to InteriorRoom(
            id = "granero",
            title = "Granero",
            region = RegionId.GRANJAS,
            width = 7, height = 7,
            wallColorHex = 0xFF5A3D2F,
            floorColorHex = 0xFF3B2B1F,
            exitX = 3.5f, exitY = 6.2f,
            exitWorldX = 12, exitWorldY = 24,
            containers = listOf(
                InteriorContainer(
                    id = "gr_crate",
                    label = "Despensa de cosecha",
                    kind = "crate",
                    x = 1.6f, y = 1.9f,
                    items = listOf(item("maiz", 2), item("garbanzos", 2), item("verduras", 1)),
                ),
                InteriorContainer(
                    id = "gr_shelf",
                    label = "Caja de herramientas",
                    kind = "shelf",
                    x = 5.4f, y = 2.4f,
                    items = listOf(item("purificador_portatil", 1, uses = 5), item("tabletas_purificadoras", 1, uses = 4), item("botas_trabajo", 1)),
                ),
            ),
        ),
        "casa_granja" to InteriorRoom(
            id = "casa_granja",
            title = "Casa de la Granja",
            region = RegionId.GRANJAS,
            width = 7, height = 7,
            wallColorHex = 0xFF4A4338,
            floorColorHex = 0xFF2D2821,
            exitX = 3.5f, exitY = 6.2f,
            exitWorldX = 5, exitWorldY = 28,
            containers = listOf(
                InteriorContainer(
                    id = "cg_cabinet",
                    label = "Alacena familiar",
                    kind = "cabinet",
                    x = 3.5f, y = 1.7f,
                    items = listOf(item("garbanzos", 2), item("frijoles", 1), item("chiles", 1), item("cantimplora_militar", 1, uses = 4, waterMl = 1000)),
                ),
            ),
        ),
        "hospital_ruinas" to InteriorRoom(
            id = "hospital_ruinas",
            title = "Hospital en Ruinas",
            region = RegionId.ZONA_ROJA,
            width = 7, height = 7,
            wallColorHex = 0xFF3E464B,
            floorColorHex = 0xFF292E31,
            exitX = 3.5f, exitY = 6.2f,
            exitWorldX = 33, exitWorldY = 23,
            containers = listOf(
                InteriorContainer(
                    id = "hr_med",
                    label = "Carrito quirúrgico",
                    kind = "medkit",
                    x = 3.5f, y = 1.7f,
                    items = listOf(item("morfina", 1), item("botiquin_militar", 1), item("pastillas_antirrad", 2), item("antibioticos", 1)),
                    isRadioactive = true,
                ),
            ),
        ),
        "puesto_militar" to InteriorRoom(
            id = "puesto_militar",
            title = "Puesto Militar",
            region = RegionId.ZONA_ROJA,
            width = 7, height = 7,
            wallColorHex = 0xFF333D32,
            floorColorHex = 0xFF1F241F,
            exitX = 3.5f, exitY = 6.2f,
            exitWorldX = 33, exitWorldY = 27,
            containers = listOf(
                InteriorContainer(
                    id = "pm_crate1",
                    label = "Cofre táctico NBT",
                    kind = "crate",
                    x = 1.8f, y = 1.7f,
                    items = listOf(item("traje_militar", 1), item("geiger_mejorado", 1), item("mochila_militar", 1)),
                    isRadioactive = true,
                ),
                InteriorContainer(
                    id = "pm_crate2",
                    label = "Suministro alfa",
                    kind = "medkit",
                    x = 5.2f, y = 1.7f,
                    items = listOf(item("autoinyector", 2), item("botiquin_militar", 1), item("morfina", 1)),
                    isRadioactive = true,
                ),
            ),
        ),
    )
}
