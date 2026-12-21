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
package com.kontur.privacy.ui.dossier

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kontur.privacy.core.safe.SafePermissionAudit
import com.kontur.privacy.core.safe.SafeProfileManager
import com.kontur.privacy.domain.model.RiskLevel
import com.kontur.privacy.ui.theme.KonturBrand
import com.kontur.privacy.ui.theme.KonturBorder
import com.kontur.privacy.ui.theme.riskColor
import com.kontur.privacy.ui.theme.riskContainerColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DossierScreen(
    onBack: () -> Unit,
    viewModel: DossierViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Досье приложения")
                        Text(
                            text = KonturBrand.SIGNATURE,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
            )
        },
    ) { padding ->
        val report = state.report
        when {
            state.isLoading -> Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }

            report == null -> Box(
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Приложение не найдено на устройстве.",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }

            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = report.appLabel,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = report.packageName + (report.versionName?.let { " · v$it" } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    RiskBadge(level = report.riskLevel)
                }

                SectionCard(title = "Почему так") {
                    report.reasons.forEach { reason ->
                        Text(
                            text = "• $reason",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(vertical = 3.dp),
                        )
                    }
                    if (!report.hasVerdictInDatabase) {
                        Text(
                            text = "Записи в базе вердиктов нет — оценка сделана по разрешениям.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }

                TrackersSection(state = state)

                SectionCard(title = "Что делать") {
                    Text(text = report.recommendation, style = MaterialTheme.typography.bodyMedium)
                }

                var safeStatus by remember {
                    mutableStateOf(SafeProfileManager.getStatus(context))
                }
                var liteMode by remember { mutableStateOf(SafeProfileManager.isLiteMode(context)) }
                var permissionAudit by remember {
                    mutableStateOf(SafePermissionAudit.audit(context, report.packageName))
                }
                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner, report.packageName) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            safeStatus = SafeProfileManager.getStatus(context)
                            liteMode = SafeProfileManager.isLiteMode(context)
                            permissionAudit = SafePermissionAudit.audit(context, report.packageName)
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                val isXiaomi = remember { SafeProfileManager.isXiaomiDevice() }
                val isSamsung = remember { SafeProfileManager.isSamsungDevice() }
                val safeReady = safeStatus.ready
                var showDeleteOffer by remember { mutableStateOf(false) }
                var showLiteSafe by remember { mutableStateOf(false) }
                var showOemOptions by remember { mutableStateOf(false) }
                var safeMessage by remember { mutableStateOf<String?>(null) }

                // На Xiaomi мастер рабочего профиля сломан прошивкой — никогда его не предлагаем.
                if (safeReady && !liteMode && !safeStatus.provisionFailed && !isXiaomi) {
                    Button(
                        onClick = {
                            when (SafeProfileManager.moveToSafe(context, report.packageName, report.appLabel)) {
                                SafeProfileManager.MoveOutcome.STARTED -> showDeleteOffer = true
                                SafeProfileManager.MoveOutcome.ALREADY_IN_SAFE -> {
                                    showDeleteOffer = true
                                    safeMessage = "Приложение уже в Сейфе"
                                }
                                SafeProfileManager.MoveOutcome.NOT_READY ->
                                    safeMessage = "Сейф недоступен на этом устройстве"
                                SafeProfileManager.MoveOutcome.FAILED ->
                                    safeMessage = "Не удалось открыть установку в Сейфе"
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Спрятать в Сейф")
                    }
                    safeMessage?.let { text ->
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else if (isXiaomi || isSamsung) {
                    Button(
                        onClick = { showOemOptions = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Спрятать в Сейф")
                    }
                    Text(
                        text = if (isXiaomi) {
                            "На Xiaomi/HyperOS рабочий профиль заблокирован прошивкой — " +
                                "предложим «Второе пространство» или «Лайт-Сейф»."
                        } else {
                            "Рабочий профиль недоступен — предложим «Защищённую папку» Samsung " +
                                "или «Лайт-Сейф»."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Button(
                        onClick = { showLiteSafe = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Изолировать права (Лайт-Сейф)")
                    }
                    if (safeStatus.provisionFailed) {
                        Text(
                            text = "Рабочий профиль не создан: похоже, прошивка его блокирует. " +
                                "Можно ограничить права вручную или открыть «Частное пространство».",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (showOemOptions) {
                    AlertDialog(
                        onDismissRequest = { showOemOptions = false },
                        title = {
                            Text(
                                if (isXiaomi) "Как перенести ${report.appLabel} во Второе пространство"
                                else "Спрятать в Сейф",
                            )
                        },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = if (isXiaomi) {
                                        SafeProfileManager.xiaomiTransferSteps(report.appLabel)
                                    } else {
                                        SafeProfileManager.SAMSUNG_SECURE_FOLDER_STEPS
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Button(
                                    onClick = {
                                        if (isXiaomi) {
                                            // Диалог оставляем открытым: после возврата из
                                            // Второго пространства пользователь сразу увидит шаг 3.
                                            SafeProfileManager.openXiaomiSecondSpace(context)
                                        } else {
                                            showOemOptions = false
                                            SafeProfileManager.openSamsungSecureFolder(context)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        if (isXiaomi) "Открыть Второе пространство"
                                        else "Открыть Защищённую папку",
                                    )
                                }
                                if (isXiaomi) {
                                    OutlinedButton(
                                        onClick = {
                                            showOemOptions = false
                                            SafeProfileManager.offerDeleteFromPersonal(
                                                context,
                                                report.packageName,
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text("Удалить с основного телефона")
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        showOemOptions = false
                                        showLiteSafe = true
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("Ограничить здесь (Лайт-Сейф)")
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { showOemOptions = false }) { Text("Закрыть") }
                        },
                    )
                }

                if (showLiteSafe) {
                    AlertDialog(
                        onDismissRequest = { showLiteSafe = false },
                        title = { Text("Изолировать права (Лайт-Сейф)") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                permissionAudit.grantedWarning?.let { warning ->
                                    Text(
                                        text = warning,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                                Text(
                                    text = "Чек-лист для ${report.appLabel}. Откройте карточку " +
                                        "приложения в настройках и выключите лишние тумблеры:",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                permissionAudit.items.forEach { item ->
                                    val mark = if (item.granted) "●" else "○"
                                    Text(
                                        text = "$mark ${item.advice}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (item.granted) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                                Text(
                                    text = "Ещё: «Ограничить фоновую активность» / запрет автозапуска.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (SafeProfileManager.canOfferPrivateSpace(context)) {
                                    Text(
                                        text = SafeProfileManager.PRIVATE_SPACE_INSTRUCTION,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    TextButton(onClick = {
                                        showLiteSafe = false
                                        SafeProfileManager.openPrivacySettings(context)
                                    }) { Text("Открыть «Частное пространство»") }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                showLiteSafe = false
                                viewModel.openSystemSettings(context)
                            }) { Text("Перейти и выключить") }
                        },
                        dismissButton = {
                            TextButton(onClick = { showLiteSafe = false }) { Text("Позже") }
                        },
                    )
                }

                if (showDeleteOffer) {
                    AlertDialog(
                        onDismissRequest = { showDeleteOffer = false },
                        title = { Text("Удалить копию из основного телефона?") },
                        text = {
                            Text(
                                "Приложение установлено в Сейф. Чтобы оно не осталось и в основном " +
                                    "профиле, удалите лишнюю копию — данные в Сейфе сохранятся.",
                            )
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                showDeleteOffer = false
                                SafeProfileManager.offerDeleteFromPersonal(context, report.packageName)
                            }) { Text("Удалить копию") }
                        },
                        dismissButton = {
                            TextButton(onClick = { showDeleteOffer = false }) { Text("Оставить") }
                        },
                    )
                }

                Button(
                    onClick = { viewModel.openSystemSettings(context) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Открыть настройки разрешений")
                }

                Spacer(modifier = Modifier.padding(bottom = 8.dp))
            }
        }
    }
}

@Composable
private fun TrackersSection(state: DossierUiState) {
    when {
        state.trackersLoading -> SectionCard(title = "Обнаруженные трекеры") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.padding(4.dp))
                Text(
                    text = "Ищем трекеры в приложении…",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        state.trackers.isNotEmpty() -> SectionCard(title = "Обнаруженные трекеры: ${state.trackers.size}") {
            Text(
                text = "В приложение вшиты сторонние библиотеки, которые собирают данные о вас:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            state.trackers.forEachIndexed { index, tracker ->
                if (index > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                Text(
                    text = TrackerHumanizer.displayName(tracker),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = TrackerHumanizer.plainExplanation(tracker),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        state.trackersNotFound -> SectionCard(title = "Обнаруженные трекеры") {
            Text(
                text = "Трекеры не обнаружены: в приложении не нашлось известных библиотек аналитики и рекламы.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        else -> Unit
    }
}

@Composable
private fun RiskBadge(level: RiskLevel) {
    val label = when (level) {
        RiskLevel.HIGH -> "Высокий риск"
        RiskLevel.MEDIUM -> "Средний риск"
        RiskLevel.LOW -> "Низкий риск"
    }
    Surface(
        color = riskContainerColor(level),
        contentColor = riskColor(level),
        shape = RoundedCornerShape(50),
        modifier = Modifier.border(
            1.dp,
            riskColor(level).copy(alpha = 0.35f),
            RoundedCornerShape(50),
        ),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, KonturBorder, RoundedCornerShape(16.dp)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            content()
        }
    }
}
