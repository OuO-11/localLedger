package com.localledger.app.ui.settings

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.localledger.app.data.AppContainer
import com.localledger.app.domain.model.*
import com.localledger.app.ui.components.*
import com.localledger.app.ui.theme.LocalLedgerColors
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable fun SettingsScreen(container: AppContainer, dark: Boolean, onTheme: (Boolean) -> Unit,
    navigate: (String) -> Unit, message: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var integrityReport by remember { mutableStateOf<IntegrityReport?>(null) }
    var integrityError by remember { mutableStateOf("") }
    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if(uri != null) {
            busy = true
            scope.launch {
                container.exportLocalBackupUseCase(uri.toString()).fold(
                    onSuccess = { message("백업 저장 완료 · " + money(it) + " bytes") },
                    onFailure = { message(it.message ?: "백업 저장 실패") })
                busy = false
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        val p = LocalLedgerColors.current
        Header("설정") { Text("인터넷 권한 0%", color = p.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            Text("화면", fontSize = 12.sp, color = p.secondary, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 6.dp))
            Panel(Modifier.padding(horizontal = 12.dp)) {
                SettingRow("다크 모드", if(dark) "퓨어 차콜·민트" else "클린 민트그레이",
                    trailing = { Switch(checked = dark, onCheckedChange = onTheme) }, onClick = { onTheme(!dark) })
            }
            Text("장부 관리", fontSize = 12.sp, color = p.secondary, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 6.dp))
            Panel(Modifier.padding(horizontal = 12.dp)) {
                SettingRow("자산 및 초기 잔액 관리", "자산 추가 · 연결 통장 · 결제일 · 초기 잔액") { navigate("accounts") }
                SettingRow("분류 편집", "추가 · 이름 · 정렬 순서") { navigate("categories") }
                SettingRow("월별 · 분류별 예산 설정", "통계에서 예산 금액 편집") { navigate("statsBudget") }
            }
            Text("데이터 · 보안", fontSize = 12.sp, color = p.secondary, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 6.dp))
            Panel(Modifier.padding(horizontal = 12.dp)) {
                SettingRow("좋은 가계부 .db 이관", "기존 백업 파일에서 가져오기 및 자동 검산") { navigate("import") }
                SettingRow("로컬 백업 내보내기 (.db)", if(busy) "저장 중…" else "기기 파일로 SQLite DB 저장") {
                    if(!busy) backup.launch("localLedger-backup.db")
                }
                SettingRow("데이터 정합성 자가 점검", if(checking) "검사 중…" else "분할 합계 · 월별 합계 · 정산 연결 · 고아 행 검사") {
                    if(!checking) {
                        checking = true; integrityReport = null; integrityError = ""
                        scope.launch {
                            withContext(Dispatchers.Default) { container.runDataIntegrityCheckUseCase() }.fold(
                                onSuccess = { integrityReport = it },
                                onFailure = { integrityError = it.message ?: "검사 실패" })
                            checking = false
                        }
                    }
                }
                SettingRow("오프라인 보안 정보", "인터넷 권한 없음 · 외부 서버 전송 없음") { navigate("security") }
            }
            if(checking) LinearProgressIndicator(Modifier.fillMaxWidth().padding(12.dp))
            if(integrityError.isNotBlank()) Text(integrityError, color = p.expense, modifier = Modifier.padding(12.dp))
            integrityReport?.let { report ->
                Panel(Modifier.padding(12.dp), band = true) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(if(report.isClean) "이상 없음" else "불일치 " + report.issues.size + "건",
                            fontWeight = FontWeight.Bold, color = if(report.isClean) p.accent else p.expense)
                        Text("검사 거래 " + report.checkedCount + "건 · 이상 " + report.issues.size + "건", fontSize = 13.sp)
                        report.issues.forEach { issue ->
                            Rule()
                            Text(integrityIssueLabel(issue), fontSize = 12.sp, color = p.expense)
                        }
                    }
                }
            }
        }
    }
}

