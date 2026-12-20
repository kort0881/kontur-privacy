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
package com.kontur.privacy.core.safe

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

/**
 * «Лайт-Сейф»: проверка того, какие опасные права уже выданы конкретному приложению.
 * Работает без рабочего профиля — по факту выданных разрешений (checkSelfPermission).
 */
object SafePermissionAudit {

    data class Group(
        /** Название в дательном падеже: «Контактам», «Геолокации». */
        val label: String,
        val permissions: List<String>,
        val advice: String,
    )

    data class Item(
        val label: String,
        val granted: Boolean,
        val advice: String,
    )

    data class Result(
        val items: List<Item>,
        val grantedLabels: List<String>,
    ) {
        val hasGranted: Boolean get() = grantedLabels.isNotEmpty()

        /** «⚠️ Сейчас у приложения есть доступ к Контактам и Геолокации». */
        val grantedWarning: String?
            get() = if (grantedLabels.isEmpty()) null else {
                "⚠️ Сейчас у приложения есть доступ к " + joinLabels(grantedLabels)
            }

        private fun joinLabels(labels: List<String>): String = when (labels.size) {
            0 -> ""
            1 -> labels[0]
            2 -> "${labels[0]} и ${labels[1]}"
            else -> labels.dropLast(1).joinToString(", ") + " и " + labels.last()
        }
    }

    private val GROUPS = listOf(
        Group(
            label = "Контактам",
            permissions = listOf(
                Manifest.permission.READ_CONTACTS,
                Manifest.permission.WRITE_CONTACTS,
            ),
            advice = "Контакты — зачем приложению вся адресная книга",
        ),
        Group(
            label = "Геолокации",
            permissions = listOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ),
            advice = "Геолокация — оставьте только для карт и такси",
        ),
        Group(
            label = "Микрофону",
            permissions = listOf(Manifest.permission.RECORD_AUDIO),
            advice = "Микрофон — только для мессенджеров и диктофона",
        ),
        Group(
            label = "Камере",
            permissions = listOf(Manifest.permission.CAMERA),
            advice = "Камера — только если приложение реально снимает фото/видео",
        ),
        Group(
            label = "Сообщениям",
            permissions = listOf(
                Manifest.permission.READ_SMS,
                Manifest.permission.RECEIVE_SMS,
                Manifest.permission.SEND_SMS,
            ),
            advice = "SMS — доступ к сообщениям и кодам подтверждения почти никогда не нужен",
        ),
        Group(
            label = "Телефону",
            permissions = listOf(
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.CALL_PHONE,
                Manifest.permission.READ_CALL_LOG,
            ),
            advice = "Телефон — журнал звонков и номер устройства не нужны для переписки",
        ),
        Group(
            label = "Фото и файлам",
            permissions = listOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
            ),
            advice = "Фото и файлы — выдавайте доступ только к выбранным снимкам",
        ),
        Group(
            label = "Календарю",
            permissions = listOf(
                Manifest.permission.READ_CALENDAR,
                Manifest.permission.WRITE_CALENDAR,
            ),
            advice = "Календарь — доступ к вашим планам не обязателен для работы",
        ),
    )

    /**
     * Опасные права, реально выданные приложению прямо сейчас.
     * Для самого Контура — ContextCompat.checkSelfPermission; для чужого пакета —
     * PackageManager.checkPermission(permission, packageName), потому что
     * checkSelfPermission проверяет только UID вызывающего процесса.
     */
    fun audit(context: Context, packageName: String): Result {
        val pm = context.packageManager
        val ownPackage = packageName == context.packageName
        val items = GROUPS.map { group ->
            val granted = group.permissions.any { permission ->
                if (ownPackage) {
                    ContextCompat.checkSelfPermission(context, permission) ==
                        PackageManager.PERMISSION_GRANTED
                } else {
                    runCatching {
                        pm.checkPermission(permission, packageName) ==
                            PackageManager.PERMISSION_GRANTED
                    }.getOrDefault(false)
                }
            }
            Item(label = group.label, granted = granted, advice = group.advice)
        }
        return Result(
            items = items,
            grantedLabels = items.filter { it.granted }.map { it.label },
        )
    }
}
