package com.voidexplorer.app.ui.screens

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.voidexplorer.app.core.model.VoidFileNode
import com.voidexplorer.app.core.util.FileSizeFormatter
import com.voidexplorer.app.data.archive.ArchiveInspectionResult
import com.voidexplorer.app.data.local.db.ExtensionStat
import com.voidexplorer.app.data.local.db.ScanLogEntity
import com.voidexplorer.app.domain.lab.BatchRenameOptions
import com.voidexplorer.app.domain.lab.BatchRenamePlanner
import com.voidexplorer.app.ui.theme.VoidThemeTokens
import com.voidexplorer.app.ui.theme.tabular

data class LabUiState(
    val inspectedNode: VoidFileNode? = null,
    val hashAlgorithm: String = "SHA-256",
    val computedHash: String? = null,
    val isHashing: Boolean = false,
    val compareNodeA: VoidFileNode? = null,
    val compareNodeB: VoidFileNode? = null,
    val compareResult: String? = null,
    val archiveResult: ArchiveInspectionResult? = null,
    val archiveError: String? = null,
    val extensionStats: List<ExtensionStat> = emptyList(),
    val scanLogs: List<ScanLogEntity> = emptyList(),
    val renameTargets: List<VoidFileNode> = emptyList(),
    val statusMessage: String? = null
)

