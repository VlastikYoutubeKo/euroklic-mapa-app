package cz.euroklicmapa.ui.map

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import cz.euroklicmapa.R
import cz.euroklicmapa.util.openUrl
import cz.euroklicmapa.util.t

/**
 * Logo and copyright that the Mapy.com terms require on every map with their tiles: logo at least 30 px tall
 * linked to mapy.com, text linked to the copyright page. Keep it where no sheet or card covers it.
 */
@Composable
fun MapyAttribution(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Row(modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.heightIn(min = 48.dp).clickable { openUrl(context, "https://mapy.com/") },
            contentAlignment = Alignment.Center,
        ) {
            Image(painterResource(R.drawable.mapy_logo), contentDescription = "Mapy.com", modifier = Modifier.size(100.dp, 30.dp))
        }
        Box(
            Modifier.heightIn(min = 48.dp).clickable { openUrl(context, "https://api.mapy.com/copyright") },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                t("© Seznam.cz a.s. a další"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .padding(start = 4.dp)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}
