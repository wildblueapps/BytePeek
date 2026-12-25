package com.personal.bytepeek.ui.treemap

import androidx.compose.ui.geometry.Rect
import com.personal.bytepeek.model.FileCategory
import com.personal.bytepeek.model.FileNode
import kotlin.math.max
import kotlin.math.min

sealed class TreemapItem {
    abstract val label: String
    abstract val size: Long
    abstract val category: FileCategory

    data class Node(val fileNode: FileNode) : TreemapItem() {
        override val label: String get() = fileNode.name
        override val size: Long get() = fileNode.size
        override val category: FileCategory get() = fileNode.category
    }

    data class SmallGroup(
        val items: List<FileNode>,
        override val size: Long
    ) : TreemapItem() {
        override val label: String get() = "Small items (${items.size})"
        override val category: FileCategory get() = FileCategory.SMALL_ITEMS
    }
}

data class TreemapTile(
    val item: TreemapItem,
    val rect: Rect
)

/**
 * Pure Kotlin Squarified Treemap layout algorithm (Bruls, Huizing, van Wijk).
 * Groups items smaller than [smallItemThreshold] (default 1.5% of the current folder's size)
 * into a single "Small items" tile to prevent untappable 1px slivers.
 */
object SquarifiedTreemap {

    private const val DEFAULT_SMALL_ITEM_THRESHOLD = 0.015

    fun computeLayout(
        folder: FileNode,
        bounds: Rect,
        smallItemThreshold: Double = DEFAULT_SMALL_ITEM_THRESHOLD
    ): List<TreemapTile> {
        if (bounds.width <= 1f || bounds.height <= 1f) return emptyList()
        val nonEmptyChildren = folder.children.filter { it.size > 0L }
        if (nonEmptyChildren.isEmpty()) return emptyList()

        val totalSize = nonEmptyChildren.sumOf { it.size }.toDouble()
        if (totalSize <= 0.0) return emptyList()

        val largeItems = ArrayList<TreemapItem>()
        val tinyNodes = ArrayList<FileNode>()

        for (child in nonEmptyChildren) {
            val fraction = child.size.toDouble() / totalSize
            if (fraction < smallItemThreshold) {
                tinyNodes.add(child)
            } else {
                largeItems.add(TreemapItem.Node(child))
            }
        }

        val items = when {
            tinyNodes.size >= 2 -> {
                val combinedSize = tinyNodes.sumOf { it.size }
                (largeItems + TreemapItem.SmallGroup(tinyNodes, combinedSize))
                    .sortedByDescending { it.size }
            }
            tinyNodes.size == 1 && largeItems.isNotEmpty() -> {
                val single = tinyNodes.first()
                (largeItems + TreemapItem.SmallGroup(tinyNodes, single.size))
                    .sortedByDescending { it.size }
            }
            else -> {
                nonEmptyChildren.map { TreemapItem.Node(it) }
            }
        }

        val totalArea = bounds.width.toDouble() * bounds.height.toDouble()
        val scaledAreas = items.map { item ->
            item to ((item.size.toDouble() / totalSize) * totalArea)
        }

        val output = ArrayList<TreemapTile>(items.size)
        squarify(
            remaining = scaledAreas,
            currentRow = emptyList(),
            bounds = bounds,
            output = output
        )
        return output
    }

    private fun squarify(
        remaining: List<Pair<TreemapItem, Double>>,
        currentRow: List<Pair<TreemapItem, Double>>,
        bounds: Rect,
        output: MutableList<TreemapTile>
    ) {
        if (remaining.isEmpty()) {
            if (currentRow.isNotEmpty()) {
                layoutRow(currentRow, bounds, output)
            }
            return
        }

        val shortSide = min(bounds.width, bounds.height).toDouble()
        if (shortSide <= 0.0) return

        val next = remaining.first()
        if (currentRow.isEmpty()) {
            squarify(remaining.drop(1), listOf(next), bounds, output)
            return
        }

        val currentWorst = worstAspectRatio(currentRow, shortSide)
        val candidateRow = currentRow + next
        val candidateWorst = worstAspectRatio(candidateRow, shortSide)

        if (candidateWorst <= currentWorst) {
            squarify(remaining.drop(1), candidateRow, bounds, output)
        } else {
            val nextBounds = layoutRow(currentRow, bounds, output)
            squarify(remaining, emptyList(), nextBounds, output)
        }
    }

    private fun worstAspectRatio(
        row: List<Pair<TreemapItem, Double>>,
        sideLength: Double
    ): Double {
        if (row.isEmpty() || sideLength <= 0.0) return Double.POSITIVE_INFINITY
        var sum = 0.0
        var minArea = Double.POSITIVE_INFINITY
        var maxArea = 0.0
        for ((_, area) in row) {
            sum += area
            if (area < minArea) minArea = area
            if (area > maxArea) maxArea = area
        }
        if (minArea <= 0.0 || sum <= 0.0) return Double.POSITIVE_INFINITY
        val s2 = sideLength * sideLength
        val sum2 = sum * sum
        return max((s2 * maxArea) / sum2, sum2 / (s2 * minArea))
    }

    private fun layoutRow(
        row: List<Pair<TreemapItem, Double>>,
        bounds: Rect,
        output: MutableList<TreemapTile>
    ): Rect {
        val rowArea = row.sumOf { it.second }
        if (rowArea <= 0.0) return bounds

        val horizontalSplit = bounds.width >= bounds.height
        return if (horizontalSplit) {
            // Fill a vertical strip along the left edge
            val stripWidth = (rowArea / bounds.height.toDouble()).toFloat().coerceAtMost(bounds.width)
            var y = bounds.top
            for ((item, area) in row) {
                val tileHeight = if (stripWidth > 0f) {
                    (area / stripWidth.toDouble()).toFloat()
                } else 0f
                val bottom = min(bounds.bottom, y + tileHeight)
                output.add(
                    TreemapTile(
                        item = item,
                        rect = Rect(bounds.left, y, bounds.left + stripWidth, bottom)
                    )
                )
                y = bottom
            }
            Rect(bounds.left + stripWidth, bounds.top, bounds.right, bounds.bottom)
        } else {
            // Fill a horizontal strip along the top edge
            val stripHeight = (rowArea / bounds.width.toDouble()).toFloat().coerceAtMost(bounds.height)
            var x = bounds.left
            for ((item, area) in row) {
                val tileWidth = if (stripHeight > 0f) {
                    (area / stripHeight.toDouble()).toFloat()
                } else 0f
                val right = min(bounds.right, x + tileWidth)
                output.add(
                    TreemapTile(
                        item = item,
                        rect = Rect(x, bounds.top, right, bounds.top + stripHeight)
                    )
                )
                x = right
            }
            Rect(bounds.left, bounds.top + stripHeight, bounds.right, bounds.bottom)
        }
    }
}
