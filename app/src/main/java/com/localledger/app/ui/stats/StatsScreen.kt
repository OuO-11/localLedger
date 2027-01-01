package com.localledger.app.ui.stats

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.localledger.app.data.AppContainer
import com.localledger.app.domain.model.*
import com.localledger.app.ui.components.*
import com.localledger.app.ui.theme.LocalLedgerColors
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.util.Locale

private val chartColors = listOf(0xFFD13B3E, 0xFF1D6FE2, 0xFF0E7490, 0xFF7C3AED,
    0xFF0F766E, 0xFF475569, 0xFF15803D, 0xFFA17400, 0xFF64748B).map { Color(it) }
private val namedColors = mapOf(
    "식비" to Color(0xFFD13B3E), "교통" to Color(0xFF1D6FE2), "생필품" to Color(0xFF0E7490),
    "쇼핑" to Color(0xFF7C3AED), "문화" to Color(0xFF0F766E), "통신" to Color(0xFF475569),
    "급여" to Color(0xFF1D6FE2), "용돈" to Color(0xFF0D9488), "정산" to Color(0xFFA17400),
    "저축" to Color(0xFF15803D), "이체" to Color(0xFF64748B), "기타" to Color(0xFF6B7280),
)
private fun categoryColor(stat: CategoryStat) = namedColors[stat.categoryName]
    ?: chartColors[Math.floorMod(stat.categoryId?.hashCode() ?: stat.categoryName.hashCode(), chartColors.size)]

