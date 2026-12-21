package com.voidexplorer.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Queue
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Canvas
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.voidexplorer.app.core.model.ConflictResolution
import com.voidexplorer.app.core.model.SystemStorageInfo
import com.voidexplorer.app.core.model.VoidFileCategory
import com.voidexplorer.app.core.model.VoidFileNode
import com.voidexplorer.app.core.util.FileSizeFormatter
import com.voidexplorer.app.data.ops.FileOperationStatus
import com.voidexplorer.app.data.ops.FileOperationTask
import com.voidexplorer.app.ui.theme.VoidMotion
import com.voidexplorer.app.ui.theme.VoidThemeTokens
import com.voidexplorer.app.ui.theme.tabular

data class VoidNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

@Composable
fun VoidTopBar(
    title: String,
    subtitle: String? = null,
    activeQueueCount: Int = 0,
    onSearchClick: () -> Unit,
    onQueueClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = VoidThemeTokens.palette
    Surface(
        color = palette.canvas,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.tertiaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onSearchClick,
                    modifier = Modifier.semantics { contentDescription = "Universal Search" }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = palette.primaryText
                    )
                }
                Box {
                    IconButton(
                        onClick = onQueueClick,
                        modifier = Modifier.semantics { contentDescription = "Active Operations Queue" }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Queue,
                            contentDescription = null,
                            tint = if (activeQueueCount > 0) palette.accent else palette.secondaryText
                        )
                    }
                    if (activeQueueCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 8.dp, end = 8.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(palette.accent)
                        )
                    }
                }
                IconButton(
                    onClick = onSettingsClick,
                    modifier = Modifier.semantics { contentDescription = "Settings" }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        tint = palette.secondaryText
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(palette.border.copy(alpha = 0.6f))
            )
        }
    }
}

