package com.localledger.app.ui.entry

import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.localledger.app.data.AppContainer
import com.localledger.app.domain.engine.SplitEngine
import com.localledger.app.domain.model.*
import com.localledger.app.ui.components.*
import com.localledger.app.ui.theme.LocalLedgerColors
import kotlinx.coroutines.launch
import java.math.BigInteger
import java.time.LocalDate

private data class SplitInput(val name: String = "", val amount: String = "",
    val existingId: Long? = null, val settled: Boolean = false)
private val splitSaver = listSaver<List<SplitInput>, String>(
    save = { rows -> rows.flatMap { listOf(it.name, it.amount, it.existingId?.toString().orEmpty(), it.settled.toString()) } },
    restore = { values -> values.chunked(4).map { SplitInput(it[0], it[1], it[2].toLongOrNull(), it[3].toBoolean()) } },
)
private fun List<SplitInput>.drafts() = map { AdvanceRow(it.name.trim(), it.amount.toLongOrNull() ?: 0L, it.existingId) }
private fun validSplit(total: Long, rows: List<SplitInput>) = SplitEngine.validate(total, rows.drafts()) == null
private fun categoryType(type: TxType) = when(type) {
    TxType.EXPENSE -> CategoryType.EXPENSE
    TxType.INCOME -> CategoryType.INCOME
    TxType.TRANSFER -> CategoryType.TRANSFER
    TxType.SAVING -> CategoryType.SAVING
    else -> CategoryType.DEBT
}

