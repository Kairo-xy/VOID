package com.voidexplorer.app.data.local.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.voidexplorer.app.core.model.ExplorerViewMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.voidDataStore: DataStore<Preferences> by preferencesDataStore(name = "void_preferences")

enum class VoidThemeMode(val label: String) {
    AMOLED("Pure AMOLED"),
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

enum class VoidAccentPreset(val label: String, val hex: Long) {
    ICE_WHITE("Ice White", 0xFFE8EEF5),
    CYAN("Electric Cyan", 0xFF4DD0E1),
    EMERALD("Emerald", 0xFF4CAF50),
    AMBER("Amber", 0xFFFFB74D),
    SLATE("Cool Slate", 0xFF90A4AE)
}

enum class VoidCornerPreset(val label: String, val cardDp: Int, val buttonDp: Int) {
    SHARP("Sharp", 4, 4),
    BALANCED("Balanced", 12, 10),
    SOFT("Soft", 20, 16)
}

enum class ListDensity(val label: String) {
    COMFORTABLE("Comfortable"),
    COMPACT("Compact")
}

enum class AnimationLevel(val label: String) {
    FULL("Smooth"),
    REDUCED("Reduced Motion")
}

data class VoidSettings(
    val themeMode: VoidThemeMode = VoidThemeMode.AMOLED,
    val accentPreset: VoidAccentPreset = VoidAccentPreset.CYAN,
    val cornerPreset: VoidCornerPreset = VoidCornerPreset.BALANCED,
    val gridColumns: Int = 3,
    val listDensity: ListDensity = ListDensity.COMFORTABLE,
    val explorerViewMode: ExplorerViewMode = ExplorerViewMode.LIST,
    val showHiddenFiles: Boolean = false,
    val foldersFirst: Boolean = true,
    val animationLevel: AnimationLevel = AnimationLevel.FULL,
    val hapticsEnabled: Boolean = true,
    val largeFileThresholdBytes: Long = 100L * 1024L * 1024L,
    val oldDownloadsDays: Int = 60,
    val showVisionTab: Boolean = true,
    val showCleanTab: Boolean = true,
    val showLabTab: Boolean = true,
    val homeModulesOrder: List<String> = DEFAULT_HOME_MODULES,
    val hiddenHomeModules: Set<String> = emptySet(),
    val bottomTabOrder: List<String> = DEFAULT_BOTTOM_TABS
) {
    val reducedMotion: Boolean get() = animationLevel == AnimationLevel.REDUCED

    companion object {
        val DEFAULT_HOME_MODULES = listOf(
            "storage_ring",
            "delta",
            "categories",
            "quick_actions",
            "favourites",
            "recent_files",
            "largest_files"
        )
        val DEFAULT_BOTTOM_TABS = listOf("home", "explorer", "vision", "clean", "lab")
    }
}

class VoidPreferencesStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT = stringPreferencesKey("accent_preset")
        val CORNER = stringPreferencesKey("corner_preset")
        val GRID_COLUMNS = intPreferencesKey("grid_columns")
        val LIST_DENSITY = stringPreferencesKey("list_density")
        val VIEW_MODE = stringPreferencesKey("explorer_view_mode")
        val SHOW_HIDDEN = booleanPreferencesKey("show_hidden_files")
        val FOLDERS_FIRST = booleanPreferencesKey("folders_first")
        val ANIMATION = stringPreferencesKey("animation_level")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val LARGE_THRESHOLD = longPreferencesKey("large_file_threshold")
        val OLD_DOWNLOAD_DAYS = intPreferencesKey("old_download_days")
        val SHOW_VISION = booleanPreferencesKey("show_vision_tab")
        val SHOW_CLEAN = booleanPreferencesKey("show_clean_tab")
        val SHOW_LAB = booleanPreferencesKey("show_lab_tab")
        val HOME_ORDER = stringPreferencesKey("home_modules_order")
        val HOME_HIDDEN = stringPreferencesKey("home_modules_hidden")
        val TAB_ORDER = stringPreferencesKey("bottom_tab_order")
    }

    val settingsFlow: Flow<VoidSettings> = context.voidDataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let { runCatching { VoidThemeMode.valueOf(it) }.getOrNull() }
            ?: VoidThemeMode.AMOLED
        val accent = prefs[Keys.ACCENT]?.let { runCatching { VoidAccentPreset.valueOf(it) }.getOrNull() }
            ?: VoidAccentPreset.CYAN
        val corner = prefs[Keys.CORNER]?.let { runCatching { VoidCornerPreset.valueOf(it) }.getOrNull() }
            ?: VoidCornerPreset.BALANCED
        val density = prefs[Keys.LIST_DENSITY]?.let { runCatching { ListDensity.valueOf(it) }.getOrNull() }
            ?: ListDensity.COMFORTABLE
        val viewMode = prefs[Keys.VIEW_MODE]?.let { runCatching { ExplorerViewMode.valueOf(it) }.getOrNull() }
            ?: ExplorerViewMode.LIST
        val anim = prefs[Keys.ANIMATION]?.let { runCatching { AnimationLevel.valueOf(it) }.getOrNull() }
            ?: AnimationLevel.FULL
        val homeOrder = prefs[Keys.HOME_ORDER]?.split(",")?.filter { it.isNotBlank() }
            ?.takeIf { it.isNotEmpty() } ?: VoidSettings.DEFAULT_HOME_MODULES
        val homeHidden = prefs[Keys.HOME_HIDDEN]?.split(",")?.filter { it.isNotBlank() }?.toSet()
            ?: emptySet()
        val tabOrder = prefs[Keys.TAB_ORDER]?.split(",")?.filter { it.isNotBlank() }
            ?.takeIf { it.isNotEmpty() } ?: VoidSettings.DEFAULT_BOTTOM_TABS

        VoidSettings(
            themeMode = theme,
            accentPreset = accent,
            cornerPreset = corner,
            gridColumns = (prefs[Keys.GRID_COLUMNS] ?: 3).coerceIn(2, 4),
            listDensity = density,
            explorerViewMode = viewMode,
            showHiddenFiles = prefs[Keys.SHOW_HIDDEN] ?: false,
            foldersFirst = prefs[Keys.FOLDERS_FIRST] ?: true,
            animationLevel = anim,
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            largeFileThresholdBytes = prefs[Keys.LARGE_THRESHOLD] ?: (100L * 1024L * 1024L),
            oldDownloadsDays = prefs[Keys.OLD_DOWNLOAD_DAYS] ?: 60,
            showVisionTab = prefs[Keys.SHOW_VISION] ?: true,
            showCleanTab = prefs[Keys.SHOW_CLEAN] ?: true,
            showLabTab = prefs[Keys.SHOW_LAB] ?: true,
            homeModulesOrder = homeOrder,
            hiddenHomeModules = homeHidden,
            bottomTabOrder = tabOrder
        )
    }

    suspend fun setThemeMode(mode: VoidThemeMode) = edit { it[Keys.THEME_MODE] = mode.name }
    suspend fun setAccentPreset(preset: VoidAccentPreset) = edit { it[Keys.ACCENT] = preset.name }
    suspend fun setCornerPreset(preset: VoidCornerPreset) = edit { it[Keys.CORNER] = preset.name }
    suspend fun setGridColumns(cols: Int) = edit { it[Keys.GRID_COLUMNS] = cols.coerceIn(2, 4) }
    suspend fun setListDensity(density: ListDensity) = edit { it[Keys.LIST_DENSITY] = density.name }
    suspend fun setExplorerViewMode(mode: ExplorerViewMode) = edit { it[Keys.VIEW_MODE] = mode.name }
    suspend fun setShowHiddenFiles(show: Boolean) = edit { it[Keys.SHOW_HIDDEN] = show }
    suspend fun setFoldersFirst(enabled: Boolean) = edit { it[Keys.FOLDERS_FIRST] = enabled }
    suspend fun setAnimationLevel(level: AnimationLevel) = edit { it[Keys.ANIMATION] = level.name }
    suspend fun setHapticsEnabled(enabled: Boolean) = edit { it[Keys.HAPTICS] = enabled }
    suspend fun setLargeFileThreshold(bytes: Long) = edit { it[Keys.LARGE_THRESHOLD] = bytes }
    suspend fun setOldDownloadsDays(days: Int) = edit { it[Keys.OLD_DOWNLOAD_DAYS] = days }
    suspend fun setShowVisionTab(show: Boolean) = edit { it[Keys.SHOW_VISION] = show }
    suspend fun setShowCleanTab(show: Boolean) = edit { it[Keys.SHOW_CLEAN] = show }
    suspend fun setShowLabTab(show: Boolean) = edit { it[Keys.SHOW_LAB] = show }
    suspend fun setHomeModulesOrder(order: List<String>) = edit { it[Keys.HOME_ORDER] = order.joinToString(",") }
    suspend fun setHiddenHomeModules(hidden: Set<String>) = edit { it[Keys.HOME_HIDDEN] = hidden.joinToString(",") }
    suspend fun setBottomTabOrder(order: List<String>) = edit { it[Keys.TAB_ORDER] = order.joinToString(",") }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.voidDataStore.edit(block)
    }
}
