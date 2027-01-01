// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin.settings

import android.content.Context
import androidx.core.os.UserManagerCompat
import io.github.aroum.kazuar.inputmethod.latin.NgramContext
import io.github.aroum.kazuar.inputmethod.latin.personalization.AppWordUsage
import io.github.aroum.kazuar.inputmethod.latin.personalization.CorrectionRejections
import io.github.aroum.kazuar.inputmethod.latin.personalization.PendingWords
import io.github.aroum.kazuar.inputmethod.latin.personalization.PersonalizationHelper
import io.github.aroum.kazuar.inputmethod.latin.personalization.UserHistoryDictionary
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

internal object LearnedWordsEditor {
    private val revision = AtomicInteger()
    @JvmStatic fun revision(): Int = revision.get()

    fun locales(context: Context): List<Locale> {
        if (!UserManagerCompat.isUserUnlocked(context)) return emptyList()
        synchronized(PersonalizationHelper.DICTIONARY_IO_LOCK) {
            PersonalizationHelper.flushAllUserHistoryDictionaries()
            val prefix = UserHistoryDictionary.NAME + "."
            return context.filesDir.list().orEmpty().asSequence()
                .filter { it.startsWith(prefix) && it.endsWith(".dict") }
                .map { it.removePrefix(prefix).removeSuffix(".dict") }
                .filter { it.matches(Regex("[a-zA-Z]{2,8}(?:_[a-zA-Z0-9]{1,16}){0,3}")) }
                .map { Locale.forLanguageTag(it.replace('_', '-')) }
                .filter { it.language.isNotEmpty() }
                .distinct().sortedBy(Locale::toLanguageTag).toList()
        }
    }

    fun words(context: Context, locale: Locale): List<String> =
        PersonalizationHelper.getUserHistoryDictionary(context, locale, null)
            .wordPropertiesForSyncing.asSequence().filter { !it.mIsBeginningOfSentence && !it.mIsNotAWord }
            .map { it.mWord }.filter { it.isNotBlank() }.distinct().sorted().toList()

    fun edit(context: Context, locale: Locale, old: String, replacement: String?) {
        require(replacement == null || validWord(replacement))
        require(UserManagerCompat.isUserUnlocked(context))
        if (old == replacement) return
        val dictionary = PersonalizationHelper.getUserHistoryDictionary(context, locale, null)
        if (replacement != null) {
            UserHistoryDictionary.addToDictionary(dictionary, NgramContext.EMPTY_PREV_WORDS_INFO,
                replacement, true, (System.currentTimeMillis() / 1000).toInt())
        }
        dictionary.removeUnigramEntryDynamically(old)

        val pending = PendingWords(context.getSharedPreferences(PendingWords.PREFERENCES_NAME, Context.MODE_PRIVATE))
        pending.forget(locale, old)
        pending.forget(locale, old.lowercase(locale))
        removeMatching(context, AppWordUsage.PREFERENCES_NAME) { key ->
            key.startsWith(locale.toLanguageTag() + ":") && key.substringAfterLast(':') == old.lowercase(locale)
        }
        removeMatching(context, CorrectionRejections.PREFERENCES_NAME) { key ->
            val pair = key.removePrefix(locale.toLanguageTag() + ":")
            val length = pair.substringBefore(':').toIntOrNull()
            val words = pair.substringAfter(':')
            length != null && length in 1..words.length
                && (words.take(length) == old || words.drop(length) == old)
        }
        dictionary.wordPropertiesForSyncing
        revision.incrementAndGet()
    }

    fun validWord(word: String): Boolean = word.isNotEmpty() && word.length <= 48 &&
        word.any(Char::isLetter) && word.none { it.isWhitespace() || it.isISOControl() }

    private fun removeMatching(context: Context, name: String, matches: (String) -> Boolean) {
        val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        prefs.all.keys.filter(matches).forEach { editor.remove(it) }
        editor.apply()
    }
}
