package com.homeworkoutcoach.app.data.room

import androidx.room.withTransaction
import com.homeworkoutcoach.app.data.BuildEntry
import com.homeworkoutcoach.app.data.BuildRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomBuildRepository(private val db: TrainingDatabase) : BuildRepository {
    private val dao get() = db.build()

    override fun entries(): Flow<List<BuildEntry>> = dao.observeEntries().map { rows ->
        rows.map { BuildEntry(it.id, it.epochDay, it.areaId, it.minutes, it.addedMillis) }
    }

    override suspend fun add(entry: BuildEntry): Long =
        dao.insert(BuildEntryEntity(0, entry.epochDay, entry.areaId, entry.minutes, entry.addedMillis))

    override suspend fun delete(id: Long) = dao.delete(id)

    override suspend fun setMinutes(id: Long, minutes: Int) = dao.setMinutes(id, minutes)

    override fun scrollDays(): Flow<Map<Long, Int>> = dao.observeScrollDays().map { rows -> rows.associate { it.epochDay to it.minutes } }

    override suspend fun saveScrollDay(epochDay: Long, minutes: Int) = dao.upsertScrollDay(ScrollDayEntity(epochDay, minutes))

    override suspend fun wipe() = db.withTransaction {
        dao.clearEntries()
        dao.clearScrollDays()
    }
}
