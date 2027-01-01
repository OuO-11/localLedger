package com.localledger.app.ui.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.localledger.app.data.AppContainer
import com.localledger.app.domain.engine.AccountBalanceCalculator
import com.localledger.app.domain.engine.LedgerQueryEngine
import com.localledger.app.domain.model.*
import com.localledger.app.ui.components.*
import com.localledger.app.ui.theme.LocalLedgerColors
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

class LedgerSelection {
    var month by mutableStateOf(YearMonth.now())
    var query by mutableStateOf("")
    var filter by mutableStateOf(FilterCriteria())
    var subtab by mutableIntStateOf(0)
    var searchOpen by mutableStateOf(false)
    fun drillDown(criteria: FilterCriteria) {
        query = ""; searchOpen = false; filter = criteria; subtab = 0
    }

    companion object {
        val Saver = listSaver<LedgerSelection, String>(
            save = { state ->
                val f = state.filter
                listOf(state.month.toString(), state.query, state.subtab.toString(), state.searchOpen.toString(),
                    f.startDate.orEmpty(), f.endDate.orEmpty(), f.accountIds.joinToString(","),
                    f.kinds.joinToString(",") { it.name }, f.categoryIds.joinToString(","),
                    f.minAmount?.toString().orEmpty(), f.maxAmount?.toString().orEmpty(), f.includeUncategorized.toString())
            },
            restore = { values ->
                LedgerSelection().apply {
                    month = YearMonth.parse(values[0])
                    query = values[1]
                    subtab = values[2].toInt()
                    searchOpen = values[3].toBoolean()
                    filter = FilterCriteria(
                        startDate = values[4].ifEmpty { null }, endDate = values[5].ifEmpty { null },
                        accountIds = values[6].split(",").mapNotNull { it.toLongOrNull() }.toSet(),
                        kinds = values[7].split(",").mapNotNull { value ->
                            FilterKind.entries.find { it.name == value }
                        }.toSet(),
                        categoryIds = values[8].split(",").mapNotNull { it.toLongOrNull() }.toSet(),
                        minAmount = values[9].toLongOrNull(), maxAmount = values[10].toLongOrNull(),
                        includeUncategorized = values[11].toBoolean(),
                    )
                }
            },
        )
    }
}

