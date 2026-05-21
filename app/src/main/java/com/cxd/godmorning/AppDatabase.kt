package com.cxd.godmorning


import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

// version = 1 代表資料庫版本，以後若新增欄位就要把數字 +1
@Database(entities = [ReadData_v2::class], version = 1, exportSchema = false)
@TypeConverters(Converters::class) // 🌟 告訴 Room 遇到 List 時要去這裡找轉換邏輯
abstract class AppDatabase : RoomDatabase() {

    abstract fun readDataDao(): ReadDataDao

    // 建立單例模式 (Singleton)，確保整個 App 共用同一個資料庫連線
    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "godmorning_database" // 你的本地資料庫名稱
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}