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
package com.kontur.privacy.core.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.kontur.privacy.MainActivity
import com.kontur.privacy.core.notify.ProtectionPrefs
import com.kontur.privacy.domain.model.RiskLevel
import com.kontur.privacy.domain.repository.RiskRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Опциональный перехват ДО установки.
 *
 * Служба доступности читает экраны установщика пакетов и карточек магазинов
 * (Google Play, RuStore). Если на экране виден пакет из базы вердиктов с риском
 * HIGH/MEDIUM — поверх магазина показывается компактный оверлей-предупреждение.
 * Один пакет — не чаще раза в 5 минут.
 */
@AndroidEntryPoint
class PreInstallAccessibilityService : AccessibilityService() {

    @Inject
    lateinit var repository: RiskRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Пакет -> уровень риска из базы вердиктов. */
    @Volatile
    private var risky: Map<String, RiskLevel> = emptyMap()

    /** Название (lowercase) -> пакет и уровень: магазины показывают только название. */
    @Volatile
    private var riskyNames: Map<String, Pair<String, RiskLevel>> = emptyMap()

    @Volatile
    private var cacheLoadedAt = 0L

    /** Пакет -> время последнего показа оверлея (дедупликация 5 минут). */
    private val lastShown = mutableMapOf<String, Long>()

    private var overlayView: View? = null
    private var overlayPackage: String? = null
    private val windowManager by lazy {
        getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        // Служба доступности держит процесс живым — отдельный foreground-монитор не нужен.
        ProtectionPrefs.syncMonitor(this)
        scope.launch { loadCache() }
    }

    private suspend fun loadCache() {
        val entries = runCatching { repository.riskyEntries() }.getOrDefault(emptyList())
        if (entries.isEmpty()) return
        val byPkg = HashMap<String, RiskLevel>(entries.size)
        val byName = HashMap<String, Pair<String, RiskLevel>>(entries.size)
        entries.forEach { entry ->
            byPkg[entry.packageName] = entry.riskLevel
            val name = entry.name.trim().lowercase()
            // Короткие названия («X», «VK») слишком часто встречаются на экране — пропускаем.
            if (name.length >= 3) byName[name] = entry.packageName to entry.riskLevel
            // Пакет уже известен системе (обновление) — его ярлык тоже кладём в индекс названий.
            val label = runCatching {
                val info = packageManager.getApplicationInfo(entry.packageName, 0)
                packageManager.getApplicationLabel(info).toString().trim().lowercase()
            }.getOrNull()
            if (!label.isNullOrEmpty() && label.length >= 3) {
                byName.putIfAbsent(label, entry.packageName to entry.riskLevel)
            }
        }
        risky = byPkg
        riskyNames = byName
        cacheLoadedAt = System.currentTimeMillis()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val eventPackage = event?.packageName?.toString() ?: return
        if (eventPackage !in WATCHED_PACKAGES) return
        if (!ProtectionPrefs.isPreInstallEnabled(this)) return
        if (!Settings.canDrawOverlays(this)) return

        val root = runCatching { rootInActiveWindow }.getOrNull() ?: return
        val texts = collectTexts(root)
        if (texts.isEmpty()) return

        val stale = System.currentTimeMillis() - cacheLoadedAt > CACHE_TTL_MS
        if (risky.isEmpty() || riskyNames.isEmpty() || stale) {
            scope.launch { loadCache() }
        }
        val verdicts = risky
        val names = riskyNames
        if (verdicts.isEmpty()) return

        // Оверлей только когда на экране одновременно есть название из базы И кнопка
        // установки — иначе ловим ложные срабатывания при скролле ленты магазина.
        if (!hasInstallButton(texts)) return

        val matched = findMatch(texts, verdicts, names) ?: return
        val (pkg, info) = matched
        val level = info.first
        val displayName = info.second
        val now = System.currentTimeMillis()
        val last = lastShown[pkg] ?: 0L
        if (now - last < DEDUP_WINDOW_MS) return
        lastShown[pkg] = now
        showOverlay(pkg, level, displayName)
    }

