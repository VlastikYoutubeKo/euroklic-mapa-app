package cz.euroklicmapa.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Wc
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import cz.euroklicmapa.data.prefs.AppModules
import cz.euroklicmapa.ui.theme.EuroklicTheme
import cz.euroklicmapa.util.t

/**
 * First run: one question, three big answers, nothing to log in to. Can be skipped (= both),
 * and the answer can be changed any time in Nastavení.
 */
@Composable
fun OnboardingScreen(onChoose: (AppModules) -> Unit, onSkip: () -> Unit) {
    // The choice is stored only at the very end, so the map does not start (and ask for location) behind the tour.
    var chosen by rememberSaveable { mutableStateOf<AppModules?>(null) }
    var touring by rememberSaveable { mutableStateOf(false) }
    chosen?.let { modules ->
        if (touring) {
            AppTourScreen(modules, onDone = { onChoose(modules) })
        } else {
            BackHandler { chosen = null }
            TourQuestionScreen(onYes = { touring = true }, onNo = { onChoose(modules) })
        }
        return
    }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                t("Co hledáte?"),
                style = MaterialTheme.typography.headlineLarge,
                color = EuroklicTheme.extended.textStrong,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                t("Vyberte, co chcete v aplikaci mít. Kdykoli to změníte v Nastavení."),
                style = MaterialTheme.typography.bodyLarge,
            )
            Choice(Icons.Rounded.Wc, t("Jen toalety"), t("Bezbariérové WC s Euroklíčem")) { chosen = AppModules.TOILETS }
            Choice(Icons.Rounded.DirectionsBus, t("Jen dopravu"), t("Odjezdy, spojení a vozidla na mapě")) { chosen = AppModules.TRANSPORT }
            Choice(Icons.Rounded.Apps, t("Obojí"), t("Toalety i doprava")) { chosen = AppModules.BOTH }
            Text(
                t("Přihlášení není potřeba. Přihlásit se můžete později v Nastavení."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onSkip, modifier = Modifier.heightIn(min = 48.dp)) { Text(t("Přeskočit")) }
        }
    }
}

@Composable
private fun Choice(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = EuroklicTheme.shapes.tile,
        color = EuroklicTheme.extended.cardSurface,
        border = androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(28.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