@Composable private fun AmountField(value: String, change: (String) -> Unit, label: String,
    modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedTextField(value, { input -> if(input.all { it in '0'..'9' }) change(input) },
        modifier = modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true,
        enabled = enabled, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
}
@Composable private fun DateField(label: String, date: String, change: (String) -> Unit, enabled: Boolean = true) {
    val context = LocalContext.current
    OutlinedButton({
        val day = LocalDate.parse(date)
        DatePickerDialog(context, { _, y, m, d -> change(LocalDate.of(y, m + 1, d).toString()) },
            day.year, day.monthValue - 1, day.dayOfMonth).show()
    }, Modifier.fillMaxWidth(), enabled = enabled) {
        Text("$label: $date", modifier = Modifier.weight(1f)); Text("⌄")
    }
}
@Composable private fun AccountChoice(label: String, selected: Long?, accounts: List<Account>, change: (Long?) -> Unit) {
    val choices: List<Long?> = listOf(null) + accounts.map { it.id }
    Choice(label, selected, choices, { id -> accounts.find { it.id == id }?.name ?: "선택" }, change)
}
@Composable private fun CategoryChoice(selected: Long?, categories: List<Category>, change: (Long?) -> Unit) {
    val choices: List<Long?> = listOf(null) + categories.map { it.id }
    Choice("분류", selected, choices, { id -> categories.find { it.id == id }?.name ?: "미분류" }, change)
}
@Composable private fun FormPage(title: String, back: () -> Unit, busy: Boolean, error: String,
    saveLabel: String = "저장", saveEnabled: Boolean = true, onSave: () -> Unit,
    content: @Composable ColumnScope.() -> Unit) {
    BackHandler(busy) {}
    Column(Modifier.fillMaxSize().imePadding()) {
        Header(title, if(busy) null else back)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
        Rule()
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
            if(error.isNotBlank()) Text(error, color = LocalLedgerColors.current.expense, fontSize = 12.sp)
            if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(back, Modifier.weight(1f), enabled = !busy) { Text("취소") }
                Button(onSave, Modifier.weight(2f), enabled = !busy && saveEnabled) { Text(saveLabel) }
            }
        }
    }
}
@Composable private fun AdvanceButton(label: String, enabled: Boolean = true, click: () -> Unit) {
    val p = LocalLedgerColors.current
    Button(click, Modifier.fillMaxWidth(), enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = p.advanceBg, contentColor = p.advance)) { Text(label) }
}
@Composable private fun SplitRowsEditor(total: Long, rows: List<SplitInput>, change: (List<SplitInput>) -> Unit, busy: Boolean) {
    val p = LocalLedgerColors.current
    val sum = rows.fold(BigInteger.ZERO) { acc, row -> acc + BigInteger.valueOf(row.amount.toLongOrNull() ?: 0L) }
    val remains = BigInteger.valueOf(total) - sum
    val hasSettled = rows.any { it.settled }
    Panel(band = true) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("빠른 분할", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(2, 3, 4).forEach { people ->
                    FilterChip(false, {
                        change(List(people - 1) { i -> (rows.getOrNull(i) ?: SplitInput()).copy(amount = (total / people).toString()) })
                    }, { Text("÷$people") }, enabled = !busy && total >= people && !hasSettled)
                }
                FilterChip(false, {
                    val n = rows.size
                    change(rows.mapIndexed { index, row -> row.copy(amount = (total / n + if(index.toLong() < total % n) 1 else 0).toString()) })
                }, { Text("전액 대납") }, enabled = !busy && total >= rows.size && !hasSettled && rows.isNotEmpty())
            }
            if(hasSettled) Text("정산완료 행은 유지됩니다. 변경하려면 먼저 연결된 정산받음 내역을 삭제하세요.", color = p.advance, fontSize = 12.sp)
            Text("대납 대상자 (이름 · 받을 금액)", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            rows.forEachIndexed { index, row ->
                Column {
                    if(row.settled) Text("대납·정산완료", fontSize = 11.sp, color = p.advance)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(row.name, { name -> change(rows.mapIndexed { i, old -> if(i == index) old.copy(name = name) else old }) },
                            modifier = Modifier.weight(1f), label = { Text("본명 석 자", fontSize = 11.sp) },
                            singleLine = true, enabled = !row.settled && !busy)
                        AmountField(row.amount, { amount -> change(rows.mapIndexed { i, old -> if(i == index) old.copy(amount = amount) else old }) },
                            "금액", Modifier.weight(1f), !row.settled && !busy)
                        TextButton({ change(rows.filterIndexed { i, _ -> i != index }) }, enabled = rows.size > 1 && !row.settled && !busy,
                            contentPadding = PaddingValues(2.dp), modifier = Modifier.width(42.dp)) { Text("삭제", fontSize = 12.sp) }
                    }
                }
            }
            OutlinedButton({ change(rows + SplitInput()) }, Modifier.fillMaxWidth(), enabled = !busy) { Text("+ 행 추가") }
            if(total <= 0L) Text("총 결제 금액을 먼저 입력해 주세요.", color = p.secondary)
            else if(remains.signum() < 0) Text("대납 합계가 총액을 초과했습니다. (" + sum + "원)", color = p.expense, fontWeight = FontWeight.Bold)
            else {
                Text("대납 합계: " + money(sum.toLong()) + "원", color = p.advance)
                Text("남은 내 지출: " + money(remains.toLong()) + "원", color = p.expense, fontWeight = FontWeight.Bold)
                val labels = (if(remains.signum() > 0) listOf("내 지출") else emptyList()) +
                    rows.mapIndexed { i, row -> row.name.ifBlank { "대납 " + (i + 1) } }
                Text("자동 생성 세부단 " + labels.size + "개 · " + labels.joinToString(" · "), fontSize = 12.sp)
            }
            if(rows.any { it.amount.isNotBlank() && (it.amount.toLongOrNull() ?: 0L) <= 0 })
                Text("대납 금액은 0보다 큰 정수로 입력하세요.", color = p.expense, fontSize = 12.sp)
            Text("세부단 내용은 저장 후 해당 행의 내역 상세 · 편집에서 수정하세요.", color = p.secondary, fontSize = 12.sp)
        }
    }
}

