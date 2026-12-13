// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin.settings

import io.github.aroum.android.common.FileDigests
import io.github.aroum.android.common.SfntFonts
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Typeface
import android.graphics.fonts.Font
import android.graphics.fonts.FontFamily
import android.util.AtomicFile
import android.util.Base64
import android.util.Log
import android.util.LruCache
import io.github.aroum.kazuar.inputmethod.latin.utils.DeviceProtectedUtils
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream

/** Fonts are immutable and content-addressed; restoring preferences never overwrites live files. */
object CustomFontStore {
    const val PREF_FONT = "pref_font"
    const val PREF_FONTS = "pref_imported_fonts"
    const val SYSTEM = "system"
    const val MONOSPACE = "monospace"
    const val MAX_FONT_BYTES = 6 * 1024 * 1024
    internal const val MAX_LIBRARY_BYTES = 8 * 1024 * 1024
    private const val MAX_STORAGE_BYTES = 64 * 1024 * 1024
    private val reference = Regex("[a-f0-9]{64}\\.(ttf|otf)")
    private val cache = LruCache<String, Typeface>(8)
    private val failures = mutableSetOf<String>()
    private val displayNames = LruCache<String, String>(16)
    private val leases = mutableMapOf<String, Int>()

    data class Entry(val id: String, val name: String)

    private fun directory(context: Context) = File(
        context.createDeviceProtectedStorageContext().filesDir, "custom-fonts")

    internal fun extension(bytes: ByteArray): String {
        require(bytes.size in 12..MAX_FONT_BYTES) { "Font must be a TTF/OTF file, up to 6 MiB" }
        val format = SfntFonts.detect(bytes)
        check(format in SfntFonts.STANDARD_FORMATS) { "Unsupported font: use TTF or OTF" }
        return checkNotNull(format).extension()
    }

    private fun referenceFor(bytes: ByteArray): String = FileDigests.sha256(bytes) + "." + extension(bytes)

    internal fun parseManifest(raw: String): List<Entry> {
        val array = JSONArray(raw)
        require(array.length() <= 16) { "Too many fonts" }
        val entries = (0 until array.length()).map {
            val item = array.getJSONObject(it)
            val id = item.getString("id")
            val name = item.getString("name")
            require(id.matches(reference) && name.isNotBlank() && name.length <= 100 &&
                name.none { ch -> ch.isISOControl() }) { "Invalid font entry" }
            Entry(id, name)
        }
        require(entries.map { it.id }.toSet().size == entries.size) { "Duplicate font" }
        return entries
    }

    internal fun manifest(entries: List<Entry>): String = JSONArray().apply {
        entries.forEach { put(JSONObject().put("id", it.id).put("name", it.name)) }
    }.toString()

    fun entries(prefs: SharedPreferences): List<Entry> =
        parseManifest(prefs.getString(PREF_FONTS, "[]") ?: "[]")

    @Synchronized fun displayEntries(context: Context, prefs: SharedPreferences): List<Entry> =
        entries(prefs).map { entry ->
            val name = displayNames.get(entry.id) ?: (FontMetadata.name(File(directory(context), entry.id))
                ?: entry.name).also { displayNames.put(entry.id, it) }
            entry.copy(name = name)
        }

    private fun build(file: File): Typeface {
        // Font.Builder throws for corrupt fonts instead of silently returning the system typeface.
        val font = Font.Builder(file).build()
        return Typeface.CustomFallbackBuilder(FontFamily.Builder(font).build())
            .setSystemFallback("sans-serif").build()
    }

