package cz.euroklicmapa.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import cz.euroklicmapa.data.model.Announcement
import cz.euroklicmapa.ui.theme.EuroklicTheme
import cz.euroklicmapa.util.isCzechUi
import cz.euroklicmapa.util.openUrl
import cz.euroklicmapa.util.t

/** One notice from the author. Plain text, dismissible, 48 dp targets; warnings get an icon, not only colour. */
@Composable
fun AnnouncementBanner(
    announcement: Announcement,
    onDismiss: () -> Unit,
    onViewed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(announcement.id) { onViewed() }
    val context = LocalContext.current
    val urgent = announcement.severity != "info"
    val body = if (isCzechUi()) announcement.text else announcement.text_en?.takeIf { it.isNotBlank() } ?: announcement.text
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        shape = EuroklicTheme.shapes.card,
        color = if (urgent) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
        contentColor = if (urgent) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                if (urgent) Icons.Rounded.WarningAmber else Icons.Rounded.Info,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
            )
            Column(modifier = Modifier.weight(1f).padding(vertical = 6.dp)) {
                Text(
                    announcement.title.ifBlank { t("Oznámení") },
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.semantics { heading() },
                )
                if (body.isNotBlank()) Text(body, style = MaterialTheme.typography.bodyMedium)
                announcement.url?.takeIf { it.isNotBlank() }?.let { url ->
                    TextButton(onClick = { openUrl(context, url) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(t("Více"))
                    }
                }
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = t("Zavřít oznámení"))
            }
        }
    }
}
