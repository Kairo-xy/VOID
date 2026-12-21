package com.voidexplorer.app

import com.voidexplorer.app.domain.treemap.SquarifiedTreemapLayout
import com.voidexplorer.app.domain.treemap.TreemapInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SquarifiedTreemapLayoutTest {
    @Test
    fun layout_respectsBoundsAndAreaProportionality() {
        val inputs = listOf(
            TreemapInput("a", "Videos", 600L),
            TreemapInput("b", "Photos", 300L),
            TreemapInput("c", "Docs", 100L),
            TreemapInput("zero", "Empty", 0L)
        )
        val w = 400f
        val h = 300f
        val rects = SquarifiedTreemapLayout.layout(inputs, w, h)

        assertEquals(3, rects.size) // zero-size ignored
        val totalArea = rects.sumOf { it.area.toDouble() }.toFloat()
        assertEquals(w * h, totalArea, 2.0f)

        rects.forEach { r ->
            assertTrue(r.x >= -0.5f && r.y >= -0.5f)
            assertTrue(r.x + r.width <= w + 0.5f)
            assertTrue(r.y + r.height <= h + 0.5f)
        }
        val videosRect = rects.first { it.id == "a" }
        assertEquals(0.6f, videosRect.area / (w * h), 0.02f)
    }

    @Test
    fun layout_groupsSmallTrailingItemsIntoOther() {
        val inputs = (1..40).map { TreemapInput("id_$it", "File $it", if (it <= 3) 1000L else 5L) }
        val rects = SquarifiedTreemapLayout.layout(inputs, 500f, 400f, maxVisibleItems = 10)
        assertTrue(rects.any { it.isGroupedOther && it.label.startsWith("Other — ") })
    }
}