    @Synchronized internal fun install(context: Context, bytes: ByteArray): String {
        val id = referenceFor(bytes)
        val dir = directory(context)
        check(dir.isDirectory || dir.mkdirs()) { "Cannot create font directory" }
        val file = File(dir, id)
        if (file.isFile) {
            require(file.readBytes().contentEquals(bytes)) { "Font integrity check failed" }
            if (cache.get(id) == null) cache.put(id, build(file))
            return id
        }
        reclaim(context, dir, bytes.size)
        require((dir.listFiles()?.sumOf { it.length() } ?: 0L) + bytes.size <= MAX_STORAGE_BYTES) {
            "Font storage is full"
        }
        val temporary = File.createTempFile("font-", ".tmp", dir)
        try {
            temporary.writeBytes(bytes)
            val typeface = build(temporary)
            val atomic = AtomicFile(file)
            val output = atomic.startWrite()
            try {
                output.write(bytes)
                atomic.finishWrite(output)
            } catch (failure: Exception) {
                atomic.failWrite(output)
                throw failure
            }
            cache.put(id, typeface)
            failures.remove(id)
        } finally {
            temporary.delete()
        }
        return id
    }

    private fun reclaim(context: Context, dir: File, incoming: Int) {
        // A killed import can leave an unreferenced staging file behind.
        dir.listFiles()?.filter { it.name.startsWith("font-") && it.name.endsWith(".tmp") }
            ?.forEach { it.delete() }
        var total = dir.listFiles()?.sumOf { it.length() } ?: 0L
        if (total + incoming <= MAX_STORAGE_BYTES) return
        val protectedRevisions = entries(DeviceProtectedUtils.getSharedPreferences(context)).map { it.id }.toMutableSet()
        protectedRevisions.addAll(leases.keys)
        // Old settings referenced by an unfinished restore must remain recoverable after process death.
        context.applicationContext.filesDir.listFiles { f -> f.isDirectory && f.name.startsWith("restore-") }
            ?.forEach { transaction ->
                val journal = AtomicFile(File(transaction, "journal.json"))
                if (journal.baseFile.exists() || File(transaction, "journal.json.bak").exists()) {
                    val json = JSONObject(String(journal.readFully(), Charsets.UTF_8))
                    val raw = json.getJSONObject("settings").getJSONObject("entries")
                        .optJSONObject(PREF_FONTS)?.getString("value") ?: "[]"
                    protectedRevisions.addAll(parseManifest(raw).map { it.id })
                }
            }
        dir.listFiles()?.filter { it.isFile && it.name.matches(reference) && it.name !in protectedRevisions }
            ?.sortedBy { it.lastModified() }?.forEach { file ->
                if (total + incoming > MAX_STORAGE_BYTES) {
                    val size = file.length()
                    if (file.delete()) total -= size
                }
            }
    }

    @Synchronized internal fun releasePrepared(values: Map<String, Any>) {
        parseManifest(values[PREF_FONTS] as? String ?: "[]").forEach { entry ->
            val count = leases[entry.id] ?: return@forEach
            if (count <= 1) leases.remove(entry.id) else leases[entry.id] = count - 1
        }
    }

    /** Called on the import worker, never on the keyboard's drawing thread. */
    @Synchronized fun importFont(context: Context, prefs: SharedPreferences, input: InputStream, name: String) {
        val bytes = BackupArchive.readBounded(input, MAX_FONT_BYTES)
        val id = referenceFor(bytes)
        val current = entries(prefs).filter { it.id != id }
        require(current.size < 16)
        val total = current.sumOf { read(context, it.id).size.toLong() } + bytes.size
        require(total <= MAX_LIBRARY_BYTES) { "Imported fonts exceed 8 MiB" }
        install(context, bytes)
        displayNames.remove(id)
        val label = FontMetadata.name(bytes) ?: name.filterNot { it.isISOControl() }.trim().take(100).ifBlank { "Imported font" }
        check(prefs.edit().putString(PREF_FONTS, manifest(current + Entry(id, label)))
            .putString(PREF_FONT, id).commit()) { "Cannot save font settings" }
    }

