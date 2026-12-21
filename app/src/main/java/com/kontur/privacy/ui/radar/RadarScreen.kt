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
package com.kontur.privacy.ui.radar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.content.Intent
import android.provider.Settings
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kontur.privacy.core.notify.ProtectionPrefs
import com.kontur.privacy.core.safe.SafeProfileManager
import com.kontur.privacy.domain.model.AppRiskReport
import com.kontur.privacy.ui.alert.AppIcon
import com.kontur.privacy.ui.theme.KonturBrand
import com.kontur.privacy.ui.theme.KonturBorder
import com.kontur.privacy.ui.theme.riskColor

/** Свежая установка: считаем NEW в течение недели. */
private const val NEW_APP_WINDOW_MS = 7L * 24 * 60 * 60 * 1000

/** Сколько карточек в группе видно по умолчанию (один ряд сетки из 2 колонок). */
private const val PREVIEW_COUNT = 2

private const val GROUP_HIGH = "high"
private const val GROUP_MEDIUM = "medium"
private const val GROUP_LOW = "low"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadarScreen(
    onAppClick: (String) -> Unit,
    viewModel: RadarViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showAbout by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Светофор")
                        Text(
                            text = KonturBrand.SIGNATURE,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showAbout = true }) {
                        Icon(Icons.Default.Info, contentDescription = "О приложении")
                    }
                    IconButton(onClick = viewModel::refresh) {
                        Icon(Icons.Default.Refresh, contentDescription = "Обновить базу вердиктов")
                    }
                },
            )
        },
    ) { padding ->
        when {
            state.isLoading -> Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }

            state.error != null -> Box(
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Ошибка: ${state.error}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            else -> {
                var expandedGroups by remember { mutableStateOf(setOf<String>()) }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(key = "monitor_toggle", span = { GridItemSpan(maxLineSpan) }) { MonitorToggle() }
                    item(key = "preinstall_toggle", span = { GridItemSpan(maxLineSpan) }) { PreInstallToggle() }
                    item(key = "safe_block", span = { GridItemSpan(maxLineSpan) }) { SafeBlock() }
                    if (state.total == 0) {
                        item(key = "empty", span = { GridItemSpan(maxLineSpan) }) { EmptyState() }
                    }
                    riskSection(
                        groupKey = GROUP_HIGH,
                        title = "🔴 Высокий риск",
                        reports = state.highRisk,
                        onAppClick = onAppClick,
                        expanded = GROUP_HIGH in expandedGroups,
                        onToggle = {
                            expandedGroups = if (GROUP_HIGH in expandedGroups) {
                                expandedGroups - GROUP_HIGH
                            } else {
                                expandedGroups + GROUP_HIGH
                            }
                        },
                    )
                    riskSection(
                        groupKey = GROUP_MEDIUM,
                        title = "🟡 Средний риск",
                        reports = state.mediumRisk,
                        onAppClick = onAppClick,
                        expanded = GROUP_MEDIUM in expandedGroups,
                        onToggle = {
                            expandedGroups = if (GROUP_MEDIUM in expandedGroups) {
                                expandedGroups - GROUP_MEDIUM
                            } else {
                                expandedGroups + GROUP_MEDIUM
                            }
                        },
                    )
                    riskSection(
                        groupKey = GROUP_LOW,
                        title = "🟢 Безопасные",
                        reports = state.lowRisk,
                        onAppClick = onAppClick,
                        expanded = GROUP_LOW in expandedGroups,
                        onToggle = {
                            expandedGroups = if (GROUP_LOW in expandedGroups) {
                                expandedGroups - GROUP_LOW
                            } else {
                                expandedGroups + GROUP_LOW
                            }
                        },
                    )
                }
            }
        }
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text("О приложении") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = KonturBrand.SIGNATURE,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Контур — аудит приватности установленных приложений. " +
                            "Показывает, что приложение знает о вас, и помогает изолировать опасное.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = "Версия 1.0.0",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Политика конфиденциальности",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Приложение работает полностью локально на устройстве. " +
                            "Списки установленных программ, текст экранов из службы доступности " +
                            "и любые персональные данные не отправляются на серверы разработчика " +
                            "и никуда не передаются.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = "Сетевые запросы используются исключительно для загрузки публичного " +
                            "справочника database.json и (при наличии токена) проверки трекеров " +
                            "через API Exodus Privacy.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = "Дисклеймер",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Оценки рисков носят информационно-справочный характер и основаны " +
                            "на публичных реестрах и анализе запрашиваемых разрешений ОС. " +
                            "Они не являются юридическим заключением или аудитом безопасности " +
                            "и не заменяют решения самого пользователя.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = "Лицензия: GNU GPLv3. Исходный код открыт: github.com/kort0881.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = "Сайт: ${KonturBrand.WEBSITE}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(KonturBrand.WEBSITE)),
                                )
                            }
                        },
                    )
                    Text(
                        text = "Telegram: ${KonturBrand.TELEGRAM_HANDLE}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(KonturBrand.TELEGRAM_URL)),
                                )
                            }
                        },
                    )
                    Text(
                        text = "© 2026 Kontur contributors · GPLv3",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showAbout = false }) { Text("Закрыть") }
            },
        )
    }
}

