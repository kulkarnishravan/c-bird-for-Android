package com.example

import com.example.data.FileCategory
import com.example.data.FileFormatting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `sanitizeName rejects traversal and blank strings`() {
        assertNull(FileFormatting.sanitizeName(""))
        assertNull(FileFormatting.sanitizeName("   "))
        assertNull(FileFormatting.sanitizeName("."))
        assertNull(FileFormatting.sanitizeName(".."))
        assertNull(FileFormatting.sanitizeName("folder/file.txt"))
        assertNull(FileFormatting.sanitizeName("folder\\file.txt"))
        assertEquals("Notes.md", FileFormatting.sanitizeName("  Notes.md  "))
    }

    @Test
    fun `makeUniqueName appends numbered suffix preserving extension`() {
        val existing = setOf("Report.txt", "Report (1).txt", "Projects")
        assertEquals("Report (2).txt", FileFormatting.makeUniqueName("Report.txt", existing, isDirectory = false))
        assertEquals("Projects (1)", FileFormatting.makeUniqueName("Projects", existing, isDirectory = true))
        assertEquals("New.md", FileFormatting.makeUniqueName("New.md", existing, isDirectory = false))
    }

    @Test
    fun `formatSize formats bytes to human readable units`() {
        assertEquals("512 B", FileFormatting.formatSize(512))
        assertEquals("1.5 KB", FileFormatting.formatSize(1536))
        assertEquals("2.0 MB", FileFormatting.formatSize(2L * 1024L * 1024L))
    }

    @Test
    fun `categorize maps file extensions accurately`() {
        assertEquals(FileCategory.FOLDER, FileFormatting.categorize("", isDirectory = true))
        assertEquals(FileCategory.TEXT, FileFormatting.categorize("md", isDirectory = false))
        assertEquals(FileCategory.CODE, FileFormatting.categorize("kt", isDirectory = false))
        assertEquals(FileCategory.IMAGE, FileFormatting.categorize("png", isDirectory = false))
        assertEquals(FileCategory.ARCHIVE, FileFormatting.categorize("zip", isDirectory = false))
    }
}
