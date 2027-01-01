// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin.inputlogic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SplitWordTest {
    @Test fun extractsOnlyTheTwoCompleteFragmentsBeforeCursor() {
        val before = "моя клав иатура"
        assertEquals("клав иатура", InputLogic.splitWordBeforeCursor(before, before.length, "иатура"))
        assertNull(InputLogic.splitWordBeforeCursor("клав иатура", 70, "иатура"))
        assertNull(InputLogic.splitWordBeforeCursor("клав иатура", 11, "слово"))
        assertNull(InputLogic.splitWordBeforeCursor("клав  иатура", 12, "иатура"))
        assertNull(InputLogic.splitWordBeforeCursor("foo@clav iatura", 15, "iatura"))
    }
}
