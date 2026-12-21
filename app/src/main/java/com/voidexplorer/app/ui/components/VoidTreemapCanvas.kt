package com.voidexplorer.app.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.onSizeChanged
import com.voidexplorer.app.core.util.FileSizeFormatter
import com.voidexplorer.app.domain.treemap.SquarifiedTreemapLayout
import com.voidexplorer.app.domain.treemap.TreemapInput
import com.voidexplorer.app.domain.treemap.TreemapRect
import com.voidexplorer.app.ui.theme.VoidThemeTokens

private fun treemapColor(key: String, accent: Color, isDark: Boolean): Color {
    return when (key.lowercase()) {
        "video", "videos" -> Color(0xFF1F3B4D)
        "image", "images" -> Color(0xFF1E3A34)
        "audio" -> Color(0xFF2D2A4A)
        "doc", "documents" -> Color(0xFF3A3528)
        "archive", "archives" -> Color(0xFF3E2930)
        "apk", "apks" -> Color(0xFF263B26)
        "folder" -> if (isDark) Color(0xFF161A20) else Color(0xFFDDE4EE)
        else -> accent.copy(alpha = 0.22f)
    }
}

@Composable
fun VoidTreemapCanvas(
    items: List<TreemapInput>,
    onRectClick: (TreemapRect) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = VoidThemeTokens.palette
    val corner = VoidThemeTokens.corner.cardDp.dp
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    val rects = remember(items, canvasSize) {
        if (canvasSize.width <= 0 || canvasSize.height <= 0) emptyList()
        else SquarifiedTreemapLayout.layout(
            inputs = items,
            boundsWidth = canvasSize.width.toFloat(),
            boundsHeight = canvasSize.height.toFloat()
        )
    }

    val titlePaint = remember(palette.primaryText) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    }
    val subPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(200, 180, 180, 180)
            textSize = 22f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(corner))
            .background(palette.secondaryCanvas)
            .border(1.dp, palette.border, RoundedCornerShape(corner))
            .onSizeChanged { canvasSize = it }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(rects) {
                    detectTapGestures { offset ->
                        val hit = rects.firstOrNull { r ->
                            offset.x >= r.x && offset.x <= r.x + r.width &&
                                offset.y >= r.y && offset.y <= r.y + r.height
                        }
                        if (hit != null) onRectClick(hit)
                    }
                }
        ) {
            val gap = 2.dp.toPx()
            val radius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            titlePaint.textSize = 11.5.sp.toPx()
            subPaint.textSize = 9.5.sp.toPx()

            for (rect in rects) {
                val rw = (rect.width - gap).coerceAtLeast(0f)
                val rh = (rect.height - gap).coerceAtLeast(0f)
                if (rw <= 2f || rh <= 2f) continue

                val fill = if (rect.isGroupedOther) palette.elevatedSurface else treemapColor(rect.colorKey, palette.accent, palette.isDark)
                val topLeft = Offset(rect.x + gap / 2f, rect.y + gap / 2f)
                val rectSize = Size(rw, rh)

                drawRoundRect(color = fill, topLeft = topLeft, size = rectSize, cornerRadius = radius)
                drawRoundRect(
                    color = if (rect.isDirectory) palette.accent.copy(alpha = 0.45f) else palette.border,
                    topLeft = topLeft,
                    size = rectSize,
                    cornerRadius = radius,
                    style = Stroke(width = 1.dp.toPx())
                )

                // Label culling for 60fps legibility
                if (rw > 64.dp.toPx() && rh > 34.dp.toPx()) {
                    val pad = 8.dp.toPx()
                    val maxChars = ((rw - pad * 2) / (6.5.dp.toPx())).toInt().coerceAtLeast(3)
                    val label = if (rect.label.length > maxChars) rect.label.take(maxChars - 1) + "…" else rect.label
                    drawContext.canvas.nativeCanvas.drawText(
                        label,
                        topLeft.x + pad,
                        topLeft.y + pad + titlePaint.textSize,
                        titlePaint
                    )
                    if (rh > 52.dp.toPx()) {
                        drawContext.canvas.nativeCanvas.drawText(
                            FileSizeFormatter.formatBytes(rect.valueBytes),
                            topLeft.x + pad,
                            topLeft.y + pad + titlePaint.textSize + subPaint.textSize + 4.dp.toPx(),
                            subPaint
                        )
                    }
                }
            }
        }
    }
}
