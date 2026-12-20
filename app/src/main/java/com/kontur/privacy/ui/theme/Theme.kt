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

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.kontur.privacy.domain.model.RiskLevel

private val LightColors = lightColorScheme(
    primary = KonturAccent,
    onPrimary = Color(0xFF04212E),
    background = Color(0xFFF4F7FB),
    onBackground = Color(0xFF0B0F17),
    surface = Color.White,
    onSurface = Color(0xFF0B0F17),
    surfaceVariant = Color(0xFFE8EEF6),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    error = RiskHigh,
)

private val DarkColors = darkColorScheme(
    primary = KonturAccent,
    onPrimary = Color(0xFF04212E),
    primaryContainer = Color(0xFF0E3A4F),
    onPrimaryContainer = KonturAccentBright,
    background = KonturBackground,
    onBackground = KonturText,
    surface = KonturSurface,
    onSurface = KonturText,
    surfaceVariant = KonturSurfaceVariant,
    onSurfaceVariant = KonturTextMuted,
    surfaceContainer = KonturSurface,
    surfaceContainerHigh = KonturSurfaceVariant,
    outline = KonturBorder,
    outlineVariant = KonturBorder,
    error = RiskHigh,
    onError = Color.White,
)

/** Тёмная тема DOSTUPNETY включена по умолчанию. */
@Composable
fun KonturTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = KonturTypography,
        content = content,
    )
}

fun riskColor(level: RiskLevel): Color = when (level) {
    RiskLevel.HIGH -> RiskHigh
    RiskLevel.MEDIUM -> RiskMedium
    RiskLevel.LOW -> RiskLow
}

/** Полупрозрачная подложка под цвет риска (alpha = 0.14f). */
fun riskContainerColor(level: RiskLevel): Color =
    riskColor(level).copy(alpha = RISK_CONTAINER_ALPHA)
