package com.voidexplorer.app

import com.voidexplorer.app.core.model.VoidFileNode
import com.voidexplorer.app.core.model.VoidFileSource
import com.voidexplorer.app.domain.clean.DuplicateDetector
import com.voidexplorer.app.domain.clean.DuplicateHashProvider
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class DuplicateDetectorTest {
    @Test
    fun findDuplicates_executesAllThreeStagesAndEliminatesFalsePositives() = runTest {
        val partialCalls = mutableListOf<String>()
        val fullCalls = mutableListOf<String>()

        val partialMap = mapOf(
            "a" to "PART_X",
            "b" to "PART_X",
            "c" to "PART_X", // collides partially with a & b
            "d" to "PART_Y"
        )
        val fullMap = mapOf(
            "a" to "FULL_TRUE",
            "b" to "FULL_TRUE",
            "c" to "FULL_DIFF"
        )

        val detector = DuplicateDetector(object : DuplicateHashProvider {
            override suspend fun computePartialHash(node: VoidFileNode): String? {
                partialCalls.add(node.id)
                return partialMap[node.id]
            }

            override suspend fun computeFullHash(node: VoidFileNode): String? {
                fullCalls.add(node.id)
                return fullMap[node.id]
            }
        })

        val candidates = listOf(
            node("a", 1000L),
            node("b", 1000L),
            node("c", 1000L),
            node("d", 1000L),
            node("unique", 999L),
            node("empty", 0L)
        )

        val groups = detector.findDuplicates(candidates)
        // unique & empty never enter partial hashing
        assertEquals(4, partialCalls.size)
        // d eliminated after partial stage
        assertEquals(3, fullCalls.size)
        // Only a & b match full SHA-256
        assertEquals(1, groups.size)
        assertEquals(listOf("a", "b"), groups.first().files.map { it.id })
        assertEquals(1000L, groups.first().reclaimableBytes)
    }

    private fun node(id: String, size: Long) = VoidFileNode(
        id = id,
        uri = "content://$id",
        displayName = "$id.bin",
        parentUri = null,
        isDirectory = false,
        mimeType = "application/octet-stream",
        extension = "bin",
        sizeBytes = size,
        lastModifiedMs = 0L,
        source = VoidFileSource.SAF
    )
}