private fun integrityIssueLabel(issue: IntegrityIssue): String = when(issue) {
    is IntegrityIssue.NonPositiveAmount -> "거래 #${issue.txId}: 0 이하 금액 (${money(issue.amount)}원)"
    is IntegrityIssue.ParentChildSumMismatch -> "부모 #${issue.parentId}: 총액 ${money(issue.parentAmount)}원 / 자식 합계 ${money(issue.childSum)}원"
    is IntegrityIssue.ChildWithoutParent -> "세부단 #${issue.txId}: 부모 ID 없음"
    is IntegrityIssue.OrphanChild -> "세부단 #${issue.txId}: 부모 #${issue.missingParentId} 없음"
    is IntegrityIssue.InvalidParentRole -> "세부단 #${issue.txId}: 부모 #${issue.parentId}가 총액 행이 아님"
    is IntegrityIssue.BrokenSettlementLink -> "거래 #${issue.txId}: ${issue.reason} (정산 ID: ${issue.settledByTxId ?: "없음"})"
    is IntegrityIssue.MonthlyTotalMismatch -> {
        fun totals(value: TotalsSummary) = "지출 ${money(value.expense)} / 수입 ${money(value.income)} / 저축 ${money(value.saving)}"
        "${issue.yearMonth} 월별 합계 불일치 (${issue.source})\n가계부: ${totals(issue.ledger)}\n비교: ${totals(issue.other)}"
    }
}

@Composable fun AccountManager(container: AppContainer, accounts: List<Account>, back: () -> Unit, message: (String) -> Unit) {
    var edit by remember { mutableStateOf<AccountDraft?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val draft = edit
    BackHandler(draft != null || saving) { if(!saving) edit = null }
    Column(Modifier.fillMaxSize()) {
        Header(if(draft == null) "자산 및 초기 잔액 관리" else "자산 편집", if(saving) null else if(draft == null) back else ({ edit = null }))
        if(draft == null) {
            LazyColumn(Modifier.fillMaxSize()) {
                item {
                    TextButton({
                        edit = AccountDraft(name = "", type = AccountType.BANK_PAY,
                            sortOrder = (accounts.maxOfOrNull { it.sortOrder } ?: 0) + 1)
                    }, Modifier.fillMaxWidth()) { Text("+ 자산 추가") }
                }
                items(accounts, key = { it.id }) { a ->
                    SettingRow(a.name, accountTypeLabel(a.type) + " · 초기 잔액 " + money(a.initialBalance)) {
                        edit = AccountDraft(a.id, a.name, a.institution, a.type, a.initialBalance, a.linkedAccountId,
                            a.billingDay, a.colorHex, a.sortOrder, a.isActive)
                    }
                }
            }
        } else {
            var name by remember(draft) { mutableStateOf(draft.name) }
            var institution by remember(draft) { mutableStateOf(draft.institution) }
            var type by remember(draft) { mutableStateOf(draft.type) }
            var balance by remember(draft) { mutableStateOf(draft.initialBalance.toString()) }
            var linked by remember(draft) { mutableStateOf(draft.linkedAccountId) }
            var day by remember(draft) { mutableStateOf(draft.billingDay?.toString().orEmpty()) }
            var order by remember(draft) { mutableStateOf(draft.sortOrder.toString()) }
            var active by remember(draft) { mutableStateOf(draft.isActive) }
            var error by remember(draft) { mutableStateOf("") }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Field(name, { name = it }, "자산 이름")
                Field(institution, { institution = it }, "금융기관 (선택)")
                Choice("자산 유형", type, AccountType.entries, ::accountTypeLabel) { type = it
                    if(type != AccountType.CHECK_CARD && type != AccountType.CREDIT_CARD) { linked = null; day = "" }
                }
                Field(balance, { balance = it }, "초기 잔액 (원)")
                if(type == AccountType.CHECK_CARD || type == AccountType.CREDIT_CARD) {
                    val links: List<Long?> = listOf(null) + accounts.filter { it.id != draft.id && it.type == AccountType.BANK_PAY }.map { it.id }
                    Choice("연결 결제 통장", linked, links, { id -> accounts.find { it.id == id }?.name ?: "없음" }) { linked = it }
                    Field(day, { day = it }, "결제일 (1~31, 선택)")
                }
                Field(order, { order = it }, "정렬 순서")
                Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(active, { active = it }); Text("사용 중인 자산") }
                if(error.isNotBlank()) Text(error, color = LocalLedgerColors.current.expense)
                Button({
                    val amount = balance.replace(",", "").trim().toLongOrNull()
                    val billing = day.trim().toIntOrNull()
                    val sort = order.trim().toIntOrNull()
                    if(name.isBlank() || amount == null || sort == null || (day.isNotBlank() && (billing == null || billing !in 1..31))) {
                        error = "이름, 초기 잔액, 정렬 순서 및 결제일을 확인하세요."
                        return@Button
                    }
                    saving = true
                    scope.launch {
                        container.upsertAccountUseCase(draft.copy(name = name, institution = institution, type = type,
                            initialBalance = amount, linkedAccountId = linked, billingDay = billing, sortOrder = sort, isActive = active))
                            .fold(onSuccess = { edit = null; message("자산 저장 완료") },
                                onFailure = { error = it.message ?: "저장 실패" })
                        saving = false
                    }
                }, Modifier.fillMaxWidth(), enabled = !saving) { Text("저장") }
            }
        }
    }
}

