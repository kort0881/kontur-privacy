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
package com.kontur.privacy.ui.alert

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.kontur.privacy.MainActivity
import com.kontur.privacy.core.notify.NewAppNotifier
import com.kontur.privacy.core.safe.SafePermissionAudit
import com.kontur.privacy.core.safe.SafeProfileManager
import com.kontur.privacy.domain.model.AppRiskReport
import com.kontur.privacy.domain.model.RiskLevel
import com.kontur.privacy.domain.repository.RiskRepository
import com.kontur.privacy.ui.theme.KonturBrand
import com.kontur.privacy.ui.theme.KonturBorder
import com.kontur.privacy.ui.theme.KonturTheme
import com.kontur.privacy.ui.theme.riskColor
import com.kontur.privacy.ui.theme.riskContainerColor
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.firstOrNull

/**
 * Диалоговое окно поверх всех окон: показывается сразу после установки приложения
 * с риском MEDIUM/HIGH. Падает обратно в пуш-уведомление, если риск низкий.
 */
@AndroidEntryPoint
class RiskAlertActivity : ComponentActivity() {

    @Inject
    lateinit var repository: RiskRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Жёстко вешаем окно поверх всех: TYPE_APPLICATION_OVERLAY не даёт Google Play
        // перекрыть предупреждение и забрать фокус после перерисовки своего экрана.
        if (Settings.canDrawOverlays(this)) {
            runCatching {
                window.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
                window.setLayout(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                )
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }

        val packageName = intent.getStringExtra(EXTRA_PACKAGE).orEmpty()
        val label = intent.getStringExtra(EXTRA_LABEL).orEmpty()
        val replaced = intent.getBooleanExtra(EXTRA_REPLACED, false)
        if (packageName.isEmpty()) {
            finish()
            return
        }

        setContent {
            KonturTheme {
                var report by remember { mutableStateOf<AppRiskReport?>(null) }
                LaunchedEffect(packageName) {
                    report = repository.observeReport(packageName).firstOrNull()
                }
                LaunchedEffect(report) {
                    val loaded = report
                    if (loaded != null && loaded.riskLevel == RiskLevel.LOW) {
                        NewAppNotifier.notify(this@RiskAlertActivity, packageName, loaded.appLabel, replaced)
                        finish()
                    }
                }
                RiskAlertContent(
                    report = report,
                    fallbackLabel = label,
                    packageName = packageName,
                    onDismiss = { finish() },
                    onOpenDossier = {
                        val openIntent = Intent(this@RiskAlertActivity, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            putExtra(MainActivity.EXTRA_OPEN_PACKAGE, packageName)
                        }
                        startActivity(openIntent)
                        finish()
                    },
                    onHideInSafe = {
                        val appLabel = report?.appLabel ?: label
                        when {
                            SafeProfileManager.isXiaomiDevice() -> {
                                SafeProfileManager.openXiaomiSecondSpace(this@RiskAlertActivity)
                                Toast.makeText(
                                    this@RiskAlertActivity,
                                    "Откройте Второе пространство Xiaomi, задайте пароль и установите " +
                                        "туда ${appLabel.ifEmpty { "приложение" }}.",
                                    Toast.LENGTH_LONG,
                                ).show()
                                finish()
                            }
                            SafeProfileManager.isSamsungDevice() &&
                                !SafeProfileManager.getStatus(this@RiskAlertActivity).ready -> {
                                SafeProfileManager.openSamsungSecureFolder(this@RiskAlertActivity)
                                Toast.makeText(
                                    this@RiskAlertActivity,
                                    "Откройте Защищённую папку Samsung, задайте пароль и установите " +
                                        "туда ${appLabel.ifEmpty { "приложение" }}.",
                                    Toast.LENGTH_LONG,
                                ).show()
                                finish()
                            }
                            else -> when (
                                SafeProfileManager.moveToSafe(this@RiskAlertActivity, packageName, appLabel)
                            ) {
                                SafeProfileManager.MoveOutcome.STARTED -> {
                                    Toast.makeText(
                                        this@RiskAlertActivity,
                                        "Открываем установку в Сейфе. Копию в основном телефоне можно удалить.",
                                        Toast.LENGTH_LONG,
                                    ).show()
                                    finish()
                                }
                                SafeProfileManager.MoveOutcome.ALREADY_IN_SAFE -> {
                                    SafeProfileManager.offerDeleteFromPersonal(this@RiskAlertActivity, packageName)
                                    finish()
                                }
                                else -> {
                                    if (SafeProfileManager.canOfferPrivateSpace(this@RiskAlertActivity)) {
                                        SafeProfileManager.openPrivacySettings(this@RiskAlertActivity)
                                        Toast.makeText(
                                            this@RiskAlertActivity,
                                            "Откройте «Частное пространство», задайте пароль и установите " +
                                                "приложение туда.",
                                            Toast.LENGTH_LONG,
                                        ).show()
                                    } else {
                                        Toast.makeText(
                                            this@RiskAlertActivity,
                                            "Сейф недоступен — откроем настройки разрешений",
                                            Toast.LENGTH_LONG,
                                        ).show()
                                        SafeProfileManager.openPermissionsSettings(
                                            this@RiskAlertActivity,
                                            packageName,
                                        )
                                    }
                                    finish()
                                }
                            }
                        }
                    },
                    onLimitManually = {
                        val audit = SafePermissionAudit.audit(this@RiskAlertActivity, packageName)
                        val message = audit.grantedWarning
                            ?: "Отключите лишние доступы: Контакты, Геолокация, Микрофон, Фоновая работа"
                        Toast.makeText(this@RiskAlertActivity, message, Toast.LENGTH_LONG).show()
                        SafeProfileManager.openPermissionsSettings(this@RiskAlertActivity, packageName)
                        finish()
                    },
                )
            }
        }
    }

