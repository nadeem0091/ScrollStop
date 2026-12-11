package com.scrollstop.app.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/** One row per day per app. `date` is ISO yyyy-MM-dd in local time. */
@Entity(tableName = "daily_stats", primaryKeys = ["date", "app"])
data class DailyStat(
    val date: String,
    val app: String,
    val blocks: Int = 0,
    @ColumnInfo(name = "used_seconds") val usedSeconds: Long = 0,
)

data class DayTotal(
    val date: String,
    val blocks: Int,
    @ColumnInfo(name = "used_seconds") val usedSeconds: Long,
)

@Dao
interface StatsDao {
    @Query("INSERT OR IGNORE INTO daily_stats(date, app, blocks, used_seconds) VALUES(:date, :app, 0, 0)")
    suspend fun ensureRow(date: String, app: String)

    @Query("UPDATE daily_stats SET blocks = blocks + 1 WHERE date = :date AND app = :app")
    suspend fun incrementBlocks(date: String, app: String)

    @Query("UPDATE daily_stats SET used_seconds = used_seconds + :seconds WHERE date = :date AND app = :app")
    suspend fun addUsedSeconds(date: String, app: String, seconds: Long)

    @Query("SELECT used_seconds FROM daily_stats WHERE date = :date AND app = :app")
    suspend fun usedSeconds(date: String, app: String): Long?

    @Query("SELECT * FROM daily_stats WHERE date = :date")
    fun observeDay(date: String): Flow<List<DailyStat>>

    @Query(
        "SELECT date, SUM(blocks) AS blocks, SUM(used_seconds) AS used_seconds FROM daily_stats " +
            "WHERE date >= :fromDate GROUP BY date ORDER BY date",
    )
    fun observeTotalsSince(fromDate: String): Flow<List<DayTotal>>

    @Query("SELECT COALESCE(SUM(blocks), 0) FROM daily_stats")
    fun observeAllTimeBlocks(): Flow<Int>
}

@Database(entities = [DailyStat::class], version = 1, exportSchema = false)
abstract class StatsDatabase : RoomDatabase() {
    abstract fun statsDao(): StatsDao

    companion object {
        fun create(context: Context): StatsDatabase =
            Room.databaseBuilder(context.applicationContext, StatsDatabase::class.java, "scrollstop_stats.db")
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}
