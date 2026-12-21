package com.voidexplorer.app.domain.clean

import com.voidexplorer.app.core.model.VoidFileNode

data class DuplicateGroup(
    val sha256: String,
    val sizeBytes: Long,
    val files: List<VoidFileNode>
) {
    val reclaimableBytes: Long
        get() = if (files.size > 1) sizeBytes * (files.size - 1) else 0L
}

data class DuplicateScanProgress(
    val stage: Int, // 1 = size grouping, 2 = partial hash, 3 = full hash
    val stageLabel: String,
    val processed: Int,
    val total: Int
)

interface DuplicateHashProvider {
    /**
     * Stage 2: SHA-256 of first 64 KB + last 64 KB.
     */
    suspend fun computePartialHash(node: VoidFileNode): String?

    /**
     * Stage 3: Full streaming SHA-256 in fixed 64 KB buffers.
     */
    suspend fun computeFullHash(node: VoidFileNode): String?
}

/**
 * 3-stage duplicate finder:
 *   1. Group candidates by exact sizeBytes (> 0)
 *   2. Partial SHA-256 (first 64 KB + last 64 KB) to eliminate non-matches rapidly
 *   3. Full streaming SHA-256 only for partial-hash collisions
 */
class DuplicateDetector(private val hashProvider: DuplicateHashProvider) {

    suspend fun findDuplicates(
        candidates: List<VoidFileNode>,
        onProgress: (DuplicateScanProgress) -> Unit = {}
    ): List<DuplicateGroup> {
        // Stage 1: exact size grouping (> 0 bytes, non-directories)
        onProgress(DuplicateScanProgress(1, "Grouping by exact file size", 0, candidates.size))
        val sizeGroups = candidates
            .asSequence()
            .filter { !it.isDirectory && it.sizeBytes > 0L }
            .groupBy { it.sizeBytes }
            .filter { it.value.size > 1 }

        val stage1Survivors = sizeGroups.values.flatten()
        if (stage1Survivors.isEmpty()) return emptyList()

        // Stage 2: partial SHA-256 (head 64 KB + tail 64 KB)
        val partialBuckets = mutableMapOf<Pair<Long, String>, MutableList<VoidFileNode>>()
        stage1Survivors.forEachIndexed { index, node ->
            onProgress(DuplicateScanProgress(2, "Computing partial hashes", index + 1, stage1Survivors.size))
            val partial = hashProvider.computePartialHash(node) ?: return@forEachIndexed
            partialBuckets.getOrPut(node.sizeBytes to partial) { mutableListOf() }.add(node)
        }

        val stage2Survivors = partialBuckets.values
            .filter { it.size > 1 }
            .flatten()
        if (stage2Survivors.isEmpty()) return emptyList()

        // Stage 3: full streaming SHA-256 only on partial-hash collisions
        val fullBuckets = mutableMapOf<Pair<Long, String>, MutableList<VoidFileNode>>()
        stage2Survivors.forEachIndexed { index, node ->
            onProgress(DuplicateScanProgress(3, "Verifying full SHA-256", index + 1, stage2Survivors.size))
            val full = hashProvider.computeFullHash(node) ?: return@forEachIndexed
            fullBuckets.getOrPut(node.sizeBytes to full) { mutableListOf() }.add(node)
        }

        return fullBuckets
            .filter { it.value.size > 1 }
            .map { (key, files) ->
                DuplicateGroup(
                    sha256 = key.second,
                    sizeBytes = key.first,
                    files = files.sortedBy { it.displayName.lowercase() }
                )
            }
            .sortedByDescending { it.reclaimableBytes }
    }
}
