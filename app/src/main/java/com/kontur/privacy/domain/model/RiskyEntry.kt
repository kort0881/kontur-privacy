/*
 * Контур — аудит приватности установленных приложений.
 * Copyright (C) 2026 Kontur contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package com.kontur.privacy.domain.model

/** Запись базы рисков с человеческим названием — для перехвата ДО установки. */
data class RiskyEntry(
    val packageName: String,
    val name: String,
    val riskLevel: RiskLevel,
)
