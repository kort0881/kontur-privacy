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
package com.kontur.privacy

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.rememberNavController
import com.kontur.privacy.core.notify.OnboardingPrefs
import com.kontur.privacy.core.notify.ProtectionPrefs
import com.kontur.privacy.ui.navigation.KonturNavHost
import com.kontur.privacy.ui.onboarding.OnboardingScreen
import com.kontur.privacy.ui.navigation.Routes
import com.kontur.privacy.ui.theme.KonturTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KonturTheme {
                val context = LocalContext.current
                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission(),
                ) { /* отказ не мешает работе приложения */ }

                val openPackage = intent?.getStringExtra(EXTRA_OPEN_PACKAGE)
                var onboardingDone by remember {
                    mutableStateOf(OnboardingPrefs.isDone(context) || openPackage != null)
                }
                var showOverlayDialog by remember {
                    mutableStateOf(
                        OnboardingPrefs.isDone(context) &&
                            !Settings.canDrawOverlays(context),
                    )
                }

                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                        android.content.pm.PackageManager.PERMISSION_GRANTED
                    ) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    if (ProtectionPrefs.isEnabled(this@MainActivity)) {
                        ProtectionPrefs.syncMonitor(this@MainActivity)
                    }
                }

                if (!onboardingDone) {
                    OnboardingScreen(
                        onFinish = {
                            onboardingDone = true
                            if (ProtectionPrefs.isEnabled(this@MainActivity)) {
                                ProtectionPrefs.syncMonitor(this@MainActivity)
                            }
                        },
                        onRequestNotifications = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                                android.content.pm.PackageManager.PERMISSION_GRANTED
                            ) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                    )
                    return@KonturTheme
                }

                if (showOverlayDialog) {
                    AlertDialog(
                        onDismissRequest = { showOverlayDialog = false },
                        title = { Text("Показ предупреждений поверх окон") },
                        text = {
                            Text(
                                "Разрешите показ поверх других окон, чтобы предупреждения о рисках " +
                                    "появлялись сразу при установке программ.",
                            )
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                showOverlayDialog = false
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}"),
                                )
                                runCatching { context.startActivity(intent) }
                            }) { Text("Разрешить") }
                        },
                        dismissButton = {
                            TextButton(onClick = { showOverlayDialog = false }) { Text("Позже") }
                        },
                    )
                }

                KonturNavHost(
                    navController = rememberNavController(),
                    startDestination = if (openPackage != null) Routes.dossier(openPackage) else Routes.RADAR,
                )
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_PACKAGE = "extra_open_package"
    }
}
