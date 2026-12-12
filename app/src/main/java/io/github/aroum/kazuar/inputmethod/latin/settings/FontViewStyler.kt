// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin.settings

import android.graphics.Typeface
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import io.github.aroum.kazuar.inputmethod.latin.R

/** Retain each view's original family/style so selecting System restores the themed appearance. */
object FontViewStyler {
    /** Used by dialog lists, whose rows are attached after the dialog itself is shown. */
    @JvmStatic fun watchDialog(root: View): Runnable {
        root.setTag(R.id.theme_dialog_root, true)
        return watch(root)
    }

    @JvmStatic fun watch(root: View): Runnable {
        val stopPalette = ThemeViewStyler.watch(root)
        val listener = android.view.ViewTreeObserver.OnGlobalLayoutListener { apply(root) }
        root.viewTreeObserver.addOnGlobalLayoutListener(listener)
        apply(root)
        return Runnable {
            stopPalette.run()
            if (root.viewTreeObserver.isAlive) root.viewTreeObserver.removeOnGlobalLayoutListener(listener)
        }
    }

    @JvmStatic fun apply(root: View) {
        if (root is TextView) {
            val original = root.getTag(R.id.font_original_typeface) as? Typeface
                ?: (root.typeface ?: Typeface.DEFAULT).also {
                    root.setTag(R.id.font_original_typeface, it)
                }
            val selected = CustomFontStore.resolve(root.context, original)
            if (root.typeface != selected) root.typeface = selected
        }
        if (root is ViewGroup) for (i in 0 until root.childCount) apply(root.getChildAt(i))
    }
}
