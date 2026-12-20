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
package com.kontur.privacy.ui.dossier

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kontur.privacy.domain.model.AppRiskReport
import com.kontur.privacy.domain.model.Tracker
import com.kontur.privacy.domain.repository.RiskRepository
import com.kontur.privacy.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DossierUiState(
    val isLoading: Boolean = true,
    val report: AppRiskReport? = null,
    val notFound: Boolean = false,
    val trackersLoading: Boolean = false,
    val trackers: List<Tracker> = emptyList(),
    val trackersNotFound: Boolean = false,
    val trackersError: String? = null,
)

@HiltViewModel
class DossierViewModel @Inject constructor(
    private val repository: RiskRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val packageName: String = savedStateHandle.get<String>(Routes.ARG_PACKAGE).orEmpty()

    private val trackersState = MutableStateFlow(TrackerSection())

    val uiState: StateFlow<DossierUiState> = combine(
        repository.observeReport(packageName),
        trackersState,
    ) { report, trackers ->
        DossierUiState(
            isLoading = false,
            report = report,
            notFound = report == null,
            trackersLoading = trackers.loading,
            trackers = trackers.trackers,
            trackersNotFound = trackers.notFound,
            trackersError = trackers.error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DossierUiState(),
    )

    init {
        loadTrackersIfUnknownApp()
    }

    /** Exodus Privacy спрашиваем только для приложений без вердикта в нашей базе. */
    private fun loadTrackersIfUnknownApp() {
        viewModelScope.launch {
            val report = repository.observeReport(packageName).filterNotNull().firstOrNull() ?: return@launch
            if (report.hasVerdictInDatabase) return@launch

            trackersState.value = TrackerSection(loading = true)
            val result = repository.fetchTrackers(packageName)
            trackersState.value = result.fold(
                onSuccess = { list ->
                    TrackerSection(loading = false, trackers = list, notFound = list.isEmpty())
                },
                onFailure = { error ->
                    TrackerSection(loading = false, error = error.message ?: "Exodus Privacy недоступен")
                },
            )
        }
    }

    fun openSystemSettings(context: android.content.Context) {
        val intent = android.content.Intent(
            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            android.net.Uri.parse("package:$packageName"),
        ).apply {
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    private data class TrackerSection(
        val loading: Boolean = false,
        val trackers: List<Tracker> = emptyList(),
        val notFound: Boolean = false,
        val error: String? = null,
    )
}
