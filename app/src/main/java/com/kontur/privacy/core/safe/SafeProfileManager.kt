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
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.CrossProfileApps
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.Settings

/** Управление «Сейфом» — изолированным рабочим профилем Android (как в Shelter). */
object SafeProfileManager {

    const val PROFILE_NAME = "Контур Сейф"

    /** Короткая инструкция для встроенного «Частного пространства» Android 15+. */
    const val PRIVATE_SPACE_INSTRUCTION =
        "Откройте «Частное пространство», задайте пароль и установите мессенджер туда — " +
            "он будет полностью изолирован от ваших фото и контактов."

    /** Пометка про оболочки Xiaomi/HyperOS в описании ошибки Сейфа. */
    const val XIAOMI_BLOCK_NOTE =
        "На Xiaomi/HyperOS системный мастер рабочего профиля часто блокируется оболочкой " +
            "производителя — это ограничение прошивки, а не сбой приложения."

    private const val FEATURE_PRIVATE_SPACE = "android.software.private_space"
    private const val MIUI_SECURITY_PKG = "com.miui.securitycore"
    private const val MIUI_SECOND_SPACE_ACTIVITY =
        "com.miui.securityspace.ui.activity.PrivateSpaceMainActivity"
    private const val SAMSUNG_KNOX_PKG = "com.samsung.android.knox.containeragent"
    private const val SAMSUNG_SECURE_FOLDER_ACTIVITY =
        "com.samsung.android.knox.containeragent.ui.accsetup.AccSetupActivity"

    /** Понятная инструкция в 3 шага для «Второго пространства» Xiaomi. */
    const val XIAOMI_SECOND_SPACE_STEPS =
        "1) Нажмите «Открыть Второе пространство» — откроется системный раздел Xiaomi.\n" +
            "2) Задайте пароль и включите Второе пространство.\n" +
            "3) Установите туда мессенджер — он работает отдельно от ваших фото, контактов и банковских приложений."

    /** Пошаговая карточка переноса конкретного приложения во «Второе пространство» Xiaomi. */
    fun xiaomiTransferSteps(appName: String): String =
        "Шаг 1. Нажмите «Открыть Второе пространство» ниже и создайте изолированный " +
            "профиль (задайте отдельный пароль или отпечаток).\n\n" +
            "Шаг 2. Внутри Второго пространства откройте Настройки → Второе пространство → " +
            "Перенос данных → Приложения и выберите «$appName», либо скачайте его там заново.\n\n" +
            "Шаг 3. Вернитесь сюда и нажмите «Удалить с основного телефона»."

    /** Понятная инструкция в 3 шага для «Защищённой папки» Samsung. */
    const val SAMSUNG_SECURE_FOLDER_STEPS =
        "1) Нажмите «Открыть Защищённую папку» — откроется системный раздел Samsung.\n" +
            "2) Задайте пароль или включите блокировку по отпечатку.\n" +
            "3) Установите туда мессенджер — он будет изолирован от остальных приложений и данных."

    /** Xiaomi / Redmi / POCO (MIUI, HyperOS). */
    fun isXiaomiDevice(): Boolean {
        val manufacturer = Build.MANUFACTURER.orEmpty()
        val brand = Build.BRAND.orEmpty()
        return manufacturer.equals("Xiaomi", ignoreCase = true) ||
            brand.equals("Xiaomi", ignoreCase = true) ||
            brand.equals("Redmi", ignoreCase = true) ||
            brand.equals("POCO", ignoreCase = true)
    }

    /** Samsung (One UI). */
    fun isSamsungDevice(): Boolean =
        Build.MANUFACTURER.orEmpty().equals("samsung", ignoreCase = true)

    /** Android 15 (API 35) и новее — там появилось «Частное пространство». */
    fun isAndroid15Plus(): Boolean = Build.VERSION.SDK_INT >= 35

    /**
     * Доступно ли встроенное «Частное пространство» как замена заблокированному Сейфу.
     * Только Android 15+ и только не Xiaomi: на HyperOS это не тот раздел и пользователь
     * попадёт в тупик.
     */
    fun canOfferPrivateSpace(context: Context): Boolean {
        if (!isAndroid15Plus() || isXiaomiDevice()) return false
        return runCatching {
            context.packageManager.hasSystemFeature(FEATURE_PRIVATE_SPACE)
        }.getOrDefault(false)
    }

    /** Открывает системный раздел приватности, где находится «Частное пространство». */
    fun openPrivacySettings(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_PRIVACY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallback = Intent(Settings.ACTION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrElse {
            runCatching { context.startActivity(fallback) }.isSuccess
        }
    }

    /** Прямой запуск «Второго пространства» Xiaomi с fallback в системные настройки. */
    fun openXiaomiSecondSpace(context: Context): Boolean {
        val component = Intent().apply {
            setClassName(MIUI_SECURITY_PKG, MIUI_SECOND_SPACE_ACTIVITY)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(component) }.isSuccess) return true
        // Fallback: общие настройки, где на MIUI/HyperOS лежит «Второе пространство».
        val fallback = Intent(Settings.ACTION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(fallback) }.isSuccess
    }