private fun androidx.compose.foundation.lazy.grid.LazyGridScope.riskSection(
    groupKey: String,
    title: String,
    reports: List<AppRiskReport>,
    onAppClick: (String) -> Unit,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    if (reports.isEmpty()) return
    item(key = "header_$groupKey", span = { GridItemSpan(maxLineSpan) }) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "$title (${reports.size})",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            if (reports.size > PREVIEW_COUNT) {
                TextButton(onClick = onToggle) {
                    Text(
                        text = if (expanded) "Свернуть ▴" else "Показать все (${reports.size}) ▾",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
    val visible = if (expanded) reports else reports.take(PREVIEW_COUNT)
    items(items = visible, key = { it.packageName }) { report ->
        AppCard(report = report, onClick = { onAppClick(report.packageName) })
    }
}

@Composable
private fun AppCard(report: AppRiskReport, onClick: () -> Unit) {
    val isNew = System.currentTimeMillis() - report.installedAt in 0..NEW_APP_WINDOW_MS
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, KonturBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                AppIcon(packageName = report.packageName, modifier = Modifier.size(48.dp))
                Row(
                    modifier = Modifier.align(Alignment.TopEnd),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isNew) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = "NEW",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .background(riskColor(report.riskLevel), CircleShape),
                    )
                }
            }
            Text(
                text = report.appLabel,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val firstReason = report.reasons.firstOrNull()
            if (!firstReason.isNullOrBlank()) {
                Text(
                    text = firstReason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun MonitorToggle() {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(ProtectionPrefs.isEnabled(context)) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = "Защита от слежки", style = MaterialTheme.typography.bodyLarge)
            Text(
                text = "Контур: защита от слежки активна — уведомление при установке",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = enabled,
            onCheckedChange = { value ->
                enabled = value
                ProtectionPrefs.setEnabled(context, value)
            },
        )
    }
}

@Composable
private fun PreInstallToggle() {
    val context = LocalContext.current
    var active by remember { mutableStateOf(ProtectionPrefs.isPreInstallActive(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                active = ProtectionPrefs.isPreInstallActive(context)
                ProtectionPrefs.syncMonitor(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = "Предупреждать ДО установки", style = MaterialTheme.typography.bodyLarge)
            Text(
                text = "Если приложение с риском есть в базе, Контур покажет предупреждение " +
                    "прямо на экране магазина или установщика. Для этого включите службу " +
                    "«Контур» в разделе «Специальные возможности».",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = active,
            onCheckedChange = { value ->
                ProtectionPrefs.setPreInstallEnabled(context, value)
                active = ProtectionPrefs.isPreInstallActive(context)
                if (value) {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    }
                }
            },
        )
    }
}

@Composable
private fun SafeBlock() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var status by remember { mutableStateOf(SafeProfileManager.getStatus(context)) }
    var apps by remember { mutableStateOf(SafeProfileManager.listSafeApps(context)) }
    var liteMode by remember { mutableStateOf(SafeProfileManager.isLiteMode(context)) }
    var showProvisionHint by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                status = SafeProfileManager.getStatus(context)
                apps = SafeProfileManager.listSafeApps(context)
                liteMode = SafeProfileManager.isLiteMode(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, KonturBorder, RoundedCornerShape(16.dp)),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = if (apps.isEmpty()) "🔒 Мой Сейф" else "🔒 Мой Сейф (${apps.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            val isXiaomi = remember { SafeProfileManager.isXiaomiDevice() }
            val isSamsung = remember { SafeProfileManager.isSamsungDevice() }
            when {
                // Xiaomi / Redmi / POCO: мастер рабочего профиля сломан прошивкой —
                // никогда не ведём пользователя в тупик.
                isXiaomi -> {
                    Text(
                        text = "На Xiaomi/HyperOS рабочий профиль заблокирован прошивкой. " +
                            "Используйте «Второе пространство» или «Лайт-Сейф».",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = SafeProfileManager.XIAOMI_SECOND_SPACE_STEPS,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            SafeProfileManager.openXiaomiSecondSpace(context)
                        }) { Text("Открыть Второе пространство Xiaomi") }
                    }
                    OutlinedButton(onClick = {
                        SafeProfileManager.setLiteMode(context, true)
                        liteMode = true
                        message = "Лайт-Сейф включён: откройте приложение в Светофоре → Досье " +
                            "→ «Изолировать права»."
                    }) { Text("Ограничить здесь (Лайт-Сейф)") }
                    if (liteMode) {
                        Text(
                            text = "Режим «Лайт-Сейф» включён: в досье приложений появится " +
                                "чек-лист выданных прав.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(onClick = {
                            SafeProfileManager.setLiteMode(context, false)
                            liteMode = false
                        }) { Text("Выключить режим") }
                    }
                }

                // Samsung: если рабочий профиль недоступен — «Защищённая папка».
                isSamsung && !status.ready -> {
                    Text(
                        text = SafeProfileManager.SAMSUNG_SECURE_FOLDER_STEPS,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(onClick = {
                        SafeProfileManager.openSamsungSecureFolder(context)
                    }) { Text("Открыть Защищённую папку") }
                    OutlinedButton(onClick = {
                        SafeProfileManager.setLiteMode(context, true)
                        liteMode = true
                    }) { Text("Ограничить здесь (Лайт-Сейф)") }
                    if (liteMode) {
                        Text(
                            text = "Режим «Лайт-Сейф» включён: в досье приложений появится " +
                                "чек-лист выданных прав.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                !status.supported -> Text(
                    text = "Рабочий профиль на этом устройстве не поддерживается. " +
                        "Для рискованных приложений используйте «Лайт-Сейф» в досье.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                !status.hasManagedProfile -> {
                    if (liteMode) {
                        Text(
                            text = "Включён режим «Контроль разрешений»: изолировать приложения " +
                                "в рабочий профиль прошивка не даёт. Открывайте досье и отключайте " +
                                "лишние права (Контакты, Геолокация, Микрофон, Фоновая работа).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(onClick = {
                            SafeProfileManager.setLiteMode(context, false)
                            liteMode = false
                        }) { Text("Выключить режим") }
                    } else if (status.provisionFailed) {
                        Text(
                            text = "Создать Сейф не удалось: похоже, прошивка не разрешает рабочий профиль. " +
                                SafeProfileManager.XIAOMI_BLOCK_NOTE +
                                " Можно включить «Контроль разрешений» — досье приложений откроет настройки " +
                                "прав с чек-листом, что выключить.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                SafeProfileManager.setLiteMode(context, true)
                                liteMode = true
                            }) { Text("Контроль разрешений") }
                            OutlinedButton(onClick = { showProvisionHint = true }) { Text("Попробовать снова") }
                        }
                        if (SafeProfileManager.canOfferPrivateSpace(context)) {
                            HorizontalDivider()
                            Text(
                                text = "Встроенное «Частное пространство» Android 15+: " +
                                    SafeProfileManager.PRIVATE_SPACE_INSTRUCTION,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedButton(onClick = {
                                SafeProfileManager.openPrivacySettings(context)
                            }) { Text("Открыть «Частное пространство»") }
                        }
                    } else {
                        Text(
                            text = "Отдельный рабочий профиль изолирует подозрительные приложения: " +
                                "у них нет доступа к вашим данным, а в фоне их можно усыпить совсем.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(onClick = { showProvisionHint = true }) {
                            Text("Создать Сейф")
                        }
                    }
                }

                !status.ready -> Text(
                    text = status.reason ?: "Рабочий профиль недоступен",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                else -> {
                    if (apps.isEmpty()) {
                        Text(
                            text = "Пока пусто. Откройте досье приложения и нажмите «Спрятать в Сейф».",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        apps.take(8).forEach { app ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (app.suspended) {
                                    Text(
                                        text = "усыплено",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        Button(
                            onClick = {
                                if (!SafeProfileManager.suspendAll(context)) {
                                    message = "Не удалось запустить усыпление"
                                }
                            },
                        ) {
                            Text("Усыпить все")
                        }
                    }
                }
            }
            message?.let { text ->
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }

    if (showProvisionHint) {
        AlertDialog(
            onDismissRequest = { showProvisionHint = false },
            title = { Text("Перед созданием Сейфа") },
            text = {
                Text(
                    "Если система выдаст ошибку при создании Сейфа:\n" +
                        "1) Проверьте, не создана ли уже на телефоне «Защищённая папка» (Samsung);\n" +
                        "2) На некоторых прошивках перед созданием профиля нужно временно выйти " +
                        "из Google-аккаунта в настройках телефона (после создания можно войти обратно).\n" +
                        "Если мастер всё равно не откроется — используйте «Частное пространство» " +
                        "(Android 15+) или «Лайт-Сейф».",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showProvisionHint = false
                    if (!SafeProfileManager.provision(context)) {
                        message = "Не удалось открыть мастер создания профиля"
                    }
                }) { Text("Запустить мастер") }
            },
            dismissButton = {
                TextButton(onClick = { showProvisionHint = false }) { Text("Отмена") }
            },
        )
    }
}

@Composable
private fun EmptyState() {
    Text(
        text = "Приложений не найдено",
        modifier = Modifier.fillMaxWidth().padding(32.dp),
        style = MaterialTheme.typography.bodyLarge,
    )
}