@Composable
fun VoidBottomBar(
    items: List<VoidNavItem>,
    selectedRoute: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = VoidThemeTokens.palette
    val settings = VoidThemeTokens.settings
    val corner = VoidThemeTokens.corner.cardDp.dp.coerceAtLeast(16.dp)
    val haptics = LocalHapticFeedback.current
    val selectedIndex = remember(items, selectedRoute) {
        items.indexOfFirst { it.route == selectedRoute }.coerceAtLeast(0)
    }

    Surface(
        color = palette.canvas,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(corner))
                    .background(palette.surface.copy(alpha = 0.96f))
                    .border(1.dp, palette.border, RoundedCornerShape(corner))
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            ) {
                val itemCount = items.size.coerceAtLeast(1)
                val tabWidth = maxWidth / itemCount
                val indicatorOffset by animateDpAsState(
                    targetValue = tabWidth * selectedIndex,
                    animationSpec = VoidMotion.pillSpring(settings.reducedMotion),
                    label = "pill_offset"
                )

                // Sliding active pill (layout-phase offset avoids recomposition during drag/spring)
                Box(
                    modifier = Modifier
                        .offset { IntOffset(x = indicatorOffset.roundToPx(), y = 0) }
                        .width(tabWidth)
                        .height(50.dp)
                        .padding(horizontal = 2.dp)
                        .clip(RoundedCornerShape((corner - 4.dp).coerceAtLeast(10.dp)))
                        .background(palette.accent.copy(alpha = 0.14f))
                        .border(
                            width = 0.75.dp,
                            color = palette.accent.copy(alpha = 0.35f),
                            shape = RoundedCornerShape((corner - 4.dp).coerceAtLeast(10.dp))
                        )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEach { item ->
                        val selected = item.route == selectedRoute
                        val fg by animateColorAsState(
                            targetValue = if (selected) palette.accent else palette.secondaryText,
                            animationSpec = tween(durationMillis = VoidMotion.tabFadeDuration(settings.reducedMotion)),
                            label = "tab_fg"
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (selected && !settings.reducedMotion) 1.08f else 1f,
                            animationSpec = VoidMotion.pillSpring(settings.reducedMotion),
                            label = "tab_scale"
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    if (item.route != selectedRoute) {
                                        if (settings.hapticsEnabled) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        onSelect(item.route)
                                    }
                                }
                                .padding(vertical = 6.dp)
                                .semantics { contentDescription = item.label },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = fg,
                                modifier = Modifier
                                    .size(20.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = fg,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VoidStorageRingCard(
    systemInfo: SystemStorageInfo,
    scannedBytes: Long,
    scannedFiles: Int,
    lastScanLabel: String,
    isScanning: Boolean,
    onScanClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = VoidThemeTokens.palette
    val corner = VoidThemeTokens.corner.cardDp.dp
    val reducedMotion = VoidThemeTokens.settings.reducedMotion
    val animatedFraction by animateFloatAsState(
        targetValue = systemInfo.usedFraction,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 550),
        label = "storage_ring"
    )
    val scannedFraction = if (systemInfo.totalBytes > 0L) {
        (scannedBytes.toDouble() / systemInfo.totalBytes.toDouble()).toFloat().coerceIn(0f, 1f)
    } else 0f

    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(corner),
        border = BorderStroke(1.dp, palette.border),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(104.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                    val stroke = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(
                        color = palette.border,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = stroke
                    )
                    drawArc(
                        color = palette.accent.copy(alpha = 0.35f),
                        startAngle = -90f,
                        sweepAngle = animatedFraction * 360f,
                        useCenter = false,
                        style = stroke
                    )
                    if (scannedFraction > 0f) {
                        drawArc(
                            color = palette.accent,
                            startAngle = -90f,
                            sweepAngle = scannedFraction * 360f,
                            useCenter = false,
                            style = stroke
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${(systemInfo.usedFraction * 100).toInt()}%",
                        style = MaterialTheme.typography.titleLarge.tabular(),
                        color = palette.primaryText
                    )
                    Text(
                        text = "Used",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.tertiaryText
                    )
                }
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "System Storage",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.tertiaryText
                )
                Text(
                    text = "${FileSizeFormatter.formatBytes(systemInfo.usedBytes)} / ${FileSizeFormatter.formatBytes(systemInfo.totalBytes)}",
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    color = palette.primaryText
                )
                Text(
                    text = "${FileSizeFormatter.formatBytes(systemInfo.freeBytes)} free",
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = palette.secondaryText
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "VOID Scanned: ${FileSizeFormatter.formatBytes(scannedBytes)} ($scannedFiles files)",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = palette.accent
                )
                Text(
                    text = "Last scan: $lastScanLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.tertiaryText
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onScanClick,
                    shape = RoundedCornerShape(VoidThemeTokens.corner.buttonDp.dp),
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) {
                    if (isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = palette.accent
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Scanning…", style = MaterialTheme.typography.labelLarge, color = palette.primaryText)
                    } else {
                        Text("Scan Now", style = MaterialTheme.typography.labelLarge, color = palette.primaryText)
                    }
                }
            }
        }
    }
}

