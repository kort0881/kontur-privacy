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
package com.kontur.privacy.core.safe

import android.app.Activity
import android.app.PendingIntent
import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageInstaller
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.util.Log
import android.widget.Toast
import java.io.File

/**
 * Выполняется внутри рабочего профиля «Сейф» (запускается через CrossProfileApps).
 * Умеет ставить APK из основного профиля в Сейф и усыплять/будить приложения Сейфа.
 */
class SafeInstallActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        when (intent?.action) {
            ACTION_INSTALL -> handleInstall(intent?.getStringExtra(EXTRA_PACKAGE).orEmpty())
            ACTION_SUSPEND_ALL -> handleSuspend(true)
            ACTION_UNSUSPEND_ALL -> handleSuspend(false)
            else -> finish()
        }
    }

    private fun handleInstall(packageName: String) {
        if (packageName.isEmpty()) {
            finish()
            return
        }
        val app = applicationContext
        Thread {
            try {
                val otherUser = otherProfileUser(app)
                if (otherUser == null) {
                    toast("Нет второго профиля для установки")
                    return@Thread
                }
                val la = app.getSystemService(LauncherApps::class.java)
                val info = la.getApplicationInfo(packageName, 0, otherUser)
                val source = File(info.sourceDir)
                if (!source.canRead()) {
                    toast("Не удалось прочитать APK приложения")
                    return@Thread
                }
                val tmp = File(cacheDir, "safe_install.apk")
                source.inputStream().use { input ->
                    tmp.outputStream().use { output -> input.copyTo(output) }
                }
                val installer = app.packageManager.packageInstaller
                val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
                val sessionId = installer.createSession(params)
                installer.openSession(sessionId).use { session ->
                    session.openWrite("base.apk", 0, tmp.length()).use { out ->
                        tmp.inputStream().use { it.copyTo(out) }
                        session.fsync(out)
                    }
                    val callback = Intent(app, SafeInstallReceiver::class.java).apply {
                        putExtra(EXTRA_PACKAGE, packageName)
                        putExtra(EXTRA_ACTION, ACTION_INSTALL)
                    }
                    val pending = PendingIntent.getBroadcast(
                        app,
                        sessionId,
                        callback,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                    )
                    session.commit(pending.intentSender)
                }
                tmp.delete()
                runOnUiThread { toast("Подтвердите установку в окне установщика рабочего профиля") }
            } catch (t: Throwable) {
                Log.w(TAG, "install into safe failed", t)
                runOnUiThread { toast("Установка в Сейф не удалась: ${t.message ?: "ошибка"}") }
            } finally {
                runOnUiThread { finish() }
            }
        }.start()
    }

    private fun handleSuspend(suspend: Boolean) {
        val app = applicationContext
        Thread {
            try {
                ensureCrossProfileAllowed(app)
                val dpm = app.getSystemService(DevicePolicyManager::class.java)
                val admin = ComponentName(app, SafeAdminReceiver::class.java)
                val la = app.getSystemService(LauncherApps::class.java)
                val myUser = Process.myUserHandle()
                val packages = la.getActivityList(null, myUser)
                    .mapNotNull { it.applicationInfo?.packageName }
                    .filter { it != app.packageName }
                    .distinct()
                    .toTypedArray()
                if (packages.isEmpty()) {
                    runOnUiThread { toast("В Сейфе пока нет приложений") }
                    return@Thread
                }
                dpm.setPackagesSuspended(admin, packages, suspend)
                runOnUiThread {
                    toast(if (suspend) "Приложения в Сейфе усыплены" else "Приложения в Сейфе разбужены")
                }
            } catch (t: Throwable) {
                Log.w(TAG, "suspend failed", t)
                runOnUiThread { toast("Не удалось: ${t.message ?: "нет прав владельца профиля"}") }
            } finally {
                runOnUiThread { finish() }
            }
        }.start()
    }

    private fun ensureCrossProfileAllowed(app: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val dpm = app.getSystemService(DevicePolicyManager::class.java) ?: return
        if (!dpm.isProfileOwnerApp(app.packageName)) return
        val admin = ComponentName(app, SafeAdminReceiver::class.java)
        runCatching { dpm.setCrossProfilePackages(admin, setOf(app.packageName)) }
    }

    private fun otherProfileUser(context: Context): android.os.UserHandle? {
        val um = context.getSystemService(android.os.UserManager::class.java) ?: return null
        val me = Process.myUserHandle()
        return runCatching { um.getUserProfiles().firstOrNull { it != me } }.getOrNull()
    }

    private fun toast(text: String) {
        Toast.makeText(applicationContext, text, Toast.LENGTH_LONG).show()
    }

    companion object {
        const val ACTION_INSTALL = "com.kontur.privacy.safe.action.INSTALL"
        const val ACTION_SUSPEND_ALL = "com.kontur.privacy.safe.action.SUSPEND_ALL"
        const val ACTION_UNSUSPEND_ALL = "com.kontur.privacy.safe.action.UNSUSPEND_ALL"
        const val EXTRA_PACKAGE = "extra_safe_package"
        const val EXTRA_LABEL = "extra_safe_label"
        private const val EXTRA_ACTION = "extra_safe_action"
        private const val TAG = "KonturSafe"
    }
}

/** Приём статуса установки APK в рабочий профиль. */
class SafeInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val packageName = intent.getStringExtra(SafeInstallActivity.EXTRA_PACKAGE).orEmpty()
        val message = if (status == PackageInstaller.STATUS_SUCCESS) {
            "Приложение установлено в Сейф. Копию в основном телефоне можно удалить."
        } else {
            val reason = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
            "Установка в Сейф не завершена: ${reason ?: status}"
        }
        Toast.makeText(context.applicationContext, message, Toast.LENGTH_LONG).show()
        if (status == PackageInstaller.STATUS_SUCCESS && packageName.isNotEmpty()) {
            // Ничего дополнительно: удаление копии из основного профиля предлагает UI «Досье».
        }
    }
}