    companion object {
        const val EXTRA_PACKAGE = "extra_package"
        const val EXTRA_LABEL = "extra_label"
        const val EXTRA_REPLACED = "extra_replaced"
    }
}

@Composable
private fun RiskAlertContent(
    report: AppRiskReport?,
    fallbackLabel: String,
    packageName: String,
    onDismiss: () -> Unit,
    onOpenDossier: () -> Unit,
    onHideInSafe: () -> Unit,
    onLimitManually: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(16.dp),
            tonalElevation = 0.dp,
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, KonturBorder, RoundedCornerShape(16.dp)),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = KonturBrand.SIGNATURE,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (report == null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        Text(
                            text = "Проверяем «${fallbackLabel.ifEmpty { packageName }}»…",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    return@Column
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AppIcon(packageName = report.packageName)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = report.appLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = report.packageName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                val badgeText = when (report.riskLevel) {
                    RiskLevel.HIGH -> "🔴 Высокий риск"
                    RiskLevel.MEDIUM -> "🟡 Средний риск"
                    RiskLevel.LOW -> "🟢 Низкий риск"
                }
                Surface(
                    color = riskContainerColor(report.riskLevel),
                    contentColor = riskColor(report.riskLevel),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.border(
                        1.dp,
                        riskColor(report.riskLevel).copy(alpha = 0.35f),
                        RoundedCornerShape(50),
                    ),
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }

                Text(
                    text = "Что насторожило:",
                    style = MaterialTheme.typography.titleSmall,
                )
                report.reasons.take(5).forEach { reason ->
                    Text(
                        text = "• $reason",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                if (report.riskLevel == RiskLevel.HIGH || report.riskLevel == RiskLevel.MEDIUM) {
                    val safeContext = LocalContext.current
                    val isXiaomi = remember { SafeProfileManager.isXiaomiDevice() }
                    val isSamsung = remember { SafeProfileManager.isSamsungDevice() }
                    val safeReady = remember(report.packageName) {
                        SafeProfileManager.getStatus(safeContext).ready
                    }
                    val oemFallback = isXiaomi || (isSamsung && !safeReady)
                    Button(
                        onClick = onHideInSafe,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Спрятать в Сейф")
                    }
                    OutlinedButton(
                        onClick = onLimitManually,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            if (safeReady && !oemFallback) "Контроль разрешений"
                            else "Ограничить здесь (Лайт-Сейф)",
                        )
                    }
                    if (oemFallback) {
                        Text(
                            text = if (isXiaomi) {
                                "На Xiaomi/HyperOS рабочий профиль заблокирован прошивкой — " +
                                    "используем «Второе пространство»."
                            } else {
                                "Рабочий профиль недоступен — используем «Защищённую папку» Samsung."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else if (!safeReady) {
                        Text(
                            text = if (SafeProfileManager.canOfferPrivateSpace(safeContext)) {
                                "Рабочий профиль недоступен — откроем «Частное пространство» Android 15."
                            } else {
                                "Рабочий профиль недоступен — ограничим права вручную."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onOpenDossier,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Открыть досье")
                    }
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Понятно")
                    }
                }
            }
        }
    }
}

@Composable
internal fun AppIcon(packageName: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap = remember(packageName) {
        runCatching {
            context.packageManager.getApplicationIcon(packageName)
                .toBitmap(96, 96)
                .asImageBitmap()
        }.getOrNull()
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            modifier = modifier.size(44.dp),
        )
    } else {
        Box(modifier = modifier.size(44.dp))
    }
}
