package com.cxd.godmorning

import androidx.room.TypeConverter
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.util.Date

class Converters {
    private val gson = Gson()

    // 處理 Date 轉換
    @TypeConverter
    fun fromTimestamp(value: Long?): Date? {
        return value?.let { Date(it) }
    }

    @TypeConverter
    fun dateToTimestamp(date: Date?): Long? {
        return date?.time
    }

    // 處理 List<DayMessage> 轉換
    @TypeConverter
    fun fromDayMessageList(value: String?): List<DayMessage> {
        if (value == null) return emptyList()
        val listType = object : TypeToken<List<DayMessage>>() {}.type
        return gson.fromJson(value, listType)
    }

    @TypeConverter
    fun toDayMessageList(list: List<DayMessage>?): String {
        return gson.toJson(list)
    }

    // 處理 List<ContextString> 轉換
    @TypeConverter
    fun fromContextStringList(value: String?): List<ContextString> {
        if (value == null) return emptyList()
        val listType = object : TypeToken<List<ContextString>>() {}.type
        return gson.fromJson(value, listType)
    }

    @TypeConverter
    fun toContextStringList(list: List<ContextString>?): String {
        return gson.toJson(list)
    }
}