@Composable
fun fileCategoryIcon(node: VoidFileNode): ImageVector {
    if (node.isDirectory) return Icons.Rounded.Folder
    return when (FileSizeFormatter.classifyCategory(node.extension, node.mimeType, node.relativePath)) {
        VoidFileCategory.IMAGES -> Icons.Rounded.Image
        VoidFileCategory.VIDEOS -> Icons.Rounded.VideoFile
        VoidFileCategory.AUDIO -> Icons.Rounded.AudioFile
        VoidFileCategory.DOCUMENTS -> Icons.Rounded.Description
        VoidFileCategory.ARCHIVES -> Icons.Rounded.Archive
        VoidFileCategory.APKS -> Icons.Rounded.Android
        else -> Icons.AutoMirrored.Rounded.InsertDriveFile
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VoidFileRow(
    node: VoidFileNode,
    compact: Boolean = false,
    selected: Boolean = false,
    showThumbnail: Boolean = true,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = VoidThemeTokens.palette
    val isMedia = !node.isDirectory && FileSizeFormatter.classifyCategory(node.extension, node.mimeType) in
        setOf(VoidFileCategory.IMAGES, VoidFileCategory.VIDEOS)
    val bg = if (selected) palette.accent.copy(alpha = 0.12f) else Color.Transparent

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (compact) 48.dp else 62.dp)
            .background(bg)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = if (compact) 6.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 34.dp else 42.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(palette.elevatedSurface)
                .border(1.dp, if (selected) palette.accent else palette.border, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (showThumbnail && isMedia) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(node.uri)
                        .size(128)
                        .crossfade(false)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = if (selected) Icons.Rounded.CheckCircle else fileCategoryIcon(node),
                    contentDescription = null,
                    tint = if (selected || node.isDirectory) palette.accent else palette.secondaryText,
                    modifier = Modifier.size(if (compact) 18.dp else 22.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = node.displayName,
                style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                color = palette.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val meta = if (node.isDirectory) {
                "Folder · ${FileSizeFormatter.formatShortDate(node.lastModifiedMs)}"
            } else {
                "${FileSizeFormatter.formatBytes(node.sizeBytes)} · ${FileSizeFormatter.formatShortDate(node.lastModifiedMs)}"
            }
            Text(
                text = meta,
                style = MaterialTheme.typography.labelMedium.tabular(),
                color = palette.tertiaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailing != null) {
            trailing()
        } else if (node.isDirectory) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = palette.tertiaryText
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VoidFileGridCard(
    node: VoidFileNode,
    selected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = VoidThemeTokens.palette
    val corner = VoidThemeTokens.corner.cardDp.dp
    val isMedia = !node.isDirectory && FileSizeFormatter.classifyCategory(node.extension, node.mimeType) in
        setOf(VoidFileCategory.IMAGES, VoidFileCategory.VIDEOS)

    Surface(
        color = if (selected) palette.accent.copy(alpha = 0.12f) else palette.surface,
        shape = RoundedCornerShape(corner),
        border = BorderStroke(1.dp, if (selected) palette.accent else palette.border),
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .background(palette.elevatedSurface),
                contentAlignment = Alignment.Center
            ) {
                if (isMedia) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(node.uri)
                            .size(256)
                            .crossfade(false)
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = fileCategoryIcon(node),
                        contentDescription = null,
                        tint = if (node.isDirectory) palette.accent else palette.secondaryText,
                        modifier = Modifier.size(30.dp)
                    )
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = palette.accent,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.padding(8.dp)) {
                Text(
                    text = node.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (node.isDirectory) "Folder" else FileSizeFormatter.formatBytes(node.sizeBytes),
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = palette.tertiaryText,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun VoidFolderTile(
    title: String,
    subtitle: String,
    sizeLabel: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = VoidThemeTokens.palette
    val corner = VoidThemeTokens.corner.cardDp.dp
    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(corner),
        border = BorderStroke(1.dp, palette.border),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Folder,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.tertiaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (sizeLabel != null) {
                Text(
                    text = sizeLabel,
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    color = palette.secondaryText
                )
            }
        }
    }
}

@Composable
fun VoidBreadcrumbBar(
    crumbs: List<Pair<String, String>>, // label to uri
    onCrumbClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = VoidThemeTokens.palette
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        crumbs.forEachIndexed { idx, (label, _) ->
            val isLast = idx == crumbs.lastIndex
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (isLast) palette.primaryText else palette.tertiaryText,
                fontWeight = if (isLast) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onCrumbClick(idx) }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
            if (!isLast) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = palette.tertiaryText,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun VoidSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "Search name, type:pdf, size:>100MB…",
    onClear: () -> Unit = { onValueChange("") },
    modifier: Modifier = Modifier
) {
    val palette = VoidThemeTokens.palette
    val shape = RoundedCornerShape(VoidThemeTokens.corner.buttonDp.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.border, shape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = palette.tertiaryText,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.tertiaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.primaryText),
                cursorBrush = SolidColor(palette.accent),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (value.isNotEmpty()) {
            IconButton(
                onClick = onClear,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear search",
                    tint = palette.secondaryText,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoidActionSheet(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    val palette = VoidThemeTokens.palette
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        contentColor = palette.primaryText
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = palette.primaryText,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            content()
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
fun VoidConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    destructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = VoidThemeTokens.palette
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.elevatedSurface,
        titleContentColor = palette.primaryText,
        textContentColor = palette.secondaryText,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (destructive) palette.danger else palette.accent,
                    contentColor = if (destructive) Color.White else palette.onAccent
                )
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.secondaryText)
            }
        }
    )
}

@Composable
fun VoidConflictDialog(
    fileName: String,
    destinationLabel: String,
    onResolve: (ConflictResolution, applyToAll: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = VoidThemeTokens.palette
    var applyAll by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.elevatedSurface,
        title = { Text("File Already Exists", style = MaterialTheme.typography.titleLarge, color = palette.primaryText) },
        text = {
            Column {
                Text(
                    text = "\"$fileName\" already exists in $destinationLabel.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.secondaryText
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { applyAll = !applyAll }
                ) {
                    Checkbox(checked = applyAll, onCheckedChange = { applyAll = it })
                    Text("Apply to all conflicts", style = MaterialTheme.typography.bodyMedium, color = palette.primaryText)
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { onResolve(ConflictResolution.SKIP, applyAll) }) {
                    Text("Skip", color = palette.secondaryText)
                }
                TextButton(onClick = { onResolve(ConflictResolution.REPLACE, applyAll) }) {
                    Text("Replace", color = palette.danger)
                }
                Button(
                    onClick = { onResolve(ConflictResolution.KEEP_BOTH, applyAll) },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent)
                ) {
                    Text("Keep Both")
                }
            }
        }
    )
}

@Composable
fun VoidEmptyState(
    icon: ImageVector,
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = VoidThemeTokens.palette
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.tertiaryText,
            modifier = Modifier.size(40.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.primaryText
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.secondaryText
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                shape = RoundedCornerShape(VoidThemeTokens.corner.buttonDp.dp)
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun VoidPermissionGate(
    title: String,
    description: String,
    primaryActionLabel: String,
    onPrimaryAction: () -> Unit,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = VoidThemeTokens.palette
    val corner = VoidThemeTokens.corner.cardDp.dp
    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(corner),
        border = BorderStroke(1.dp, palette.border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = palette.primaryText)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(description, style = MaterialTheme.typography.bodyMedium, color = palette.secondaryText)
            Spacer(modifier = Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onPrimaryAction,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                    shape = RoundedCornerShape(VoidThemeTokens.corner.buttonDp.dp)
                ) {
                    Text(primaryActionLabel)
                }
                if (secondaryActionLabel != null && onSecondaryAction != null) {
                    OutlinedButton(
                        onClick = onSecondaryAction,
                        border = BorderStroke(1.dp, palette.border),
                        shape = RoundedCornerShape(VoidThemeTokens.corner.buttonDp.dp)
                    ) {
                        Text(secondaryActionLabel, color = palette.primaryText)
                    }
                }
            }
        }
    }
}

