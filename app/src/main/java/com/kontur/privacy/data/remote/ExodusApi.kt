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

import kotlinx.serialization.json.JsonElement
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Path

/**
 * Публичный API Exodus Privacy (reports.exodus-privacy.eu.org).
 * Требует заголовок Authorization: Token <...> — его добавляет OkHttp-перехватчик.
 * Ответ — JSON-объект, где ключом является имя пакета.
 */
interface ExodusApi {

    @Headers("Accept: application/json")
    @GET("api/search/{packageName}/details")
    suspend fun getDetails(@Path("packageName") packageName: String): Map<String, JsonElement>
}