@Composable fun CategoryManager(container: AppContainer, categories: List<Category>, back: () -> Unit, message: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var edit by remember { mutableStateOf<CategoryDraft?>(null) }
    var saving by remember { mutableStateOf(false) }
    val draft = edit
    BackHandler(draft != null || saving) { if(!saving) edit = null }
    Column(Modifier.fillMaxSize()) {
        Header(if(draft == null) "분류 편집" else "분류 추가 · 수정", if(saving) null else if(draft == null) back else ({ edit = null }))
        if(draft == null) {
            LazyColumn(Modifier.fillMaxSize()) {
                item { TextButton({ edit = CategoryDraft(txType = CategoryType.EXPENSE, name = "",
                    sortOrder = (categories.maxOfOrNull { it.sortOrder } ?: 0) + 1) }, Modifier.fillMaxWidth()) { Text("+ 분류 추가") } }
                CategoryType.entries.forEach { type ->
                    val rows = categories.filter { it.txType == type }.sortedBy { it.sortOrder }
                    if(rows.isNotEmpty()) {
                        item { Text(categoryTypeLabel(type), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.fillMaxWidth().background(LocalLedgerColors.current.band).padding(10.dp)) }
                        items(rows, key = { it.id }) { c ->
                            SettingRow(c.name, "정렬 " + c.sortOrder) { edit = CategoryDraft(c.id, c.txType, c.name, c.sortOrder) }
                        }
                    }
                }
            }
        } else {
            var name by remember(draft) { mutableStateOf(draft.name) }
            var type by remember(draft) { mutableStateOf(draft.txType) }
            var order by remember(draft) { mutableStateOf(draft.sortOrder.toString()) }
            var error by remember(draft) { mutableStateOf("") }
            Column(Modifier.padding(14.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Field(name, { name = it }, "분류 이름")
                if(draft.id == null) Choice("거래 유형", type, CategoryType.entries, ::categoryTypeLabel) { type = it }
                else Text("거래 유형: " + categoryTypeLabel(type), fontSize = 13.sp)
                Field(order, { order = it }, "정렬 순서")
                if(error.isNotEmpty()) Text(error, color = LocalLedgerColors.current.expense)
                Button({
                    val sort = order.trim().toIntOrNull()
                    if(name.isBlank() || sort == null) { error = "이름과 정렬 순서를 확인하세요."; return@Button }
                    saving = true
                    scope.launch {
                        container.upsertCategoryUseCase(draft.copy(name = name, txType = type, sortOrder = sort))
                            .fold(onSuccess = { edit = null; message("분류 저장 완료") },
                                onFailure = { error = it.message ?: "저장 실패" })
                        saving = false
                    }
                }, Modifier.fillMaxWidth(), enabled = !saving) { Text("저장") }
            }
        }
    }
}

@Composable fun ImportScreen(container: AppContainer, back: () -> Unit) {
    val p = LocalLedgerColors.current
    val scope = rememberCoroutineScope()
    var summary by remember { mutableStateOf<MigrationSummary?>(null) }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri != null) {
            busy = true; summary = null; error = ""
            scope.launch {
                container.importLegacyGoodCashbookUseCase(uri.toString()).fold(
                    onSuccess = { summary = it },
                    onFailure = { failure ->
                        error = failure.message ?: "이관 실패"
                        if(failure is MigrationError.VerificationFailed) summary = failure.summary
                    })
                busy = false
            }
        }
    }
    BackHandler(busy) {}
    Column(Modifier.fillMaxSize()) {
        Header("좋은 가계부 .db 이관", if(busy) null else back)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Panel(band = true) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("기존 백업 파일 가져오기", fontWeight = FontWeight.Bold)
                        Text("SQLite 백업을 읽기 전용으로 분석하며, 알림 로그는 제외합니다. 기존 데이터가 없는 경우에만 이관합니다.", fontSize = 13.sp)
                        Text("자동 검산이 실패하면 이관은 롤백됩니다.", fontSize = 12.sp, color = p.secondary)
                    }
                }
                Button({ picker.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth().padding(top = 8.dp), enabled = !busy) { Text(".db 파일 선택") }
                if(busy) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text("이관 및 자동 검산 중…", fontSize = 12.sp)
                }
                if(error.isNotBlank()) Text(error, color = p.expense)
            }
            summary?.let { report ->
                item {
                    Panel {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(if(report.isVerified && error.isBlank()) "자동 검산 통과" else "자동 검산 실패 · 이관 롤백",
                                color = if(report.isVerified && error.isBlank()) p.accent else p.expense, fontWeight = FontWeight.Bold)
                            Text("원본 거래 " + report.sourceCashbookRows + "건 / 이관 " + report.migratedCashbookRows + "건")
                            Text("0원 제외 " + report.skippedZeroAmountRows + "건 / 생성 부모 " + report.synthesizedParentRows + "건")
                            Text("자산 " + report.accountsImported + " · 분류 " + report.categoriesImported + " · 예산 " + report.budgetsImported)
                            Text("제외 알림 로그 " + money(report.skippedPushMessages) + "건")
                            Text("정산 연결 " + report.settledLinks + "건 / 미정산 " + report.unsettledAdvances + "건")
                            Text("초기 분류 사전 " + report.seededMerchantStats + "개 / 검토 필요 " + report.needsReviewRows + "건")
                            report.warnings.forEach { Text(it, fontSize = 12.sp, color = p.secondary) }
                        }
                    }
                    Text("월별 원본 / 이관 합계", fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp))
                }
                items(report.monthlyChecks, key = { it.yearMonth }) { check ->
                    Panel {
                        Column(Modifier.padding(10.dp)) {
                            Text(check.yearMonth + if(check.matches) " · 일치" else " · 불일치", color = if(check.matches) p.accent else p.expense,
                                fontWeight = FontWeight.SemiBold)
                            Text("지출 " + money(check.source.expense) + " / " + money(check.migrated.expense), fontSize = 12.sp)
                            Text("수입 " + money(check.source.income) + " / " + money(check.migrated.income), fontSize = 12.sp)
                            Text("저축 " + money(check.source.saving) + " / " + money(check.migrated.saving), fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable fun SecurityScreen(back: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Header("오프라인 보안 정보", back)
        Panel(Modifier.padding(14.dp), band = true) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("완전 오프라인", fontWeight = FontWeight.Bold, color = LocalLedgerColors.current.accent)
                Text("앱에 INTERNET 권한이 없습니다. 가계부 데이터는 기기의 로컬 DB에 저장되며 자동 백업은 비활성화되어 있습니다.")
                Text("이관과 내보내기는 직접 선택한 파일을 통해 수행합니다.", fontSize = 12.sp)
            }
        }
    }
}
