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

/** Serializable snapshot persisted locally inside Room. */
data class SavedGameSnapshot(
    val playerX: Float,
    val playerY: Float,
    val health: Float,
    val food: Float,
    val thirst: Float,
    val energy: Float,
    val radTotalMSv: Float,
    val currentRegion: RegionId,
    val isRaining: Boolean,
    val conditions: List<ConditionType>,
    val buffs: List<ActiveBuff>,
    val isFlashlightOn: Boolean,
    val maxStatus: MaxStatus,
    val maxX: Float,
    val maxY: Float,
    val heardPuppyCry: Boolean,
    val tutorialStep: Int,
    val missionText: String,
    val radioVisited: Boolean,
    val geigerUnlocked: Boolean,
    val keysCount: Int,
    val ropeUsedLedges: List<String>,
    val inventory: List<InventoryItem>,
    val equipped: Map<String, String>,
    val revealedCells: List<Int>,
    val hiddenKeys: List<HiddenKeySpot>,
    val lockables: Map<String, LockedDoorOrTrunk>,
    val interiorRooms: Map<String, InteriorRoom>,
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