    private fun hasInstallButton(texts: List<String>): Boolean =
        texts.any { raw ->
            val t = raw.trim()
            INSTALL_BUTTONS.any { it.equals(t, ignoreCase = true) }
        }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        removeOverlay()
        scope.cancel()
        super.onDestroy()
        // Службу доступности выключили — возвращаем защиту через foreground-монитор,
        // дав системе обновить список включённых служб.
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            runCatching { ProtectionPrefs.syncMonitor(applicationContext) }
        }, 800L)
    }

    private fun findMatch(
        texts: List<String>,
        verdicts: Map<String, RiskLevel>,
        names: Map<String, Pair<String, RiskLevel>>,
    ): Pair<String, Pair<RiskLevel, String>>? {
        for (raw in texts) {
            val text = raw.trim()
            if (text.isEmpty()) continue
            // 1) Человеческое название из базы («MAX», «ВКонтакте», «ТамТам»).
            val norm = text.lowercase().replace(Regex("\\s+"), " ")
            names[norm]?.let { (pkg, level) -> return pkg to (level to text) }
            // 2) Точный ID пакета на экране (установщик часто показывает его под названием).
            verdicts[text]?.let { return text to (it to text) }
            // 3) ID внутри строки («Приложение com.example...»).
            if (text.contains('.')) {
                for ((pkg, level) in verdicts) {
                    if (text.contains(pkg, ignoreCase = true)) return pkg to (level to pkg)
                }
            }
        }
        return null
    }

    private fun collectTexts(root: AccessibilityNodeInfo): List<String> {
        val out = ArrayList<String>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        val visited = HashSet<String>()
        queue.add(root)
        var processed = 0
        while (queue.isNotEmpty() && processed < MAX_NODES) {
            val node = queue.removeFirst()
            processed++
            val key = "${node.viewIdResourceName}|${node.text}|${node.contentDescription}|${node.hashCode()}"
            if (!visited.add(key)) continue
            node.text?.toString()?.takeIf { it.isNotBlank() }?.let { out.add(it) }
            node.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let { out.add(it) }
            for (i in 0 until node.childCount) {
                val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
                queue.add(child)
            }
        }
        return out
    }

    private fun showOverlay(packageName: String, level: RiskLevel, displayName: String) {
        // Если уже висит оверлей по этому же пакету — не дублируем.
        if (overlayView != null && overlayPackage == packageName) return
        removeOverlay()

        val density = resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()

        val accent = when (level) {
            RiskLevel.HIGH -> Color.parseColor("#D93025")
            RiskLevel.MEDIUM -> Color.parseColor("#F9A825")
            RiskLevel.LOW -> Color.parseColor("#2E7D32")
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.WHITE)
                setStroke(dp(1), Color.parseColor("#33000000"))
            }
            elevation = dp(8).toFloat()
        }

        val title = TextView(this).apply {
            text = when (level) {
                RiskLevel.HIGH -> "🔴 Высокий риск"
                RiskLevel.MEDIUM -> "🟡 Средний риск"
                RiskLevel.LOW -> "🟢 Низкий риск"
            }
            setTextColor(accent)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        val body = TextView(this).apply {
            text = "$displayName — установка не рекомендована. Контур предупреждает до установки."
            setTextColor(Color.parseColor("#333333"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            maxLines = 3
            ellipsize = TextUtils.TruncateAt.END
        }

        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, 0)
        }
        val dossier = Button(this).apply {
            text = "Открыть досье"
            setOnClickListener {
                val intent = Intent(this@PreInstallAccessibilityService, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(MainActivity.EXTRA_OPEN_PACKAGE, packageName)
                }
                runCatching { startActivity(intent) }
                removeOverlay()
            }
        }
        val dismiss = Button(this).apply {
            text = "Понятно"
            setOnClickListener { removeOverlay() }
        }
        buttons.addView(dossier, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        buttons.addView(dismiss, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        card.addView(title)
        card.addView(body)
        card.addView(buttons)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(48)
        }

        runCatching {
            windowManager.addView(card, params)
            overlayView = card
            overlayPackage = packageName
        }
    }

    private fun removeOverlay() {
        overlayView?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        overlayView = null
        overlayPackage = null
    }

    companion object {
        private const val DEDUP_WINDOW_MS = 5L * 60 * 1000
        private const val MAX_NODES = 400
        private const val CACHE_TTL_MS = 10L * 60 * 1000

        /** Кнопки, подтверждающие, что на экране именно карточка перед установкой. */
        private val INSTALL_BUTTONS = setOf("Установить", "Install", "Обновить", "Update")

        /** Установщики пакетов и магазины, где показываются карточки приложений. */
        val WATCHED_PACKAGES = setOf(
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.android.vending",
            "ru.vk.store",
        )
    }
}