@Composable
fun LabScreen(
    state: LabUiState,
    onPickFileForInspect: () -> Unit,
    onComputeHash: (String) -> Unit,
    onPickCompareA: () -> Unit,
    onPickCompareB: () -> Unit,
    onRunCompare: () -> Unit,
    onPickArchiveToInspect: () -> Unit,
    onPickZipToCreate: () -> Unit,
    onExportCsv: () -> Unit,
    onExportJson: () -> Unit,
    onExecuteBatchRename: (BatchRenameOptions) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = VoidThemeTokens.palette
    var toolIndex by remember { mutableStateOf(0) }
    val tools = listOf("Inspector", "Hash", "Compare", "Rename", "Extensions", "Archive", "Export", "Logs")

    var expectedHash by remember { mutableStateOf("") }
    var prefix by remember { mutableStateOf("") }
    var suffix by remember { mutableStateOf("") }
    var findText by remember { mutableStateOf("") }
    var replaceText by remember { mutableStateOf("") }
    var useNumbering by remember { mutableStateOf(true) }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tools.forEachIndexed { idx, label ->
                val active = toolIndex == idx
                Surface(
                    color = if (active) palette.accent else palette.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, if (active) palette.accent else palette.border),
                    modifier = Modifier.clickable { toolIndex = idx }
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (active) palette.onAccent else palette.secondaryText,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        if (!state.statusMessage.isNullOrBlank()) {
            Surface(
                color = palette.accent.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    state.statusMessage,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accent,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (toolIndex) {
                0 -> item(key = "inspector") {
                    LabCard("Metadata Inspector") {
                        Button(
                            onClick = onPickFileForInspect,
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent)
                        ) { Text("Pick File") }
                        Spacer(modifier = Modifier.height(12.dp))
                        val n = state.inspectedNode
                        if (n == null) {
                            Text("Select any file from Explorer or the picker to inspect its exact metadata and provider flags.", style = MaterialTheme.typography.bodyMedium, color = palette.tertiaryText)
                        } else {
                            MetaRow("Name", n.displayName)
                            MetaRow("Human Size", FileSizeFormatter.formatBytes(n.sizeBytes))
                            MetaRow("Exact Bytes", FileSizeFormatter.formatExactBytes(n.sizeBytes))
                            MetaRow("Extension", n.extension.ifBlank { "(none)" })
                            MetaRow("MIME", n.mimeType)
                            MetaRow("Source", n.source.name)
                            MetaRow("Modified", FileSizeFormatter.formatDateTime(n.lastModifiedMs))
                            MetaRow("Capabilities", buildString {
                                if (n.flags.readable) append("R ")
                                if (n.flags.writable) append("W ")
                                if (n.flags.renamable) append("Rename ")
                                if (n.flags.deletable) append("Delete ")
                                if (n.flags.supportsMove) append("Move")
                            }.trim().ifBlank { "Read-only" })
                            MetaRow("URI", n.uri)
                        }
                    }
                }

                1 -> item(key = "hasher") {
                    LabCard("Streaming Checksum Hasher") {
                        Text(
                            "Streams in fixed 64 KB buffers — never loads entire files into RAM.",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.tertiaryText
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onPickFileForInspect,
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent)
                            ) { Text(if (state.inspectedNode == null) "Pick File" else "Change File") }
                            OutlinedButton(
                                onClick = { onComputeHash("SHA-256") },
                                enabled = state.inspectedNode != null && !state.isHashing
                            ) { Text("SHA-256", color = palette.primaryText) }
                            OutlinedButton(
                                onClick = { onComputeHash("SHA-1") },
                                enabled = state.inspectedNode != null && !state.isHashing
                            ) { Text("SHA-1", color = palette.primaryText) }
                        }
                        if (state.inspectedNode != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(state.inspectedNode.displayName, style = MaterialTheme.typography.bodyMedium, color = palette.primaryText)
                        }
                        if (state.isHashing) {
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(color = palette.accent, modifier = Modifier.fillMaxWidth())
                        }
                        if (state.computedHash != null) {
                            val clipboard = LocalClipboardManager.current
                            var copied by remember(state.computedHash) { mutableStateOf(false) }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${state.hashAlgorithm}:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.tertiaryText,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(state.computedHash))
                                        copied = true
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy checksum",
                                        tint = if (copied) palette.success else palette.accent
                                    )
                                }
                                if (copied) {
                                    Text("Copied", style = MaterialTheme.typography.labelSmall, color = palette.success)
                                }
                            }
                            Text(
                                state.computedHash,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = palette.accent
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = expectedHash,
                                onValueChange = { expectedHash = it.trim() },
                                label = { Text("Paste expected hash to verify") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (expectedHash.isNotEmpty()) {
                                val matches = expectedHash.equals(state.computedHash, ignoreCase = true)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    if (matches) "MATCH — Checksum verified" else "MISMATCH — Checksums differ",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (matches) palette.success else palette.danger
                                )
                            }
                        }
                    }
                }

                2 -> item(key = "compare") {
                    LabCard("File Comparison") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onPickCompareA, modifier = Modifier.weight(1f)) {
                                Text(state.compareNodeA?.displayName ?: "Pick File A", maxLines = 1, color = palette.primaryText)
                            }
                            OutlinedButton(onClick = onPickCompareB, modifier = Modifier.weight(1f)) {
                                Text(state.compareNodeB?.displayName ?: "Pick File B", maxLines = 1, color = palette.primaryText)
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onRunCompare,
                            enabled = state.compareNodeA != null && state.compareNodeB != null,
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent)
                        ) { Text("Compare Byte-for-Byte") }
                        if (state.compareResult != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(state.compareResult, style = MaterialTheme.typography.bodyMedium, color = palette.accent)
                        }
                    }
                }

                3 -> item(key = "batch_rename") {
                    val options = BatchRenameOptions(
                        prefix = prefix,
                        suffix = suffix,
                        findText = findText,
                        replaceText = replaceText,
                        useNumbering = useNumbering
                    )
                    val preview = remember(state.renameTargets, options) {
                        BatchRenamePlanner.plan(state.renameTargets.map { it.uri to it.displayName }, options)
                    }
                    LabCard("Batch Rename (Preview First)") {
                        if (state.renameTargets.isEmpty()) {
                            Text("Multi-select files in Explorer first to queue them for batch rename.", style = MaterialTheme.typography.bodyMedium, color = palette.tertiaryText)
                        } else {
                            OutlinedTextField(value = prefix, onValueChange = { prefix = it }, label = { Text("Prefix") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = suffix, onValueChange = { suffix = it }, label = { Text("Suffix") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = findText, onValueChange = { findText = it }, label = { Text("Find") }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = replaceText, onValueChange = { replaceText = it }, label = { Text("Replace") }, singleLine = true, modifier = Modifier.weight(1f))
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Before → After Preview (${preview.size} items):", style = MaterialTheme.typography.labelLarge, color = palette.accent)
                            preview.take(10).forEach { p ->
                                Text(
                                    "${p.originalName} → ${p.newName}${if (!p.isValid) " [${p.error}]" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (p.isValid) palette.secondaryText else palette.danger,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = { onExecuteBatchRename(options) },
                                enabled = preview.all { it.isValid } && preview.any { it.isChanged },
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent)
                            ) { Text("Apply Rename") }
                        }
                    }
                }

                4 -> {
                    if (state.extensionStats.isEmpty()) {
                        item(key = "ext_empty") {
                            Text("Run a scan to analyze storage usage by file extension.", style = MaterialTheme.typography.bodyMedium, color = palette.tertiaryText)
                        }
                    } else {
                        val maxBytes = state.extensionStats.maxOf { it.totalBytes }.coerceAtLeast(1L)
                        items(state.extensionStats, key = { "ext_${it.extension}" }) { stat ->
                            Surface(
                                color = palette.surface,
                                shape = RoundedCornerShape(VoidThemeTokens.corner.cardDp.dp),
                                border = BorderStroke(1.dp, palette.border)
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        Text(".${stat.extension}", style = MaterialTheme.typography.titleMedium, color = palette.primaryText, modifier = Modifier.weight(1f))
                                        Text(
                                            "${FileSizeFormatter.formatBytes(stat.totalBytes)} · ${stat.fileCount}",
                                            style = MaterialTheme.typography.labelMedium.tabular(),
                                            color = palette.secondaryText
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { (stat.totalBytes.toFloat() / maxBytes.toFloat()).coerceIn(0f, 1f) },
                                        color = palette.accent,
                                        trackColor = palette.border,
                                        modifier = Modifier.fillMaxWidth().height(4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                5 -> item(key = "archive_tool") {
                    LabCard("VOID Archive (zip4j)") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onPickArchiveToInspect,
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent)
                            ) { Text("Inspect ZIP") }
                            OutlinedButton(onClick = onPickZipToCreate) {
                                Text("Create ZIP from Selected", color = palette.primaryText)
                            }
                        }
                        if (state.archiveError != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(state.archiveError, color = palette.danger, style = MaterialTheme.typography.bodySmall)
                        }
                        state.archiveResult?.let { info ->
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                "Valid: ${info.isValid} · ${info.entryCount} entries · ${FileSizeFormatter.formatBytes(info.totalUncompressedBytes)}",
                                style = MaterialTheme.typography.labelLarge.tabular(),
                                color = if (info.isValid) palette.success else palette.danger
                            )
                            info.entries.take(25).forEach { e ->
                                Text(
                                    "${e.name} (${FileSizeFormatter.formatBytes(e.uncompressedSize)})",
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = palette.secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                6 -> item(key = "export_tool") {
                    LabCard("Export Storage Report") {
                        Text(
                            "Export your latest scan summary and top folders/files using Android's Save dialog (SAF). No network upload ever.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.tertiaryText
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onExportCsv,
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent)
                            ) { Text("Export CSV") }
                            OutlinedButton(onClick = onExportJson) {
                                Text("Export JSON", color = palette.primaryText)
                            }
                        }
                    }
                }

                7 -> {
                    if (state.scanLogs.isEmpty()) {
                        item(key = "logs_empty") {
                            Text("No scan logs recorded yet.", style = MaterialTheme.typography.bodyMedium, color = palette.tertiaryText)
                        }
                    } else {
                        items(state.scanLogs, key = { "log_${it.id}" }) { log ->
                            Surface(
                                color = palette.surface,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, palette.border)
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                                    Text(
                                        "[${log.level}] ${log.targetLabel}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = when (log.level) {
                                            "ERROR" -> palette.danger
                                            "WARN" -> palette.warning
                                            else -> palette.accent
                                        }
                                    )
                                    Text(log.message, style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
                                }
                            }
                        }
                    }
                }
            }
            item(key = "lab_bottom") { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun LabCard(title: String, content: @Composable () -> Unit) {
    val palette = VoidThemeTokens.palette
    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(VoidThemeTokens.corner.cardDp.dp),
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = palette.primaryText)
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun MetaRow(label: String, value: String) {
    val palette = VoidThemeTokens.palette
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = palette.tertiaryText, modifier = Modifier.width(96.dp))
        Text(value, style = MaterialTheme.typography.bodySmall.tabular(), color = palette.primaryText, modifier = Modifier.weight(1f))
    }
}
