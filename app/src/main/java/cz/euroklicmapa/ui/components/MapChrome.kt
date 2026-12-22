package cz.euroklicmapa.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import cz.euroklicmapa.data.prefs.DesignVariant
import cz.euroklicmapa.ui.theme.EuroklicTheme
import cz.euroklicmapa.ui.theme.contrastBorder

// Shared map chrome: the toilet map and the Odjezdy map use the same mode switch, search box and
// filter chips, so switching modes changes the content, not the controls.

/** Filter chip floating over the map: brand fill + check when selected, light border otherwise. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapFilterChip(label: String, selected: Boolean, icon: ImageVector? = null, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = when {
            selected -> {
                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
            }
            icon != null -> {
                { Icon(icon, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
            }
            else -> null
        },
        shape = EuroklicTheme.shapes.pill,
        elevation = FilterChipDefaults.filterChipElevation(elevation = 2.dp),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = MaterialTheme.colorScheme.outlineVariant,
            selectedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            borderWidth = EuroklicTheme.shapes.outlineWidth,
            selectedBorderWidth = if (EuroklicTheme.variant == DesignVariant.KONTRAST) 2.dp else 0.dp,
        ),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = EuroklicTheme.extended.chipBackground,
            labelColor = EuroklicTheme.extended.chipText,
            iconColor = EuroklicTheme.extended.chipText,
            selectedContainerColor = EuroklicTheme.extended.selectedChip,
            selectedLabelColor = EuroklicTheme.extended.onSelectedChip,
            selectedLeadingIconColor = EuroklicTheme.extended.onSelectedChip,
        ),
    )
}

/** Same surface as the toilet map's search field, as a button that opens a search screen. */
@Composable
fun MapSearchButton(placeholder: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        border = contrastBorder(),
        shape = EuroklicTheme.shapes.sheet,
        color = EuroklicTheme.extended.cardSurface,
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .semantics { role = Role.Button },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp).heightIn(min = 56.dp),
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(12.dp))
            Text(placeholder, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** "Seznam": the same places as text, one tap from the map (the text-first path, also for TalkBack). */
@Composable
fun MapListButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    androidx.compose.material3.Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 52.dp),
        shape = EuroklicTheme.shapes.pill,
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 3.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
        ) {
            androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.AutoMirrored.Rounded.List, contentDescription = null, modifier = Modifier.size(20.dp))
            androidx.compose.material3.Text(cz.euroklicmapa.util.t("Seznam"), style = MaterialTheme.typography.titleSmall)
        }
    }
}
