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
package com.kontur.privacy

import android.app.Application
import com.kontur.privacy.core.notify.ProtectionPrefs
import com.kontur.privacy.core.notify.RiskDbPrefs
import com.kontur.privacy.domain.repository.RiskRepository
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@HiltAndroidApp
class KonturApp : Application() {

    @Inject
    lateinit var repository: RiskRepository

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        // При любом старте процесса возвращаем железную страховку — foreground-монитор
        // PACKAGE_ADDED, даже если службу доступности выключили или сбросила система.
        appScope.launch { runCatching { ProtectionPrefs.syncMonitor(this@KonturApp) } }
        // Фоновое обновление базы рисков раз в сутки. Любая ошибка сети глотается:
        // приложение продолжает работать на встроенных 117 вердиктах.
        val lastSync = RiskDbPrefs.lastSyncMs(this)
        if (System.currentTimeMillis() - lastSync > SYNC_INTERVAL_MS) {
            appScope.launch {
                runCatching { repository.refreshFromRemote() }
            }
        }
    }

    private companion object {
        const val SYNC_INTERVAL_MS = 24L * 60 * 60 * 1000
    }
}
