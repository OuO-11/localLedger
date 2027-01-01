package com.localledger.app.ui.assets

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.localledger.app.data.AppContainer
import com.localledger.app.domain.model.*
import com.localledger.app.ui.components.*
import com.localledger.app.ui.theme.LocalLedgerColors

@Composable fun AssetsScreen(container: AppContainer, onAccount: (Long) -> Unit, onDetail: (Long) -> Unit,
    onManage: () -> Unit) {
    val p = LocalLedgerColors.current
    val flow = remember { container.getAssetsWithBalancesUseCase() }
    val assets by flow.collectAsState(AssetOverview(emptyList(), 0L, emptyList(), 0L))
    Column(Modifier.fillMaxSize()) {
        Header("자산") {
            TextButton(onManage) { Text("관리 ›", fontSize = 12.sp, color = p.secondary) }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            item {
                Panel(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), band = true) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Text("총 자산 (등록 자산 합계)", color = p.secondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text(money(assets.totalBalance) + "원", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Text("초기 잔액에 거래를 단순 가감한 값 · 은행 실제 잔액과 자동 대사하지 않음",
                            fontSize = 11.sp, color = p.secondary)
                    }
                }
            }
            if(assets.groups.isEmpty()) item {
                EmptyMessage("등록된 자산이 없습니다.")
                SettingRow("자산 및 초기 잔액 관리", onClick = onManage)
            }
            assets.groups.forEach { group ->
                item {
                    Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(when(group.kind) {
                            AssetGroupKind.CASH -> "현금"
                            AssetGroupKind.BANK_PAY -> "통장 · 페이"
                            AssetGroupKind.CARD -> "카드"
                        }, fontSize = 12.sp, color = p.secondary, fontWeight = FontWeight.Bold)
                        Text(money(group.subtotal) + "원", fontSize = 12.sp, color = p.secondary)
                    }
                    Panel(Modifier.padding(horizontal = 12.dp)) {
                        group.accounts.forEachIndexed { i, balance ->
                            val account = balance.account
                            Row(Modifier.fillMaxWidth().clickable { onAccount(account.id) }.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                val color = runCatching { Color(android.graphics.Color.parseColor(account.colorHex)) }.getOrDefault(p.accent)
                                Box(Modifier.size(9.dp).background(color, CircleShape))
                                Column(Modifier.weight(1f)) {
                                    Text(account.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                val linked = assets.groups.flatMap { it.accounts }.find { it.account.id == account.linkedAccountId }?.account?.name
                                Text(linked?.let { "연결: " + it } ?: account.institution.ifBlank { accountTypeLabel(account.type) }, fontSize = 11.sp, color = p.secondary)
                                }
                                Text(money(balance.balance), fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                                    color = if(balance.balance < 0) p.expense else p.text)
                            }
                            if(i < group.accounts.lastIndex) Rule()
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 16.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("대납 · 미정산", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = p.advance)
                    Text(if(assets.unsettled.isEmpty()) "0건" else assets.unsettled.size.toString() + "건 · " + money(assets.unsettledTotal) + "원",
                        fontSize = 12.sp, color = p.advance)
                }
            }
            if(assets.unsettled.isEmpty()) item {
                Text("미정산 내역이 없습니다.", modifier = Modifier.padding(horizontal = 14.dp),
                    fontSize = 12.sp, color = p.secondary)
            }
            items(assets.unsettled, key = { it.id }) { tx ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).background(p.surface)
                    .clickable { onDetail(tx.id) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tx.counterpartyName.ifBlank { tx.description.ifBlank { "대납" } }, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(listOfNotNull(tx.txDate, tx.description.takeIf { it.isNotBlank() }).joinToString(" · "),
                            fontSize = 11.sp, color = p.secondary)
                    }
                    Text(money(tx.amount) + "원", fontSize = 14.sp, color = p.advanceAmount, fontWeight = FontWeight.Bold)
                }
                Rule()
            }
        }
    }
}
