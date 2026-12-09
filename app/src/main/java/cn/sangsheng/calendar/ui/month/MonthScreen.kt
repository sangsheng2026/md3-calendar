package cn.sangsheng.calendar.ui.month

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.sangsheng.calendar.R
import cn.sangsheng.calendar.core.DateX
import cn.sangsheng.calendar.data.CalendarEvent
import cn.sangsheng.calendar.data.CountdownItem
import cn.sangsheng.calendar.data.WeekStart
import cn.sangsheng.calendar.ui.cards.CardDeck
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

private val BASE_MONTH: YearMonth = YearMonth.of(1900, 1)
private const val PAGE_COUNT = 2400

/**
 * 月历的三档高度，用 0/1/2 表示：
 * 0 = 压成一周（只为看下面的倒数日）
 * 1 = 整月标准行高
 * 2 = 整月撑开，格子里多显示干支
 */
private val LEVELS = listOf(0f, 1f, 2f)

@Composable
fun MonthScreen(
    today: LocalDate,
    selected: LocalDate,
    events: List<CalendarEvent>,
    countdowns: List<CountdownItem>,
    weekStart: WeekStart,
    showLunar: Boolean,
    showFestival: Boolean,
    onSelect: (LocalDate) -> Unit,
    onOpenAdd: () -> Unit,
    onOpenMenu: () -> Unit,
    modifier: Modifier = Modifier,
    onEventClick: (CalendarEvent) -> Unit = {},
    onCountdownClick: (CountdownItem) -> Unit = {},
    onAlmanacClick: () -> Unit = {},
    focusMonth: YearMonth? = null,
    onFocusConsumed: () -> Unit = {},
    gridLevel: Int = 1,
    onGridLevelChange: (Int) -> Unit = {},
) {
    val cs = MaterialTheme.colorScheme
    val todayPage = remember(today) {
        ChronoUnit.MONTHS.between(BASE_MONTH, YearMonth.from(today)).toInt().coerceIn(0, PAGE_COUNT - 1)
    }
    val pagerState = rememberPagerState(initialPage = todayPage, pageCount = { PAGE_COUNT })
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val currentMonth by remember {
        derivedStateOf { BASE_MONTH.plusMonths(pagerState.currentPage.toLong()) }
    }

    // 0f..2f 连续值。拖动时直接写这个 state（每帧一次），松手再补个吸附动画
    val fracState = remember { mutableFloatStateOf(gridLevel.toFloat().coerceIn(0f, 2f)) }
    var snapJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    fun snapTo(target: Float) {
        snapJob?.cancel()
        snapJob = scope.launch {
            animate(fracState.floatValue, target, animationSpec = tween(300)) { value, _ ->
                fracState.floatValue = value
            }
            onGridLevelChange(target.roundToInt())
        }
    }

    LaunchedEffect(pagerState.settledPage) {
        val ym = BASE_MONTH.plusMonths(pagerState.settledPage.toLong())
        if (YearMonth.from(selected) != ym) {
            onSelect(if (YearMonth.from(today) == ym) today else ym.atDay(1))
        }
    }

    LaunchedEffect(focusMonth) {
        if (focusMonth != null) {
            val page = ChronoUnit.MONTHS.between(BASE_MONTH, focusMonth).toInt()
                .coerceIn(0, PAGE_COUNT - 1)
            pagerState.scrollToPage(page)
            onFocusConsumed()
        }
    }

    // ---- 由 fraction 推出的几何量 ----
    val frac = fracState.floatValue
    val collapseT = frac.coerceIn(0f, 1f)                 // 0=一周 1=整月
    val expandT = (frac - 1f).coerceIn(0f, 1f)            // 0=标准行高 1=撑开

    val cellHeight: Dp = CELL_HEIGHT + (CELL_HEIGHT_EXPANDED - CELL_HEIGHT) * expandT

    // 折叠时只有「选中日所在那一行」保持原高，其余行同步压扁到 0
    val selectedRow = remember(currentMonth, weekStart, selected) {
        val days = DateX.monthGrid(currentMonth, weekStart)
        val index = days.indexOf(selected)
        if (index < 0) 0 else index / 7
    }
    val rowWeights: List<Float> = List(GRID_ROWS) { row ->
        if (row == selectedRow || collapseT >= 0.999f) 1f else collapseT
    }
    val gridHeight: Dp = cellHeight * rowWeights.sum()

    // 撑开态才显示格子里那行干支，且晚一点出现，避免和行高变化互相打架
    val detailAlpha = ((expandT - 0.45f) / 0.55f).coerceIn(0f, 1f)

    fun snapToNearest() {
        snapTo(LEVELS.minBy { abs(it - fracState.floatValue) })
    }

    // 像素 → fraction 的换算：折叠段走 5 行的高度差，撑开段走撑开的增量
    fun spanPxAt(f: Float): Float = with(density) {
        val spanDp = if (f < 1f) {
            CELL_HEIGHT * (GRID_ROWS - 1)
        } else {
            (CELL_HEIGHT_EXPANDED - CELL_HEIGHT) * GRID_ROWS
        }
        spanDp.toPx().coerceAtLeast(1f)
    }

    // 卡片区滚不动了，手势继续接管月历：上滑先收月历，下拉到顶再展开月历
    val nestedConnection = remember(density) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if (dy >= 0f) return Offset.Zero
                val f = fracState.floatValue
                if (f <= 0f) return Offset.Zero
                val span = spanPxAt(f)
                val next = (f + dy / span).coerceAtLeast(0f)
                snapJob?.cancel()
                fracState.floatValue = next
                return Offset(0f, (next - f) * span)
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                val dy = available.y
                if (dy <= 0f) return Offset.Zero
                val f = fracState.floatValue
                if (f >= 2f) return Offset.Zero
                val span = spanPxAt(f)
                val next = (f + dy / span).coerceAtMost(2f)
                snapJob?.cancel()
                fracState.floatValue = next
                return Offset(0f, (next - f) * span)
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                snapToNearest()
                return Velocity.Zero
            }
        }
    }

    Column(modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 22.dp, end = 10.dp, top = 8.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                AnimatedContent(
                    targetState = currentMonth.monthValue,
                    transitionSpec = {
                        val forward = targetState > initialState
                        val direction = if (forward) 1 else -1
                        (slideInHorizontally(tween(260)) { full -> full / 3 * direction } +
                            fadeIn(tween(200))) togetherWith
                            (slideOutHorizontally(tween(260)) { full -> -full / 3 * direction } +
                                fadeOut(tween(120))) using SizeTransform(clip = false)
                    },
                    label = "monthTitle",
                ) { monthValue ->
                    Text(
                        text = "${monthValue}月",
                        style = MaterialTheme.typography.displayLarge,
                        color = cs.onSurface,
                        modifier = Modifier.clickable {
                            scope.launch { pagerState.animateScrollToPage(todayPage) }
                        },
                    )
                }

                // 选中日距今几天，跟在「12月」后面
                val dayDiff = ChronoUnit.DAYS.between(today, selected)
                val hint = when {
                    dayDiff == 0L -> "今天"
                    dayDiff > 0 -> "${dayDiff}天后"
                    else -> "${-dayDiff}天前"
                }
                Text(
                    text = hint,
                    fontSize = 15.sp,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp, bottom = 18.dp),
                )
            }

            Spacer(Modifier.weight(1f))
            IconButton(onClick = onOpenAdd) {
                Icon(
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = "新建事件",
                    modifier = Modifier.size(25.dp),
                    tint = cs.onSurface,
                )
            }
            IconButton(onClick = onOpenMenu) {
                Icon(
                    painter = painterResource(R.drawable.ic_more),
                    contentDescription = "更多",
                    modifier = Modifier.size(23.dp),
                    tint = cs.onSurface,
                )
            }
        }

        // ---- 月历卡片：高度跟着 fraction 变，永不滚出屏幕 ----
        val dragState = rememberDraggableState { delta ->
            val f = fracState.floatValue
            val spanPx = spanPxAt(f)
            snapJob?.cancel()
            fracState.floatValue = (f + delta / spanPx).coerceIn(0f, 2f)
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .draggable(
                    state = dragState,
                    orientation = Orientation.Vertical,
                    onDragStopped = { snapToNearest() },
                ),
            shape = RoundedCornerShape(28.dp),
            color = cs.surfaceContainerLow,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Column(Modifier.padding(vertical = 6.dp)) {
                WeekdayHeader(weekStart = weekStart)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(gridHeight),
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                        pageSpacing = 0.dp,
                    ) { page ->
                        MonthGrid(
                            ym = BASE_MONTH.plusMonths(page.toLong()),
                            today = today,
                            selected = selected,
                            events = events,
                            weekStart = weekStart,
                            showLunar = showLunar,
                            showFestival = showFestival,
                            onSelect = onSelect,
                            cellHeight = cellHeight,
                            detailAlpha = detailAlpha,
                            rowWeights = rowWeights,
                        )
                    }
                }

                // 抓手：提示这块能上下拖，点一下在「一周 / 整月」间切
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(18.dp)
                        .clickable {
                            val cur = fracState.floatValue.roundToInt()
                            val next = if (cur == 1) 0 else 1
                            snapTo(next.toFloat())
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .width(34.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(cs.onSurface.copy(alpha = 0.22f))
                    )
                }
            }
        }

        // ---- 卡片区：独立滚动，跟月历高度互不干扰 ----
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .nestedScroll(nestedConnection),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 150.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                CardDeck(
                    today = today,
                    selected = selected,
                    events = events,
                    countdowns = countdowns,
                    onEventClick = onEventClick,
                    onCountdownClick = onCountdownClick,
                    onAlmanacClick = onAlmanacClick,
                )
            }
        }
    }
}