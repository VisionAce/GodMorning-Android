package com.cxd.godmorning

import com.google.firebase.firestore.DocumentId
import java.util.Date
import androidx.room.Entity
import androidx.room.PrimaryKey

// 對應 Swift 的 ContextString
data class ContextString(
    val page: String = "",
    val context: List<String> = emptyList()
)

// 對應 Swift 的 DayMessage
data class DayMessage(
    val data: List<ContextString> = emptyList(),
    val day: String = "",
    val type: String = "",
    val week: String = ""
)

// 對應 Swift 的 Stgdata_v1 (用來接收 Firebase 的資料)
data class Stgdata_v1(
    @DocumentId val id: String = "",
    val created_day: Date? = null,
    val day_messages: List<DayMessage> = emptyList(),
    val db_version: String = "",
    val ended_day: Date? = null,
    val outline: List<ContextString> = emptyList(),
    val section_name: String = "",
    val section_number: String = "",
    val started_day: Date? = null,
    val training_name: String = "",
    val training_topic: String = "",
    val training_year: String = "",
    val type: String = ""
)

// 對應 Swift 的 StgMetadata
data class StgMetadata(
    @DocumentId val id: String = "",
    val version: String = ""
)

// 對應 SwiftData 的 @Model class ReadData_v2
@Entity(tableName = "read_data")
data class ReadData_v2(
    @PrimaryKey val id: String,
    val created_day: Date?,
    val ended_day: Date?,
    val section_name: String,
    val section_number: String,
    val started_day: Date?,
    val training_name: String,
    val training_topic: String,
    val training_year: String,
    val type: String,
    // 這裡我們直接存 List，但稍後要透過 Converter 告訴 Room 怎麼存
    val day_messages: List<DayMessage>,
    val outline: List<ContextString>,
    val readingWeek: String? = null,
    val noteMessageID: String? = null
)
