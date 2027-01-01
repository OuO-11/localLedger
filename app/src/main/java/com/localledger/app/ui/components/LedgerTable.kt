package com.localledger.app.ui.components

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.localledger.app.domain.model.*
import com.localledger.app.ui.theme.LocalLedgerColors
import java.time.LocalDate

@Composable private fun FourColumns(
    background: Color, modifier: Modifier = Modifier, childBar: Color? = null, parentDivider: Boolean = false,
    first: @Composable () -> Unit, second: @Composable () -> Unit,
    third: @Composable () -> Unit, fourth: @Composable () -> Unit,
) {
    val p = LocalLedgerColors.current
    Row(modifier.fillMaxWidth().background(background).height(IntrinsicSize.Min).drawWithContent {
        drawContent()
        listOf(44.dp.toPx(), 130.dp.toPx(), size.width - 78.dp.toPx()).forEach { x ->
            drawLine(p.vline, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
        }
        drawLine(if(parentDivider) p.strongBorder else p.border,
            Offset(0f, size.height - 0.5.dp.toPx()), Offset(size.width, size.height - 0.5.dp.toPx()), 1.dp.toPx(),
            pathEffect = if(parentDivider) PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())) else null)
        if(childBar != null) drawLine(childBar, Offset(1.5.dp.toPx(), 0f),
            Offset(1.5.dp.toPx(), size.height), 3.dp.toPx())
    }, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(44.dp).padding(horizontal = 3.dp), contentAlignment = Alignment.Center) { first() }
        Box(Modifier.width(86.dp).padding(horizontal = 3.dp)) { second() }
        Box(Modifier.weight(1f).padding(horizontal = 7.dp)) { third() }
        Box(Modifier.width(78.dp).padding(start = 3.dp, end = 7.dp), contentAlignment = Alignment.CenterEnd) { fourth() }
    }
}

@Composable fun LedgerColumnHeader() {
    val p = LocalLedgerColors.current
    FourColumns(p.band, Modifier.heightIn(min = 28.dp),
        first = { Text("분류", fontSize = 11.sp, color = p.secondary) },
        second = { Text("상태/자산", fontSize = 11.sp, color = p.secondary) },
        third = { Text("내용", fontSize = 11.sp, color = p.secondary) },
        fourth = { Text("금액", fontSize = 11.sp, color = p.secondary) })
}

