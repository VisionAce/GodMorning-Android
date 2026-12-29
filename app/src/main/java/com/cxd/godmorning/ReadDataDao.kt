package com.cxd.godmorning

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ReadDataDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(data: List<ReadData_v2>)

    @Query("SELECT * FROM read_data ORDER BY created_day DESC")
    fun getAllReadData(): Flow<List<ReadData_v2>>

    @Query("DELETE FROM read_data")
    suspend fun deleteAllReadData()
}
