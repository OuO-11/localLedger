package com.localledger.app.domain.usecase

import com.localledger.app.domain.repository.ThemeRepository

class UpdateThemePreferenceUseCase(
    private val themeRepo: ThemeRepository,
) {
    suspend operator fun invoke(isDark: Boolean) {
        themeRepo.setDarkTheme(isDark)
    }
}
