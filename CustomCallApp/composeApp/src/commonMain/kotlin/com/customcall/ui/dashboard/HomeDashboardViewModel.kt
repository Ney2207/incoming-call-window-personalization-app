package com.customcall.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.customcall.core.model.AppSettings
import com.customcall.core.model.CallSource
import com.customcall.core.model.CallThemeConfig
import com.customcall.core.model.contract.CallRepository
import com.customcall.core.model.contract.VideoAssetProcessor
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeDashboardUiState(
    val isLoading: Boolean = true,
    val activeDefaultTheme: CallThemeConfig? = null,
    val savedThemesCount: Int = 0,
    val contactRulesCount: Int = 0,
    val enabledSources: Set<CallSource> = CallSource.entries.toSet(),
    val isOnboardingCompleted: Boolean = false,
)

class HomeDashboardViewModel(
    private val callRepository: CallRepository,
    private val videoAssetProcessor: VideoAssetProcessor,
) : ViewModel() {

    private var latestSettings: AppSettings = AppSettings()

    val uiState: StateFlow<HomeDashboardUiState> = combine(
        callRepository.observeThemes(),
        callRepository.observeContactRules(),
        callRepository.observeAppSettings(),
    ) { themes, rules, settings ->
        latestSettings = settings
        val resolvedDefaultTheme = settings.defaultThemeId?.let { defaultId ->
            themes.firstOrNull { it.id == defaultId }
        } ?: themes.firstOrNull()

        HomeDashboardUiState(
            isLoading = false,
            activeDefaultTheme = resolvedDefaultTheme,
            savedThemesCount = themes.size,
            contactRulesCount = rules.size,
            enabledSources = settings.enabledSources,
            isOnboardingCompleted = settings.isOnboardingCompleted,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeDashboardUiState(),
    )

    init {
        pruneOrphanedVideoAssets()
    }

    fun onToggleCallSource(source: CallSource, enabled: Boolean) {
        viewModelScope.launch {
            val current = runCatching { callRepository.observeAppSettings().first() }
                .getOrDefault(latestSettings)
            val updatedSources = if (enabled) {
                current.enabledSources + source
            } else {
                current.enabledSources - source
            }
            callRepository.updateAppSettings(
                current.copy(enabledSources = updatedSources),
            )
        }
    }

    private fun pruneOrphanedVideoAssets() {
        viewModelScope.launch {
            runCatching {
                val activeIds = callRepository.observeThemes()
                    .first()
                    .map { it.id }
                    .toSet()
                videoAssetProcessor.clearUnusedAssets(activeIds)
            }
        }
    }
}