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
import com.kontur.privacy.core.notify.NewAppNotifier

/** Реагирует на установку и обновление пакетов и шлёт локальное уведомление. */
class PackageAddedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_PACKAGE_ADDED && action != Intent.ACTION_PACKAGE_REPLACED) return

        // PACKAGE_ADDED с EXTRA_REPLACING=true — это обновление; его обработает PACKAGE_REPLACED,
        // чтобы не слать два уведомления. Первая установка идёт без этого флага.
        if (action == Intent.ACTION_PACKAGE_ADDED && intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return

        val packageName = intent.data?.schemeSpecificPart ?: return
        val pm = context.packageManager

        val appInfo = runCatching {
            pm.getApplicationInfo(packageName, 0)
        }.getOrNull() ?: return

        val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
            (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
        if (isSystem) return

        val label = runCatching { pm.getApplicationLabel(appInfo).toString() }
            .getOrDefault(packageName)

        NewAppNotifier.notify(
            context = context,
            packageName = packageName,
            label = label,
            replaced = action == Intent.ACTION_PACKAGE_REPLACED,
        )
    }
}
