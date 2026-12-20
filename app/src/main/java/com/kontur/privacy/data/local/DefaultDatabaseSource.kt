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
package com.kontur.privacy.data.local

import android.content.Context
import com.kontur.privacy.data.remote.RiskDatabaseDto
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.Json

/** Fallback-база вердиктов из assets/default_database.json. */
@Singleton
class DefaultDatabaseSource @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json,
) {
    fun load(): RiskDatabaseDto = runCatching {
        context.assets.open(ASSET_NAME).bufferedReader().use { it.readText() }
    }.mapCatching { json.decodeFromString<RiskDatabaseDto>(it) }
        .getOrElse { RiskDatabaseDto() }

    private companion object {
        const val ASSET_NAME = "default_database.json"
    }
}
