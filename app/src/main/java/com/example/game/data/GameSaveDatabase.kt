package com.example.game.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.game.model.ActiveBuff
import com.example.game.model.ConditionType
import com.example.game.model.EquipSlot
import com.example.game.model.HiddenKeySpot
import com.example.game.model.InteriorRoom
import com.example.game.model.InventoryItem
import com.example.game.model.LockedDoorOrTrunk
import com.example.game.model.MaxStatus
import com.example.game.model.RegionId
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

@Entity(tableName = "game_save")
data class GameSaveEntity(
    @PrimaryKey val slotId: Int = 1,
    val jsonPayload: String,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Dao
interface GameSaveDao {
    @Query("SELECT * FROM game_save WHERE slotId = 1 LIMIT 1")
    fun observeSave(): Flow<GameSaveEntity?>

    @Query("SELECT * FROM game_save WHERE slotId = 1 LIMIT 1")
    suspend fun getSave(): GameSaveEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSave(save: GameSaveEntity)

    @Query("DELETE FROM game_save WHERE slotId = 1")
    suspend fun clearSave()
}

@Database(entities = [GameSaveEntity::class], version = 1, exportSchema = false)
abstract class ZonaCeroDatabase : RoomDatabase() {
    abstract fun gameSaveDao(): GameSaveDao

    companion object {
        @Volatile private var instance: ZonaCeroDatabase? = null

        fun get(context: Context): ZonaCeroDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ZonaCeroDatabase::class.java,
                    "zona_cero.db",
                ).build().also { instance = it }
            }
        }
    }
}

/**
 * Serializable snapshot persisted locally inside Room.
 * Every field carries a default value so future updates that add fields can still
 * deserialize older player saves without wiping progress.
 */
data class SavedGameSnapshot(
    val schemaVersion: Int = 1,
    val playerX: Float = 7.5f,
    val playerY: Float = 8.5f,
    val health: Float = 100f,
    val food: Float = 85f,
    val thirst: Float = 80f,
    val energy: Float = 92f,
    val radTotalMSv: Float = 0f,
    val currentRegion: RegionId = RegionId.PUEBLO,
    val isRaining: Boolean = false,
    val conditions: List<ConditionType> = emptyList(),
    val buffs: List<ActiveBuff> = emptyList(),
    val isFlashlightOn: Boolean = true,
    val maxStatus: MaxStatus = MaxStatus.UNFOUND,
    val maxX: Float = 6.5f,
    val maxY: Float = 8.5f,
    val heardPuppyCry: Boolean = false,
    val tutorialStep: Int = 0,
    val missionText: String = "",
    val radioVisited: Boolean = false,
    val geigerUnlocked: Boolean = false,
    val keysCount: Int = 0,
    val ropeUsedLedges: List<String> = emptyList(),
    val inventory: List<InventoryItem> = emptyList(),
    val equipped: Map<String, String> = emptyMap(),
    val revealedCells: List<Int> = emptyList(),
    val hiddenKeys: List<HiddenKeySpot> = emptyList(),
    val lockables: Map<String, LockedDoorOrTrunk> = emptyMap(),
    val interiorRooms: Map<String, InteriorRoom> = emptyMap(),
    val mapVersion: Int = 1,
    val playTimeSec: Int = 0,
    val ratsDefeated: Int = 0,
    val exploredHouseIds: List<String> = emptyList(),
    val itemsLooted: Int = 0,
    val distanceWalked: Float = 0f,
)

class GameSaveRepository(context: Context) {
    private val dao = ZonaCeroDatabase.get(context).gameSaveDao()
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val adapter = moshi.adapter(SavedGameSnapshot::class.java)

    val saveFlow: Flow<GameSaveEntity?> = dao.observeSave()

    suspend fun save(snapshot: SavedGameSnapshot) = withContext(Dispatchers.IO) {
        val json = adapter.toJson(snapshot)
        dao.upsertSave(GameSaveEntity(slotId = 1, jsonPayload = json, updatedAtMs = System.currentTimeMillis()))
    }

    suspend fun load(): SavedGameSnapshot? = withContext(Dispatchers.IO) {
        val raw = dao.getSave()?.jsonPayload ?: return@withContext null
        runCatching { adapter.fromJson(raw) }.getOrNull()
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        dao.clearSave()
    }
}

fun Map<EquipSlot, String>.toRawMap(): Map<String, String> = mapKeys { it.key.name }
fun Map<String, String>.toEquipSlotMap(): Map<EquipSlot, String> =
    mapNotNull { (k, v) -> runCatching { EquipSlot.valueOf(k) to v }.getOrNull() }.toMap()
