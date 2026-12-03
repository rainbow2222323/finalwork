package com.example.finalwork.core.data

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * 日期工具。全局统一使用 epochDay（LocalDate.toEpochDay）作为“某一天”的标识。
 */
object DateUtils {

    fun todayEpochDay(): Long = LocalDate.now().toEpochDay()

    fun epochDayOf(date: LocalDate): Long = date.toEpochDay()

    /** 最近 [days] 天的日期（含今天），由远到近排列。 */
    fun recentDays(days: Int): List<LocalDate> {
        val today = LocalDate.now()
        val start = today.minusDays((days - 1).toLong())
        return generateSequence(start) { it.plusDays(1) }.take(days).toList()
    }

    /** 本周（周一到周日）最近 7 天。 */
    fun currentWeek(): List<LocalDate> {
        val today = LocalDate.now()
        val monday = today.with(DayOfWeek.MONDAY)
        return generateSequence(monday) { it.plusDays(1) }.take(7).toList()
    }

    /** 日历热力图用的最近 [weeks] 周（每周 7 天，周一对齐）。 */
    fun recentWeeks(weeks: Int): List<List<LocalDate>> {
        val today = LocalDate.now()
        val thisMonday = today.with(DayOfWeek.MONDAY)
        return (weeks - 1 downTo 0).map { back ->
            val monday = thisMonday.minusWeeks(back.toLong())
            generateSequence(monday) { it.plusDays(1) }.take(7).toList()
        }
    }

    fun formatTime(hour: Int, minute: Int): String =
        String.format("%02d:%02d", hour, minute)

    /** 当天第几分钟（0..1439）-> "HH:mm"。 */
    fun formatMinuteOfDay(minuteOfDay: Int): String =
        formatTime(minuteOfDay / 60, minuteOfDay % 60)

    fun formatDuration(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h > 0 && m > 0 -> "${h}小时${m}分"
            h > 0 -> "${h}小时"
            else -> "${m}分钟"
        }
    }
}
