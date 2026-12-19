package cz.euroklicmapa.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Wc
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import cz.euroklicmapa.data.prefs.AppMode
import cz.euroklicmapa.data.prefs.AppModePrefs
import cz.euroklicmapa.ui.theme.EuroklicTheme
import cz.euroklicmapa.util.t
import kotlinx.coroutines.launch

/**
 * Toalety | Odjezdy switch. The same control in the same place (top left) on both maps, so it is clear these are
 * two modes of one app and which one is active. The choice is persisted by [AppModePrefs]; `MainActivity` swaps the root.
 *
 * @param current the mode whose map this is drawn on.
 */
@Composable
fun ModeSwitchPill(current: AppMode, modifier: Modifier = Modifier) {
    Surface(
        shape = EuroklicTheme.shapes.pill,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        shadowElevation = 3.dp,
        modifier = modifier,
    ) {
        Row(Modifier.padding(3.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Segment(AppMode.EUROKLIC, current, t("Toalety"), Icons.Rounded.Wc)
            Segment(AppMode.ODJEZDY, current, t("Odjezdy"), Icons.Rounded.DirectionsBus)
        }
    }
}

@Composable
private fun Segment(target: AppMode, current: AppMode, label: String, icon: ImageVector) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val on = target == current
    Surface(
        shape = EuroklicTheme.shapes.pill,
        color = if (on) EuroklicTheme.extended.brandButton else Color.Transparent,
        contentColor = if (on) EuroklicTheme.extended.onBrandButton else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .heightIn(min = 44.dp)
            .selectable(selected = on, role = Role.Tab) {
                if (!on) scope.launch { AppModePrefs(context).set(target) }
            },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}