@Composable
fun LedgerScreen(container: AppContainer, selection: LedgerSelection, accounts: List<Account>,
    categories: List<Category>, onManual: () -> Unit, onDetail: (Long) -> Unit, message: (String) -> Unit) {
    val p = LocalLedgerColors.current
    val scope = rememberCoroutineScope()
    val month = selection.month
    val query = selection.query
    val filter = selection.filter
    val active = query.isNotBlank() || filter.activeCount > 0
    var sheet by remember { mutableStateOf(false) }
    var addSheet by remember { mutableStateOf(false) }
    var memoDay by remember { mutableStateOf<LedgerDay?>(null) }
    var selectedDay by remember(month) { mutableStateOf(if(YearMonth.now() == month) LocalDate.now().dayOfMonth else 1) }
    val monthFlow = remember(month) { container.getLedgerByMonthUseCase(month.year, month.monthValue) }
    val monthly by monthFlow.collectAsState(LedgerMonthData(month.year, month.monthValue, emptyList(), TotalsSummary()))
    val resultFlow = remember(query, filter) { container.searchAndFilterTransactionsUseCase(query, filter) }
    val result by resultFlow.collectAsState(FilteredLedgerResult(emptyList(), 0, TotalsSummary()))
    val memoFlow = remember { container.dailyMemoRepository.observeAllMemos() }
    val memos by memoFlow.collectAsState(emptyList())
    val resultDays = remember(result, memos, query, filter) {
        val byDate = result.displayRows.groupBy { it.tx.txDate }
        val matchesByDate = result.rows.groupBy { it.tx.txDate }
        val memoMap = memos.associateBy { it.memoDate }
        val dates = byDate.keys.toMutableSet()
        if(query.isNotBlank() && filter.accountIds.isEmpty() && filter.categoryIds.isEmpty() &&
            !filter.includeUncategorized && filter.kinds.isEmpty() && filter.minAmount == null && filter.maxAmount == null) {
            memos.filter {
                LedgerQueryEngine.normalizeForSearch(it.content).contains(LedgerQueryEngine.normalizeForSearch(query)) &&
                    (filter.startDate == null || it.memoDate >= filter.startDate) &&
                    (filter.endDate == null || it.memoDate <= filter.endDate)
            }.forEach { dates.add(it.memoDate) }
        }
        dates.sortedWith(nullsLast(reverseOrder<String>())).map { date ->
            val rows = byDate[date].orEmpty()
            LedgerDay(date, rows, date?.let { memoMap[it]?.content },
                AccountBalanceCalculator.totals(matchesByDate[date].orEmpty().map { it.tx }))
        }
    }
    val displayedDays = if(active) resultDays else monthly.days
    val summary = if(active) result.summary else monthly.summary
    val monthlyRows = remember(result) {
        result.rows.groupBy { it.tx.txDate?.take(7) }.mapNotNull { (key, rows) ->
            key?.let { runCatching { YearMonth.parse(it) }.getOrNull() }?.let { ym ->
                ym to AccountBalanceCalculator.totals(rows.map { it.tx })
            }
        }.sortedByDescending { it.first }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(46.dp).background(p.surface).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            MonthControls(month) { selection.month = it }
            Spacer(Modifier.weight(1f))
            IconButton({ selection.searchOpen = !selection.searchOpen; if(!selection.searchOpen) selection.query = "" },
                Modifier.size(34.dp)) { Icon(Icons.Filled.Search, "전체 검색", tint = if(selection.searchOpen) p.accent else p.text) }
            Box(Modifier.size(36.dp).clickable { sheet = true }.semantics { contentDescription = "필터" },
                contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(21.dp)) {
                    val path = Path().apply {
                        moveTo(size.width * .08f, size.height * .15f)
                        lineTo(size.width * .92f, size.height * .15f)
                        lineTo(size.width * .60f, size.height * .52f)
                        lineTo(size.width * .60f, size.height * .88f)
                        lineTo(size.width * .40f, size.height * .77f)
                        lineTo(size.width * .40f, size.height * .52f)
                        close()
                    }
                    drawPath(path, if(filter.activeCount > 0) p.accent else p.text, style = Stroke(1.7.dp.toPx()))
                }
                if(filter.activeCount > 0) Box(Modifier.align(Alignment.TopEnd).background(p.accent, CircleShape)
                    .padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                    Text(filter.activeCount.toString(), fontSize = 10.sp, color = p.accentText)
                }
            }
        }
        Rule()
        if(selection.searchOpen) {
            Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                BasicTextField(
                    value = query, onValueChange = { selection.query = it }, singleLine = true,
                    textStyle = TextStyle(fontSize = 13.sp, color = p.text),
                    cursorBrush = SolidColor(p.accent),
                    modifier = Modifier.weight(1f).background(p.band, RoundedCornerShape(8.dp))
                        .border(1.dp, p.border, RoundedCornerShape(8.dp)).padding(horizontal = 9.dp, vertical = 8.dp),
                    decorationBox = { inner ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Search, null, Modifier.size(15.dp), tint = p.secondary)
                            Box(Modifier.weight(1f)) {
                                if(query.isBlank()) Text("내용·자산·분류·메모 전체 검색", fontSize = 12.sp, color = p.secondary, maxLines = 1)
                                inner()
                            }
                        }
                    },
                )
                if(query.isNotEmpty()) Text("지우기", fontSize = 12.sp, color = p.secondary,
                    modifier = Modifier.clickable { selection.query = "" }.padding(7.dp))
            }
            Rule()
        }
        if(filter.activeCount > 0) ActiveFilterBar(filter, accounts, categories) { selection.filter = it }
        val view = if(active) 0 else selection.subtab
        if(!active) Subtabs(listOf("일일", "달력", "월별"), selection.subtab) { selection.subtab = it }
        if(active) Text("검색·필터 결과 " + result.count + "건", color = p.accent, fontSize = 12.sp,
            modifier = Modifier.fillMaxWidth().background(p.accentSoft).padding(horizontal = 12.dp, vertical = 6.dp))
        if(view == 0) LedgerColumnHeader()
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when(view) {
                0 -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 70.dp)) {
                    if(displayedDays.isEmpty()) item { EmptyMessage("표시할 내역이 없습니다.") }
                    displayedDays.forEach { day -> ledgerDay(day, { memoDay = it }, onDetail, active) }
                }
                1 -> {
                    val days = displayedDays.filter { it.date?.startsWith(month.toString()) == true }
                    val date = month.atDay(selectedDay.coerceIn(1, month.lengthOfMonth())).toString()
                    val day = days.find { it.date == date } ?: LedgerDay(date, emptyList(), memos.find { it.memoDate == date }?.content, TotalsSummary())
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 70.dp)) {
                        item { CalendarGrid(month, days, selectedDay) { selectedDay = it } }
                        item { LedgerColumnHeader() }
                        ledgerDay(day, { memoDay = it }, onDetail)
                        if(day.rows.isEmpty()) item { EmptyMessage("선택한 날짜의 내역이 없습니다.") }
                    }
                }
                2 -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 70.dp)) {
                    if(monthlyRows.isEmpty()) item { EmptyMessage("월별 내역이 없습니다.") }
                    monthlyRows.groupBy { it.first.year }.forEach { (year, rows) ->
                        item { Text(year.toString() + "년", fontWeight = FontWeight.Bold, fontSize = 13.sp,
                            modifier = Modifier.fillMaxWidth().background(p.band).padding(10.dp)) }
                        items(rows, key = { it.first.toString() }) { (ym, totals) ->
                            Row(Modifier.fillMaxWidth().clickable { selection.month = ym; selection.subtab = 0
                                if(active) selection.filter = selection.filter.copy(startDate = ym.atDay(1).toString(), endDate = ym.atEndOfMonth().toString())
                            }.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(ym.monthValue.toString() + "월", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("수입 " + money(totals.income), color = p.income, fontSize = 12.sp)
                                    Text("지출 " + money(totals.expense), color = p.expense, fontSize = 12.sp)
                                    Text("저축 " + money(totals.saving), color = p.saving, fontSize = 12.sp)
                                }
                            }
                            Rule()
                        }
                    }
                }
            }
            FloatingActionButton(onClick = { addSheet = true }, modifier = Modifier.align(Alignment.BottomEnd)
                .padding(14.dp).size(50.dp), shape = CircleShape, containerColor = p.accent, contentColor = p.accentText) {
                Icon(Icons.Filled.Add, "내역 추가")
            }
        }
        SummaryDock(summary)
    }
    if(sheet) FilterSheet(filter, accounts, categories, { sheet = false }) { criteria ->
        selection.filter = criteria
        criteria.startDate?.let { runCatching { YearMonth.from(LocalDate.parse(it)) }.getOrNull() }?.let { selection.month = it }
        sheet = false
    }
    if(addSheet) LedgerSheet("내역 추가", { addSheet = false }) {
        SettingRow("자동입력", "자료 가져오기") { addSheet = false; message("자동입력은 MVP2에서 지원합니다.") }
        SettingRow("수동입력", "직접 거래 작성") { addSheet = false; onManual() }
    }
    memoDay?.let { day ->
        var content by remember(day.date) { mutableStateOf(day.memo.orEmpty()) }
        var saving by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf("") }
        LedgerSheet("일별 메모 · " + day.date, { if(!saving) memoDay = null }) {
            Field(content, { content = it }, "메모 (비우면 삭제)", singleLine = false)
            if(error.isNotBlank()) Text(error, color = p.expense, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ memoDay = null }, Modifier.weight(1f), enabled = !saving) { Text("취소") }
                Button(onClick = {
                    val date = day.date ?: return@Button
                    saving = true
                    scope.launch {
                        container.upsertDailyMemoUseCase(date, content).fold(
                            onSuccess = { memoDay = null; message("일별 메모를 저장했습니다.") },
                            onFailure = { error = it.message ?: "메모 저장 실패" })
                        saving = false
                    }
                }, enabled = !saving, modifier = Modifier.weight(2f)) { Text("저장") }
            }
        }
    }
}

