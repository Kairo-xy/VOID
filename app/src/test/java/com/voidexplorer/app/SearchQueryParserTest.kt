package com.voidexplorer.app

import com.voidexplorer.app.core.model.VoidFileCategory
import com.voidexplorer.app.core.model.VoidFileNode
import com.voidexplorer.app.core.model.VoidFileSource
import com.voidexplorer.app.domain.search.SearchQueryParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchQueryParserTest {
    @Test
    fun parseAndMatch_combinedQuery() {
        val now = 1_700_000_000_000L
        val q = SearchQueryParser.parse("type:pdf size:>10MB name:report modified:30d", nowMs = now)
        assertEquals(VoidFileCategory.DOCUMENTS, q.category)
        assertEquals("pdf", q.extension)
        assertEquals("report", q.nameContains)
        assertEquals(10L * 1024L * 1024L, q.minSizeBytes)

        val matchNode = VoidFileNode(
            id = "1",
            uri = "content://1",
            displayName = "Q4_Report.pdf",
            parentUri = null,
            isDirectory = false,
            mimeType = "application/pdf",
            extension = "pdf",
            sizeBytes = 15L * 1024L * 1024L,
            lastModifiedMs = now - (5L * 86_400_000L),
            source = VoidFileSource.SAF
        )
        val tooSmall = matchNode.copy(sizeBytes = 2L * 1024L * 1024L)
        val tooOld = matchNode.copy(lastModifiedMs = now - (45L * 86_400_000L))

        assertTrue(SearchQueryParser.matches(matchNode, q))
        assertFalse(SearchQueryParser.matches(tooSmall, q))
        assertFalse(SearchQueryParser.matches(tooOld, q))
    }
}
