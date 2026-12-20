/*
 * Контур — аудит приватности установленных приложений.
 * Copyright (C) 2026 Kontur contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.kontur.privacy.ui.radar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kontur.privacy.domain.model.AppRiskReport
import com.kontur.privacy.domain.repository.RiskRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RadarUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val highRisk: List<AppRiskReport> = emptyList(),
    val mediumRisk: List<AppRiskReport> = emptyList(),
    val lowRisk: List<AppRiskReport> = emptyList(),
    val error: String? = null,
) {
    val total: Int get() = highRisk.size + mediumRisk.size + lowRisk.size
}

@HiltViewModel
class RadarViewModel @Inject constructor(
    private val repository: RiskRepository,
) : ViewModel() {

    private val refreshing = MutableStateFlow(false)

    val uiState: StateFlow<RadarUiState> = combine(
        repository.observeReports(),
        refreshing,
    ) { reports, isRefreshing ->
        RadarUiState(
            isLoading = false,
            isRefreshing = isRefreshing,
            highRisk = reports.filter { it.riskLevel == com.kontur.privacy.domain.model.RiskLevel.HIGH }
                .sortedByDescending { it.installedAt },
            mediumRisk = reports.filter { it.riskLevel == com.kontur.privacy.domain.model.RiskLevel.MEDIUM }
                .sortedByDescending { it.installedAt },
            lowRisk = reports.filter { it.riskLevel == com.kontur.privacy.domain.model.RiskLevel.LOW }
                .sortedByDescending { it.installedAt },
        )
    }.catch { throwable ->
        emit(RadarUiState(isLoading = false, error = throwable.message ?: "Не удалось прочитать приложения"))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RadarUiState(),
    )

    fun refresh() {
        viewModelScope.launch {
            refreshing.value = true
            repository.refreshFromRemote()
            refreshing.value = false
        }
    }
}
