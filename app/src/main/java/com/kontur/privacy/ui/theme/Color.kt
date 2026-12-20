/*
 * Контур — аудит приватности установленных приложений.
 * Copyright (C) 2026 Kontur contributors
 * Design code: DOSTUPNETY (https://dostupnety.website, @kibersosnew)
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
package com.kontur.privacy.ui.theme

import androidx.compose.ui.graphics.Color

// Фирменная тёмная палитра DOSTUPNETY.
val KonturBackground = Color(0xFF0B0F17)
val KonturSurface = Color(0xFF131A26)
val KonturSurfaceVariant = Color(0xFF1B2433)
val KonturBorder = Color(0xFF1E293B)
val KonturAccent = Color(0xFF38BDF8)
val KonturAccentBright = Color(0xFF00E5FF)
val KonturText = Color(0xFFE6EDF7)
val KonturTextMuted = Color(0xFF94A3B8)

// Светофор рисков: спокойные цвета, подложки — alpha = 0.14f.
val RiskHigh = Color(0xFFFF4D6D)
val RiskMedium = Color(0xFFFFB703)
val RiskLow = Color(0xFF10B981)

// Совместимые имена из ранних версий.
val GreenPrimary = RiskLow
val GreenDark = RiskLow
val Amber = RiskMedium
val Red = RiskHigh
val NeutralSurface = KonturBackground

const val RISK_CONTAINER_ALPHA = 0.14f
