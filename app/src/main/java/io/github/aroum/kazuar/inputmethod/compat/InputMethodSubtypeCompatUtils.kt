package io.github.aroum.kazuar.inputmethod.compat

import android.text.TextUtils
import android.util.Log
import android.view.inputmethod.InputMethodSubtype
import io.github.aroum.kazuar.inputmethod.annotations.UsedForTesting
import io.github.aroum.kazuar.inputmethod.latin.RichInputMethodSubtype
import io.github.aroum.kazuar.inputmethod.latin.common.Constants
import io.github.aroum.kazuar.inputmethod.latin.common.LocaleUtils
import java.util.*

object InputMethodSubtypeCompatUtils {
    @kotlin.jvm.JvmStatic
    fun getLocaleObject(subtype: InputMethodSubtype): Locale {
        val languageTag = subtype.languageTag
        if (!languageTag.isNullOrEmpty()) {
            return Locale.forLanguageTag(languageTag)
        }
        return LocaleUtils.constructLocaleFromString(subtype.locale)
    }
}