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
package com.kontur.privacy.core.notify

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import com.kontur.privacy.core.accessibility.PreInstallAccessibilityService
import com.kontur.privacy.core.service.ProtectionMonitorService

/** Хранит выбор пользователя: включён ли постоянный монитор новых установок. */
object ProtectionPrefs {

    private const val PREFS = "kontur_protection"
    private const val KEY_ENABLED = "monitor_enabled"
    private const val KEY_PREINSTALL_ENABLED = "preinstall_enabled"

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .apply()
        syncMonitor(context)
    }

    /**
     * Запускает монитор, только если он нужен и служба доступности его не заменяет:
     * при включённом PreInstallAccessibilityService процесс и так жив, значок в шторке не нужен.
     */
    fun syncMonitor(context: Context) {
        // Монитор работает как страховка всегда, пока защита включена — даже если служба
        // доступности активна или система её внезапно сбросила.
        if (isEnabled(context)) {
            ProtectionMonitorService.start(context)
        } else {
            ProtectionMonitorService.stop(context)
        }
    }

    /** Хочет ли пользователь предупреждения ДО установки (доступность). */
    fun isPreInstallEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_PREINSTALL_ENABLED, false)

    fun setPreInstallEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_PREINSTALL_ENABLED, enabled)
            .apply()
    }

    /** Включён ли сейчас PreInstallAccessibilityService в системных настройках доступности. */
    fun isPreInstallServiceEnabled(context: Context): Boolean {
        val expected = ComponentName(context, PreInstallAccessibilityService::class.java)
            .flattenToString()
            .lowercase()
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ).orEmpty().lowercase()
        return enabled.split(':').any { it.trim() == expected }
    }

    /** Переключатель на экране «Радар»: активен, только если пользователь включил и службу. */
    fun isPreInstallActive(context: Context): Boolean =
        isPreInstallEnabled(context) && isPreInstallServiceEnabled(context)
}
