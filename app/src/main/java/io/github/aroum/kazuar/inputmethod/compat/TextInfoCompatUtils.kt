package io.github.aroum.kazuar.inputmethod.compat

import android.view.textservice.TextInfo
import io.github.aroum.kazuar.inputmethod.annotations.UsedForTesting

object TextInfoCompatUtils {
    @kotlin.jvm.JvmStatic
    @UsedForTesting
    fun newInstance(charSequence: CharSequence, start: Int, end: Int, cookie: Int,
                    sequenceNumber: Int): TextInfo {
        return TextInfo(charSequence, start, end, cookie, sequenceNumber)
    }

    @kotlin.jvm.JvmStatic
    @UsedForTesting
    fun getCharSequenceOrString(textInfo: TextInfo?): CharSequence? {
        if (textInfo == null) return null
        return textInfo.charSequence ?: textInfo.text
    }
}