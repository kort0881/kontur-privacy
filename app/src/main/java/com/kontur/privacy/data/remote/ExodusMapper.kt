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
package com.kontur.privacy.data.remote

import com.kontur.privacy.domain.model.Tracker
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

object ExodusMapper {

    /**
     * Достаёт карточку приложения из ответа Exodus.
     * Ответ бывает двух видов: {"<package>": {...}} либо {"<package>": {...}, "reports": [...]}.
     */
    fun parseDetails(
        packageName: String,
        raw: Map<String, JsonElement>,
        json: Json,
    ): List<Tracker> {
        val element: JsonElement? = raw[packageName]
            ?: raw.values.firstOrNull { it is JsonObject && it.contains("trackers") }
            ?: return emptyList()
        val details = runCatching {
            json.decodeFromJsonElement(ExodusAppDetailsDto.serializer(), element)
        }.getOrNull() ?: return emptyList()

        return details.trackers
            .filter { it.name.isNotBlank() }
            .distinctBy { it.id to it.name }
            .map { dto ->
                Tracker(
                    id = dto.id,
                    name = dto.name.trim(),
                    description = dto.description?.trim()?.takeIf { it.isNotEmpty() },
                    website = dto.website?.trim()?.takeIf { it.isNotEmpty() },
                )
            }
            .sortedBy { it.name.lowercase() }
    }
}
