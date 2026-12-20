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
package com.kontur.privacy.core.scanner

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import com.kontur.privacy.domain.model.Tracker
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.zip.ZipFile
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class TrackerSignature(
    val id: Int,
    val name: String,
    val description: String? = null,
    val website: String? = null,
    val signatures: List<String> = emptyList(),
)

/**
 * Оффлайн-поиск трекеров: ищет строки классов известных SDK в DEX-файлах APK приложения.
 * Не требует сети и токенов, работает на любом установленном приложении.
 */
@Singleton
class LocalTrackerScanner @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json,
) {

    private val signatures: List<TrackerSignature> by lazy {
        runCatching {
            context.assets.open(SIGNATURES_ASSET).use { stream ->
                json.decodeFromString(
                    kotlinx.serialization.builtins.ListSerializer(TrackerSignature.serializer()),
                    stream.readBytes().decodeToString(),
                )
            }
        }.getOrDefault(emptyList())
    }

    /** Сканирует APK-файлы приложения и возвращает найденные трекеры. */
    @Suppress("DEPRECATION")
    fun scan(packageName: String): List<Tracker> {
        if (signatures.isEmpty()) return emptyList()
        val pm = context.packageManager
        val appInfo = runCatching { pm.getApplicationInfo(packageName, 0) }.getOrNull()
            ?: return emptyList()
        val apks = buildList {
            appInfo.sourceDir?.let { add(it) }
            appInfo.splitSourceDirs?.forEach { add(it) }
        }.distinct()

        val found = LinkedHashMap<Int, Tracker>()
        for (apkPath in apks) {
            val hits = scanZip(apkPath)
            if (hits.isEmpty()) continue
            for (sig in signatures) {
                if (found.containsKey(sig.id)) continue
                if (sig.name in hits) {
                    found[sig.id] = Tracker(
                        id = sig.id,
                        name = sig.name,
                        description = sig.description,
                        website = sig.website,
                    )
                }
            }
        }
        return found.values.sortedBy { it.name.lowercase() }
    }

    /** Возвращает множество сигнатур, найденных в DEX-файлах APK. */
    private fun scanZip(apkPath: String): Set<String> {
        val hits = HashSet<String>()
        val file = File(apkPath)
        if (!file.exists()) return hits
        runCatching {
            ZipFile(file).use { zip ->
                val entries = zip.entries().asSequence()
                    .filter { it.name.startsWith("classes") && it.name.endsWith(".dex") }
                    .toList()
                for (entry in entries) {
                    val bytes = zip.getInputStream(entry).use { it.readBytes() }
                    for (sig in signatures) {
                        if (sig.name in hits) continue
                        if (sig.signatures.any { containsAscii(bytes, it) }) {
                            hits.add(sig.name)
                        }
                    }
                }
            }
        }
        return hits
    }

    /** Простой поиск ASCII-подстроки в массиве байт без декодирования всего DEX. */
    private fun containsAscii(haystack: ByteArray, needle: String): Boolean {
        if (needle.isEmpty() || haystack.size < needle.length) return false
        val target = needle.toByteArray(Charsets.US_ASCII)
        val last = haystack.size - target.size
        var i = 0
        outer@ while (i <= last) {
            var j = 0
            while (j < target.size) {
                if (haystack[i + j] != target[j]) {
                    i++
                    continue@outer
                }
                j++
            }
            return true
        }
        return false
    }

    companion object {
        private const val SIGNATURES_ASSET = "trackers_signatures.json"
    }
}
