// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin.settings

import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test

class FontMetadataTest {
    private fun font(vararg names: Pair<Int, String>, otf: Boolean = false): ByteArray {
        val strings = names.map { it.second.toByteArray(StandardCharsets.UTF_16BE) }
        val storage = 6 + 12 * names.size
        val data = ByteBuffer.allocate(28 + storage + strings.sumOf { it.size })
        data.putInt(if (otf) 0x4f54544f else 0x00010000).putShort(1).put(ByteArray(6))
        data.putInt(0x6e616d65).putInt(0).putInt(28).putInt(data.capacity() - 28)
        data.putShort(0).putShort(names.size.toShort()).putShort(storage.toShort())
        var offset = 0
        for (i in names.indices) {
            data.putShort(3).putShort(1).putShort(0x0409).putShort(names[i].first.toShort())
                .putShort(strings[i].size.toShort()).putShort(offset.toShort())
            offset += strings[i].size
        }
        strings.forEach { data.put(it) }
        return data.array()
    }

    @Test fun fullNameWinsOverFamilyForTtfAndOtf() {
        for (otf in listOf(false, true)) {
            assertEquals("Example Nerd Font Bold", FontMetadata.name(font(
                1 to "Example", 16 to "Example Nerd Font", 4 to "Example Nerd Font Bold", otf = otf)))
        }
    }

    @Test fun unicodeFamilyIsUsedWhenFullNameIsMissing() {
        assertEquals("Шрифт", FontMetadata.name(font(1 to "Legacy", 16 to "Шрифт")))
    }

    @Test fun invalidOffsetsAndTruncatedTablesReturnNoName() {
        val data = font(4 to "Example")
        ByteBuffer.wrap(data).putInt(20, -1)
        assertNull(FontMetadata.name(data))
        assertNull(FontMetadata.name(ByteArray(5)))
        val truncated = font(4 to "Example").copyOf(35)
        assertNull(FontMetadata.name(truncated))
        assertNull(FontMetadata.name(font(4 to "Bad\u0000name")))
    }

    @Test fun existingFileUsesMetadataInsteadOfItsFilename() {
        val file = Files.createTempFile("unrelated-filename", ".ttf").toFile()
        try {
            file.writeBytes(font(4 to "Real Font Name"))
            assertEquals("Real Font Name", FontMetadata.name(file))
        } finally { file.delete() }
    }
}
