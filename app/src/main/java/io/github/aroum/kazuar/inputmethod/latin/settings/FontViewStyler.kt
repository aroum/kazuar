// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin.settings

import android.graphics.Typeface
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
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
        // Preference rows and asynchronous text appearances can reset fonts after layout.
        val listener = ViewTreeObserver.OnPreDrawListener {
            apply(root)
            true
        }
        root.viewTreeObserver.addOnPreDrawListener(listener)
        apply(root)
        return Runnable {
            stopPalette.run()
            if (root.viewTreeObserver.isAlive) root.viewTreeObserver.removeOnPreDrawListener(listener)
        }
    }

    @JvmStatic fun apply(root: View) {
        apply(root, CustomFontStore.selectedTypeface(root.context))
    }

    private fun apply(root: View, selected: Typeface?) {
        if (root.visibility != View.VISIBLE) return
        if (root is TextView) {
            val original = root.getTag(R.id.font_original_typeface) as? Typeface
                ?: (root.typeface ?: Typeface.DEFAULT).also {
                    root.setTag(R.id.font_original_typeface, it)
                }
            val styled = CustomFontStore.withStyle(selected, original)
            if (root.typeface != styled) root.typeface = styled
        }
        if (root is ViewGroup) for (i in 0 until root.childCount) apply(root.getChildAt(i), selected)
    }
}