@Composable fun ManualEntry(container: AppContainer, initialDate: String, accounts: List<Account>,
    categories: List<Category>, back: () -> Unit, onSaved: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val usable = accounts.filter { it.isActive }
    var type by rememberSaveable { mutableStateOf(TxType.EXPENSE) }
    var date by rememberSaveable { mutableStateOf(initialDate) }
    var amount by rememberSaveable { mutableStateOf("") }
    var from by rememberSaveable { mutableStateOf<Long?>(null) }
    var to by rememberSaveable { mutableStateOf<Long?>(null) }
    var category by rememberSaveable { mutableStateOf<Long?>(null) }
    var description by rememberSaveable { mutableStateOf("") }
    var split by rememberSaveable { mutableStateOf(false) }
    var rows by rememberSaveable(stateSaver = splitSaver) { mutableStateOf(listOf(SplitInput())) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val value = amount.toLongOrNull() ?: 0L
    val validAccounts = (type == TxType.INCOME || usable.any { it.id == from }) &&
        (type == TxType.EXPENSE || usable.any { it.id == to }) &&
        (type == TxType.INCOME || type == TxType.EXPENSE || from != to)
    val splitActive = type == TxType.EXPENSE && split
    FormPage("수동입력", back, busy, error, saveEnabled = value > 0 && validAccounts &&
        (!splitActive || validSplit(value, rows)), onSave = {
        busy = true; error = ""
        val draft = ManualTxDraft(type, date, amount = value, fromAccountId = from, toAccountId = to,
            categoryId = category, description = description, splitRows = if(splitActive) rows.drafts() else emptyList())
        scope.launch {
            container.saveManualTransactionUseCase(draft).fold(
                onSuccess = { onSaved(draft.txDate) }, onFailure = { error = it.message ?: "저장 실패" })
            busy = false
        }
    }) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(TxType.EXPENSE, TxType.INCOME, TxType.TRANSFER, TxType.SAVING).forEach { option ->
                FilterChip(type == option, { type = option; category = null; if(type != TxType.EXPENSE) split = false },
                    { Text(TxLabels.typeLabel(option)) }, modifier = Modifier.weight(1f), enabled = !busy)
            }
        }
        DateField("날짜", date, { date = it }, !busy)
        AmountField(amount, { amount = it }, "금액 (원)", enabled = !busy)
        if(amount.isNotEmpty() && value <= 0L) Text("금액은 0보다 큰 정수로 입력하세요.", color = LocalLedgerColors.current.expense, fontSize = 12.sp)
        if(type != TxType.INCOME) AccountChoice(if(type == TxType.EXPENSE) "결제 자산" else "출금 자산", from, usable) { from = it }
        if(type != TxType.EXPENSE) AccountChoice("입금 자산", to, usable) { to = it }
        if(usable.isEmpty()) Text("설정 > 자산 및 초기 잔액 관리에서 자산을 먼저 등록하세요.", fontSize = 12.sp)
        if(type in listOf(TxType.TRANSFER, TxType.SAVING) && from != null && from == to)
            Text("출금 자산과 입금 자산은 같을 수 없습니다.", color = LocalLedgerColors.current.expense)
        CategoryChoice(category, categories.filter { it.txType == categoryType(type) }) { category = it }
        Field(description, { description = it }, "내용", singleLine = false)
        if(type == TxType.EXPENSE) {
            AdvanceButton(if(split) "대납 분할 닫기" else "대납 분할 설정하기", !busy) {
                split = !split
                if(split && rows.size == 1 && rows[0].amount.isBlank() && value > 1)
                    rows = listOf(rows[0].copy(amount = (value / 2).toString()))
            }
            if(split) SplitRowsEditor(value, rows, { rows = it }, busy)
        }
    }
}

@Composable fun SplitEntry(container: AppContainer, id: Long, accounts: List<Account>, back: () -> Unit, message: (String) -> Unit) {
    val flow = remember(container) { container.transactionRepository.observeAll() }
    val transactions by flow.collectAsState(initial = null)
    val tx = transactions?.find { it.id == id }
    if(tx == null) {
        Column { Header("대납 분할", back); EmptyMessage(if(transactions == null) "내역을 불러오는 중…" else "거래를 찾을 수 없습니다.") }
        return
    }
    if(tx.parentId != null || tx.txType != TxType.EXPENSE || tx.splitRole !in listOf(SplitRole.NONE, SplitRole.PARENT_TOTAL)) {
        Column { Header("대납 분할", back); EmptyMessage("분할할 수 없는 거래입니다.") }
        return
    }
    val children = transactions.orEmpty().filter { it.parentId == id && it.splitRole == SplitRole.ADVANCE_PAY }.sortedBy { it.id }
    var rows by rememberSaveable(id, stateSaver = splitSaver) {
        mutableStateOf(children.map { SplitInput(it.counterpartyName, it.amount.toString(), it.id, it.settlementStatus == SettlementStatus.SETTLED) }
            .ifEmpty { listOf(SplitInput(amount = (tx.amount / 2).toString())) })
    }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    FormPage("대납 분할", back, busy, error, saveLabel = "분할 적용", saveEnabled = validSplit(tx.amount, rows), onSave = {
        busy = true; error = ""
        scope.launch {
            container.splitExpenseUseCase(id, rows.drafts()).fold(
                onSuccess = { message("대납 분할을 저장했습니다."); back() },
                onFailure = { error = it.message ?: "분할 저장 실패" })
            busy = false
        }
    }) {
        Panel(band = true) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("원본 총액 유지: " + money(tx.amount) + "원", fontWeight = FontWeight.Bold)
                accounts.find { it.id == tx.fromAccountId }?.let { Text(it.name, fontSize = 13.sp) }
                Text("총액은 수정할 수 없습니다. 대납 금액에 따라 남은 내 지출과 세부단이 자동 생성됩니다.", fontSize = 12.sp)
            }
        }
        SplitRowsEditor(tx.amount, rows, { rows = it }, busy)
    }
}

