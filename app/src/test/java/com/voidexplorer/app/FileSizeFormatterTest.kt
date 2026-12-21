package com.voidexplorer.app

import com.voidexplorer.app.core.model.VoidFileCategory
import com.voidexplorer.app.core.util.FileSizeFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FileSizeFormatterTest {
    @Test
    fun formatBytes_handlesUnitsAndNegatives() {
        assertEquals("0 B", FileSizeFormatter.formatBytes(-50L))
        assertEquals("512 B", FileSizeFormatter.formatBytes(512L))
        assertEquals("1 KB", FileSizeFormatter.formatBytes(1024L))
        assertEquals("1.5 MB", FileSizeFormatter.formatBytes((1.5 * 1024 * 1024).toLong()))
        assertEquals("2 GB", FileSizeFormatter.formatBytes(2L * 1024 * 1024 * 1024))
    }

    @Test
    fun formatSignedDelta_formatsPositiveNegativeZero() {
        assertEquals("0 B", FileSizeFormatter.formatSignedDelta(0L))
        assertEquals("+2 KB", FileSizeFormatter.formatSignedDelta(2048L))
        assertEquals("-1 MB", FileSizeFormatter.formatSignedDelta(-1024L * 1024L))
    }

    @Test
    fun parseSizeToken_parsesValidSizes() {
        assertEquals(100L * 1024L * 1024L, FileSizeFormatter.parseSizeToken("100MB"))
        assertEquals(5L * 1024L * 1024L, FileSizeFormatter.parseSizeToken("5mb"))
        assertEquals(2L * 1024L * 1024L * 1024L, FileSizeFormatter.parseSizeToken("2 GB"))
        assertNull(FileSizeFormatter.parseSizeToken("abc"))
    }

    @Test
    fun classifyCategory_mapsExtensionsProperly() {
        assertEquals(VoidFileCategory.IMAGES, FileSizeFormatter.classifyCategory("jpg"))
        assertEquals(VoidFileCategory.VIDEOS, FileSizeFormatter.classifyCategory("mp4"))
        assertEquals(VoidFileCategory.AUDIO, FileSizeFormatter.classifyCategory("flac"))
        assertEquals(VoidFileCategory.DOCUMENTS, FileSizeFormatter.classifyCategory("pdf"))
        assertEquals(VoidFileCategory.ARCHIVES, FileSizeFormatter.classifyCategory("zip"))
        assertEquals(VoidFileCategory.APKS, FileSizeFormatter.classifyCategory("apk"))
        assertEquals(VoidFileCategory.OTHER, FileSizeFormatter.classifyCategory("xyz"))
    }
}
