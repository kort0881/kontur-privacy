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
package com.kontur.privacy.data.repository

import com.kontur.privacy.BuildConfig
import com.kontur.privacy.core.notify.RiskDbPrefs
import com.kontur.privacy.core.scanner.DangerousCombinationAnalyzer
import com.kontur.privacy.core.scanner.InstalledAppsScanner
import com.kontur.privacy.core.scanner.LocalTrackerScanner
import android.content.Context
import com.kontur.privacy.data.local.DefaultDatabaseSource
import com.kontur.privacy.data.local.VerdictDao
import com.kontur.privacy.data.local.VerdictEntity
import com.kontur.privacy.data.local.toEntity
import com.kontur.privacy.data.remote.ExodusApi
import com.kontur.privacy.data.remote.ExodusMapper
import com.kontur.privacy.data.remote.RiskApi
import com.kontur.privacy.domain.model.AppRiskReport
import com.kontur.privacy.domain.model.RiskLevel
import com.kontur.privacy.domain.model.RiskyEntry
import com.kontur.privacy.domain.model.Tracker
import com.kontur.privacy.domain.repository.RiskRepository
import javax.inject.Inject
import javax.inject.Singleton
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

@Singleton
class RiskRepositoryImpl @Inject constructor(
    private val scanner: InstalledAppsScanner,
    private val combinationAnalyzer: DangerousCombinationAnalyzer,
    private val dao: VerdictDao,
    private val defaultDatabase: DefaultDatabaseSource,
    private val api: RiskApi,
    private val exodusApi: ExodusApi,
    private val localTrackerScanner: LocalTrackerScanner,
    private val json: Json,
    @ApplicationContext private val context: Context,
) : RiskRepository {

    private val seedMutex = Mutex()

    @Volatile
    private var seeded = false

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    override fun observeReports(): Flow<List<AppRiskReport>> =
        flow {
            ensureSeeded()
            emit(Unit)
        }.flatMapLatest {
            dao.observeAll().map { entities ->
                val verdicts = entities.associateBy { it.packageName }
                withContext(Dispatchers.IO) { buildReports(verdicts) }
            }
        }

    override suspend fun riskyVerdicts(): Map<String, RiskLevel> = withContext(Dispatchers.IO) {
        ensureSeeded()
        dao.getAll().mapNotNull { entity ->
            val level = RiskLevel.fromString(entity.riskLevel)
            if (level == RiskLevel.HIGH || level == RiskLevel.MEDIUM) {
                entity.packageName to level
            } else {
                null
            }
        }.toMap()
    }

    override suspend fun riskyEntries(): List<RiskyEntry> = withContext(Dispatchers.IO) {
        ensureSeeded()
        dao.getAll().mapNotNull { entity ->
            val level = RiskLevel.fromString(entity.riskLevel)
            if (level != RiskLevel.HIGH && level != RiskLevel.MEDIUM) return@mapNotNull null
            val name = entity.name.takeIf { it.isNotBlank() } ?: entity.packageName
            RiskyEntry(packageName = entity.packageName, name = name, riskLevel = level)
        }
    }

    override suspend fun refreshFromRemote(): Result<Unit> = withContext(Dispatchers.IO) {
        var lastError: Throwable? = null
        for (url in DATABASE_URLS) {
            val attempt = runCatching {
                val dto = api.fetchDatabase(url)
                require(dto.entries.isNotEmpty()) { "Удалённая база вердиктов пуста" }
                val now = System.currentTimeMillis()
                dao.upsertAll(dto.entries.map { it.toEntity(now) })
                RiskDbPrefs.markSynced(context, now)
            }
            if (attempt.isSuccess) return@withContext Result.success(Unit)
            lastError = attempt.exceptionOrNull()
        }
        // Сеть недоступна или все источники ответили ошибкой: оставляем локальные
        // вердикты нетронутыми, пользователю ничего не показываем.
        Result.failure(lastError ?: IllegalStateException("Нет доступных источников базы"))
    }

    private companion object {
        /** Источники базы вердиктов: GitHub Raw и зеркало экосистемы DOSTUPNETY. */
        val DATABASE_URLS = listOf(
            "https://raw.githubusercontent.com/kontur-privacy/verdicts/main/database.json",
            "https://dostupnety.website/kontur/database.json",
        )
    }

    override suspend fun fetchTrackers(packageName: String): Result<List<Tracker>> =
        withContext(Dispatchers.IO) {
            val localScan = suspend {
                runCatching { localTrackerScanner.scan(packageName) }.getOrDefault(emptyList<Tracker>())
            }
            if (BuildConfig.EXODUS_API_TOKEN.isBlank()) {
                return@withContext Result.success(localScan())
            }
            val remote = runCatching {
                val raw = exodusApi.getDetails(packageName)
                ExodusMapper.parseDetails(packageName, raw, json)
            }
            remote.fold(
                onSuccess = { list ->
                    // Если Exodus не знает приложение — не оставляем пустоту, пробуем локальный скан.
                    if (list.isNotEmpty()) Result.success(list) else Result.success(localScan())
                },
                onFailure = { error ->
                    // 401 и любые сетевые сбои — молча уходим на оффлайн-анализатор.
                    val fallback = localScan()
                    if (fallback.isNotEmpty()) {
                        Result.success(fallback)
                    } else {
                        Result.success(emptyList<Tracker>())
                    }
                },
            )
        }

    private suspend fun ensureSeeded() = seedMutex.withLock {
        if (seeded) return@withLock
        if (dao.count() == 0) {
            val now = System.currentTimeMillis()
            dao.upsertAll(defaultDatabase.load().entries.map { it.toEntity(now) })
        }
        seeded = true
    }

    private fun buildReports(verdicts: Map<String, VerdictEntity>): List<AppRiskReport> =
        scanner.scanUserApps().map { app ->
            val verdict = verdicts[app.packageName]
            val combinations = combinationAnalyzer.analyze(app.permissions)

            var level = verdict?.let { RiskLevel.fromString(it.riskLevel) } ?: RiskLevel.LOW
            combinations.forEach { level = level.max(it.level) }

            val reasons = buildList {
                verdict?.let { addAll(it.reasons) }
                combinations.forEach { add("${it.title}: ${it.explanation}") }
                if (isEmpty()) add("Явных опасных комбинаций разрешений не найдено.")
            }

            val recommendation = verdict?.recommendation?.takeIf { it.isNotBlank() }
                ?: if (combinations.isNotEmpty()) {
                    "Перейдите в настройки разрешений и отзовите лишние доступы."
                } else {
                    "Действий не требуется. Проверяйте разрешения после обновлений."
                }

            AppRiskReport(
                packageName = app.packageName,
                appLabel = app.label,
                versionName = app.versionName,
                installedAt = app.installedAt,
                riskLevel = level,
                reasons = reasons,
                recommendation = recommendation,
                combinations = combinations,
                hasVerdictInDatabase = verdict != null,
            )
        }
}
