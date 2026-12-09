package cn.sangsheng.calendar.ui.month

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.sangsheng.calendar.core.DateX
import cn.sangsheng.calendar.data.CalendarEvent
import cn.sangsheng.calendar.data.WeekStart
import cn.sangsheng.calendar.lunar.LunarEngine
import cn.sangsheng.calendar.lunar.OfficialHolidays
import java.time.LocalDate
import java.time.YearMonth

/** 标准行高（折叠轴中间那一档） */
val CELL_HEIGHT = 56.dp

/** 撑开态行高：给"农历日 + 干支日"两行小字腾位置 */
val CELL_HEIGHT_EXPANDED = 84.dp

val GRID_ROWS = 6

/**
 * 有日程的标记色。
 * 刻意不跟随 Monet 取色 —— 壁纸配色千变万化，只有固定高饱和的琥珀色
 * 才能在任何主题下都一眼认出"这天有事"。
 */
val EVENT_MARK_COLOR = Color(0xFFF59E0B)

@Composable
fun WeekdayHeader(
    weekStart: WeekStart,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val labels = remember(weekStart) { DateX.weekdayLabels(weekStart) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        labels.forEachIndexed { index, label ->
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    text = label,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (DateX.isWeekendColumn(index, weekStart)) {
                        cs.primary.copy(alpha = 0.85f)
                    } else {
                        cs.onSurfaceVariant
                    },
                )
            }
        }
    }
}

@Composable
fun MonthGrid(
    ym: YearMonth,
    today: LocalDate,
    selected: LocalDate,
    events: List<CalendarEvent>,
    weekStart: WeekStart,
    showLunar: Boolean,
    showFestival: Boolean,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    cellHeight: Dp = CELL_HEIGHT,
    /** 0 = 标准态；1 = 撑开态，格子里多一行干支日 */
    detailAlpha: Float = 0f,
    /** 每一行的可见比例（6 项）。折叠时只有选中日那一行是 1，其余趋近 0 */
    rowWeights: List<Float> = List(GRID_ROWS) { 1f },
) {
    val days = remember(ym, weekStart) { DateX.monthGrid(ym, weekStart) }
    val eventDates by remember(events, ym, weekStart) {
        derivedStateOf { days.filter { d -> events.any { it.occursOn(d) } }.toHashSet() }
    }

    Column(modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        days.chunked(7).forEachIndexed { rowIndex, week ->
            val weight = rowWeights.getOrElse(rowIndex) { 1f }.coerceIn(0f, 1f)
            if (weight < 0.02f) return@forEachIndexed
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(cellHeight * weight)
                    .clipToBounds(),
            ) {
                week.forEachIndexed { index, date ->
                    Box(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        DayCell(
                            date = date,
                            inMonth = YearMonth.from(date) == ym,
                            isWeekend = DateX.isWeekendColumn(index, weekStart),
                            isToday = date == today,
                            isSelected = date == selected,
                            hasEvent = date in eventDates,
                            showLunar = showLunar,
                            showFestival = showFestival,
                            detailAlpha = detailAlpha,
                            dim = weight,
                            onClick = { onSelect(date) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    inMonth: Boolean,
    isWeekend: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    hasEvent: Boolean,
    showLunar: Boolean,
    showFestival: Boolean,
    detailAlpha: Float,
    dim: Float,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val lunar = remember(date) { LunarEngine.of(date) }

    val targetContainer = when {
        isSelected -> cs.primary
        isToday -> cs.primaryContainer
        else -> Color.Transparent
    }
    val container by animateColorAsState(
        targetValue = targetContainer,
        animationSpec = tween(durationMillis = 220),
        label = "cellContainer",
    )

    val numberColor = when {
        isSelected -> cs.onPrimary
        isToday -> cs.onPrimaryContainer
        !inMonth -> (if (isWeekend) cs.primary else cs.onSurface).copy(alpha = 0.3f)
        isWeekend -> cs.primary
        else -> cs.onSurface
    }

    val labelColor = when {
        isSelected -> cs.onPrimary.copy(alpha = 0.85f)
        isToday -> cs.onPrimaryContainer.copy(alpha = 0.8f)
        !inMonth -> (if (isWeekend) cs.primary else cs.onSurfaceVariant).copy(alpha = 0.3f)
        isWeekend -> cs.primary.copy(alpha = 0.8f)
        else -> cs.onSurfaceVariant
    }

    // 日程标记：选中/今天的底色是深色，用自带的前景色；其余一律用固定琥珀色
    val markColor = when {
        isSelected -> cs.onPrimary
        isToday -> cs.onPrimaryContainer
        !inMonth -> EVENT_MARK_COLOR.copy(alpha = 0.45f)
        else -> EVENT_MARK_COLOR
    }

    // 调休上班日优先标"班"
    val isMakeupWorkday = OfficialHolidays.isMakeupWorkday(date)

    // 小字内容：农历 / 节日节气 两个开关自由组合
    val rawLabel = when {
        showFestival && showLunar -> lunar.cellLabel
        showFestival -> if (lunar.cellLabel != lunar.lunarOnlyLabel) lunar.cellLabel else ""
        showLunar -> lunar.lunarOnlyLabel
        else -> ""
    }
    val label = if (isMakeupWorkday) "班" else rawLabel
    val finalLabelColor = if (isMakeupWorkday) cs.error else labelColor

    Column(
        modifier = Modifier
            .widthIn(min = 42.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(container)
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 5.dp)
            .alpha(dim),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = date.dayOfMonth.toString(),
            fontSize = 21.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.SemiBold,
            color = numberColor,
        )
        Text(
            text = label,
            fontSize = 10.sp,
            lineHeight = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Clip,
            color = finalLabelColor,
            fontWeight = if (isMakeupWorkday) FontWeight.SemiBold else FontWeight.Normal,
        )
        // 展开态才有的第三行：干支日（如「甲戌」）
        if (detailAlpha > 0.01f) {
            Text(
                text = lunar.ganZhiDay,
                fontSize = 9.sp,
                lineHeight = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Clip,
                color = labelColor.copy(alpha = labelColor.alpha * 0.7f),
                modifier = Modifier
                    .alpha(detailAlpha)
                    .height((11 * detailAlpha).dp),
            )
        }
        // 日程标记：平时是 3dp 圆点，撑开后拉成一条短横条
        Box(
            Modifier
                .padding(top = 3.dp)
                .height(3.dp)
                .width(if (hasEvent && detailAlpha > 0.5f) 16.dp else 3.dp)
                .clip(CircleShape)
                .background(if (hasEvent) markColor else Color.Transparent)
        )
    }
}