@Composable
fun VoidOperationsBanner(
    activeTask: FileOperationTask?,
    onCancel: (String) -> Unit,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = VoidThemeTokens.palette
    AnimatedVisibility(visible = activeTask != null) {
        val task = activeTask ?: return@AnimatedVisibility
        val isRunning = task.status == FileOperationStatus.RUNNING || task.status == FileOperationStatus.QUEUED
        val fraction = if (task.totalItems > 0) {
            (task.processedItems.toFloat() / task.totalItems.toFloat()).coerceIn(0f, 1f)
        } else 0f

        Surface(
            color = palette.elevatedSurface,
            border = BorderStroke(1.dp, palette.border),
            modifier = modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenQueue)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(task.title, style = MaterialTheme.typography.labelLarge, color = palette.primaryText, maxLines = 1)
                        Text(task.currentFile, style = MaterialTheme.typography.labelSmall, color = palette.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (isRunning) {
                        TextButton(onClick = { onCancel(task.id) }) {
                            Text("Cancel", color = palette.danger)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { fraction },
                    color = palette.accent,
                    trackColor = palette.border,
                    modifier = Modifier.fillMaxWidth().height(3.dp)
                )
            }
        }
    }
}

@Composable
fun VoidSettingsRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean? = null,
    onCheckedChange: ((Boolean) -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    trailingText: String? = null,
    modifier: Modifier = Modifier
) {
    val palette = VoidThemeTokens.palette
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clickable(enabled = onClick != null || onCheckedChange != null) {
                when {
                    onCheckedChange != null && checked != null -> onCheckedChange(!checked)
                    onClick != null -> onClick()
                }
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = palette.primaryText)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = palette.tertiaryText)
            }
        }
        if (trailingText != null) {
            Text(trailingText, style = MaterialTheme.typography.labelLarge, color = palette.accent)
        }
        if (checked != null && onCheckedChange != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = palette.onAccent,
                    checkedTrackColor = palette.accent,
                    uncheckedThumbColor = palette.secondaryText,
                    uncheckedTrackColor = palette.border
                )
            )
        }
    }
}
