package cn.sangsheng.calendar.ui.lunar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.sangsheng.calendar.R
import cn.sangsheng.calendar.core.DateX
import cn.sangsheng.calendar.lunar.AlmanacInfo
import cn.sangsheng.calendar.lunar.LunarEngine
import java.time.LocalDate

/**
 * 黄历二级页。
 * 入口是月视图里那张「冬月十八 / 干支」卡片。
 * 全部取色与字号走 MaterialTheme（动态取色时自动跟随壁纸），
 * 只有「宜 / 忌 / 吉」这类需要一眼区分的才用容器色。
 */
@Composable
fun AlmanacSheet(
    date: LocalDate,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val tp = MaterialTheme.typography
    val lunar = remember(date) { LunarEngine.of(date) }
    val info = remember(date) { LunarEngine.almanac(date) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 6.dp, top = 2.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_back),
                    contentDescription = "返回",
                    modifier = Modifier.size(24.dp),
                    tint = cs.onSurface,
                )
            }
            Text(
                text = "${date.year}年${date.monthValue}月${date.dayOfMonth}日 " +
                    DateX.weekdayFullName(date),
                style = tp.titleLarge,
                color = cs.onSurface,
            )
        }

        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 农历 + 干支
            Section(container = cs.primaryContainer) {
                Text(
                    text = lunar.lunarFullName,
                    style = tp.headlineLarge,
                    color = cs.onPrimaryContainer,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "${lunar.ganZhiYear}${lunar.shengXiao}年 ${lunar.ganZhiMonth}月 ${lunar.ganZhiDay}日",
                    style = tp.bodyMedium,
                    color = cs.onPrimaryContainer.copy(alpha = 0.78f),
                )
                if (lunar.jieQi != null || lunar.festival != null) {
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        lunar.jieQi?.let { Tag(it, cs.onPrimaryContainer, cs.onPrimaryContainer.copy(alpha = 0.16f)) }
                        lunar.festival?.let {
                            Spacer(Modifier.width(8.dp))
                            Tag(it, cs.onPrimaryContainer, cs.onPrimaryContainer.copy(alpha = 0.16f))
                        }
                    }
                }
            }

            // 宜 / 忌
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                YiJiCard(
                    title = "宜",
                    items = info.yi,
                    container = cs.tertiaryContainer,
                    contentColor = cs.onTertiaryContainer,
                    modifier = Modifier.weight(1f),
                )
                YiJiCard(
                    title = "忌",
                    items = info.ji,
                    container = cs.secondaryContainer,
                    contentColor = cs.onSecondaryContainer,
                    modifier = Modifier.weight(1f),
                )
            }

            // 神煞
            Section(container = cs.surfaceContainerHigh) {
                InfoRow("胎神", info.taiShen.ifBlank { "—" }, "彭祖", pengZu(info))
                Spacer(Modifier.height(16.dp))
                InfoRow("星宿", "${info.xiu.ifBlank { "—" }} · ${info.xiuLuck}", "五行", info.naYin.ifBlank { "—" })
                Spacer(Modifier.height(16.dp))
                InfoRow(
                    "建除",
                    info.zhiXing.ifBlank { "—" },
                    "冲煞",
                    info.chongDesc.ifBlank { "煞" + info.sha },
                )
            }

            // 十二时辰：只给「吉」上容器色，凶保持素面
            Section(container = cs.surfaceContainerHigh) {
                Text(
                    text = "十二时辰",
                    style = tp.labelLarge,
                    color = cs.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    info.hours.take(12).forEach { hour ->
                        val bg = if (hour.isAuspicious) cs.primaryContainer else Color.Transparent
                        val fg = if (hour.isAuspicious) cs.onPrimaryContainer else cs.onSurfaceVariant
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(MaterialTheme.shapes.small)
                                .background(bg)
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = hour.zhi,
                                style = tp.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = fg,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = hour.luck,
                                style = tp.labelSmall,
                                color = fg.copy(alpha = 0.8f),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}

private fun pengZu(info: AlmanacInfo): String {
    val parts = listOf(info.pengZuGan, info.pengZuZhi).filter { it.isNotBlank() }
    return if (parts.isEmpty()) "—" else parts.joinToString(" · ")
}

@Composable
private fun Section(
    container: Color,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = container,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp),
            content = content,
        )
    }
}

@Composable
private fun YiJiCard(
    title: String,
    items: List<String>,
    container: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    val tp = MaterialTheme.typography
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        color = container,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).background(contentColor.copy(alpha = 0.55f), CircleShape))
                Spacer(Modifier.width(7.dp))
                Text(
                    text = title,
                    style = tp.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor.copy(alpha = 0.85f),
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (items.isEmpty()) "—" else items.joinToString(" "),
                style = tp.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = contentColor,
            )
        }
    }
}

@Composable
private fun InfoRow(
    labelA: String,
    valueA: String,
    labelB: String,
    valueB: String,
) {
    val cs = MaterialTheme.colorScheme
    val tp = MaterialTheme.typography
    Row(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(labelA, style = tp.labelMedium, color = cs.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(
                valueA,
                style = tp.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = cs.onSurface,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(labelB, style = tp.labelMedium, color = cs.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(
                valueB,
                style = tp.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = cs.onSurface,
            )
        }
    }
}

@Composable
private fun Tag(text: String, color: Color, background: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Medium,
        color = color,
        modifier = Modifier
            .clip(MaterialTheme.shapes.small)
            .background(background)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}