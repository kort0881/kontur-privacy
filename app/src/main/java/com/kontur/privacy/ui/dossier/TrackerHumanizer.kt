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

import com.kontur.privacy.domain.model.Tracker

/** Переводит названия трекеров Exodus в понятные человеку пояснения. */
object TrackerHumanizer {

    private val known: List<Pair<String, String>> = listOf(
        "firebase" to "аналитика и сбор статистики Google",
        "google analytics" to "аналитика Google",
        "google ad" to "рекламная сеть Google",
        "admob" to "реклама Google AdMob",
        "appmetrica" to "аналитика Яндекса",
        "yandex" to "сервисы Яндекса",
        "appsflyer" to "отслеживание установок и рекламных кампаний",
        "mytracker" to "аналитика VK / My.com",
        "facebook" to "сервисы Meta (Facebook)",
        "instagram" to "сервисы Meta (Instagram)",
        "criteo" to "рекламные баннеры и ретаргетинг",
        "adjust" to "атрибуция установок",
        "branch" to "атрибуция установок и диплинки",
        "sentry" to "отчёты о падениях и ошибках",
        "crashlytics" to "отчёты о падениях и ошибках",
        "amplitude" to "продуктовая аналитика",
        "mixpanel" to "продуктовая аналитика",
        "onesignal" to "push-уведомления и аналитика",
        "vungle" to "реклама в видео",
        "unity ads" to "реклама в играх",
        "ironsource" to "рекламная сеть для игр",
        "huawei" to "сервисы Huawei (HMS)",
        "appodeal" to "рекламный посредник",
        "my.com" to "сервисы VK / My.com",
    )

    fun plainExplanation(tracker: Tracker): String {
        val haystack = tracker.name.lowercase()
        known.firstOrNull { (key, _) -> key in haystack }?.let { return it.second }
        val description = tracker.description.orEmpty().trim()
        if (description.isEmpty()) return "сторонний трекер, назначение не описано"
        val firstSentence = description.substringBefore(". ").trim().trimEnd('.')
        return firstSentence.take(120).replaceFirstChar { it.lowercase() }
    }

    fun displayName(tracker: Tracker): String = tracker.name.trim()
}