    @Synchronized fun remove(prefs: SharedPreferences, id: String) {
        val editor = prefs.edit().putString(PREF_FONTS, manifest(entries(prefs).filter { it.id != id }))
        if (prefs.getString(PREF_FONT, SYSTEM) == id) editor.putString(PREF_FONT, SYSTEM)
        // Keep immutable revisions for in-flight restores and crash recovery journals.
        check(editor.commit()) { "Cannot save font settings" }
    }

    private fun read(context: Context, id: String): ByteArray {
        require(id.matches(reference)) { "Invalid font reference" }
        val bytes = File(directory(context), id).inputStream().use {
            BackupArchive.readBounded(it, MAX_FONT_BYTES)
        }
        require(referenceFor(bytes) == id) { "Font integrity check failed" }
        return bytes
    }

    @JvmStatic fun resolve(context: Context, fallback: Typeface): Typeface =
        withStyle(selectedTypeface(context), fallback)

    internal fun withStyle(selected: Typeface?, fallback: Typeface): Typeface = when {
        selected == null -> fallback
        fallback.style == Typeface.NORMAL -> selected
        else -> Typeface.create(selected, fallback.style)
    }

    @Synchronized internal fun selectedTypeface(context: Context): Typeface? {
        val prefs = DeviceProtectedUtils.getSharedPreferences(context)
        val selected = prefs.getString(PREF_FONT, SYSTEM) ?: SYSTEM
        if (selected == SYSTEM) return null
        if (selected == MONOSPACE) return Typeface.MONOSPACE
        return cache.get(selected) ?: if (selected in failures) null else try {
            require(entries(prefs).any { it.id == selected }) { "Font is not imported" }
            read(context, selected)
            build(File(directory(context), selected)).also { cache.put(selected, it) }
        } catch (failure: Exception) {
            failures.add(selected)
            Log.w("CustomFontStore", "Cannot load selected font; using system font", failure)
            null
        }
    }

    /** Embedded in settings JSON so both settings-only and full backups remain portable. */
    @Synchronized internal fun exportFonts(context: Context, values: Map<String, *>): JSONArray = JSONArray().apply {
        val entries = parseManifest(values[PREF_FONTS] as? String ?: "[]")
        var total = 0
        entries.forEach { entry ->
            val bytes = read(context, entry.id)
            total += bytes.size
            require(total <= MAX_LIBRARY_BYTES)
            put(JSONObject().put("id", entry.id).put("data", Base64.encodeToString(bytes, Base64.NO_WRAP)))
        }
    }

    @Synchronized internal fun prepareSettings(context: Context, values: Map<String, Any>, fonts: JSONArray?): Map<String, Any> {
        val entries = parseManifest(values[PREF_FONTS] as? String ?: "[]")
        val payload = fonts ?: JSONArray()
        require(payload.length() == entries.size) { "Missing font files" }
        var total = 0
        val seen = mutableSetOf<String>()
        val pinned = mutableListOf<String>()
        // Validate all payloads before publishing any preference pointers.
        try {
            for (i in 0 until payload.length()) {
                val item = payload.getJSONObject(i)
                val id = item.getString("id")
                require(entries.any { it.id == id } && seen.add(id)) { "Unexpected font file" }
                val encoded = item.getString("data")
                require(encoded.length <= (MAX_FONT_BYTES + 2) / 3 * 4) { "Font is too large" }
                val bytes = Base64.decode(encoded, Base64.NO_WRAP)
                total += bytes.size
                require(total <= MAX_LIBRARY_BYTES && referenceFor(bytes) == id) { "Invalid font payload" }
                install(context, bytes)
                leases[id] = (leases[id] ?: 0) + 1
                pinned.add(id)
            }
            val selected = values[PREF_FONT] as? String ?: SYSTEM
            require(selected == SYSTEM || selected == MONOSPACE || entries.any { it.id == selected }) {
                "Selected font is missing"
            }
            return values
        } catch (failure: Exception) {
            pinned.forEach { id ->
                val count = leases[id] ?: return@forEach
                if (count <= 1) leases.remove(id) else leases[id] = count - 1
            }
            throw failure
        }
    }
}
