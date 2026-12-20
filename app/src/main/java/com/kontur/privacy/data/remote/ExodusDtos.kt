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

import kotlinx.serialization.Serializable

@Serializable
data class ExodusAppDetailsDto(
    val id: Int? = null,
    val name: String? = null,
    val trackers: List<ExodusTrackerDto> = emptyList(),
)

@Serializable
data class ExodusTrackerDto(
    val id: Int = 0,
    val name: String = "",
    val description: String? = null,
    val website: String? = null,
)