@Composable fun TransactionDetailEntry(container: AppContainer, id: Long, accounts: List<Account>,
    categories: List<Category>, back: () -> Unit, openSplit: (Long) -> Unit, openParent: (Long) -> Unit, message: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val flow = remember(container) { container.transactionRepository.observeAll() }
    val transactions by flow.collectAsState(initial = null)
    val tx = transactions?.find { it.id == id }
    if(tx == null) {
        Column { Header("내역 상세 · 편집", back); EmptyMessage(if(transactions == null) "내역을 불러오는 중…" else "삭제되었거나 없는 거래입니다.") }
        return
    }
    val p = LocalLedgerColors.current
    val isChild = tx.splitRole == SplitRole.MY_EXPENSE || tx.splitRole == SplitRole.ADVANCE_PAY
    val isParent = tx.splitRole == SplitRole.PARENT_TOTAL
    val advance = tx.splitRole == SplitRole.ADVANCE_PAY
    val settlement = tx.splitRole == SplitRole.SETTLEMENT_IN
    val hasSettled = transactions.orEmpty().any { it.parentId == id && it.settlementStatus == SettlementStatus.SETTLED }
    var category by rememberSaveable(id) { mutableStateOf(tx.categoryId) }
    var description by rememberSaveable(id) { mutableStateOf(tx.description) }
    var counterparty by rememberSaveable(id) { mutableStateOf(tx.counterpartyName) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var action by remember { mutableStateOf<String?>(null) }
    val relevant = categories.filter { it.id == tx.categoryId || it.txType == categoryType(tx.txType) ||
        (advance && it.txType == CategoryType.EXPENSE) }
    fun remove(mode: SettledHandlingMode? = null) {
        val unsplit = action == "unsplit"
        busy = true; error = ""
        scope.launch {
            val result = if(unsplit) container.unsplitExpenseUseCase(id, mode) else container.deleteTransactionUseCase(id, mode)
            result.fold(onSuccess = {
                action = null
                message(if(unsplit) "대납 분할을 해제했습니다." else "내역을 삭제했습니다.")
                if(!unsplit) back()
            }, onFailure = { error = it.message ?: "처리 실패"; action = null })
            busy = false
        }
    }
    FormPage("내역 상세 · 편집", back, busy, error, saveEnabled = !advance || counterparty.isNotBlank(), onSave = {
        busy = true; error = ""
        scope.launch {
            container.updateTransactionUseCase(id, category, description, if(advance) counterparty else null).fold(
                onSuccess = { message("내역을 저장했습니다."); back() },
                onFailure = { error = it.message ?: "저장 실패" })
            busy = false
        }
    }) {
        Panel(band = true) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(tx.txDate ?: "날짜 미상", color = p.secondary, fontSize = 13.sp)
                Text(when {
                    isParent -> "원본 총액 (지출 합계 미반영)"
                    settlement -> "정산받음 (수입 합계 미반영)"
                    else -> TxLabels.statusLabel(tx)
                }, color = if(advance || settlement) p.advance else p.secondary, fontWeight = FontWeight.Bold)
                Text(money(tx.amount) + "원", fontWeight = FontWeight.Bold, fontSize = 24.sp,
                    color = if(advance || settlement) p.advanceAmount else p.text)
                if(!isChild) {
                    val asset = listOfNotNull(accounts.find { it.id == tx.fromAccountId }?.name,
                        accounts.find { it.id == tx.toAccountId }?.name).joinToString(" → ")
                    if(asset.isNotBlank()) Text(asset, fontSize = 13.sp)
                }
            }
        }
        CategoryChoice(category, relevant) { category = it }
        Field(description, { description = it }, "내용", singleLine = false)
        if(advance) Field(counterparty, { counterparty = it }, "상대방 본명 석 자")
        if(isChild) {
            Text("인원·금액 변경은 부모 행의 대납 분할 수정에서 변경하세요.", color = p.secondary, fontSize = 12.sp)
            tx.parentId?.let { parentId -> OutlinedButton({ openParent(parentId) }, Modifier.fillMaxWidth(), enabled = !busy) { Text("부모 내역 보기") } }
        }
        if(isParent || (tx.splitRole == SplitRole.NONE && tx.txType == TxType.EXPENSE))
            AdvanceButton(if(isParent) "대납 분할 수정" else "대납 분할 설정하기", !busy) { openSplit(id) }
        if(advance && tx.settlementStatus == SettlementStatus.UNSETTLED)
            AdvanceButton("지금 수동으로 정산완료 처리", !busy) { action = "settle" }
        if(isParent) OutlinedButton({ action = "unsplit" }, Modifier.fillMaxWidth(), enabled = !busy) { Text("대납 분할 해제") }
        if(!isChild) TextButton({ action = "delete" }, Modifier.fillMaxWidth(), enabled = !busy) { Text("내역 삭제", color = p.expense) }
    }
    if(action == "settle") {
        val active = accounts.filter { it.isActive }
        var account by remember { mutableStateOf<Long?>(null) }
        var date by remember { mutableStateOf(LocalDate.now().toString()) }
        AlertDialog(onDismissRequest = { if(!busy) action = null }, title = { Text("수동 정산완료") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(money(tx.amount) + "원 · " + tx.counterpartyName, color = p.advance)
                    AccountChoice("입금 자산", account, active) { account = it }
                    DateField("입금 날짜", date, { date = it }, !busy)
                }
            }, confirmButton = {
                Button({
                    val deposit = account ?: return@Button
                    busy = true; error = ""
                    scope.launch {
                        container.settleAdvanceManuallyUseCase(id, deposit, date).fold(
                            onSuccess = { message("대납·정산완료 처리되었습니다.") },
                            onFailure = { error = it.message ?: "정산 처리 실패" })
                        action = null; busy = false
                    }
                }, enabled = !busy && active.any { it.id == account }) { Text("정산완료") }
            }, dismissButton = { TextButton({ action = null }, enabled = !busy) { Text("취소") } })
    } else if(action == "delete" || action == "unsplit") {
        val unsplit = action == "unsplit"
        val title = if(unsplit) "대납 분할 해제" else "내역 삭제"
        if(isParent && hasSettled) {
            AlertDialog(onDismissRequest = { if(!busy) action = null }, title = { Text(title) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if(unsplit) "세부단을 삭제하고 원본 총액을 일반 지출로 복원합니다." else "부모와 모든 세부단을 삭제합니다.")
                        Text("정산완료 내역이 있습니다. 연결된 정산받음을 어떻게 처리할까요?")
                        Button({ remove(SettledHandlingMode.CONVERT_TO_INCOME) }, Modifier.fillMaxWidth(), enabled = !busy) {
                            Text("① 일반 수입으로 전환 (권장)")
                        }
                        OutlinedButton({ remove(SettledHandlingMode.DELETE_ALL) }, Modifier.fillMaxWidth(), enabled = !busy) {
                            Text("② 정산받음까지 모두 삭제", color = p.expense)
                        }
                    }
                }, confirmButton = { TextButton({ action = null }, enabled = !busy) { Text("취소") } })
        } else {
            val warning = when {
                settlement -> "연결된 대납 건이 다시 대납·미정산으로 돌아갑니다."
                unsplit -> "세부단을 삭제하고 원본 총액을 일반 지출로 되돌립니다."
                isParent -> "부모와 모든 세부단을 함께 삭제합니다."
                else -> "이 내역을 삭제하시겠습니까?"
            }
            AlertDialog(onDismissRequest = { if(!busy) action = null }, title = { Text(title) }, text = { Text(warning) },
                confirmButton = { TextButton({ remove() }, enabled = !busy) { Text(if(unsplit) "분할 해제" else "삭제", color = p.expense) } },
                dismissButton = { TextButton({ action = null }, enabled = !busy) { Text("취소") } })
        }
    }
}
