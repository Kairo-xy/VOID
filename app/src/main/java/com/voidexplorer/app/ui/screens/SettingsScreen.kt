package com.voidexplorer.app.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.voidexplorer.app.BuildConfig
import com.voidexplorer.app.data.local.prefs.AnimationLevel
import com.voidexplorer.app.data.local.prefs.ListDensity
import com.voidexplorer.app.data.local.prefs.VoidAccentPreset
import com.voidexplorer.app.data.local.prefs.VoidCornerPreset
import com.voidexplorer.app.data.local.prefs.VoidPreferencesStore
import com.voidexplorer.app.data.local.prefs.VoidSettings
import com.voidexplorer.app.data.local.prefs.VoidThemeMode
import com.voidexplorer.app.ui.components.VoidSettingsRow
import com.voidexplorer.app.ui.theme.VoidThemeTokens
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    settings: VoidSettings,
    prefs: VoidPreferencesStore,
    scope: CoroutineScope,
    voidBinCount: Int,
    onClearVoidBin: () -> Unit,
    onBack: () -> Unit
) {
    val palette = VoidThemeTokens.palette

    Surface(color = palette.canvas, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = palette.primaryText)
                }
                Text("Settings", style = MaterialTheme.typography.headlineMedium, color = palette.primaryText)
            }
            HorizontalDivider(color = palette.border.copy(alpha = 0.6f))

            LazyColumn(
                contentPadding = PaddingValues(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                item { SettingsHeader("APPEARANCE") }
                item {
                    ChipRow(
                        label = "Theme",
                        options = VoidThemeMode.entries.map { it.label to (it == settings.themeMode) },
                        onSelect = { idx -> scope.launch { prefs.setThemeMode(VoidThemeMode.entries[idx]) } }
                    )
                }
                item {
                    ChipRow(
                        label = "Accent",
                        options = VoidAccentPreset.entries.map { it.label to (it == settings.accentPreset) },
                        onSelect = { idx -> scope.launch { prefs.setAccentPreset(VoidAccentPreset.entries[idx]) } }
                    )
                }
                item {
                    ChipRow(
                        label = "Corners",
                        options = VoidCornerPreset.entries.map { it.label to (it == settings.cornerPreset) },
                        onSelect = { idx -> scope.launch { prefs.setCornerPreset(VoidCornerPreset.entries[idx]) } }
                    )
                }

                item { SettingsHeader("EXPLORER & DISPLAY") }
                item {
                    ChipRow(
                        label = "Grid Columns",
                        options = listOf(2, 3, 4).map { "$it cols" to (it == settings.gridColumns) },
                        onSelect = { idx -> scope.launch { prefs.setGridColumns(listOf(2, 3, 4)[idx]) } }
                    )
                }
                item {
                    ChipRow(
                        label = "List Density",
                        options = ListDensity.entries.map { it.label to (it == settings.listDensity) },
                        onSelect = { idx -> scope.launch { prefs.setListDensity(ListDensity.entries[idx]) } }
                    )
                }
                item {
                    VoidSettingsRow(
                        title = "Show Hidden Files",
                        subtitle = "Display dotfiles and dot-folders",
                        checked = settings.showHiddenFiles,
                        onCheckedChange = { scope.launch { prefs.setShowHiddenFiles(it) } }
                    )
                }
                item {
                    VoidSettingsRow(
                        title = "Folders First",
                        checked = settings.foldersFirst,
                        onCheckedChange = { scope.launch { prefs.setFoldersFirst(it) } }
                    )
                }
                item {
                    VoidSettingsRow(
                        title = "Reduced Motion",
                        subtitle = "Disable ring and transition animations for battery savings",
                        checked = settings.reducedMotion,
                        onCheckedChange = {
                            scope.launch {
                                prefs.setAnimationLevel(if (it) AnimationLevel.REDUCED else AnimationLevel.FULL)
                            }
                        }
                    )
                }
                item {
                    VoidSettingsRow(
                        title = "Haptic Feedback",
                        checked = settings.hapticsEnabled,
                        onCheckedChange = { scope.launch { prefs.setHapticsEnabled(it) } }
                    )
                }

                item { SettingsHeader("BOTTOM NAVIGATION MODULES") }
                item {
                    VoidSettingsRow(
                        title = "Show Vision Tab",
                        checked = settings.showVisionTab,
                        onCheckedChange = { scope.launch { prefs.setShowVisionTab(it) } }
                    )
                }
                item {
                    VoidSettingsRow(
                        title = "Show Clean Tab",
                        checked = settings.showCleanTab,
                        onCheckedChange = { scope.launch { prefs.setShowCleanTab(it) } }
                    )
                }
                item {
                    VoidSettingsRow(
                        title = "Show Lab Tab",
                        checked = settings.showLabTab,
                        onCheckedChange = { scope.launch { prefs.setShowLabTab(it) } }
                    )
                }

                item { SettingsHeader("SAFETY & CLEANUP") }
                item {
                    VoidSettingsRow(
                        title = "Clear VOID Bin",
                        subtitle = "$voidBinCount staged file(s) stored in app-private recovery bin",
                        trailingText = if (voidBinCount > 0) "Empty" else null,
                        onClick = if (voidBinCount > 0) onClearVoidBin else null
                    )
                }

                item { SettingsHeader("PRIVACY & SCOPED STORAGE") }
                item {
                    Surface(
                        color = palette.surface,
                        shape = RoundedCornerShape(VoidThemeTokens.corner.cardDp.dp),
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("VOID v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium, color = palette.primaryText)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Zero internet permission, zero analytics, zero ads, zero root required. Operates strictly within Android Scoped Storage (SAF + MediaStore).",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.secondaryText
                            )
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(20.dp)) }
            }
        }
    }
}

@Composable
private fun SettingsHeader(text: String) {
    val palette = VoidThemeTokens.palette
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = palette.tertiaryText,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
    )
}

@Composable
private fun ChipRow(
    label: String,
    options: List<Pair<String, Boolean>>,
    onSelect: (Int) -> Unit
) {
    val palette = VoidThemeTokens.palette
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = palette.primaryText)
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEachIndexed { idx, (text, selected) ->
                Surface(
                    color = if (selected) palette.accent else palette.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, if (selected) palette.accent else palette.border),
                    modifier = Modifier.clickable { onSelect(idx) }
                ) {
                    Text(
                        text,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) palette.onAccent else palette.secondaryText,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
