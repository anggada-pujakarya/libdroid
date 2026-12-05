package com.anggada.libdroid.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.anggada.libdroid.data.model.AppLanguage
import com.anggada.libdroid.data.model.ReadingLevel
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private val Context.libDroidDataStore: DataStore<Preferences> by preferencesDataStore(name = "libdroid_prefs")

/** Persists the language flag and reading level with DataStore Preferences. */
class UserPreferences(context: Context) {

    private val store = context.applicationContext.libDroidDataStore

    private val safeData: Flow<Preferences> = store.data.catch { error ->
        if (error is IOException) emit(emptyPreferences()) else throw error
    }

    val language: Flow<AppLanguage> = safeData
        .map { prefs -> AppLanguage.fromCode(prefs[KEY_LANGUAGE]) ?: defaultLanguage() }
        .distinctUntilChanged()

    val readingLevel: Flow<ReadingLevel> = safeData
        .map { prefs -> ReadingLevel.fromKey(prefs[KEY_LEVEL]) ?: ReadingLevel.ENTHUSIAST }
        .distinctUntilChanged()

    suspend fun setLanguage(language: AppLanguage) {
        store.edit { it[KEY_LANGUAGE] = language.code }
    }

    suspend fun setReadingLevel(level: ReadingLevel) {
        store.edit { it[KEY_LEVEL] = level.key }
    }

    private fun defaultLanguage(): AppLanguage {
        val lang = Locale.getDefault().language
        return if (lang == "in" || lang == "id") AppLanguage.ID else AppLanguage.EN
    }

    private companion object {
        val KEY_LANGUAGE = stringPreferencesKey("language")
        val KEY_LEVEL = stringPreferencesKey("reading_level")
    }
}
