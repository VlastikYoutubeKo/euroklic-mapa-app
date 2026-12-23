package cz.euroklicmapa.ui.components

import cz.euroklicmapa.util.t
import cz.euroklicmapa.ui.theme.EuroklicTheme
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import java.util.concurrent.TimeUnit

/** Below this the data is considered current and the banner stays hidden. */
private val FRESH_WINDOW_MS = TimeUnit.HOURS.toMillis(2)

fun dataAgeText(lastSyncMillis: Long?, now: Long = System.currentTimeMillis()): String? {
    if (lastSyncMillis == null) return t("Zatím se nepodařilo stáhnout aktuální data")
    val age = now - lastSyncMillis
    if (age < FRESH_WINDOW_MS) return null
    val hours = TimeUnit.MILLISECONDS.toHours(age)
    val days = TimeUnit.MILLISECONDS.toDays(age)
    val ago = when {
        days >= 1L -> t("před %s dny", days)
        hours >= 1L -> t("před %s h", hours)
        else -> t("před chvílí")
    }
    return t("Offline data · aktualizováno %s", ago)
}

/** Non-hidden staleness notice. Renders nothing when the cache is current. */
@Composable
fun DataFreshnessBanner(lastSyncMillis: Long?, modifier: Modifier = Modifier) {
    val online by cz.euroklicmapa.util.rememberIsOnline()
    // Offline mode: always say so (even with fresh data) so it's clear the app runs from the
    // downloaded places (map tiles are never stored).
    val text = if (!online) {
        t("Jste offline · místa jsou ze stažených dat, mapa se nenačte")
    } else {
        dataAgeText(lastSyncMillis) ?: return
    }
    Surface(
        shape = EuroklicTheme.shapes.pill,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(EuroklicTheme.shapes.outlineWidth, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.clearAndSetSemantics { contentDescription = text },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                Icons.Rounded.CloudOff,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
