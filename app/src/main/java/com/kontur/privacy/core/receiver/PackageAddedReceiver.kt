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
package com.kontur.privacy.core.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import com.kontur.privacy.core.notify.NewAppNotifier
import com.kontur.privacy.ui.alert.RiskAlertActivity

/** Реагирует на установку и обновление пакетов и шлёт локальное уведомление. */
class PackageAddedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_PACKAGE_ADDED && action != Intent.ACTION_PACKAGE_REPLACED) return

        // PACKAGE_ADDED с EXTRA_REPLACING=true — это обновление; его обработает PACKAGE_REPLACED,
        // чтобы не слать два уведомления. Первая установка идёт без этого флага.
        if (action == Intent.ACTION_PACKAGE_ADDED && intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return

        val packageName = intent.data?.schemeSpecificPart ?: return
        if (packageName == context.packageName) return

        // Одно событие приходит и статическому приёмнику, и приёмнику в сервисе —
        // обрабатываем только первое за окно дебаунса.
        val now = System.currentTimeMillis()
        synchronized(lastHandled) {
            val prev = lastHandled[packageName]
            if (prev != null && now - prev < DEBOUNCE_MS) return
            lastHandled[packageName] = now
        }

        val pm = context.packageManager

        val appInfo = runCatching {
            pm.getApplicationInfo(packageName, 0)
        }.getOrNull() ?: return

        val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
            (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
        if (isSystem) return

        val label = runCatching { pm.getApplicationLabel(appInfo).toString() }
            .getOrDefault(packageName)
        val replaced = action == Intent.ACTION_PACKAGE_REPLACED
        val appContext = context.applicationContext

        // Google Play через 0.5–1 с после установки перерисовывает экран и забирает фокус,
        // поэтому окно показываем с задержкой: оно ляжет уже поверх финального экрана «Открыть».
        val pendingResult = goAsync()
        Handler(Looper.getMainLooper()).postDelayed({
            try {
                showAlertOrNotify(appContext, packageName, label, replaced)
            } finally {
                pendingResult.finish()
            }
        }, ALERT_DELAY_MS)
    }

    private fun showAlertOrNotify(
        context: Context,
        packageName: String,
        label: String,
        replaced: Boolean,
    ) {
        // Есть разрешение «Поверх других окон» — показываем диалог-предупреждение поверх экрана.
        // Это же разрешение даёт право стартовать Activity из фона на Android 10+.
        if (Settings.canDrawOverlays(context)) {
            val alertIntent = Intent(context, RiskAlertActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                putExtra(RiskAlertActivity.EXTRA_PACKAGE, packageName)
                putExtra(RiskAlertActivity.EXTRA_LABEL, label)
                putExtra(RiskAlertActivity.EXTRA_REPLACED, replaced)
            }
            runCatching { context.startActivity(alertIntent) }.onFailure {
                NewAppNotifier.notify(context, packageName, label, replaced)
            }
            return
        }

        // Fallback: обычный пуш-баннер.
        NewAppNotifier.notify(
            context = context,
            packageName = packageName,
            label = label,
            replaced = replaced,
        )
    }

    companion object {
        private const val ALERT_DELAY_MS = 1500L
        private const val DEBOUNCE_MS = 3000L
        private val lastHandled = HashMap<String, Long>()
    }
}
