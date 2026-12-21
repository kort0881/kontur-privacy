/*
 * Контур — аудит приватности установленных приложений.
 * Copyright (C) 2026 Kontur contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package com.kontur.privacy.core.notify

import android.content.Context

/** Служебные отметки фонового обновления базы рисков. */
object RiskDbPrefs {

    private const val PREFS = "kontur_risk_db"
    private const val KEY_LAST_SYNC = "last_sync_ms"

    /** Когда база последний раз успешно обновлялась из сети (0 — никогда). */
    fun lastSyncMs(context: Context): Long =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_SYNC, 0L)

    fun markSynced(context: Context, timestampMs: Long) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_SYNC, timestampMs)
            .apply()
    }
}
