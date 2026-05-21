package com.cxd.godmorning

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ReadDataDao {
    /**
     * 對應 SwiftData 的 modelContext.insert()
     * 使用 REPLACE 策略：如果 id 相同（主鍵衝突），就直接覆蓋舊資料達成更新效果。
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReadData(data: ReadData_v2)

    /**
     * 對應 SwiftData 的 @Query
     * 回傳 Flow<List<...>>，當資料庫中的 read_data 表格有任何變動時，
     * Flow 會自動發送最新的 List 給 UI (搭配 collectAsState 使用)。
     */
    @Query("SELECT * FROM read_data ORDER BY created_day DESC")
    fun getAllReadData(): Flow<List<ReadData_v2>>

    /**
     * 對應 DeveloperView 裡面的「刪除模型與重置版本」
     * 執行此指令會清空本地資料庫中的所有閱讀資料。
     */
    @Query("DELETE FROM read_data")
    suspend fun deleteAllReadData()
}