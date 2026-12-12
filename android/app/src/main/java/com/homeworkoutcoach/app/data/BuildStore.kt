package com.homeworkoutcoach.app.data

import kotlinx.coroutines.flow.Flow

/** Building time added by hand ("+ Add time"). */
data class BuildEntry(val id: Long = 0, val epochDay: Long, val areaId: String, val minutes: Int, val addedMillis: Long)

/** Time added by hand, and the scroll minutes of past days. All on the phone. */
interface BuildRepository {
    fun entries(): Flow<List<BuildEntry>>

    suspend fun add(entry: BuildEntry): Long

    suspend fun delete(id: Long)

    /** Changes the minutes of entry [id]. */
    suspend fun setMinutes(id: Long, minutes: Int)

    /** Minutes in the picked apps, by epoch day. */
    fun scrollDays(): Flow<Map<Long, Int>>

    suspend fun saveScrollDay(epochDay: Long, minutes: Int)

    suspend fun wipe()
}
