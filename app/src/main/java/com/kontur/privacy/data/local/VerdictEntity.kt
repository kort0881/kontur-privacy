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

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.kontur.privacy.data.remote.RiskEntryDto

@Entity(tableName = "verdicts")
data class VerdictEntity(
    @PrimaryKey val packageName: String,
    val name: String = "",
    val riskLevel: String,
    val reasons: List<String>,
    val recommendation: String,
    val updatedAt: Long,
)

fun RiskEntryDto.toEntity(updatedAt: Long = System.currentTimeMillis()) = VerdictEntity(
    packageName = packageName,
    name = name,
    riskLevel = riskLevel,
    reasons = reasons,
    recommendation = recommendation,
    updatedAt = updatedAt,
)
