package cz.euroklicmapa.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Which parts of the app the person wants. Whatever is switched off has no tab and no screen. */
enum class AppModules { BOTH, TOILETS, TRANSPORT }

/** Choice from the first-run screen / Nastavení. Shares the single `"settings"` DataStore. */
class ModulesPrefs(private val appContext: Context) {
    val modules: Flow<AppModules> = appContext.settingsDataStore.data.map { prefs ->
        AppModules.entries.firstOrNull { it.name == prefs[MODULES] } ?: AppModules.BOTH
    }

    /**
     * False until the first-run screen was answered or skipped. People updating from an older version
     * (they already have a stored "Co je nového" version) are not asked.
     */
    val onboardingDone: Flow<Boolean> = appContext.settingsDataStore.data.map {
        it[DONE] ?: !it[LAST_SEEN_VERSION].isNullOrEmpty()
    }

    suspend fun set(modules: AppModules) {
        appContext.settingsDataStore.edit {
            it[MODULES] = modules.name
            it[DONE] = true
        }
    }

    suspend fun skipOnboarding() {
        appContext.settingsDataStore.edit { it[DONE] = true }
    }

    private companion object {
        val MODULES = stringPreferencesKey("app_modules")
        val DONE = booleanPreferencesKey("onboarding_done_v2")
        /** Same key as [WhatsNewPrefs]. */
        val LAST_SEEN_VERSION = stringPreferencesKey("last_seen_version")
    }
}
