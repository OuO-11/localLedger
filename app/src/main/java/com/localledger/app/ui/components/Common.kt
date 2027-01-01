package com.localledger.app.ui.components

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.localledger.app.domain.model.*
import com.localledger.app.ui.theme.LocalLedgerColors
import java.time.YearMonth
import java.util.Locale

fun money(amount: Long): String = String.format(Locale.KOREA, "%,d", amount)
fun monthLabel(month: YearMonth) = month.year.toString() + "년 " + month.monthValue + "월"
fun kindLabel(kind: FilterKind): String = when(kind) {
    FilterKind.EXPENSE -> "지출"
    FilterKind.INCOME -> "수입"
    FilterKind.TRANSFER -> "이동"
    FilterKind.SAVING -> "저축"
    FilterKind.ADVANCE_UNSETTLED -> "대납·미정산"
    FilterKind.ADVANCE_SETTLED -> "대납·정산완료"
    FilterKind.SETTLEMENT_IN -> "정산받음"
}
fun accountTypeLabel(type: AccountType) = when(type) {
    AccountType.CASH -> "현금"
    AccountType.BANK_PAY -> "통장 · 페이"
    AccountType.CHECK_CARD -> "체크카드"
    AccountType.CREDIT_CARD -> "신용카드"
}
fun categoryTypeLabel(type: CategoryType) = when(type) {
    CategoryType.EXPENSE -> "지출"
    CategoryType.INCOME -> "수입"
    CategoryType.TRANSFER -> "이동"
    CategoryType.SAVING -> "저축"
    CategoryType.DEBT -> "정산·부채"
}

@Composable fun Rule() { HorizontalDivider(thickness = 1.dp, color = LocalLedgerColors.current.border) }

@Composable fun Header(title: String, back: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}) {
    val p = LocalLedgerColors.current
    Row(Modifier.fillMaxWidth().background(p.surface).height(48.dp).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (back != null) IconButton(onClick = back, modifier = Modifier.size(38.dp)) {
            Icon(Icons.Filled.ArrowBack, "뒤로")
        }
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        actions()
    }
    Rule()
}

@Composable fun MonthControls(month: YearMonth, onMonth: (YearMonth) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton({ onMonth(month.minusMonths(1)) }, Modifier.size(32.dp)) {
            Icon(Icons.Filled.KeyboardArrowLeft, "이전 달")
        }
        Text(monthLabel(month), fontSize = 15.sp, fontWeight = FontWeight.Bold)
        IconButton({ onMonth(month.plusMonths(1)) }, Modifier.size(32.dp)) {
            Icon(Icons.Filled.KeyboardArrowRight, "다음 달")
        }
    }
}

@Composable fun Subtabs(labels: List<String>, selected: Int, select: (Int) -> Unit) {
    val p = LocalLedgerColors.current
    Row(Modifier.fillMaxWidth().background(p.surface)) {
        labels.forEachIndexed { i, label ->
            Column(Modifier.weight(1f).height(36.dp).clickable { select(i) },
                horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        color = if(i == selected) p.accent else p.secondary)
                }
                Box(Modifier.fillMaxWidth(.64f).height(2.dp)
                    .background(if(i == selected) p.accent else Color.Transparent))
            }
        }
    }
    Rule()
}

@Composable fun EmptyMessage(message: String) {
    Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
        Text(message, fontSize = 13.sp, color = LocalLedgerColors.current.secondary)
    }
}

@Composable fun Panel(modifier: Modifier = Modifier, band: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalLedgerColors.current
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).border(1.dp, p.border, RoundedCornerShape(10.dp))
        .background(if(band) p.band else p.surface, RoundedCornerShape(10.dp)), content = content)
}

@Composable fun SettingRow(title: String, detail: String = "",
    trailing: @Composable () -> Unit = { Icon(Icons.Filled.KeyboardArrowRight, null) },
    onClick: () -> Unit) {
    val p = LocalLedgerColors.current
    Row(Modifier.fillMaxWidth().background(p.surface).clickable(onClick = onClick)
        .padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            if(detail.isNotBlank()) Text(detail, fontSize = 12.sp, color = p.secondary)
        }
        trailing()
    }
    Rule()
}

@Composable fun Field(value: String, change: (String) -> Unit, label: String,
    modifier: Modifier = Modifier, singleLine: Boolean = true) {
    OutlinedTextField(value = value, onValueChange = change, label = { Text(label) },
        modifier = modifier.fillMaxWidth(), singleLine = singleLine, shape = RoundedCornerShape(8.dp))
}

@Composable fun <T> Choice(label: String, selected: T, choices: List<T>, display: (T) -> String, select: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton({ open = true }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(8.dp)) {
            Text(label + ": " + display(selected), modifier = Modifier.weight(1f), maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            Text("⌄")
        }
        DropdownMenu(open, { open = false }) {
            choices.forEach { item ->
                DropdownMenuItem(text = { Text(display(item)) }, onClick = { select(item); open = false })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun LedgerSheet(title: String, close: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalLedgerColors.current
    ModalBottomSheet(onDismissRequest = close, containerColor = p.surface,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Rule()
            content()
        }
    }
}
