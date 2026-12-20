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
package com.kontur.privacy.core.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.kontur.privacy.MainActivity
import com.kontur.privacy.core.receiver.PackageAddedReceiver

/**
 * Постоянный монитор новых установок.
 *
 * Держит динамически зарегистрированный приёмник PACKAGE_ADDED/PACKAGE_REPLACED, пока сервис
 * жив: на современных прошивках (Samsung, Xiaomi, Pixel) статический манифест-приёмник и
 * приложение в неактивном состоянии могут глушить системный broadcast, а процесс с foreground
 * service системой не выгружается.
 */
class ProtectionMonitorService : Service() {

    private var packageReceiver: BroadcastReceiver? = null

    override fun onCreate() {
        super.onCreate()
        ensureMonitorChannel()
        registerPackageReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundCompat()
        if (packageReceiver == null) registerPackageReceiver()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        unregisterPackageReceiver()
        super.onDestroy()
    }

    private fun registerPackageReceiver() {
        val receiver = PackageAddedReceiver()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        packageReceiver = receiver
    }

    private fun unregisterPackageReceiver() {
        packageReceiver?.let { runCatching { unregisterReceiver(it) } }
        packageReceiver = null
    }

    private fun startForegroundCompat() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, 0)
        }
    }

    private fun buildNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = android.app.PendingIntent.getActivity(
            this,
            0,
            intent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, MONITOR_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle("Контур")
            .setContentText("Контур: защита от слежки активна")
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun ensureMonitorChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        // Старый канал с IMPORTANCE_LOW удаляем: важность канала после создания не понизить.
        runCatching { manager.deleteNotificationChannel(LEGACY_MONITOR_CHANNEL_ID) }
        val channel = NotificationChannel(
            MONITOR_CHANNEL_ID,
            "Защита от слежки",
            NotificationManager.IMPORTANCE_MIN,
        ).apply {
            description = "Тихий постоянный индикатор работы монитора"
            setShowBadge(false)
            setSound(null, null)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val MONITOR_CHANNEL_ID = "protection_monitor_min"
        private const val LEGACY_MONITOR_CHANNEL_ID = "protection_monitor"
        const val NOTIFICATION_ID = 1001

        fun start(context: Context) {
            val intent = Intent(context, ProtectionMonitorService::class.java)
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ProtectionMonitorService::class.java))
        }
    }
}