    /** Прямой запуск «Защищённой папки» Samsung с fallback в системные настройки. */
    fun openSamsungSecureFolder(context: Context): Boolean {
        val component = Intent().apply {
            setClassName(SAMSUNG_KNOX_PKG, SAMSUNG_SECURE_FOLDER_ACTIVITY)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(component) }.isSuccess) return true
        val fallback = Intent(Settings.ACTION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(fallback) }.isSuccess
    }

    /** Нужно ли вместо мастера рабочего профиля предлагать OEM-фолбэк. */
    fun needsOemFallback(context: Context): Boolean =
        isXiaomiDevice() || (isSamsungDevice() && !getStatus(context).ready)

    data class SafeStatus(
        val supported: Boolean,
        val hasManagedProfile: Boolean,
        val managedByUs: Boolean,
        val ready: Boolean,
        val reason: String? = null,
        val provisionFailed: Boolean = false,
    )

    data class SafeApp(
        val packageName: String,
        val label: String,
        val suspended: Boolean,
    )

    private fun dpm(context: Context): DevicePolicyManager? =
        context.getSystemService(DevicePolicyManager::class.java)

    private fun userManager(context: Context): UserManager? =
        context.getSystemService(UserManager::class.java)

    private fun launcherApps(context: Context): LauncherApps? =
        context.getSystemService(LauncherApps::class.java)

    private fun managedProfile(context: Context): UserHandle? {
        val um = userManager(context) ?: return null
        val me = Process.myUserHandle()
        return runCatching {
            // getProfileCount()>1: среди профилей текущего пользователя есть рабочий.
            um.getUserProfiles().firstOrNull { it != me }
        }.getOrNull()
    }

    /** Проверка поддержки рабочего профиля и того, кто им владеет. */
    fun getStatus(context: Context): SafeStatus {
        val pm = context.packageManager
        val supported = pm.hasSystemFeature(PackageManager.FEATURE_MANAGED_USERS)
        if (!supported) {
            return SafeStatus(
                supported = false,
                hasManagedProfile = false,
                managedByUs = false,
                ready = false,
                reason = "Устройство не поддерживает рабочий профиль",
            )
        }
        val profile = managedProfile(context)
        val hasProfile = profile != null
        if (hasProfile) clearProvisionAttempt(context)
        val ownerHere = runCatching { dpm(context)?.isProfileOwnerApp(context.packageName) == true }
            .getOrDefault(false)
        val installedInProfile = if (profile != null) isAppInProfile(context, context.packageName, profile) else false
        val managedByUs = ownerHere || installedInProfile
        val attempted = wasProvisionAttempted(context)
        if (hasProfile && !managedByUs) {
            return SafeStatus(
                supported = true,
                hasManagedProfile = true,
                managedByUs = false,
                ready = false,
                reason = "Рабочий профиль уже занят другой программой",
                provisionFailed = attempted,
            )
        }
        val failed = !hasProfile && attempted
        val reason = when {
            hasProfile -> null
            failed && isXiaomiDevice() ->
                "Создать Сейф не удалось: $XIAOMI_BLOCK_NOTE"
            failed -> "Создать Сейф не удалось: похоже, прошивка блокирует рабочий профиль"
            else -> "Сейф ещё не создан"
        }
        return SafeStatus(
            supported = true,
            hasManagedProfile = hasProfile,
            managedByUs = managedByUs,
            ready = hasProfile && managedByUs,
            reason = reason,
            provisionFailed = failed,
        )
    }

    /** Запускает системное создание рабочего профиля с именем «Контур Сейф». */
    fun provision(context: Context): Boolean {
        // MIUI/HyperOS ломает ACTION_PROVISION_MANAGED_PROFILE («Не удалось настроить
        // устройство»), поэтому на Xiaomi мастер не запускаем никогда.
        if (isXiaomiDevice()) return false
        val activity = context.findActivity() ?: return false
        val admin = ComponentName(context, SafeAdminReceiver::class.java)
        val intent = Intent(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE).apply {
            // PACKAGE_NAME deprecated и не принимается с Android 10 — только COMPONENT_NAME.
            putExtra(DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME, admin)
            putExtra("android.app.extra.PROVISIONING_PROFILE_NAME", PROFILE_NAME)
            putExtra(DevicePolicyManager.EXTRA_PROVISIONING_SKIP_ENCRYPTION, true)
        }
        return runCatching {
            markProvisionAttempt(context)
            activity.startActivityForResult(intent, REQUEST_PROVISION)
            true
        }.getOrDefault(false)
    }

    /** Пользователь включил «Контроль разрешений» вместо рабочего профиля. */
    fun isLiteMode(context: Context): Boolean =
        prefs(context).getBoolean(KEY_LITE_MODE, false)

    fun setLiteMode(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_LITE_MODE, enabled).apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun markProvisionAttempt(context: Context) {
        prefs(context).edit().putLong(KEY_PROVISION_ATTEMPT_TS, System.currentTimeMillis()).apply()
    }

    private fun clearProvisionAttempt(context: Context) {
        prefs(context).edit().remove(KEY_PROVISION_ATTEMPT_TS).apply()
    }

    /** Провижининг пытались запустить, но профиля так и нет — прошивка, скорее всего, блокирует. */
    private fun wasProvisionAttempted(context: Context): Boolean {
        val ts = prefs(context).getLong(KEY_PROVISION_ATTEMPT_TS, 0L)
        if (ts == 0L) return false
        // Даём мастеру время: считаем попытку провалившейся через 20 секунд.
        return System.currentTimeMillis() - ts > 20_000L
    }

    /** Список приложений, установленных в «Сейфе» (рабочем профиле). */
    fun listSafeApps(context: Context): List<SafeApp> {
        val profile = managedProfile(context) ?: return emptyList()
        val la = launcherApps(context) ?: return emptyList()
        val myPackage = context.packageName
        return runCatching {
            la.getActivityList(null, profile)
                .mapNotNull { info ->
                    val pkg = info.applicationInfo?.packageName ?: return@mapNotNull null
                    if (pkg == myPackage) return@mapNotNull null
                    val appInfo = info.applicationInfo
                    SafeApp(
                        packageName = pkg,
                        label = info.label?.toString() ?: pkg,
                        suspended = (appInfo?.flags ?: 0) and ApplicationInfo.FLAG_SUSPENDED != 0,
                    )
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
        }.getOrDefault(emptyList())
    }

    fun isInSafe(context: Context, packageName: String): Boolean {
        val profile = managedProfile(context) ?: return false
        return isAppInProfile(context, packageName, profile)
    }

    private fun isAppInProfile(context: Context, packageName: String, user: UserHandle): Boolean {
        val la = launcherApps(context) ?: return false
        return runCatching { la.getActivityList(packageName, user).isNotEmpty() }.getOrDefault(false)
    }

    /**
     * Открывает установку приложения в рабочем профиле (SafeInstallActivity в профиле).
     * Если приложение уже в Сейфе — возвращает ALREADY_IN_SAFE, чтобы предложить удалить лишнюю копию.
     */
    fun moveToSafe(context: Context, packageName: String, label: String): MoveOutcome {
        val status = getStatus(context)
        if (!status.ready) return MoveOutcome.NOT_READY
        if (isInSafe(context, packageName)) return MoveOutcome.ALREADY_IN_SAFE
        val profile = managedProfile(context) ?: return MoveOutcome.NOT_READY
        val started = startInProfile(
            context = context,
            target = profile,
            intent = Intent(context, SafeInstallActivity::class.java).apply {
                action = SafeInstallActivity.ACTION_INSTALL
                putExtra(SafeInstallActivity.EXTRA_PACKAGE, packageName)
                putExtra(SafeInstallActivity.EXTRA_LABEL, label)
            },
        )
        return if (started) MoveOutcome.STARTED else MoveOutcome.FAILED
    }

    /** Принудительно усыпить все приложения в Сейфе (setPackagesSuspended). */
    fun suspendAll(context: Context): Boolean {
        val profile = managedProfile(context) ?: return false
        return startInProfile(
            context = context,
            target = profile,
            intent = Intent(context, SafeInstallActivity::class.java).apply {
                action = SafeInstallActivity.ACTION_SUSPEND_ALL
            },
        )
    }

    fun unsuspendAll(context: Context): Boolean {
        val profile = managedProfile(context) ?: return false
        return startInProfile(
            context = context,
            target = profile,
            intent = Intent(context, SafeInstallActivity::class.java).apply {
                action = SafeInstallActivity.ACTION_UNSUSPEND_ALL
            },
        )
    }

    private fun startInProfile(context: Context, target: UserHandle, intent: Intent): Boolean {
        val activity = context.findActivity() ?: return false
        val cross = context.getSystemService(CrossProfileApps::class.java)
        return runCatching {
            if (cross != null && cross.canInteractAcrossProfiles()) {
                cross.startActivity(intent, target, activity, null)
            } else {
                // Если взаимодействие между профилями ещё не разрешено — просим включить.
                cross?.createRequestInteractAcrossProfilesIntent()?.let {
                    activity.startActivity(it)
                    return false
                }
                return false
            }
            true
        }.getOrDefault(false)
    }

    /** Предложение удалить копию приложения из основного телефона. */
    fun offerDeleteFromPersonal(context: Context, packageName: String) {
        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    /** Fallback: настройки разрешений приложения с подсказкой, что отключить. */
    fun openPermissionsSettings(context: Context, packageName: String) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:$packageName"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    enum class MoveOutcome { STARTED, ALREADY_IN_SAFE, NOT_READY, FAILED }

    const val REQUEST_PROVISION = 4201
    private const val PREFS = "kontur_safe"
    private const val KEY_LITE_MODE = "lite_mode"
    private const val KEY_PROVISION_ATTEMPT_TS = "provision_attempt_ts"

    private fun Context.findActivity(): Activity? {
        var ctx: Context? = this
        while (ctx is ContextWrapper) {
            if (ctx is Activity) return ctx
            ctx = ctx.baseContext
        }
        return null
    }
}
