/*
 * Контур — аудит приватности установленных приложений.
 * Copyright (C) 2026 Kontur contributors
 * Design code: DOSTUPNETY (https://dostupnety.website, @kibersosnew)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package com.kontur.privacy.ui.onboarding

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.kontur.privacy.core.notify.OnboardingPrefs
import com.kontur.privacy.core.notify.ProtectionPrefs
import com.kontur.privacy.ui.theme.KonturAccent
import com.kontur.privacy.ui.theme.KonturBackground
import com.kontur.privacy.ui.theme.KonturBorder
import com.kontur.privacy.ui.theme.KonturSurface
import com.kontur.privacy.ui.theme.KonturText
import com.kontur.privacy.ui.theme.KonturTextMuted

/**
 * Короткий онбординг при первом запуске: 3 экрана без технического жаргона.
 * На третьем экране одна кнопка последовательно открывает два системных разрешения:
 * показ поверх других окон и защиту до установки (служба доступности).
 */
@Composable
fun OnboardingScreen(
    onFinish: () -> Unit,
    onRequestNotifications: () -> Unit = {},
) {
    val context = LocalContext.current
    var step by rememberSaveable { mutableStateOf(0) }
    var requestedPermission by rememberSaveable { mutableStateOf(false) }
    var openedAccessibility by rememberSaveable { mutableStateOf(false) }

    fun openOverlaySettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}"),
        )
        runCatching { context.startActivity(intent) }
    }

    fun openAccessibilitySettings() {
        ProtectionPrefs.setPreInstallEnabled(context, true)
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        runCatching { context.startActivity(intent) }
    }

    fun finishOnboarding() {
        OnboardingPrefs.markDone(context)
        onFinish()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, step, requestedPermission) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && step == LAST_STEP && requestedPermission) {
                val overlayOk = Settings.canDrawOverlays(context)
                val accessibilityOk = ProtectionPrefs.isPreInstallServiceEnabled(context)
                if (overlayOk && !accessibilityOk && !openedAccessibility) {
                    openedAccessibility = true
                    openAccessibilitySettings()
                } else if (overlayOk && accessibilityOk) {
                    ProtectionPrefs.setPreInstallEnabled(context, true)
                    finishOnboarding()
                } else if (overlayOk) {
                    // Пользователь вернулся из настроек доступности: служба всё ещё выключена.
                    requestedPermission = false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = KonturBackground) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 32.dp),
        ) {
            Text(
                text = "КОНТУР • DOSTUPNETY",
                style = MaterialTheme.typography.labelMedium,
                color = KonturAccent,
            )
            Spacer(Modifier.height(24.dp))

            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                when (step) {
                    0 -> OnboardingPage(
                        title = "Спокойствие за свои данные",
                        body = "Контур смотрит, какие приложения стоят на телефоне, " +
                            "и показывает, какие из них слишком много о вас знают: " +
                            "читают переписки, слушают микрофон, следят за перемещениями.\n\n" +
                            "Без регистрации, без рекламы и без сбора ваших данных.",
                    )
                    1 -> OnboardingPage(
                        title = "Как это работает",
                        body = "Когда вы ставите или обновляете приложение, Контур сразу " +
                            "предупреждает, если оно рискованное, и объясняет простыми " +
                            "словами, почему.\n\n" +
                            "Все проверки идут прямо на телефоне. Ваши данные никуда " +
                            "не отправляются.",
                    )
                    else -> OnboardingPage(
                        title = "Одно нажатие — и всё готово",
                        body = "Чтобы Контур работал в полную силу, нужно два разрешения:\n\n" +
                            "1. Показывать подсказку поверх других окон — иначе " +
                            "предупреждение не появится в момент установки.\n" +
                            "2. Защита до установки — Контур заглянет на экран установщика " +
                            "и остановит вас до того, как рискованное приложение встанет " +
                            "на телефон.\n\n" +
                            "Нажмите кнопку ниже: телефон сам откроет нужные экраны — " +
                            "просто включайте переключатели.",
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(TOTAL_STEPS) { index ->
                    Box(
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(if (index == step) 10.dp else 7.dp)
                            .background(
                                color = if (index == step) KonturAccent else KonturBorder,
                                shape = CircleShape,
                            ),
                    )
                }
            }
            Spacer(Modifier.height(20.dp))

            if (step < LAST_STEP) {
                val isFirst = step == 0
                Button(
                    onClick = {
                        if (isFirst) onRequestNotifications()
                        step += 1
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Text(if (isFirst) "Понятно, дальше" else "Дальше")
                }
                if (!isFirst) {
                    TextButton(
                        onClick = { step -= 1 },
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) { Text("Назад") }
                }
            } else {
                Button(
                    onClick = {
                        requestedPermission = true
                        openedAccessibility = false
                        if (!Settings.canDrawOverlays(context)) {
                            openOverlaySettings()
                        } else if (!ProtectionPrefs.isPreInstallServiceEnabled(context)) {
                            openedAccessibility = true
                            openAccessibilitySettings()
                        } else {
                            ProtectionPrefs.setPreInstallEnabled(context, true)
                            finishOnboarding()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Text("Включить защиту")
                }
                TextButton(
                    onClick = { finishOnboarding() },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) { Text("Настроить позже") }
            }
        }
    }
}

@Composable
private fun OnboardingPage(title: String, body: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, KonturBorder, RoundedCornerShape(20.dp))
            .background(KonturSurface, RoundedCornerShape(20.dp))
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = KonturText,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyLarge,
            color = KonturTextMuted,
            lineHeight = MaterialTheme.typography.bodyLarge.lineHeight * 1.15f,
        )
    }
}

private const val TOTAL_STEPS = 3
private const val LAST_STEP = TOTAL_STEPS - 1
