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
package com.kontur.privacy.domain.repository

import com.kontur.privacy.domain.model.AppRiskReport
import com.kontur.privacy.domain.model.RiskLevel
import com.kontur.privacy.domain.model.RiskyEntry
import com.kontur.privacy.domain.model.Tracker
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface RiskRepository {

    /** Поток отчётов: приложения устройства, объединённые с базой вердиктов. */
    fun observeReports(): Flow<List<AppRiskReport>>

    fun observeReport(packageName: String): Flow<AppRiskReport?> =
        observeReports().map { reports -> reports.firstOrNull { it.packageName == packageName } }

    /**
     * Пакеты из базы вердиктов с уровнем риска HIGH или MEDIUM.
     * Используется перехватом ДО установки: приложение ещё не стоит на устройстве,
     * поэтому смотрим только в базу вердиктов.
     */
    suspend fun riskyVerdicts(): Map<String, RiskLevel> = emptyMap()

    /**
     * Записи базы с риском HIGH/MEDIUM вместе с человеческими названиями —
     * нужны перехвату ДО установки: магазин показывает на экране только название.
     */
    suspend fun riskyEntries(): List<RiskyEntry> = emptyList()

    /** Обновляет локальный кэш вердиктов из удалённой базы. */
    suspend fun refreshFromRemote(): Result<Unit>

    /** Спрашивает Exodus Privacy, какие трекеры вшиты в приложение. */
    suspend fun fetchTrackers(packageName: String): Result<List<Tracker>>
}
