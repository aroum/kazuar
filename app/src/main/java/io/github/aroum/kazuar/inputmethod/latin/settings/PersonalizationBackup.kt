// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin.settings

import android.content.Context
import io.github.aroum.kazuar.inputmethod.keyboard.TouchCalibration
import io.github.aroum.kazuar.inputmethod.latin.personalization.AppWordUsage
import io.github.aroum.kazuar.inputmethod.latin.personalization.BlockedWords
import io.github.aroum.kazuar.inputmethod.latin.personalization.CorrectionRejections
import io.github.aroum.kazuar.inputmethod.latin.personalization.PendingWords
import org.json.JSONObject

internal object PersonalizationBackup {
    private const val MAX_TIMESTAMP = 0xffff_ffffL
    private val limits = mapOf(
        PendingWords.PREFERENCES_NAME to 512,
        CorrectionRejections.PREFERENCES_NAME to 512,
        AppWordUsage.PREFERENCES_NAME to 1024,
        BlockedWords.PREFERENCES_NAME to BlockedWords.MAX_ENTRIES,
        TouchCalibration.PREFERENCES_NAME to 65536,
    )

    fun export(context: Context): JSONObject {
        val stores = JSONObject()
        for (name in limits.keys) {
            stores.put(name, JSONObject(context.getSharedPreferences(name, Context.MODE_PRIVATE).all))
        }
        return JSONObject().put("version", 1).put("stores", stores)
    }

    fun validate(snapshot: JSONObject): Map<String, Map<String, Long>> {
        require(snapshot.getInt("version") == 1) { "Unsupported personalization format" }
        val stores = snapshot.getJSONObject("stores")
        require(stores.keys().asSequence().all(limits::containsKey))
        return stores.keys().asSequence().associateWith { name ->
            val entries = stores.getJSONObject(name)
            require(entries.length() <= limits.getValue(name))
            entries.keys().asSequence().associateWith { key ->
                require(key.length in 1..512 && key.none { it.code < 32 })
                val raw = entries.get(key)
                require(raw is Int || raw is Long)
                val value = (raw as Number).toLong()
                require(validValue(name, value)) { "Invalid personalization value in $name" }
                value
            }
        }
    }

    fun restore(context: Context, snapshot: Map<String, Map<String, Long>>) {
        snapshot.forEach { (name, values) ->
            require(name in limits)
            val editor = context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear()
            values.forEach { (key, value) -> editor.putLong(key, value) }
            check(editor.commit()) { "Cannot restore $name" }
            if (name == BlockedWords.PREFERENCES_NAME) BlockedWords.invalidate()
        }
    }

    private fun validValue(name: String, value: Long): Boolean = when (name) {
        PendingWords.PREFERENCES_NAME -> value in 0..MAX_TIMESTAMP
        CorrectionRejections.PREFERENCES_NAME ->
            value >= 0 && value / 4 <= MAX_TIMESTAMP && value % 4 in 1..2
        AppWordUsage.PREFERENCES_NAME ->
            value >= 0 && value / 8 <= MAX_TIMESTAMP / 86400 && value % 8 in 1..4
        TouchCalibration.PREFERENCES_NAME ->
            value >= 0 && value ushr 24 in 1..48
                    && (value ushr 12 and 4095) <= 3000 && (value and 4095) <= 3000
        BlockedWords.PREFERENCES_NAME -> value == 1L
        else -> false
    }
}
