package com.allenshiina.chronoloop

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "timeline_tracks")
data class TimelineTrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val position: Int,
    val character: String,
    val initials: String,
    val tintArgb: Int
)

@Entity(
    tableName = "timeline_blocks",
    foreignKeys = [ForeignKey(entity = TimelineTrackEntity::class, parentColumns = ["id"], childColumns = ["trackId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("trackId")]
)
data class TimelineBlockEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trackId: Long,
    val isBuff: Boolean,
    val title: String,
    val startSeconds: Int,
    val durationSeconds: Int,
    val colorArgb: Int,
    val detail: String
)

data class TimelineTrackWithBlocks(
    @Embedded val track: TimelineTrackEntity,
    @Relation(parentColumn = "id", entityColumn = "trackId") val blocks: List<TimelineBlockEntity>
)

@Dao
interface TimelineDao {
    @Transaction
    @Query("SELECT * FROM timeline_tracks ORDER BY position")
    fun observeTimeline(): Flow<List<TimelineTrackWithBlocks>>

    @Query("SELECT COUNT(*) FROM timeline_tracks")
    suspend fun trackCount(): Int

    @Insert
    suspend fun insertTrack(track: TimelineTrackEntity): Long

    @Insert
    suspend fun insertBlocks(blocks: List<TimelineBlockEntity>)

    @Insert
    suspend fun insertBlock(block: TimelineBlockEntity)

    @Update
    suspend fun updateBlock(block: TimelineBlockEntity)

    @Query("DELETE FROM timeline_blocks WHERE id = :blockId")
    suspend fun deleteBlock(blockId: Long)
}

@Database(entities = [TimelineTrackEntity::class, TimelineBlockEntity::class], version = 1, exportSchema = false)
abstract class TimelineDatabase : RoomDatabase() {
    abstract fun timelineDao(): TimelineDao

    suspend fun seedIfEmpty() {
        if (timelineDao().trackCount() > 0) return
        withTransaction {
            val dao = timelineDao()
            val ids = listOf(
                dao.insertTrack(TimelineTrackEntity(position = 0, character = "角色 A", initials = "A", tintArgb = 0xFF8DA8E8.toInt())),
                dao.insertTrack(TimelineTrackEntity(position = 1, character = "角色 B", initials = "B", tintArgb = 0xFFE0B47D.toInt())),
                dao.insertTrack(TimelineTrackEntity(position = 2, character = "主输出", initials = "C", tintArgb = 0xFFB5A0E8.toInt()))
            )
            dao.insertBlocks(listOf(
                TimelineBlockEntity(trackId = ids[0], isBuff = false, title = "登场", startSeconds = 0, durationSeconds = 2, colorArgb = 0xFF8097D6.toInt(), detail = "角色 A 登场 · 0 秒"),
                TimelineBlockEntity(trackId = ids[0], isBuff = false, title = "共鸣技能", startSeconds = 4, durationSeconds = 2, colorArgb = 0xFF8097D6.toInt(), detail = "角色 A 共鸣技能 · 4 秒"),
                TimelineBlockEntity(trackId = ids[0], isBuff = false, title = "切换", startSeconds = 10, durationSeconds = 1, colorArgb = 0xFF8097D6.toInt(), detail = "切换至下一位角色 · 10 秒"),
                TimelineBlockEntity(trackId = ids[0], isBuff = true, title = "团队增益 A", startSeconds = 4, durationSeconds = 10, colorArgb = 0xFF5E9F91.toInt(), detail = "团队增益 A · 4–14 秒"),
                TimelineBlockEntity(trackId = ids[1], isBuff = false, title = "登场", startSeconds = 10, durationSeconds = 2, colorArgb = 0xFFC18B55.toInt(), detail = "角色 B 登场 · 10 秒"),
                TimelineBlockEntity(trackId = ids[1], isBuff = false, title = "强化技能", startSeconds = 13, durationSeconds = 3, colorArgb = 0xFFC18B55.toInt(), detail = "角色 B 强化技能 · 13 秒"),
                TimelineBlockEntity(trackId = ids[1], isBuff = true, title = "伤害增益", startSeconds = 13, durationSeconds = 8, colorArgb = 0xFF5E9F91.toInt(), detail = "伤害增益 · 13–21 秒"),
                TimelineBlockEntity(trackId = ids[2], isBuff = false, title = "输出启动", startSeconds = 21, durationSeconds = 2, colorArgb = 0xFF9A83D1.toInt(), detail = "主输出开始 · 21 秒"),
                TimelineBlockEntity(trackId = ids[2], isBuff = false, title = "共鸣解放", startSeconds = 25, durationSeconds = 3, colorArgb = 0xFF9A83D1.toInt(), detail = "主输出共鸣解放 · 25 秒"),
                TimelineBlockEntity(trackId = ids[2], isBuff = true, title = "爆发窗口", startSeconds = 21, durationSeconds = 9, colorArgb = 0xFFB18A54.toInt(), detail = "主输出爆发窗口 · 21–30 秒")
            ))
        }
    }

    companion object {
        @Volatile private var INSTANCE: TimelineDatabase? = null

        fun getInstance(context: Context): TimelineDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(context.applicationContext, TimelineDatabase::class.java, "chronoloop_timeline.db")
                    .build().also { INSTANCE = it }
            }
    }
}
