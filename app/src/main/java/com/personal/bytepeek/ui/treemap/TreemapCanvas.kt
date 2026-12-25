package com.personal.bytepeek.ui.treemap

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.bytepeek.model.FileNode
import com.personal.bytepeek.util.formatBytes

@Composable
fun TreemapCanvas(
    folder: FileNode,
    onItemClick: (TreemapItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val surfaceBackground = MaterialTheme.colorScheme.surfaceContainerLowest

    BoxWithConstraints(modifier = modifier) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        val tiles = remember(folder, widthPx, heightPx) {
            SquarifiedTreemap.computeLayout(
                folder = folder,
                bounds = Rect(0f, 0f, widthPx, heightPx)
            )
        }

        val gapPx = with(density) { 1.5.dp.toPx() }
        val cornerPx = with(density) { 5.dp.toPx() }
        val textPaddingPx = with(density) { 6.dp.toPx() }
        val minWidthForLabelPx = with(density) { 54.dp.toPx() }
        val minHeightForSingleLinePx = with(density) { 26.dp.toPx() }
        val minHeightForTwoLinesPx = with(density) { 42.dp.toPx() }

        val titleStyle = TextStyle(
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 14.sp
        )
        val sizeStyle = TextStyle(
            color = Color.White.copy(alpha = 0.86f),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Normal,
            lineHeight = 13.sp
        )

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(tiles) {
                    detectTapGestures { offset ->
                        val tapped = tiles.firstOrNull { tile ->
                            tile.rect.contains(offset)
                        }
                        if (tapped != null) {
                            onItemClick(tapped.item)
                        }
                    }
                }
        ) {
            drawRect(color = surfaceBackground)

            for (tile in tiles) {
                val insetLeft = tile.rect.left + gapPx
                val insetTop = tile.rect.top + gapPx
                val insetWidth = (tile.rect.width - gapPx * 2f).coerceAtLeast(0f)
                val insetHeight = (tile.rect.height - gapPx * 2f).coerceAtLeast(0f)
                if (insetWidth <= 0.5f || insetHeight <= 0.5f) continue

                val category = tile.item.category
                val topLeft = Offset(insetLeft, insetTop)
                val tileSize = Size(insetWidth, insetHeight)
                val radius = CornerRadius(cornerPx, cornerPx)

                drawRoundRect(
                    color = category.fillColor,
                    topLeft = topLeft,
                    size = tileSize,
                    cornerRadius = radius
                )

                drawRoundRect(
                    color = category.borderColor,
                    topLeft = topLeft,
                    size = tileSize,
                    cornerRadius = radius,
                    style = Stroke(width = 1.dp.toPx())
                )

                // Only render labels inside rectangles large enough to display them cleanly
                if (insetWidth >= minWidthForLabelPx && insetHeight >= minHeightForSingleLinePx) {
                    val availW = (insetWidth - textPaddingPx * 2f).toInt().coerceAtLeast(1)
                    val availH = (insetHeight - textPaddingPx * 2f).toInt().coerceAtLeast(1)

                    clipRect(
                        left = insetLeft + textPaddingPx * 0.5f,
                        top = insetTop + textPaddingPx * 0.5f,
                        right = insetLeft + insetWidth - textPaddingPx * 0.5f,
                        bottom = insetTop + insetHeight - textPaddingPx * 0.5f
                    ) {
                        val isDir = (tile.item as? TreemapItem.Node)?.fileNode?.isDirectory == true
                        val displayName = if (isDir) "${tile.item.label}/" else tile.item.label

                        val nameLayout = textMeasurer.measure(
                            text = displayName,
                            style = titleStyle,
                            overflow = TextOverflow.Ellipsis,
                            maxLines = 1,
                            constraints = Constraints(maxWidth = availW, maxHeight = availH)
                        )

                        drawText(
                            textLayoutResult = nameLayout,
                            topLeft = Offset(insetLeft + textPaddingPx, insetTop + textPaddingPx)
                        )

                        if (insetHeight >= minHeightForTwoLinesPx) {
                            val sizeText = formatBytes(tile.item.size)
                            val sizeTop = insetTop + textPaddingPx + nameLayout.size.height + 2.dp.toPx()
                            val remainingH = (insetTop + insetHeight - textPaddingPx - sizeTop)
                                .toInt()
                                .coerceAtLeast(0)
                            if (remainingH > 0) {
                                val sizeLayout = textMeasurer.measure(
                                    text = sizeText,
                                    style = sizeStyle,
                                    overflow = TextOverflow.Ellipsis,
                                    maxLines = 1,
                                    constraints = Constraints(maxWidth = availW, maxHeight = remainingH)
                                )
                                drawText(
                                    textLayoutResult = sizeLayout,
                                    topLeft = Offset(insetLeft + textPaddingPx, sizeTop)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
