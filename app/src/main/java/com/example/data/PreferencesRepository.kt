package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.folioDataStore: DataStore<Preferences> by preferencesDataStore(name = "folio_prefs")

data class UserPreferences(
    val isDarkTheme: Boolean = false,
    val viewMode: ViewMode = ViewMode.LIST,
    val sortOption: SortOption = SortOption.NAME,
    val sortDirection: SortDirection = SortDirection.ASC,
    val dragActionMode: DragActionMode = DragActionMode.MOVE,
    val pinnedPaths: Set<String> = emptySet(),
    val mountedSafUris: Set<String> = emptySet()
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val IS_DARK_THEME = booleanPreferencesKey("cbird_dark_theme")
        val VIEW_MODE = stringPreferencesKey("view_mode")
        val SORT_OPTION = stringPreferencesKey("sort_option")
        val SORT_DIRECTION = stringPreferencesKey("sort_direction")
        val DRAG_ACTION_MODE = stringPreferencesKey("drag_action_mode")
        val PINNED_PATHS = stringSetPreferencesKey("pinned_paths")
        val MOUNTED_SAF_URIS = stringSetPreferencesKey("mounted_saf_uris")
    }

    val preferencesFlow: Flow<UserPreferences> = context.folioDataStore.data.map { prefs ->
        UserPreferences(
            isDarkTheme = prefs[Keys.IS_DARK_THEME] ?: false,
            viewMode = prefs[Keys.VIEW_MODE]?.let { runCatching { ViewMode.valueOf(it) }.getOrNull() } ?: ViewMode.LIST,
            sortOption = prefs[Keys.SORT_OPTION]?.let { runCatching { SortOption.valueOf(it) }.getOrNull() } ?: SortOption.NAME,
            sortDirection = prefs[Keys.SORT_DIRECTION]?.let { runCatching { SortDirection.valueOf(it) }.getOrNull() } ?: SortDirection.ASC,
            dragActionMode = prefs[Keys.DRAG_ACTION_MODE]?.let { runCatching { DragActionMode.valueOf(it) }.getOrNull() } ?: DragActionMode.MOVE,
            pinnedPaths = prefs[Keys.PINNED_PATHS] ?: emptySet(),
            mountedSafUris = prefs[Keys.MOUNTED_SAF_URIS] ?: emptySet()
        )
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.folioDataStore.edit { it[Keys.IS_DARK_THEME] = enabled }
    }

    suspend fun setViewMode(mode: ViewMode) {
        context.folioDataStore.edit { it[Keys.VIEW_MODE] = mode.name }
    }

    suspend fun setSort(option: SortOption, direction: SortDirection) {
        context.folioDataStore.edit {
            it[Keys.SORT_OPTION] = option.name
            it[Keys.SORT_DIRECTION] = direction.name
        }
    }

    suspend fun setDragActionMode(mode: DragActionMode) {
        context.folioDataStore.edit { it[Keys.DRAG_ACTION_MODE] = mode.name }
    }

    suspend fun togglePinnedPath(path: String) {
        context.folioDataStore.edit { prefs ->
            val current = prefs[Keys.PINNED_PATHS]?.toMutableSet() ?: mutableSetOf()
            if (!current.add(path)) {
                current.remove(path)
            }
            prefs[Keys.PINNED_PATHS] = current
        }
    }

    suspend fun addMountedSafUri(uriString: String) {
        context.folioDataStore.edit { prefs ->
            val current = prefs[Keys.MOUNTED_SAF_URIS]?.toMutableSet() ?: mutableSetOf()
            current.add(uriString)
            prefs[Keys.MOUNTED_SAF_URIS] = current
        }
    }

    suspend fun removeMountedSafUri(uriString: String) {
        context.folioDataStore.edit { prefs ->
            val current = prefs[Keys.MOUNTED_SAF_URIS]?.toMutableSet() ?: mutableSetOf()
            current.remove(uriString)
            prefs[Keys.MOUNTED_SAF_URIS] = current
        }
    }
}
