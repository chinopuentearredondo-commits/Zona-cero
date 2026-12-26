package com.example.game.data

import com.example.game.model.HiddenKeySpot
import com.example.game.model.HouseStyle
import com.example.game.model.InteriorContainer
import com.example.game.model.InteriorRoom
import com.example.game.model.RatEnemy
import com.example.game.model.RegionId

/**
 * 10 larger multi-room 2D cutaway house interiors covering 5 distinct visual styles.
 * Each building has 2 connected rooms separated by a dividing wall with a walkable doorway.
 * Exactly 2 out of 10 houses are locked (1/5 = 20%), each paired with a key placed strictly nearby.
 */
object WorldInteriorsData {

    fun buildInteriors(): Map<String, InteriorRoom> = mapOf(
        // 1. RADIO / OFICINA (unlocked) - Pueblo
        "radio_station" to InteriorRoom(
            id = "radio_station",
            title = "Estación de Radio",
            region = RegionId.PUEBLO,
            style = HouseStyle.RADIO_OFICINA,
            room1Label = "Recepción",
            room2Label = "Sala de Radio",
            width = 10, height = 7,
            dividerX = 5.0f, doorGapTop = 2.6f, doorGapBottom = 4.4f,
            wallColorHex = 0xFF3E4842,
            floorColorHex = 0xFF474C49,
            floor2ColorHex = 0xFF3A413D,
            exitX = 2.5f, exitY = 6.2f,
            exitWorldX = 8, exitWorldY = 9,
            worldOriginX = 5, worldOriginY = 5,
            worldFootprintW = 6, worldFootprintH = 4,
            isRadioStation = true,
            containers = listOf(
                InteriorContainer(
                    id = "radio_shelf",
                    label = "Archivador de emergencia",
                    kind = "shelf",
                    x = 1.6f, y = 1.4f,
                    items = listOf(
                        WorldMapData.item("agua_purificada", 2),
                        WorldMapData.item("palo_madera", 1, uses = 20),
                        WorldMapData.item("botella_vacia", 2),
                    ),
                ),
                InteriorContainer(
                    id = "radio_console",
                    label = "Consola de radio y Geiger",
                    kind = "radio",
                    x = 7.6f, y = 1.5f,
                    items = listOf(
                        WorldMapData.item("mapa_viejo", 1),
                        WorldMapData.item("pilas_aa", 2),
                    ),
                ),
                InteriorContainer(
                    id = "radio_table",
                    label = "Mesa del operador",
                    kind = "table",
                    x = 7.8f, y = 4.8f,
                    items = listOf(
                        WorldMapData.item("linterna_vieja", 1, uses = 100),
                        WorldMapData.item("cerillos", 1, uses = 10),
                    ),
                ),
            ),
        ),

        // 2. RESIDENCIAL (unlocked) - Pueblo
        "casa_inicial" to InteriorRoom(
            id = "casa_inicial",
            title = "Casa del Pueblo",
            region = RegionId.PUEBLO,
            style = HouseStyle.RESIDENCIAL,
            room1Label = "Sala / Cocina",
            room2Label = "Dormitorio",
            width = 10, height = 7,
            dividerX = 5.0f, doorGapTop = 2.6f, doorGapBottom = 4.4f,
            wallColorHex = 0xFF4F463B,
            floorColorHex = 0xFF5A4938,
            floor2ColorHex = 0xFF4E3F31,
            exitX = 2.5f, exitY = 6.2f,
            exitWorldX = 17, exitWorldY = 9,
            worldOriginX = 15, worldOriginY = 5,
            worldFootprintW = 6, worldFootprintH = 4,
            containers = listOf(
                InteriorContainer(
                    id = "ci_kitchen",
                    label = "Alacena de cocina",
                    kind = "cabinet",
                    x = 1.6f, y = 1.5f,
                    items = listOf(
                        WorldMapData.item("atun", 1),
                        WorldMapData.item("frijoles", 1),
                        WorldMapData.item("cuchillo_cocina", 1, uses = 30),
                    ),
                ),
                InteriorContainer(
                    id = "ci_table",
                    label = "Mesa del comedor",
                    kind = "table",
                    x = 3.4f, y = 4.5f,
                    items = listOf(
                        WorldMapData.item("botella_vacia", 1),
                        WorldMapData.item("verduras", 1),
                        WorldMapData.item("mochila_chica", 1),
                    ),
                ),
                InteriorContainer(
                    id = "ci_med",
                    label = "Botiquín del dormitorio",
                    kind = "medkit",
                    x = 8.1f, y = 1.6f,
                    items = listOf(
                        WorldMapData.item("vendaje_gasa", 1),
                        WorldMapData.item("analgesicas", 1),
                        WorldMapData.item("yodo", 1),
                    ),
                ),
            ),
        ),

        // 3. RESIDENCIAL (unlocked) - Max rescue house
        "casa_max" to InteriorRoom(
            id = "casa_max",
            title = "Casa del Perrito",
            region = RegionId.PUEBLO,
            style = HouseStyle.RESIDENCIAL,
            room1Label = "Comedor",
            room2Label = "Cuarto trasero",
            width = 10, height = 7,
            dividerX = 5.0f, doorGapTop = 2.6f, doorGapBottom = 4.4f,
            wallColorHex = 0xFF463B36,
            floorColorHex = 0xFF4D3F33,
            floor2ColorHex = 0xFF3E332A,
            exitX = 2.5f, exitY = 6.2f,
            exitWorldX = 17, exitWorldY = 18,
            worldOriginX = 15, worldOriginY = 14,
            worldFootprintW = 6, worldFootprintH = 4,
            isMaxHouse = true,
            rats = listOf(
                RatEnemy("rat_1", 6.8f, 2.3f, hp = 4, maxHp = 4),
                RatEnemy("rat_2", 8.2f, 3.0f, hp = 4, maxHp = 4),
                RatEnemy("rat_3", 7.3f, 4.3f, hp = 4, maxHp = 4),
            ),
            containers = listOf(
                InteriorContainer(
                    id = "max_shelf",
                    label = "Estante polvoriento",
                    kind = "shelf",
                    x = 1.6f, y = 1.5f,
                    items = listOf(
                        WorldMapData.item("sardinas", 1),
                        WorldMapData.item("navaja", 1),
                        WorldMapData.item("mascara_polvo", 1),
                    ),
                ),
                InteriorContainer(
                    id = "max_crate",
                    label = "Caja junto a Max",
                    kind = "crate",
                    x = 8.4f, y = 1.5f,
                    items = listOf(
                        WorldMapData.item("agua_purificada", 1),
                        WorldMapData.item("chiles", 1),
                        WorldMapData.item("botiquin_normal", 1),
                    ),
                ),
            ),
        ),

        // 4. RESIDENCIAL (LOCKED #1 of 2 — 1/5 houses!)
        "pueblo_cerrada" to InteriorRoom(
            id = "pueblo_cerrada",
            title = "Casa Cerrada",
            region = RegionId.PUEBLO,
            style = HouseStyle.RESIDENCIAL,
            room1Label = "Vestíbulo",
            room2Label = "Despensa privada",
            width = 10, height = 7,
            dividerX = 5.0f, doorGapTop = 2.6f, doorGapBottom = 4.4f,
            wallColorHex = 0xFF3E454C,
            floorColorHex = 0xFF474E54,
            floor2ColorHex = 0xFF383E44,
            exitX = 2.5f, exitY = 6.2f,
            exitWorldX = 7, exitWorldY = 18,
            worldOriginX = 4, worldOriginY = 14,
            worldFootprintW = 6, worldFootprintH = 4,
            containers = listOf(
                InteriorContainer(
                    id = "pc_crate",
                    label = "Baúl reforzado",
                    kind = "crate",
                    x = 7.6f, y = 1.6f,
                    items = listOf(
                        WorldMapData.item("linterna_potente", 1, uses = 100),
                        WorldMapData.item("mochila_grande", 1),
                        WorldMapData.item("bate_beisbol", 1, uses = 50),
                    ),
                ),
                InteriorContainer(
                    id = "pc_med",
                    label = "Gabinete médico",
                    kind = "medkit",
                    x = 1.6f, y = 1.8f,
                    items = listOf(
                        WorldMapData.item("antibioticos", 1),
                        WorldMapData.item("vendaje_compresivo", 1),
                        WorldMapData.item("tabletas_purificadoras", 1, uses = 4),
                    ),
                ),
            ),
        ),

        // 5. TIENDA / GASOLINERA (unlocked) - Carretera
        "tienda_carretera" to InteriorRoom(
            id = "tienda_carretera",
            title = "Tienda y Gasolinera",
            region = RegionId.CARRETERA,
            style = HouseStyle.TIENDA_GASOLINERA,
            room1Label = "Mostrador",
            room2Label = "Trastienda",
            width = 10, height = 7,
            dividerX = 5.0f, doorGapTop = 2.6f, doorGapBottom = 4.4f,
            wallColorHex = 0xFF4F4A38,
            floorColorHex = 0xFF4D4B43,
            floor2ColorHex = 0xFF3E3C35,
            exitX = 2.5f, exitY = 6.2f,
            exitWorldX = 33, exitWorldY = 8,
            worldOriginX = 30, worldOriginY = 4,
            worldFootprintW = 7, worldFootprintH = 4,
            containers = listOf(
                InteriorContainer(
                    id = "tc_shelf",
                    label = "Góndola de bebidas",
                    kind = "shelf",
                    x = 1.8f, y = 1.6f,
                    items = listOf(
                        WorldMapData.item("bebida_energetica", 2),
                        WorldMapData.item("agua_purificada", 1),
                        WorldMapData.item("purificador_portatil", 1, uses = 5),
                    ),
                ),
                InteriorContainer(
                    id = "tc_cabinet",
                    label = "Mostrador saqueado",
                    kind = "cabinet",
                    x = 7.4f, y = 1.8f,
                    items = listOf(
                        WorldMapData.item("chiles", 1),
                        WorldMapData.item("maiz", 1),
                        WorldMapData.item("pilas_aa", 2),
                    ),
                ),
                InteriorContainer(
                    id = "tc_crate",
                    label = "Cajas de almacén",
                    kind = "crate",
                    x = 7.9f, y = 5.0f,
                    items = listOf(
                        WorldMapData.item("atun", 1),
                        WorldMapData.item("cerillos", 1, uses = 10),
                    ),
                ),
            ),
        ),

        // 6. RADIO / OFICINA (unlocked) - Carretera
        "oficina_carretera" to InteriorRoom(
            id = "oficina_carretera",
            title = "Oficina de Correos",
            region = RegionId.CARRETERA,
            style = HouseStyle.RADIO_OFICINA,
            room1Label = "Atención",
            room2Label = "Archivo postal",
            width = 10, height = 7,
            dividerX = 5.0f, doorGapTop = 2.6f, doorGapBottom = 4.4f,
            wallColorHex = 0xFF42474A,
            floorColorHex = 0xFF4A4F52,
            floor2ColorHex = 0xFF3A3F42,
            exitX = 2.5f, exitY = 6.2f,
            exitWorldX = 44, exitWorldY = 8,
            worldOriginX = 41, worldOriginY = 4,
            worldFootprintW = 6, worldFootprintH = 4,
            containers = listOf(
                InteriorContainer(
                    id = "oc_table",
                    label = "Escritorio de envíos",
                    kind = "table",
                    x = 2.0f, y = 2.0f,
                    items = listOf(
                        WorldMapData.item("mapa_viejo", 1),
                        WorldMapData.item("brujula", 1),
                    ),
                ),
                InteriorContainer(
                    id = "oc_shelf",
                    label = "Estante de paquetes",
                    kind = "shelf",
                    x = 7.7f, y = 1.6f,
                    items = listOf(
                        WorldMapData.item("botiquin_normal", 1),
                        WorldMapData.item("cuerda", 1, uses = 3),
                        WorldMapData.item("pilas_aa", 1),
                    ),
                ),
            ),
        ),

        // 7. ALMACÉN / BÚNKER (unlocked) - Carretera
        "almacen_carretera" to InteriorRoom(
            id = "almacen_carretera",
            title = "Almacén y Taller",
            region = RegionId.CARRETERA,
            style = HouseStyle.ALMACEN_BUNKER,
            room1Label = "Área de carga",
            room2Label = "Taller mecánico",
            width = 10, height = 7,
            dividerX = 5.0f, doorGapTop = 2.6f, doorGapBottom = 4.4f,
            wallColorHex = 0xFF3B3F42,
            floorColorHex = 0xFF363A3D,
            floor2ColorHex = 0xFF2B2F31,
            exitX = 2.5f, exitY = 6.2f,
            exitWorldX = 42, exitWorldY = 13,
            worldOriginX = 39, worldOriginY = 14,
            worldFootprintW = 7, worldFootprintH = 4,
            containers = listOf(
                InteriorContainer(
                    id = "ac_crate",
                    label = "Caja industrial",
                    kind = "crate",
                    x = 1.8f, y = 1.6f,
                    items = listOf(
                        WorldMapData.item("mascara_gas", 1),
                        WorldMapData.item("traje_ligero", 1),
                        WorldMapData.item("pastillas_antirrad", 1),
                    ),
                    isRadioactive = true,
                ),
                InteriorContainer(
                    id = "ac_bench",
                    label = "Banco de herramientas",
                    kind = "table",
                    x = 7.7f, y = 1.8f,
                    items = listOf(
                        WorldMapData.item("botas_trabajo", 1),
                        WorldMapData.item("navaja", 1),
                    ),
                ),
            ),
        ),

        // 8. CLÍNICA / GRANJA (unlocked) - Granjas
        "granero" to InteriorRoom(
            id = "granero",
            title = "Granero del Valle",
            region = RegionId.GRANJAS,
            style = HouseStyle.CLINICA_GRANJA,
            room1Label = "Despensa agrícola",
            room2Label = "Taller y reservas",
            width = 10, height = 7,
            dividerX = 5.0f, doorGapTop = 2.6f, doorGapBottom = 4.4f,
            wallColorHex = 0xFF5A3D2F,
            floorColorHex = 0xFF534031,
            floor2ColorHex = 0xFF423428,
            exitX = 2.5f, exitY = 6.2f,
            exitWorldX = 17, exitWorldY = 31,
            worldOriginX = 14, worldOriginY = 27,
            worldFootprintW = 7, worldFootprintH = 4,
            containers = listOf(
                InteriorContainer(
                    id = "gr_crate",
                    label = "Cosecha almacenada",
                    kind = "crate",
                    x = 1.7f, y = 1.6f,
                    items = listOf(
                        WorldMapData.item("maiz", 2),
                        WorldMapData.item("garbanzos", 2),
                        WorldMapData.item("verduras", 1),
                    ),
                ),
                InteriorContainer(
                    id = "gr_shelf",
                    label = "Estante de campo",
                    kind = "shelf",
                    x = 7.7f, y = 1.7f,
                    items = listOf(
                        WorldMapData.item("purificador_portatil", 1, uses = 5),
                        WorldMapData.item("tabletas_purificadoras", 1, uses = 4),
                        WorldMapData.item("cantimplora_militar", 1, uses = 4, waterMl = 1000),
                    ),
                ),
            ),
        ),

        // 9. CLÍNICA / GRANJA (unlocked) - Zona Roja
        "hospital_ruinas" to InteriorRoom(
            id = "hospital_ruinas",
            title = "Clínica en Ruinas",
            region = RegionId.ZONA_ROJA,
            style = HouseStyle.CLINICA_GRANJA,
            room1Label = "Consulta",
            room2Label = "Farmacia",
            width = 10, height = 7,
            dividerX = 5.0f, doorGapTop = 2.6f, doorGapBottom = 4.4f,
            wallColorHex = 0xFF3E464B,
            floorColorHex = 0xFF46504D,
            floor2ColorHex = 0xFF394240,
            exitX = 2.5f, exitY = 6.2f,
            exitWorldX = 45, exitWorldY = 30,
            worldOriginX = 42, worldOriginY = 26,
            worldFootprintW = 7, worldFootprintH = 4,
            containers = listOf(
                InteriorContainer(
                    id = "hr_med",
                    label = "Carrito quirúrgico",
                    kind = "medkit",
                    x = 1.8f, y = 1.6f,
                    items = listOf(
                        WorldMapData.item("morfina", 1),
                        WorldMapData.item("botiquin_militar", 1),
                    ),
                    isRadioactive = true,
                ),
                InteriorContainer(
                    id = "hr_cab",
                    label = "Estante de farmacia",
                    kind = "cabinet",
                    x = 7.7f, y = 1.7f,
                    items = listOf(
                        WorldMapData.item("pastillas_antirrad", 2),
                        WorldMapData.item("antibioticos", 1),
                        WorldMapData.item("vendaje_compresivo", 1),
                    ),
                    isRadioactive = true,
                ),
            ),
        ),

        // 10. ALMACÉN / BÚNKER (LOCKED #2 of 2 — 1/5 houses!)
        "puesto_militar" to InteriorRoom(
            id = "puesto_militar",
            title = "Búnker Militar",
            region = RegionId.ZONA_ROJA,
            style = HouseStyle.ALMACEN_BUNKER,
            room1Label = "Control blindado",
            room2Label = "Armería NBT",
            width = 10, height = 7,
            dividerX = 5.0f, doorGapTop = 2.6f, doorGapBottom = 4.4f,
            wallColorHex = 0xFF333D32,
            floorColorHex = 0xFF303630,
            floor2ColorHex = 0xFF232823,
            exitX = 2.5f, exitY = 6.2f,
            exitWorldX = 45, exitWorldY = 38,
            worldOriginX = 42, worldOriginY = 39,
            worldFootprintW = 7, worldFootprintH = 4,
            containers = listOf(
                InteriorContainer(
                    id = "pm_crate1",
                    label = "Cofre táctico NBT",
                    kind = "crate",
                    x = 7.5f, y = 1.6f,
                    items = listOf(
                        WorldMapData.item("traje_militar", 1),
                        WorldMapData.item("geiger_mejorado", 1),
                        WorldMapData.item("mochila_militar", 1),
                    ),
                    isRadioactive = true,
                ),
                InteriorContainer(
                    id = "pm_crate2",
                    label = "Suministro alfa",
                    kind = "medkit",
                    x = 1.8f, y = 1.6f,
                    items = listOf(
                        WorldMapData.item("autoinyector", 2),
                        WorldMapData.item("botiquin_militar", 1),
                        WorldMapData.item("morfina", 1),
                    ),
                    isRadioactive = true,
                ),
            ),
        ),

        // 11. COMISARÍA (LOCKED #3 of 3 — 3/14 ≈ 1/5 houses locked!) - Pueblo
        "comisaria_pueblo" to InteriorRoom(
            id = "comisaria_pueblo",
            title = "Comisaría del Pueblo",
            region = RegionId.PUEBLO,
            style = HouseStyle.COMISARIA,
            room1Label = "Guardia",
            room2Label = "Armería / Celdas",
            width = 10, height = 7,
            dividerX = 5.0f, doorGapTop = 2.6f, doorGapBottom = 4.4f,
            wallColorHex = 0xFF39424B,
            floorColorHex = 0xFF42484F,
            floor2ColorHex = 0xFF343A40,
            exitX = 2.5f, exitY = 6.2f,
            exitWorldX = 17, exitWorldY = 24,
            worldOriginX = 14, worldOriginY = 20,
            worldFootprintW = 6, worldFootprintH = 4,
            containers = listOf(
                InteriorContainer(
                    id = "com_desk",
                    label = "Escritorio de guardia",
                    kind = "table",
                    x = 1.8f, y = 1.6f,
                    items = listOf(
                        WorldMapData.item("pilas_aa", 2),
                        WorldMapData.item("linterna_potente", 1, uses = 100),
                        WorldMapData.item("navaja", 1),
                    ),
                ),
                InteriorContainer(
                    id = "com_armory",
                    label = "Armero reforzado",
                    kind = "crate",
                    x = 7.7f, y = 1.6f,
                    items = listOf(
                        WorldMapData.item("bate_beisbol", 1, uses = 50),
                        WorldMapData.item("botiquin_normal", 1),
                        WorldMapData.item("cantimplora_militar", 1, uses = 4, waterMl = 2000),
                    ),
                ),
            ),
        ),

        // 12. TALLER MECÁNICO (unlocked) - Carretera
        "taller_mecanico" to InteriorRoom(
            id = "taller_mecanico",
            title = "Taller Mecánico",
            region = RegionId.CARRETERA,
            style = HouseStyle.TALLER_MECANICO,
            room1Label = "Bahía de reparación",
            room2Label = "Oficina / Bodega",
            width = 10, height = 7,
            dividerX = 5.0f, doorGapTop = 2.6f, doorGapBottom = 4.4f,
            wallColorHex = 0xFF4A4239,
            floorColorHex = 0xFF3E3D3A,
            floor2ColorHex = 0xFF4B433B,
            exitX = 2.5f, exitY = 6.2f,
            exitWorldX = 34, exitWorldY = 14,
            worldOriginX = 32, worldOriginY = 15,
            worldFootprintW = 6, worldFootprintH = 4,
            containers = listOf(
                InteriorContainer(
                    id = "tm_tools",
                    label = "Banco de herramientas",
                    kind = "shelf",
                    x = 1.7f, y = 1.6f,
                    items = listOf(
                        WorldMapData.item("botas_trabajo", 1),
                        WorldMapData.item("cuerda", 1, uses = 3),
                        WorldMapData.item("pilas_aa", 2),
                    ),
                ),
                InteriorContainer(
                    id = "tm_crate",
                    label = "Caja de repuestos",
                    kind = "crate",
                    x = 7.8f, y = 1.7f,
                    items = listOf(
                        WorldMapData.item("cerillos", 1, uses = 10),
                        WorldMapData.item("bebida_energetica", 2),
                        WorldMapData.item("mochila_chica", 1),
                    ),
                ),
            ),
        ),

        // 13. FARMACIA DEL CRUCE (unlocked) - Granjas
        "farmacia_cruce" to InteriorRoom(
            id = "farmacia_cruce",
            title = "Farmacia del Cruce",
            region = RegionId.GRANJAS,
            style = HouseStyle.FARMACIA,
            room1Label = "Mostrador",
            room2Label = "Almacén médico",
            width = 10, height = 7,
            dividerX = 5.0f, doorGapTop = 2.6f, doorGapBottom = 4.4f,
            wallColorHex = 0xFF3E5248,
            floorColorHex = 0xFF5D6660,
            floor2ColorHex = 0xFF4B544E,
            exitX = 2.5f, exitY = 6.2f,
            exitWorldX = 9, exitWorldY = 48,
            worldOriginX = 4, worldOriginY = 49,
            worldFootprintW = 7, worldFootprintH = 4,
            containers = listOf(
                InteriorContainer(
                    id = "fc_med",
                    label = "Estante farmacéutico",
                    kind = "medkit",
                    x = 1.7f, y = 1.6f,
                    items = listOf(
                        WorldMapData.item("antibioticos", 1),
                        WorldMapData.item("analgesicas", 2),
                        WorldMapData.item("vendaje_gasa", 2),
                    ),
                ),
                InteriorContainer(
                    id = "fc_back",
                    label = "Gabinete sellado",
                    kind = "cabinet",
                    x = 7.8f, y = 1.6f,
                    items = listOf(
                        WorldMapData.item("yodo", 2),
                        WorldMapData.item("tabletas_purificadoras", 1, uses = 4),
                        WorldMapData.item("agua_purificada", 2),
                    ),
                ),
            ),
        ),

        // 14. CABAÑA DEL GUARDABOSQUES (unlocked) - Bosque
        "cabana_guardabosques" to InteriorRoom(
            id = "cabana_guardabosques",
            title = "Cabaña Guardabosques",
            region = RegionId.BOSQUE,
            style = HouseStyle.CABANA_BOSQUE,
            room1Label = "Estancia",
            room2Label = "Refugio",
            width = 10, height = 7,
            dividerX = 5.0f, doorGapTop = 2.6f, doorGapBottom = 4.4f,
            wallColorHex = 0xFF4E3B2B,
            floorColorHex = 0xFF5A422E,
            floor2ColorHex = 0xFF4A3626,
            exitX = 2.5f, exitY = 6.2f,
            exitWorldX = 34, exitWorldY = 41,
            worldOriginX = 32, worldOriginY = 37,
            worldFootprintW = 6, worldFootprintH = 4,
            containers = listOf(
                InteriorContainer(
                    id = "cg_shelf",
                    label = "Repisa del bosque",
                    kind = "shelf",
                    x = 1.6f, y = 1.6f,
                    items = listOf(
                        WorldMapData.item("cuerda", 1, uses = 3),
                        WorldMapData.item("cerillos", 1, uses = 10),
                        WorldMapData.item("frijoles", 1),
                    ),
                ),
                InteriorContainer(
                    id = "cg_crate",
                    label = "Baúl de explorador",
                    kind = "crate",
                    x = 7.7f, y = 1.6f,
                    items = listOf(
                        WorldMapData.item("brujula", 1),
                        WorldMapData.item("purificador_portatil", 1, uses = 5),
                        WorldMapData.item("chiles", 1),
                    ),
                ),
            ),
        ),
    )
}
