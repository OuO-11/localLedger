package com.localledger.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import com.localledger.app.data.AppContainer
import com.localledger.app.ui.navigation.LocalLedgerApp
import com.localledger.app.ui.theme.LocalLedgerTheme

enum class MainTab(val route: String, val label: String) {
    LEDGER("ledger", "가계부"), STATS("stats", "통계"), ASSETS("assets", "자산"), SETTINGS("settings", "설정")
}

class MainActivity : ComponentActivity() {
    private val container by lazy { AppContainer(applicationContext) }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val themeFlow = remember { container.themePreferences.isDarkTheme }
            val dark by themeFlow.collectAsState(false)
            SideEffect {
                val style = if(dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            LocalLedgerTheme(dark) { LocalLedgerApp(container, dark) }
        }
    }
}
