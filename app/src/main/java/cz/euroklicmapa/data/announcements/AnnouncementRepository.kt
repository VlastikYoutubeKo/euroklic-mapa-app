package cz.euroklicmapa.data.announcements

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import cz.euroklicmapa.data.analytics.Analytics
import cz.euroklicmapa.data.analytics.AnalyticsEvent
import cz.euroklicmapa.data.model.Announcement
import cz.euroklicmapa.data.prefs.settingsDataStore
import cz.euroklicmapa.data.remote.EuroklicApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Notices the author posts on the web (e.g. "NRZP paused key distribution"). Fetched once per
 * app start, kept in memory only; a failure just means no banner. Dismissed ids are remembered in
 * the shared `"settings"` DataStore so a closed notice stays closed, while a new one shows.
 */
class AnnouncementRepository(
    private val appContext: Context,
    private val api: EuroklicApi,
    private val scope: CoroutineScope,
) {
    private val fetched = MutableStateFlow<List<Announcement>>(emptyList())
    private val dismissedKey = stringSetPreferencesKey("dismissed_announcements")

    /** Active, not-yet-dismissed notices, newest first. */
    val visible: Flow<List<Announcement>> = combine(
        fetched,
        appContext.settingsDataStore.data.map { it[dismissedKey].orEmpty() },
    ) { all, dismissed -> all.filter { it.id.toString() !in dismissed } }

    fun refresh() {
        scope.launch {
            runCatching { api.announcements("android") }
                .onSuccess { if (it.success) fetched.value = it.announcements }
        }
    }

    fun dismiss(id: Int) {
        scope.launch {
            appContext.settingsDataStore.edit { it[dismissedKey] = it[dismissedKey].orEmpty() + id.toString() }
        }
    }

    fun trackViewed() = Analytics.track(AnalyticsEvent.ANNOUNCEMENT_VIEW)
}
