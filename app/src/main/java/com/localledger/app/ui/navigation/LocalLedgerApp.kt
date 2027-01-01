package com.localledger.app.ui.navigation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.localledger.app.MainTab
import com.localledger.app.data.AppContainer
import com.localledger.app.domain.model.FilterCriteria
import com.localledger.app.ui.assets.AssetsScreen
import com.localledger.app.ui.components.Rule
import com.localledger.app.ui.entry.ManualEntry
import com.localledger.app.ui.entry.SplitEntry
import com.localledger.app.ui.entry.TransactionDetailEntry
import com.localledger.app.ui.ledger.LedgerScreen
import com.localledger.app.ui.ledger.LedgerSelection
import com.localledger.app.ui.settings.*
import com.localledger.app.ui.stats.StatsScreen
import com.localledger.app.ui.theme.LocalLedgerColors
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

@Composable fun LocalLedgerApp(container: AppContainer, dark: Boolean) {
    val p = LocalLedgerColors.current
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: MainTab.LEDGER.route
    val selection = rememberSaveable(saver = LedgerSelection.Saver) { LedgerSelection() }
    val accountsFlow = remember { container.accountRepository.observeAccounts() }
    val categoryFlow = remember { container.categoryRepository.observeCategories() }
    val accounts by accountsFlow.collectAsState(emptyList())
    val categories by categoryFlow.collectAsState(emptyList())
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val message: (String) -> Unit = { text -> scope.launch { snackbar.showSnackbar(text) }; Unit }
    val back: () -> Unit = { nav.popBackStack(); Unit }
    val navigate: (String) -> Unit = { destination -> nav.navigate(destination) { launchSingleTop = true } }
    val detail: (Long) -> Unit = { navigate("detail/" + it) }
    fun switchTab(target: String) {
        if(route == target) return
        nav.navigate(target) {
            popUpTo(MainTab.LEDGER.route) { inclusive = false }
            launchSingleTop = true
        }
    }
    val drill: (FilterCriteria) -> Unit = { filter ->
        selection.drillDown(filter)
        switchTab(MainTab.LEDGER.route)
    }
    val main = MainTab.entries.any { it.route == route } || route == "statsBudget"
    Scaffold(containerColor = p.background, snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if(main) {
                Column(Modifier.fillMaxWidth().background(p.surface).navigationBarsPadding()) {
                    Rule()
                    Row(Modifier.fillMaxWidth().height(56.dp)) {
                        MainTab.entries.forEach { tab ->
                            val selected = tab.route == route || (tab == MainTab.STATS && route == "statsBudget")
                            val color = if(selected) p.accent else p.secondary
                            Column(Modifier.weight(1f).fillMaxHeight().clickable { switchTab(tab.route) },
                                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                                TabIcon(tab, color)
                                Text(tab.label, color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }) { padding ->
        NavHost(navController = nav, startDestination = MainTab.LEDGER.route,
            modifier = Modifier.padding(padding).fillMaxSize()) {
            composable("ledger") { LedgerScreen(container, selection, accounts, categories, { navigate("manual") }, detail, message) }
            composable("stats") { StatsScreen(container, selection.month, { selection.month = it }, categories, drill, message) }
            composable("statsBudget") { StatsScreen(container, selection.month, { selection.month = it }, categories, drill, message, initialTab = 2) }
            composable("assets") { AssetsScreen(container, { id -> drill(FilterCriteria(accountIds = setOf(id))) }, detail, { navigate("accounts") }) }
            composable("settings") {
                SettingsScreen(container, dark, { value ->
                    scope.launch {
                        runCatching { container.updateThemePreferenceUseCase(value) }
                            .onFailure { message(it.message ?: "테마 저장 실패") }
                    }
                }, { dest -> if(dest == "statsBudget") switchTab(dest) else navigate(dest) }, message)
            }
            composable("accounts") { AccountManager(container, accounts, back, message) }
            composable("categories") { CategoryManager(container, categories, back, message) }
            composable("import") { ImportScreen(container, back) }
            composable("security") { SecurityScreen(back) }
            composable("manual") {
                val initialDate = if(selection.month == YearMonth.now()) LocalDate.now() else selection.month.atDay(1)
                ManualEntry(container, initialDate.toString(), accounts, categories, back) { date ->
                    selection.month = YearMonth.from(LocalDate.parse(date))
                    selection.query = ""
                    selection.filter = FilterCriteria()
                    selection.searchOpen = false
                    selection.subtab = 0
                    message("내역을 저장했습니다.")
                    back()
                }
            }
            composable("detail/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { screen ->
                TransactionDetailEntry(container, screen.arguments?.getLong("id") ?: 0L, accounts, categories, back,
                    { id -> navigate("split/" + id) }, { id -> nav.popBackStack(); detail(id) }, message)
            }
            composable("split/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { screen ->
                SplitEntry(container, screen.arguments?.getLong("id") ?: 0L, accounts, back, message)
            }
        }
    }
}

@Composable private fun TabIcon(tab: MainTab, color: Color) {
    val paths = remember(tab) {
        when(tab) {
            MainTab.LEDGER -> listOf("M4 19.5A2.5 2.5 0 0 1 6.5 17H20",
                "M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2z")
            MainTab.STATS -> listOf("M21.21 15.89A10 10 0 1 1 8 2.83", "M22 12A10 10 0 0 0 12 2v10z")
            MainTab.ASSETS -> listOf("M19 7V5a2 2 0 0 0-2-2H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-2",
                "M18 12h4v4h-4a2 2 0 0 1 0-4z")
            MainTab.SETTINGS -> listOf("M15 12a3 3 0 1 1-6 0a3 3 0 1 1 6 0",
                "M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9c.26.6.77 1 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z")
        }.map { PathParser().parsePathString(it).toPath() }
    }
    Canvas(Modifier.size(19.dp)) {
        scale(size.width / 24f, size.height / 24f, pivot = Offset.Zero) {
            paths.forEach { drawPath(it, color, style = Stroke(width = 1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
        }
    }
}
