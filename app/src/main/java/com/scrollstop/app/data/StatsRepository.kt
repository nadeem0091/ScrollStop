package com.scrollstop.app.data

import com.scrollstop.app.detection.AppId
import com.scrollstop.app.util.DateUtil
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

data class WeekDay(val date: LocalDate, val blocks: Int)

class StatsRepository(private val dao: StatsDao) {

    suspend fun recordBlock(app: AppId, date: LocalDate = DateUtil.today()) {
        val d = date.toString()
        dao.ensureRow(d, app.name)
        dao.incrementBlocks(d, app.name)
    }

    suspend fun addUsedSeconds(app: AppId, seconds: Long, date: LocalDate = DateUtil.today()) {
        if (seconds <= 0) return
        val d = date.toString()
        dao.ensureRow(d, app.name)
        dao.addUsedSeconds(d, app.name, seconds)
    }

    suspend fun usedSeconds(app: AppId, date: LocalDate = DateUtil.today()): Long =
        dao.usedSeconds(date.toString(), app.name) ?: 0L

    /** Per-app rows for one day (used for "used X of Y minutes" on the cards). */
    fun observeDay(date: LocalDate): Flow<Map<AppId, DailyStat>> =
        dao.observeDay(date.toString()).map { rows ->
            rows.mapNotNull { row -> runCatching { AppId.valueOf(row.app) }.getOrNull()?.let { it to row } }.toMap()
        }

    /** The last 7 days including [today], oldest first; days without data have 0 blocks. */
    fun observeWeek(today: LocalDate): Flow<List<WeekDay>> {
        val from = today.minusDays(6)
        return dao.observeTotalsSince(from.toString()).map { rows ->
            val byDate = rows.associateBy { it.date }
            (0L..6L).map { i ->
                val day = from.plusDays(i)
                WeekDay(day, byDate[day.toString()]?.blocks ?: 0)
            }
        }
    }

    fun observeAllTimeBlocks(): Flow<Int> = dao.observeAllTimeBlocks()
}
