package cn.sangsheng.calendar.lunar

import com.nlf.calendar.Lunar
import com.nlf.calendar.Solar
import java.time.LocalDate

/**
 * 单日农历信息。
 * cellLabel 是月历格子里那行小字，优先级：
 * 节气 > 农历节日（自建表 + 库补充如除夕）> 公历节日（自建表）> 移动节日 > 农历日名
 */
data class LunarDayInfo(
    val lunarMonthName: String,
    val lunarDayName: String,
    val lunarFullName: String,
    val cellLabel: String,
    /** 只含农历的标签（初一显示月名），关闭节日显示时用 */
    val lunarOnlyLabel: String,
    val jieQi: String?,
    val festival: String?,
    val ganZhiYear: String,
    val ganZhiMonth: String,
    val ganZhiDay: String,
    val ganZhiFull: String,
    val shengXiao: String,
)

/** 十二时辰里的一个：地支 + 吉凶 */
data class HourLuck(
    val zhi: String,
    val luck: String,
    val isAuspicious: Boolean,
)

/** 未来的一个节日或节气，用于倒数卡片 */
data class UpcomingFestival(
    val name: String,
    val date: LocalDate,
    val isJieQi: Boolean,
)

/**
 * 黄历详情。
 * 这些是择日术的内容（宜忌、彭祖百忌、胎神、星宿、建除、冲煞、时辰吉凶），
 * 严格说不属于农历历法本身，所以只放在点开后的二级页里，不占主屏。
 */
data class AlmanacInfo(
    val yi: List<String>,
    val ji: List<String>,
    val pengZuGan: String,
    val pengZuZhi: String,
    val taiShen: String,
    val xiu: String,
    val xiuLuck: String,
    val naYin: String,
    val zhiXing: String,
    val chongDesc: String,
    val sha: String,
    val hours: List<HourLuck>,
)

object LunarEngine {

    private val cache = object : LinkedHashMap<LocalDate, LunarDayInfo>(1024, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<LocalDate, LunarDayInfo>?): Boolean =
            size > 5000
    }

    @Synchronized
    fun of(date: LocalDate): LunarDayInfo {
        cache[date]?.let { return it }
        val info = compute(date)
        cache[date] = info
        return info
    }

    private fun compute(date: LocalDate): LunarDayInfo {
        val solar = Solar.fromYmd(date.year, date.monthValue, date.dayOfMonth)
        val lunar: Lunar = solar.getLunar()

        val isLeap = lunar.getMonth() < 0
        val monthAbs = Math.abs(lunar.getMonth())
        val monthName = (if (isLeap) "闰" else "") + lunar.getMonthInChinese() + "月"
        val dayName = lunar.getDayInChinese()
        val lunarFullName = monthName + dayName

        val jieQi = lunar.getJieQi()?.takeIf { it.isNotBlank() }

        // 自建中国节日表优先；库里的农历节日只作补充（能补上"除夕"）
        val ownLunar = HolidayTable.lunarFixed(monthAbs, lunar.getDay())
        val libLunar = lunar.getFestivals()?.firstOrNull()?.takeIf { it.isNotBlank() }
        val ownSolar = HolidayTable.solarFixed(date)
        val moving = HolidayTable.moving(date)

        val festival = ownLunar ?: libLunar ?: ownSolar ?: moving

        // 初一显示月名（传统历书习惯），其余显示日名
        val fallback = if (dayName == "初一") monthName else dayName
        val cellLabel = jieQi ?: festival ?: fallback

        val gzYear = lunar.getYearInGanZhi()
        val gzMonth = lunar.getMonthInGanZhi()
        val gzDay = lunar.getDayInGanZhi()

        return LunarDayInfo(
            lunarMonthName = monthName,
            lunarDayName = dayName,
            lunarFullName = lunarFullName,
            cellLabel = cellLabel,
            lunarOnlyLabel = fallback,
            jieQi = jieQi,
            festival = festival,
            ganZhiYear = gzYear,
            ganZhiMonth = gzMonth,
            ganZhiDay = gzDay,
            ganZhiFull = "${gzYear}年 ${gzMonth}月 ${gzDay}日",
            shengXiao = lunar.getYearShengXiao(),
        )
    }

    /** 从某天开始向后找最近的节气（含当天） */
    fun nextJieQi(from: LocalDate, maxDays: Int = 40): Pair<String, Long>? {
        for (i in 0..maxDays) {
            val d = from.plusDays(i.toLong())
            val info = of(d)
            if (info.jieQi != null) return info.jieQi to i.toLong()
        }
        return null
    }

    /** 未来若干天内的全部节气，按日期排 */
    fun jieQiWithin(from: LocalDate, days: Int): List<Pair<String, LocalDate>> {
        val result = mutableListOf<Pair<String, LocalDate>>()
        for (i in 0..days) {
            val d = from.plusDays(i.toLong())
            of(d).jieQi?.let { result += it to d }
        }
        return result
    }

    /** 未来若干天内的节日/节气，同一天只保留一个（节气优先） */
    fun upcomingEvents(from: LocalDate, days: Int = 75): List<UpcomingFestival> {
        val byDate = LinkedHashMap<LocalDate, UpcomingFestival>()
        for (i in 0..days) {
            val d = from.plusDays(i.toLong())
            val info = of(d)
            val name = info.jieQi ?: info.festival ?: continue
            byDate.putIfAbsent(d, UpcomingFestival(name, d, info.jieQi != null))
        }
        return byDate.values.toList()
    }

    /** 黄历详情，只给二级页用 */
    fun almanac(date: LocalDate): AlmanacInfo {
        val lunar = Solar.fromYmd(date.year, date.monthValue, date.dayOfMonth).getLunar()
        val hours = lunar.times.map { t ->
            val luck = t.tianShenLuck.orEmpty()
            HourLuck(zhi = t.zhi.orEmpty(), luck = luck, isAuspicious = luck == "吉")
        }
        return AlmanacInfo(
            yi = lunar.dayYi.toList(),
            ji = lunar.dayJi.toList(),
            pengZuGan = lunar.pengZuGan.orEmpty(),
            pengZuZhi = lunar.pengZuZhi.orEmpty(),
            taiShen = lunar.dayPositionTai.orEmpty(),
            xiu = lunar.xiu.orEmpty(),
            xiuLuck = lunar.xiuLuck.orEmpty(),
            naYin = lunar.dayNaYin.orEmpty(),
            zhiXing = lunar.zhiXing.orEmpty(),
            chongDesc = buildString {
                // 库里给的 dayChongDesc 是「(辛亥)猪」，标题里只要「冲猪煞东」
                lunar.dayChongShengXiao.orEmpty().takeIf { it.isNotBlank() }?.let { append("冲$it") }
                lunar.daySha.orEmpty().takeIf { it.isNotBlank() }?.let { append("煞$it") }
            }.ifBlank { lunar.dayChongDesc.orEmpty() },
            sha = lunar.daySha.orEmpty(),
            hours = hours,
        )
    }
}