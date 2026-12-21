package com.voidexplorer.app.domain.treemap

import kotlin.math.max
import kotlin.math.min

data class TreemapInput(
    val id: String,
    val label: String,
    val valueBytes: Long,
    val isDirectory: Boolean = false,
    val colorKey: String = "other"
)

data class TreemapRect(
    val id: String,
    val label: String,
    val valueBytes: Long,
    val isDirectory: Boolean,
    val colorKey: String,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val isGroupedOther: Boolean = false,
    val groupedCount: Int = 1
) {
    val area: Float get() = max(0f, width) * max(0f, height)
}

/**
 * Pure Kotlin squarified treemap layout (Bruls, Huizing, van Wijk).
 * Groups very small trailing entries into a single "Other — X items" cell to keep 60fps legibility.
 */
object SquarifiedTreemapLayout {

    fun layout(
        inputs: List<TreemapInput>,
        boundsWidth: Float,
        boundsHeight: Float,
        maxVisibleItems: Int = 24,
        minFractionForIndividual: Float = 0.015f
    ): List<TreemapRect> {
        if (boundsWidth <= 0f || boundsHeight <= 0f) return emptyList()
        val positive = inputs.filter { it.valueBytes > 0L }.sortedByDescending { it.valueBytes }
        if (positive.isEmpty()) return emptyList()

        val totalBytes = positive.sumOf { it.valueBytes.toDouble() }
        if (totalBytes <= 0.0) return emptyList()

        // Group tail items into "Other — X items"
        val prepared = mutableListOf<TreemapInput>()
        val grouped = mutableListOf<TreemapInput>()
        for (item in positive) {
            val fraction = item.valueBytes.toDouble() / totalBytes
            if (prepared.size < maxVisibleItems && (fraction >= minFractionForIndividual || prepared.size < 4)) {
                prepared.add(item)
            } else {
                grouped.add(item)
            }
        }
        val groupedMeta = mutableMapOf<String, Int>()
        if (grouped.isNotEmpty()) {
            val groupedBytes = grouped.sumOf { it.valueBytes }
            val otherId = "__void_treemap_other__"
            groupedMeta[otherId] = grouped.size
            prepared.add(
                TreemapInput(
                    id = otherId,
                    label = "Other — ${grouped.size} items",
                    valueBytes = groupedBytes,
                    isDirectory = false,
                    colorKey = "other"
                )
            )
        }

        val sortedPrepared = prepared.sortedByDescending { it.valueBytes }
        val totalArea = (boundsWidth * boundsHeight).toDouble()
        val scaled = sortedPrepared.map { item ->
            ScaledItem(
                input = item,
                area = (item.valueBytes.toDouble() / totalBytes) * totalArea
            )
        }

        val results = mutableListOf<TreemapRect>()
        squarify(
            remaining = scaled,
            row = mutableListOf(),
            x = 0f,
            y = 0f,
            w = boundsWidth,
            h = boundsHeight,
            out = results,
            groupedMeta = groupedMeta
        )
        return results
    }

    private data class ScaledItem(val input: TreemapInput, val area: Double)

    private fun squarify(
        remaining: List<ScaledItem>,
        row: MutableList<ScaledItem>,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        out: MutableList<TreemapRect>,
        groupedMeta: Map<String, Int>
    ) {
        if (remaining.isEmpty()) {
            layoutRow(row, x, y, w, h, out, groupedMeta)
            return
        }
        val side = min(w, h).toDouble()
        if (side <= 0.0) return

        val candidate = remaining.first()
        if (row.isEmpty()) {
            row.add(candidate)
            squarify(remaining.drop(1), row, x, y, w, h, out, groupedMeta)
            return
        }

        val currentWorst = worstAspectRatio(row, side)
        val nextWorst = worstAspectRatio(row + candidate, side)
        if (nextWorst <= currentWorst) {
            row.add(candidate)
            squarify(remaining.drop(1), row, x, y, w, h, out, groupedMeta)
        } else {
            val rect = layoutRow(row, x, y, w, h, out, groupedMeta)
            squarify(remaining, mutableListOf(), rect.x, rect.y, rect.w, rect.h, out, groupedMeta)
        }
    }

    private data class Bounds(val x: Float, val y: Float, val w: Float, val h: Float)

    private fun worstAspectRatio(row: List<ScaledItem>, sideLength: Double): Double {
        if (row.isEmpty() || sideLength <= 0.0) return Double.MAX_VALUE
        var sum = 0.0
        var minArea = Double.MAX_VALUE
        var maxArea = 0.0
        for (item in row) {
            val a = item.area
            sum += a
            if (a < minArea) minArea = a
            if (a > maxArea) maxArea = a
        }
        if (sum <= 0.0 || minArea <= 0.0) return Double.MAX_VALUE
        val s2 = sideLength * sideLength
        val sum2 = sum * sum
        return max((s2 * maxArea) / sum2, sum2 / (s2 * minArea))
    }

    private fun layoutRow(
        row: List<ScaledItem>,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        out: MutableList<TreemapRect>,
        groupedMeta: Map<String, Int>
    ): Bounds {
        if (row.isEmpty()) return Bounds(x, y, w, h)
        val rowArea = row.sumOf { it.area }
        val horizontal = w >= h

        return if (horizontal) {
            val rowWidth = if (h > 0f) (rowArea / h.toDouble()).toFloat().coerceIn(0f, w) else 0f
            var curY = y
            for ((idx, item) in row.withIndex()) {
                val cellH = if (idx == row.lastIndex) {
                    (y + h - curY).coerceAtLeast(0f)
                } else if (rowArea > 0.0) {
                    ((item.area / rowArea) * h.toDouble()).toFloat().coerceIn(0f, y + h - curY)
                } else 0f
                out.add(item.input.toRect(x, curY, rowWidth, cellH, groupedMeta))
                curY += cellH
            }
            Bounds(x + rowWidth, y, (w - rowWidth).coerceAtLeast(0f), h)
        } else {
            val rowHeight = if (w > 0f) (rowArea / w.toDouble()).toFloat().coerceIn(0f, h) else 0f
            var curX = x
            for ((idx, item) in row.withIndex()) {
                val cellW = if (idx == row.lastIndex) {
                    (x + w - curX).coerceAtLeast(0f)
                } else if (rowArea > 0.0) {
                    ((item.area / rowArea) * w.toDouble()).toFloat().coerceIn(0f, x + w - curX)
                } else 0f
                out.add(item.input.toRect(curX, y, cellW, rowHeight, groupedMeta))
                curX += cellW
            }
            Bounds(x, y + rowHeight, w, (h - rowHeight).coerceAtLeast(0f))
        }
    }

    private fun TreemapInput.toRect(
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        groupedMeta: Map<String, Int>
    ): TreemapRect {
        val groupedCount = groupedMeta[id] ?: 1
        return TreemapRect(
            id = id,
            label = label,
            valueBytes = valueBytes,
            isDirectory = isDirectory,
            colorKey = colorKey,
            x = x,
            y = y,
            width = w,
            height = h,
            isGroupedOther = groupedMeta.containsKey(id),
            groupedCount = groupedCount
        )
    }
}