private fun LazyListScope.ledgerDay(day: LedgerDay, memo: (LedgerDay) -> Unit, detail: (Long) -> Unit, fullDate: Boolean = false) {
    item(key = "day-" + day.date) { DayBand(day, if(day.date != null) ({ memo(day) }) else null, fullDate) }
    items(day.rows, key = { "tx-" + it.tx.id }) { row -> LedgerTransactionRow(row) { detail(row.tx.id) } }
}

@Composable private fun CalendarGrid(month: YearMonth, days: List<LedgerDay>, selected: Int, select: (Int) -> Unit) {
    val p = LocalLedgerColors.current
    val byDate = days.associateBy { it.date }
    val offset = month.atDay(1).dayOfWeek.value % 7
    val weeks = (offset + month.lengthOfMonth() + 6) / 7
    Row(Modifier.fillMaxWidth().background(p.band)) {
        listOf("일","월","화","수","목","금","토").forEachIndexed { i, label ->
            Box(Modifier.weight(1f).padding(vertical = 5.dp), contentAlignment = Alignment.Center) {
                Text(label, color = when(i) { 0 -> p.expense; 6 -> p.income; else -> p.secondary }, fontSize = 11.sp)
            }
        }
    }
    repeat(weeks) { week ->
        Row(Modifier.fillMaxWidth()) {
            repeat(7) { weekday ->
                val day = week * 7 + weekday - offset + 1
                val valid = day in 1..month.lengthOfMonth()
                val data = if(valid) byDate[month.atDay(day).toString()] else null
                Column(Modifier.weight(1f).heightIn(min = 56.dp).background(
                    if(!valid) p.subrow else if(day == selected) p.accentSoft else p.surface)
                    .border(.5.dp, p.vline).then(if(valid) Modifier.clickable { select(day) } else Modifier)
                    .padding(vertical = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if(valid) {
                        Box(Modifier.size(20.dp).background(if(day == selected) p.accent else Color.Transparent, CircleShape),
                            contentAlignment = Alignment.Center) {
                            Text(day.toString(), fontSize = 11.sp, color = when {
                                day == selected -> p.accentText; weekday == 0 -> p.expense; weekday == 6 -> p.income; else -> p.text
                            })
                        }
                        if(data != null) {
                            if(data.totals.expense > 0) Text(money(data.totals.expense), color = p.expense, fontSize = 9.sp, maxLines = 1)
                            if(data.totals.income > 0) Text(money(data.totals.income), color = p.income, fontSize = 9.sp, maxLines = 1)
                            if(!data.memo.isNullOrBlank()) Box(Modifier.size(4.dp).background(p.accent, CircleShape))
                        }
                    }
                }
            }
        }
    }
    Rule()
}