@Composable fun StatsScreen(container: AppContainer, month: YearMonth, onMonth: (YearMonth) -> Unit,
    categories: List<Category>, drill: (FilterCriteria) -> Unit, message: (String) -> Unit, initialTab: Int = 0) {
    val p = LocalLedgerColors.current
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableIntStateOf(initialTab) }
    val type = if(tab == 1) TxType.INCOME else TxType.EXPENSE
    val statsFlow = remember(month, type) { container.getMonthlyStatsUseCase(month.year, month.monthValue, type) }
    val stats by statsFlow.collectAsState(emptyList())
    val budgetFlow = remember(month) { container.getMonthlyBudgetsUseCase(month.year, month.monthValue) }
    val budgets by budgetFlow.collectAsState(emptyList())
    var editing by remember { mutableStateOf(false) }
    var editId by remember { mutableStateOf<Long?>(null) }
    var editAmount by remember { mutableStateOf("") }
    var common by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(46.dp).background(p.surface).padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            MonthControls(month, onMonth)
            Text("통계", color = p.secondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Rule()
        Subtabs(listOf("지출", "수입", "예산"), tab) { tab = it }
        if(tab != 2) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 12.dp)) {
                item {
                    Panel(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Box(Modifier.fillMaxWidth().padding(14.dp), contentAlignment = Alignment.Center) {
                            Donut(stats, if(tab == 0) "총 지출" else "총 수입")
                        }
                    }
                }
                item { Text("분류별 순위", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = p.secondary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) }
                if(stats.isEmpty()) item { EmptyMessage("해당 월의 통계가 없습니다.") }
                itemsIndexed(stats) { _, stat ->
                    val color = categoryColor(stat)
                    Row(Modifier.fillMaxWidth().background(p.surface).clickable {
                        drill(FilterCriteria(startDate = month.atDay(1).toString(), endDate = month.atEndOfMonth().toString(),
                            kinds = setOf(if(type == TxType.EXPENSE) FilterKind.EXPENSE else FilterKind.INCOME),
                            categoryIds = setOfNotNull(stat.categoryId), includeUncategorized = stat.categoryId == null))
                    }.padding(horizontal = 14.dp, vertical = 11.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.background(color, RoundedCornerShape(5.dp)).padding(5.dp), contentAlignment = Alignment.Center) {
                            Text(String.format(Locale.KOREA, "%.1f%%", stat.ratioPercent), fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(stat.categoryName, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(money(stat.amount), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            }
                            ProgressBar(stat.ratioPercent, color)
                        }
                    }
                    Rule()
                }
            }
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item { OutlinedButton({
                    editId = null; editAmount = ""; common = false; creating = true; error = ""; editing = true
                }, Modifier.fillMaxWidth()) { Text("+ 예산 추가") } }
                if(budgets.isEmpty()) item { EmptyMessage("설정된 예산이 없습니다.") }
                itemsIndexed(budgets) { _, budget ->
                    Panel(Modifier.clickable {
                        editId = budget.categoryId; editAmount = budget.budgetAmount.toString()
                        common = false; creating = false; error = ""; editing = true
                    }) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            val color = if(budget.isOver) p.expense else p.accent
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(budget.categoryName, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text(String.format(Locale.KOREA, "%.1f%%", budget.ratePercent), color = color, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            ProgressBar(budget.ratePercent, color)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("사용 " + money(budget.usedAmount), fontSize = 12.sp, color = p.secondary)
                                Text("예산 " + money(budget.budgetAmount), fontSize = 12.sp, color = p.secondary)
                            }
                            if(budget.isOver) Text("예산 초과 " + money(budget.usedAmount - budget.budgetAmount), color = p.expense, fontSize = 12.sp)
                            if(budget.isCommonFallback) Text("공통 예산 적용", color = p.secondary, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
    if(editing) LedgerSheet("예산 금액 수정", { if(!saving) editing = false }) {
        val choices: List<Long?> = listOf(null) + categories.filter { it.txType == CategoryType.EXPENSE }.map { it.id }
        if(creating) Choice("분류", editId, choices, { id -> if(id == null) "전체 예산" else categories.find { it.id == id }?.name ?: "미분류" }) { editId = it }
        else Text(if(editId == null) "전체 예산" else categories.find { it.id == editId }?.name ?: "미분류",
            fontWeight = FontWeight.SemiBold)
        Field(editAmount, { editAmount = it }, "예산 금액 (원)")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(common, { common = it })
            Text("매월 공통 예산 수정 (선택하지 않으면 이번 달)")
        }
        if(error.isNotBlank()) Text(error, color = p.expense, fontSize = 12.sp)
        Button({
            val amount = editAmount.replace(",", "").trim().toLongOrNull()
            if(amount == null || amount < 0) { error = "0 이상의 금액을 입력하세요."; return@Button }
            saving = true
            scope.launch {
                container.upsertBudgetUseCase(editId, if(common) 0 else month.year, if(common) 0 else month.monthValue, amount)
                    .fold(onSuccess = { editing = false; message("예산 저장 완료") }, onFailure = { error = it.message ?: "예산 저장 실패" })
                saving = false
            }
        }, enabled = !saving, modifier = Modifier.fillMaxWidth()) { Text("저장") }
    }
}

@Composable private fun Donut(stats: List<CategoryStat>, label: String) {
    val p = LocalLedgerColors.current
    Box(Modifier.size(140.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 20.dp.toPx()
            val inset = 18.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            drawArc(p.chip, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            var start = -90f
            stats.forEach { stat ->
                val sweep = (stat.ratioPercent * 3.6).toFloat()
                drawArc(categoryColor(stat), start, sweep, false,
                    Offset(inset, inset), arcSize, style = Stroke(stroke))
                start += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, fontSize = 11.sp, color = p.secondary)
            Text(money(stats.sumOf { it.amount }) + "원", fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable private fun ProgressBar(percent: Double, color: Color) {
    Box(Modifier.fillMaxWidth().height(5.dp).background(LocalLedgerColors.current.chip, RoundedCornerShape(8.dp))) {
        Box(Modifier.fillMaxWidth((percent / 100).toFloat().coerceIn(0f, 1f)).fillMaxHeight()
            .background(color, RoundedCornerShape(8.dp)))
    }
}
