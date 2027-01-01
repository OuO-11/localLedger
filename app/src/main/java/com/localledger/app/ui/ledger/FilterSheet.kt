package com.localledger.app.ui.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.localledger.app.domain.model.*
import com.localledger.app.ui.components.*
import com.localledger.app.ui.theme.LocalLedgerColors
import java.time.LocalDate

@Composable fun ActiveFilterBar(filter: FilterCriteria, accounts: List<Account>, categories: List<Category>,
    change: (FilterCriteria) -> Unit) {
    val p = LocalLedgerColors.current
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        @Composable fun Chip(label: String, remove: () -> Unit) {
            Text(label + " ×", fontSize = 11.sp, color = p.accent,
                modifier = Modifier.background(p.accentSoft, RoundedCornerShape(20.dp)).clickable(onClick = remove)
                    .padding(horizontal = 8.dp, vertical = 4.dp))
        }
        if(filter.startDate != null || filter.endDate != null)
            Chip((filter.startDate ?: "전체") + " ~ " + (filter.endDate ?: "전체")) {
                change(filter.copy(startDate = null, endDate = null))
            }
        filter.accountIds.forEach { id -> Chip(accounts.find { it.id == id }?.name ?: "자산") {
            change(filter.copy(accountIds = filter.accountIds - id))
        } }
        filter.kinds.forEach { kind -> Chip(kindLabel(kind)) { change(filter.copy(kinds = filter.kinds - kind)) } }
        filter.categoryIds.forEach { id -> Chip(categories.find { it.id == id }?.name ?: "분류") {
            change(filter.copy(categoryIds = filter.categoryIds - id))
        } }
        if(filter.includeUncategorized) Chip("미분류") { change(filter.copy(includeUncategorized = false)) }
        if(filter.minAmount != null || filter.maxAmount != null)
            Chip((filter.minAmount?.let(::money) ?: "0") + " ~ " + (filter.maxAmount?.let(::money) ?: "제한 없음")) {
                change(filter.copy(minAmount = null, maxAmount = null))
            }
        Text("초기화", fontSize = 11.sp, color = p.secondary,
            modifier = Modifier.background(p.chip, RoundedCornerShape(20.dp)).clickable { change(FilterCriteria()) }.padding(4.dp))
    }
    Rule()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable fun FilterSheet(initial: FilterCriteria, accounts: List<Account>, categories: List<Category>,
    close: () -> Unit, apply: (FilterCriteria) -> Unit) {
    var start by remember { mutableStateOf(initial.startDate.orEmpty()) }
    var end by remember { mutableStateOf(initial.endDate.orEmpty()) }
    var min by remember { mutableStateOf(initial.minAmount?.toString().orEmpty()) }
    var max by remember { mutableStateOf(initial.maxAmount?.toString().orEmpty()) }
    var ids by remember { mutableStateOf(initial.accountIds) }
    var kinds by remember { mutableStateOf(initial.kinds) }
    var cats by remember { mutableStateOf(initial.categoryIds) }
    var unclassified by remember { mutableStateOf(initial.includeUncategorized) }
    var error by remember { mutableStateOf("") }
    LedgerSheet("상세 필터", close) {
        Column(Modifier.heightIn(max = 500.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("기간 (YYYY-MM-DD)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(start, { start = it }, "시작일", Modifier.weight(1f))
                Field(end, { end = it }, "종료일", Modifier.weight(1f))
            }
            Text("자산", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                accounts.forEach { a -> FilterChip(selected = a.id in ids, onClick = {
                    ids = if(a.id in ids) ids - a.id else ids + a.id
                }, label = { Text(a.name) }) }
                if(accounts.isEmpty()) Text("등록된 자산 없음", fontSize = 12.sp)
            }
            Text("거래 유형", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterKind.entries.forEach { k -> FilterChip(selected = k in kinds, onClick = {
                    kinds = if(k in kinds) kinds - k else kinds + k
                }, label = { Text(kindLabel(k)) }) }
            }
            Text("분류", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                categories.forEach { c -> FilterChip(selected = c.id in cats, onClick = {
                    cats = if(c.id in cats) cats - c.id else cats + c.id
                }, label = { Text(c.name + " · " + categoryTypeLabel(c.txType)) }) }
                FilterChip(selected = unclassified, onClick = { unclassified = !unclassified }, label = { Text("미분류") })
            }
            Text("금액 범위", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(min, { min = it }, "최소", Modifier.weight(1f))
                Field(max, { max = it }, "최대", Modifier.weight(1f))
            }
            if(error.isNotBlank()) Text(error, color = LocalLedgerColors.current.expense, fontSize = 12.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({
                start = ""; end = ""; min = ""; max = ""; ids = emptySet(); kinds = emptySet()
                cats = emptySet(); unclassified = false; error = ""
            }, Modifier.weight(1f)) { Text("초기화") }
            Button({
                val s = start.trim().takeIf { it.isNotEmpty() }
                val e = end.trim().takeIf { it.isNotEmpty() }
                val low = min.trim().replace(",", "").takeIf { it.isNotEmpty() }
                val high = max.trim().replace(",", "").takeIf { it.isNotEmpty() }
                val sd = s?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                val ed = e?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                val l = low?.toLongOrNull()
                val h = high?.toLongOrNull()
                error = when {
                    (s != null && sd == null) || (e != null && ed == null) -> "날짜 형식을 확인해 주세요."
                    sd != null && ed != null && sd.isAfter(ed) -> "시작일이 종료일보다 늦습니다."
                    (low != null && (l == null || l < 0)) || (high != null && (h == null || h < 0)) -> "금액은 0 이상의 정수여야 합니다."
                    l != null && h != null && l > h -> "최소 금액이 최대 금액보다 큽니다."
                    else -> ""
                }
                if(error.isEmpty()) apply(FilterCriteria(sd?.toString(), ed?.toString(), ids, kinds, cats, l, h, unclassified))
            }, Modifier.weight(1f)) { Text("적용") }
        }
    }
}
