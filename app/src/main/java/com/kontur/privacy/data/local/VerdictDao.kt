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

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface VerdictDao {
    @Query("SELECT * FROM verdicts")
    fun observeAll(): Flow<List<VerdictEntity>>

    @Query("SELECT * FROM verdicts")
    suspend fun getAll(): List<VerdictEntity>

    @Query("SELECT COUNT(*) FROM verdicts")
    suspend fun count(): Int

    @Upsert
    suspend fun upsertAll(entities: List<VerdictEntity>)

    @Query("DELETE FROM verdicts")
    suspend fun clear()
}
