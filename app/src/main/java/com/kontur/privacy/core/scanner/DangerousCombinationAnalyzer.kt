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
package com.kontur.privacy.core.scanner

import android.Manifest
import com.kontur.privacy.domain.model.RiskLevel
import javax.inject.Inject
import javax.inject.Singleton

data class DetectedCombination(
    val id: String,
    val title: String,
    val explanation: String,
    val level: RiskLevel,
    val matchedPermissions: List<String>,
)

/**
 * Поиск опасных комбинаций разрешений: по отдельности каждое может быть безобидным,
 * а вместе — профилирование пользователя.
 */
@Singleton
class DangerousCombinationAnalyzer @Inject constructor() {

    fun analyze(permissions: Collection<String>): List<DetectedCombination> {
        val granted = permissions.toSet()
        val result = mutableListOf<DetectedCombination>()

        val contacts = Manifest.permission.READ_CONTACTS
        val mic = Manifest.permission.RECORD_AUDIO
        val fine = Manifest.permission.ACCESS_FINE_LOCATION
        val coarse = Manifest.permission.ACCESS_COARSE_LOCATION

        if (granted.containsAll(listOf(contacts, mic)) && (fine in granted || coarse in granted)) {
            result += DetectedCombination(
                id = "contacts_location_mic",
                title = "Контакты + геолокация + микрофон",
                explanation = "Приложение видит ваш круг общения, знает, где вы находитесь, и может записывать звук.",
                level = RiskLevel.HIGH,
                matchedPermissions = granted.filter { it in setOf(contacts, mic, fine, coarse) },
            )
        }

        val readSms = Manifest.permission.READ_SMS
        val receiveSms = Manifest.permission.RECEIVE_SMS
        val internet = Manifest.permission.INTERNET
        if ((readSms in granted || receiveSms in granted) && internet in granted) {
            result += DetectedCombination(
                id = "sms_internet",
                title = "SMS + интернет",
                explanation = "Приложение читает сообщения и передаёт данные наружу — типичная схема перехвата кодов подтверждения.",
                level = RiskLevel.HIGH,
                matchedPermissions = granted.filter { it in setOf(readSms, receiveSms, internet) },
            )
        }

        val backgroundLocation = Manifest.permission.ACCESS_BACKGROUND_LOCATION
        if (backgroundLocation in granted) {
            result += DetectedCombination(
                id = "background_location",
                title = "Геолокация в фоне",
                explanation = "Приложение отслеживает местоположение, даже когда вы им не пользуетесь.",
                level = RiskLevel.MEDIUM,
                matchedPermissions = listOf(backgroundLocation),
            )
        }

        val accessibility = Manifest.permission.BIND_ACCESSIBILITY_SERVICE
        val overlay = Manifest.permission.SYSTEM_ALERT_WINDOW
        if (accessibility in granted || overlay in granted) {
            result += DetectedCombination(
                id = "accessibility_overlay",
                title = "Специальные доступы",
                explanation = "Через службы специальных возможностей или поверх других окон приложение может читать экран и нажимать за вас.",
                level = RiskLevel.MEDIUM,
                matchedPermissions = granted.filter { it in setOf(accessibility, overlay) },
            )
        }

        return result
    }
}
