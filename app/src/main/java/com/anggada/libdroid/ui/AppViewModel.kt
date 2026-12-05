package com.anggada.libdroid.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.anggada.libdroid.LibDroidApplication
import com.anggada.libdroid.data.BulletinRepository
import com.anggada.libdroid.data.model.AppLanguage
import com.anggada.libdroid.data.model.BulletinSnapshot
import com.anggada.libdroid.data.model.ReadingLevel
import com.anggada.libdroid.data.prefs.UserPreferences
import com.anggada.libdroid.sync.SyncScheduler
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class Section { HOME, OLDER, CURRENT }

data class UiState(
    val isLoaded: Boolean = false,
    val language: AppLanguage = AppLanguage.EN,
    val level: ReadingLevel = ReadingLevel.ENTHUSIAST,
    val snapshot: BulletinSnapshot = BulletinSnapshot(),
)

/**
 * Holds everything that must survive fold/unfold: the open section, the selected
 * topic and the era filter live in [SavedStateHandle]; language and reading level
 * live in DataStore.
 */
class AppViewModel(
    private val app: LibDroidApplication,
    private val repository: BulletinRepository,
    private val preferences: UserPreferences,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    val uiState: StateFlow<UiState> = combine(
        repository.snapshot,
        preferences.language,
        preferences.readingLevel,
    ) { snapshot, language, level ->
        UiState(
            isLoaded = snapshot.versions.isNotEmpty(),
            language = language,
            level = level,
            snapshot = snapshot,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    /** Section name (see [Section]); stored as a String so it always fits in a Bundle. */
    val sectionName: StateFlow<String> = savedState.getStateFlow(KEY_SECTION, Section.HOME.name)
    val selectedTopicId: StateFlow<String?> = savedState.getStateFlow<String?>(KEY_TOPIC, null)
    val eraFilter: StateFlow<String?> = savedState.getStateFlow<String?>(KEY_ERA, null)

    init {
        viewModelScope.launch {
            runCatching { repository.ensureSeeded() }
            SyncScheduler.catchUpIfMissed(app, repository.lastSyncEpochMs())
        }
    }

    fun openSection(section: Section) {
        savedState.set<String?>(KEY_TOPIC, null)
        savedState.set<String>(KEY_SECTION, section.name)
    }

    fun selectTopic(topicId: String?) {
        savedState.set<String?>(KEY_TOPIC, topicId)
    }

    fun setEraFilter(eraId: String?) {
        savedState.set<String?>(KEY_ERA, eraId)
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { preferences.setLanguage(language) }
    }

    fun setReadingLevel(level: ReadingLevel) {
        viewModelScope.launch { preferences.setReadingLevel(level) }
    }

    companion object {
        private const val KEY_SECTION = "section"
        private const val KEY_TOPIC = "selected_topic"
        private const val KEY_ERA = "era_filter"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as LibDroidApplication
                AppViewModel(
                    app = app,
                    repository = app.container.repository,
                    preferences = app.container.preferences,
                    savedState = createSavedStateHandle(),
                )
            }
        }
    }
}

fun sectionOf(name: String): Section =
    Section.entries.firstOrNull { it.name == name } ?: Section.HOME