@Composable fun LedgerTransactionRow(row: LedgerRow, onClick: () -> Unit) {
    val p = LocalLedgerColors.current
    val tx = row.tx
    val parent = tx.splitRole == SplitRole.PARENT_TOTAL
    val advance = tx.splitRole == SplitRole.ADVANCE_PAY || tx.splitRole == SplitRole.SETTLEMENT_IN
    val mine = tx.splitRole == SplitRole.MY_EXPENSE
    val tone = when {
        parent -> p.tertiary
        advance -> p.advanceAmount
        tx.txType == TxType.EXPENSE -> p.expense
        tx.txType == TxType.INCOME -> p.income
        tx.txType == TxType.TRANSFER -> p.transfer
        tx.txType == TxType.SAVING -> p.saving
        else -> p.transfer
    }
    FourColumns(if(row.isChild) p.subrow else p.surface,
        Modifier.heightIn(min = if(row.isChild) 38.dp else 42.dp).clickable(onClick = onClick),
        childBar = if(row.isChild) if(advance) p.advance else p.mineBar else null,
        parentDivider = parent,
        first = {
            if(!row.isChild) Text(row.categoryName ?: "미분류", color = p.secondary,
                fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
        },
        second = {
            Column {
                if(advance || mine) {
                    Text(row.statusLabel, fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, softWrap = false,
                        color = if(advance) p.advance else p.mineText,
                        modifier = Modifier.background(if(advance) p.advanceBg else p.mineBg,
                            RoundedCornerShape(4.dp)).padding(horizontal = 3.dp, vertical = 2.dp))
                }
                if(!row.isChild) {
                    if(row.fromAccountName != null && row.toAccountName != null) {
                        Text(row.fromAccountName, fontSize = 11.sp, lineHeight = 13.sp, color = p.secondary)
                        Text("→ " + row.toAccountName, fontSize = 10.sp, lineHeight = 12.sp, color = p.tertiary)
                    } else {
                        val asset = row.fromAccountName ?: row.toAccountName
                        if(asset != null) Text(asset, fontSize = if(advance) 10.sp else 11.sp,
                            lineHeight = 13.sp, color = p.secondary)
                    }
                }
            }
        },
        third = {
            Column(Modifier.padding(vertical = if(row.isChild) 6.dp else 8.dp)) {
                val description = tx.description.ifBlank { tx.merchantRaw.ifBlank { tx.counterpartyName.ifBlank { "(내용 없음)" } } }
                Text(description, fontSize = 12.5.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
                if(tx.counterpartyName.isNotBlank() && !description.contains(tx.counterpartyName))
                    Text(tx.counterpartyName, fontSize = 10.sp, color = p.secondary)
                if(row.isFilterContext) Text("참고 · 결과 합계 제외", fontSize = 9.sp, color = p.secondary)
            }
        },
        fourth = {
            Column(horizontalAlignment = Alignment.End) {
                val amount = money(tx.amount)
                Text(amount, color = tone, fontSize = if(amount.length > 10) 9.sp else if(amount.length > 8) 11.sp else 12.5.sp,
                    fontWeight = if(parent) FontWeight.Medium else FontWeight.Bold, maxLines = 1, softWrap = false)
                if(parent) Text("총액", fontSize = 9.5.sp, color = p.tertiary)
            }
        })
}

@Composable fun DayBand(day: LedgerDay, onMemo: (() -> Unit)?, fullDate: Boolean = false) {
    val p = LocalLedgerColors.current
    val date = day.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    Row(Modifier.fillMaxWidth().background(p.band).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(if(date == null) "날짜 미상" else if(fullDate) date.toString().replace('-', '.') else date.dayOfMonth.toString().padStart(2, '0'),
            fontSize = 14.sp, fontWeight = FontWeight.Bold)
        if(date != null) {
            val weekday = listOf("월","화","수","목","금","토","일")[date.dayOfWeek.value - 1]
            Text(weekday, fontSize = 10.sp, color = when(weekday) { "토" -> p.income; "일" -> p.expense; else -> p.secondary },
                modifier = Modifier.background(p.surface, RoundedCornerShape(4.dp)).padding(3.dp))
            if(!fullDate) Text(date.year.toString() + "." + date.monthValue.toString().padStart(2, '0'), fontSize = 11.sp, color = p.secondary)
        }
        Spacer(Modifier.weight(1f))
        if(day.totals.income != 0L) Text("+" + money(day.totals.income), fontSize = 11.sp, color = p.income, maxLines = 1)
        if(day.totals.expense != 0L) Text("−" + money(day.totals.expense), fontSize = 11.sp, color = p.expense, maxLines = 1)
        if(day.totals.saving != 0L) Text(money(day.totals.saving), fontSize = 11.sp, color = p.saving, maxLines = 1)
        if(onMemo != null) Icon(Icons.Filled.Edit, "일별 메모", tint = if(day.memo != null) p.accent else p.secondary,
            modifier = Modifier.clickable(onClick = onMemo).padding(5.dp).size(18.dp))
    }
    Rule()
    if(!day.memo.isNullOrBlank()) {
        Row(Modifier.fillMaxWidth().background(p.subrow).then(if(onMemo != null) Modifier.clickable(onClick = onMemo) else Modifier)
            .padding(horizontal = 10.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("일별 메모", color = p.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(day.memo, fontSize = 11.5.sp, color = p.secondary)
        }
        Rule()
    }
}

@Composable fun SummaryDock(summary: TotalsSummary) {
    val p = LocalLedgerColors.current
    val values = listOf(Triple("지출", summary.expense, p.dockExpense), Triple("수입", summary.income, p.dockIncome),
        Triple("저축", summary.saving, p.dockSaving), Triple("합계", summary.net, p.text))
    Column(Modifier.fillMaxWidth().background(p.dock)) {
        Box(Modifier.fillMaxWidth().height(1.5.dp).background(p.dockBorder))
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(vertical = 4.dp)) {
            values.forEachIndexed { i, (label, value, color) ->
                if(i > 0) Box(Modifier.fillMaxHeight().width(1.dp).background(p.dockVline))
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(label, fontSize = 10.sp, fontWeight = FontWeight.Normal, color = p.dockLabel, lineHeight = 12.sp)
                    Text((if(label == "합계" && value >= 0) "+" else "") + money(value), fontSize = if(money(value).length > 10) 9.sp else 11.5.sp,
                        fontWeight = FontWeight.Normal, color = color, maxLines = 1, softWrap = false, lineHeight = 14.sp)
                }
            }
        }
    }
}
