package com.example.data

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
import com.example.dsp.ChannelDelayConfig
import com.example.dsp.CrossoverConfig
import com.example.dsp.DspConfiguration
import com.example.dsp.FilterSlope
import com.example.dsp.FilterType
import com.example.dsp.MasterEffects
import com.example.dsp.default21Channels
import com.example.dsp.defaultEqBands
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "dsp_presets")
data class PresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String,
    val category: String,
    val isFactory: Boolean = false,
    val isPinned: Boolean = false,
    val configJson: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Dao
interface PresetDao {
    @Query("SELECT * FROM dsp_presets ORDER BY isPinned DESC, updatedAt DESC")
    fun observeAllPresets(): Flow<List<PresetEntity>>

    @Query("SELECT COUNT(*) FROM dsp_presets")
    suspend fun getPresetCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPreset(preset: PresetEntity): Long

    @Query("DELETE FROM dsp_presets WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE dsp_presets SET isPinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean)
}

@Database(entities = [PresetEntity::class], version = 2, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun presetDao(): PresetDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "jile_dsp_presets.db"
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

class PresetRepository(private val dao: PresetDao) {

    val allPresets: Flow<List<PresetEntity>> = dao.observeAllPresets()

    suspend fun ensureFactoryPresetsSeeded() {
        if (dao.getPresetCount() > 0) return
        val base = default21Channels()
        val factoryConfigs = listOf(
            Triple("SQ 2.1 Reference", "จูนเวทีเสียง 2.1 สมดุล + Time Alignment", true) to DspConfiguration(
                presetName = "SQ 2.1 Reference",
                channels = base
            ),
            Triple("SPL 2.1 Bass", "เน้นซับวูฟเฟอร์หนักแน่น 45-80Hz + Dynamic Bass", true) to DspConfiguration(
                presetName = "SPL 2.1 Bass",
                channels = base.map { ch ->
                    if (ch.id == 2) {
                        ch.copy(
                            levelDb = 3.5f,
                            eqBands = defaultEqBands(listOf(5.0f, 4.0f, 1.5f, -1.0f, 0f, 0f, 0f, 0f, 0f, 0f)),
                            crossover = CrossoverConfig(30f, FilterType.BUTTERWORTH, FilterSlope.DB_24, 90f, FilterType.LINKWITZ_RILEY, FilterSlope.DB_24)
                        )
                    } else {
                        ch.copy(eqBands = defaultEqBands(listOf(2.0f, 1.5f, 0f, -1.5f, 0f, 1.0f, 2.0f, 2.5f, 2.0f, 1.5f)))
                    }
                },
                effects = MasterEffects(dynamicBassDb = 4.5f, compThresholdDb = -10f, compRatio = 3.5f)
            ),
            Triple("Vocal & Acoustic", "เสียงร้องใสเด่น อบอุ่น พร้อม Reverb ห้องคอนเสิร์ต", true) to DspConfiguration(
                presetName = "Vocal & Acoustic",
                channels = base.map { ch ->
                    if (ch.id in 0..1) {
                        ch.copy(eqBands = defaultEqBands(listOf(-1.0f, 0f, 1.0f, 2.5f, 3.0f, 2.5f, 1.5f, 1.0f, 0.5f, 0f)))
                    } else ch
                },
                effects = MasterEffects(reverbEnabled = true, reverbMix = 0.24f, reverbRoomSize = 0.52f, dynamicBassDb = 1.0f)
            ),
            Triple("Wide Stage 2.1", "เวทีเสียงกว้าง 1.35x ปลายแหลมคมชัด เบสกระชับ", false) to DspConfiguration(
                presetName = "Wide Stage 2.1",
                channels = base.map { ch ->
                    ch.copy(eqBands = defaultEqBands(listOf(3.5f, 2.5f, 0.5f, -2.0f, -1.0f, 0.5f, 2.5f, 3.5f, 4.0f, 3.0f)))
                },
                effects = MasterEffects(stereoWidth = 1.35f, dynamicBassDb = 3.0f, loudnessContour = true)
            ),
            Triple("Flat 2.1 Reset", "ค่ามาตรฐานเรียบสนิท 0 dB ไม่มี Delay สำหรับเริ่มจูนใหม่", false) to DspConfiguration(
                presetName = "Flat 2.1 Reset",
                channels = base.map { ch ->
                    ch.copy(
                        levelDb = 0f,
                        eqBands = defaultEqBands(),
                        crossover = CrossoverConfig(20f, FilterType.BUTTERWORTH, FilterSlope.OFF, 20000f, FilterType.BUTTERWORTH, FilterSlope.OFF),
                        delay = ChannelDelayConfig(0f, 0f, false)
                    )
                },
                effects = MasterEffects(compressorEnabled = false, dynamicBassDb = 0f, reverbEnabled = false, stereoWidth = 1.0f)
            )
        )

        factoryConfigs.forEachIndexed { idx, (meta, cfg) ->
            dao.insertPreset(
                PresetEntity(
                    name = meta.first,
                    description = meta.second,
                    category = "Factory",
                    isFactory = true,
                    isPinned = meta.third,
                    configJson = DspJsonCodec.toJsonString(cfg),
                    updatedAt = System.currentTimeMillis() - idx * 1000L
                )
            )
        }
    }

    suspend fun savePreset(
        name: String,
        description: String,
        config: DspConfiguration,
        existingId: Long = 0L,
        isPinned: Boolean = true
    ): Long {
        val cleanName = name.trim().ifEmpty { "My 2.1 Setup" }
        val updatedConfig = config.copy(presetName = cleanName)
        return dao.insertPreset(
            PresetEntity(
                id = existingId,
                name = cleanName,
                description = description.ifBlank { "บันทึกการปรับแต่งเสียง 2.1 ส่วนตัว" },
                category = "User",
                isFactory = false,
                isPinned = isPinned,
                configJson = DspJsonCodec.toJsonString(updatedConfig),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun togglePin(id: Long, pinned: Boolean) = dao.setPinned(id, pinned)

    suspend fun deletePreset(id: Long) = dao.deleteById(id)
}
