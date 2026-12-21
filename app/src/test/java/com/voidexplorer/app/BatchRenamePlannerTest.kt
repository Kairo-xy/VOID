package com.voidexplorer.app

import com.voidexplorer.app.domain.lab.BatchRenameOptions
import com.voidexplorer.app.domain.lab.BatchRenamePlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BatchRenamePlannerTest {
    @Test
    fun plan_appliesPrefixSuffixFindReplaceAndNumbering() {
        val items = listOf("u1" to "old_img.png", "u2" to "old_pic.png")
        val plan = BatchRenamePlanner.plan(
            items,
            BatchRenameOptions(
                prefix = "v_",
                suffix = "_final",
                findText = "old_",
                replaceText = "",
                useNumbering = true,
                startNumber = 1,
                paddingDigits = 2
            )
        )
        assertTrue(plan.all { it.isValid })
        assertEquals("v_img_final_01.png", plan[0].newName)
        assertEquals("v_pic_final_02.png", plan[1].newName)
    }

    @Test
    fun plan_detectsCollisionsAndInvalidChars() {
        val items = listOf("u1" to "a.txt", "u2" to "b.txt")
        val collision = BatchRenamePlanner.plan(items, BatchRenameOptions(findText = "b", replaceText = "a"))
        assertFalse(collision[0].isValid)
        assertFalse(collision[1].isValid)

        val invalid = BatchRenamePlanner.plan(listOf("u1" to "a.txt"), BatchRenameOptions(prefix = "../"))
        assertFalse(invalid[0].isValid)
    }
}
