package com.cxd.godmorning

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeParseException
import java.time.temporal.TemporalAdjusters

internal class ReadingWeek(now: Instant) {
    private val monday = now.plusSeconds(4 * 3600)
        .atZone(TAIPEI).toLocalDate()
        .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    private val reference = monday.atTime(12, 0).atZone(TAIPEI).toInstant()

    fun current(reads: List<ReadData_v2>) = latest(reads.filter { read ->
        val assigned = assignedWeek(read)
        if (assigned != null) {
            assigned == monday
        } else {
            val start = read.started_day?.toInstant()
            val end = read.ended_day?.toInstant()
            start != null && end != null && start <= reference && reference < end
        }
    })

    fun archived(reads: List<ReadData_v2>) = latest(reads.filter { read ->
        assignedWeek(read)?.let { it < monday }
            ?: (read.ended_day?.toInstant()?.let { it <= reference } == true)
    })

    private fun assignedWeek(read: ReadData_v2): LocalDate? {
        val value = read.readingWeek ?: return null
        return try {
            LocalDate.parse(value).takeIf { it.toString() == value && it.dayOfWeek == DayOfWeek.MONDAY }
        } catch (_: DateTimeParseException) {
            null
        }
    }

    private fun latest(reads: List<ReadData_v2>): List<ReadData_v2> = reads
        .filter { ('第' in it.section_number || '週' in it.section_number) && ' ' !in it.section_number }
        .sortedWith(compareByDescending<ReadData_v2> { it.created_day }.thenByDescending { it.id.toLongOrNull() })
        .distinctBy { it.section_number to it.training_topic }

    companion object {
        val TAIPEI: ZoneId = ZoneId.of("Asia/Taipei")
    }
}
