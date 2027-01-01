package com.localledger.app.ui.entry

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.localledger.app.data.AppContainer
import com.localledger.app.domain.model.*
import com.localledger.app.ui.components.*
import com.localledger.app.ui.theme.LocalLedgerColors

@Composable fun EntryPlaceholder(title: String, back: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Header(title, back)
        EmptyMessage("Step 4에서 완성할 화면입니다.")
    }
}

@Composable fun TransactionDetailEntry(container: AppContainer, id: Long, accounts: List<Account>,
    categories: List<Category>, back: () -> Unit, navigate: (String) -> Unit) {
    val flow = remember { container.transactionRepository.observeAll() }
    val rows by flow.collectAsState(emptyList())
    val tx = rows.find { it.id == id }
    Column(Modifier.fillMaxSize()) {
        Header("내역 상세 · 편집", back)
        if(tx == null) EmptyMessage("내역을 불러오는 중이거나 삭제된 거래입니다.")
        else {
            Panel(Modifier.padding(14.dp), band = true) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(TxLabels.statusLabel(tx), fontWeight = FontWeight.Bold,
                        color = if(tx.splitRole == SplitRole.ADVANCE_PAY || tx.splitRole == SplitRole.SETTLEMENT_IN)
                            LocalLedgerColors.current.advance else LocalLedgerColors.current.accent)
                    Text(money(tx.amount) + "원", fontWeight = FontWeight.Bold)
                    Text(tx.txDate ?: "날짜 미상")
                    Text("분류: " + (categories.find { it.id == tx.categoryId }?.name ?: "미분류"))
                    Text(tx.description.ifBlank { "내용 없음" })
                    if(tx.counterpartyName.isNotBlank()) Text("상대 본명: " + tx.counterpartyName)
                    val asset = listOfNotNull(accounts.find { it.id == tx.fromAccountId }?.name,
                        accounts.find { it.id == tx.toAccountId }?.name).joinToString(" → ")
                    if(asset.isNotBlank() && tx.parentId == null) Text(asset)
                }
            }
            SettingRow("내역 수정", "Step 4에서 지원") { navigate("edit/" + id) }
            if(tx.splitRole == SplitRole.PARENT_TOTAL || (tx.splitRole == SplitRole.NONE && tx.txType == TxType.EXPENSE)) {
                SettingRow(if(tx.splitRole == SplitRole.PARENT_TOTAL) "대납 분할 수정" else "대납 분할 설정하기", "Step 4에서 지원") {
                    navigate("split/" + id)
                }
            }
            if(tx.splitRole == SplitRole.PARENT_TOTAL) SettingRow("대납 분할 해제", "Step 4에서 지원") { navigate("unsplit/" + id) }
            if(tx.splitRole == SplitRole.ADVANCE_PAY && tx.settlementStatus == SettlementStatus.UNSETTLED)
                SettingRow("지금 수동으로 정산완료 처리", "Step 4에서 지원") { navigate("settle/" + id) }
            if(tx.parentId == null) SettingRow("내역 삭제", "Step 4에서 지원") { navigate("delete/" + id) }
            else SettingRow("부모 내역 보기", "금액·인원 변경은 부모 내역에서") { navigate("detail/" + tx.parentId) }
        }
    }
}
