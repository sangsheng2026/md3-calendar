package cn.sangsheng.calendar.data

import java.time.LocalDate
import java.time.LocalTime

/** 日程重复规则。「自定义」暂时没做，先覆盖常用的五档 */
enum class RepeatRule(val label: String) {
    NONE("永不"),
    DAILY("每天"),
    WEEKLY("每周"),
    MONTHLY("每月"),
    YEARLY("每年"),
}

data class CalendarEvent(
    val id: String,
    val title: String,
    val date: LocalDate,
    val timeText: String? = null,
    val note: String = "",
    val colorIndex: Int = 0,
    val remindEnabled: Boolean = false,
    /** 提前多少分钟提醒，0 = 准时 */
    val remindMinutesBefore: Int = 10,
    /** 重复规则，date 是第一次发生的日子 */
    val repeat: RepeatRule = RepeatRule.NONE,
) {
    /** 解析 HH:mm 形式的时间文本；解析不出来返回 null */
    fun timeOrNull(): LocalTime? {
        val raw = timeText?.trim() ?: return null
        val parts = raw.split(":", "：")
        if (parts.size != 2) return null
        val hour = parts[0].trim().toIntOrNull() ?: return null
        val minute = parts[1].trim().toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return LocalTime.of(hour, minute)
    }

    /** 这一天是否有这个日程（含重复规则展开） */
    fun occursOn(day: LocalDate): Boolean = when (repeat) {
        RepeatRule.NONE -> date == day
        RepeatRule.DAILY -> !day.isBefore(date)
        RepeatRule.WEEKLY -> !day.isBefore(date) && day.dayOfWeek == date.dayOfWeek
        // 每月 31 号遇到小月自然没有这个月的实例，符合直觉
        RepeatRule.MONTHLY -> !day.isBefore(date) && day.dayOfMonth == date.dayOfMonth
        RepeatRule.YEARLY -> !day.isBefore(date) &&
            day.monthValue == date.monthValue && day.dayOfMonth == date.dayOfMonth
    }

    /** 从 from（含）起最近的一次发生 */
    fun nextOccurrence(from: LocalDate): LocalDate? {
        if (repeat == RepeatRule.NONE) return date.takeIf { !it.isBefore(from) }
        var day = maxOf(date, from)
        repeat(400) {
            if (occursOn(day)) return day
            day = day.plusDays(1)
        }
        return null
    }
}

data class CountdownItem(
    val id: String,
    val title: String,
    val target: LocalDate,
    val note: String = "",
)