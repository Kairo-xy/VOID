package com.voidexplorer.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.voidexplorer.app.core.model.VoidFileNode
import com.voidexplorer.app.data.local.db.SearchHistoryEntity
import com.voidexplorer.app.ui.components.VoidEmptyState
import com.voidexplorer.app.ui.components.VoidFileRow
import com.voidexplorer.app.ui.components.VoidSearchField
import com.voidexplorer.app.ui.theme.VoidThemeTokens

@Composable
fun SearchScreen(
    query: String,
    results: List<VoidFileNode>,
    history: List<SearchHistoryEntity>,
    onQueryChange: (String) -> Unit,
    onSubmitQuery: (String) -> Unit,
    onClearHistory: () -> Unit,
    onOpenFile: (VoidFileNode) -> Unit,
    onBack: () -> Unit
) {
    val palette = VoidThemeTokens.palette
    val quickChips = listOf("type:pdf", "type:image", "type:video", "size:>100MB", "modified:30d", "ext:zip")

    Surface(color = palette.canvas, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = palette.primaryText)
                }
                VoidSearchField(
                    value = query,
                    onValueChange = {
                        onQueryChange(it)
                    },
                    onClear = { onQueryChange("") },
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickChips.forEach { chip ->
                    Surface(
                        color = palette.surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.clickable {
                            val next = if (query.isBlank()) chip else "$query $chip"
                            onQueryChange(next)
                            onSubmitQuery(next)
                        }
                    ) {
                        Text(
                            chip,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = palette.border.copy(alpha = 0.5f), modifier = Modifier.padding(top = 8.dp))

            if (query.isBlank()) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("RECENT SEARCHES", style = MaterialTheme.typography.labelMedium, color = palette.tertiaryText, modifier = Modifier.weight(1f))
                        if (history.isNotEmpty()) {
                            TextButton(onClick = onClearHistory) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = palette.tertiaryText)
                                Text("Clear", color = palette.tertiaryText)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    history.forEach { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onQueryChange(entry.query)
                                    onSubmitQuery(entry.query)
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = palette.tertiaryText)
                            Text(
                                entry.query,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.primaryText,
                                modifier = Modifier.padding(start = 10.dp)
                            )
                        }
                    }
                }
            } else if (results.isEmpty()) {
                VoidEmptyState(
                    icon = Icons.Rounded.Search,
                    title = "No Matches",
                    description = "Try keywords or filters like type:image, size:>50MB, or ext:apk."
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(results, key = { it.id }) { node ->
                        VoidFileRow(node = node, compact = true, onClick = {
                            onSubmitQuery(query)
                            onOpenFile(node)
                        })
                        HorizontalDivider(color = palette.border.copy(alpha = 0.35f))
                    }
                }
            }
        }
    }
}
