package cz.euroklicmapa.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wc
import androidx.compose.ui.graphics.vector.ImageVector
import cz.euroklicmapa.util.t

/** The three places of the app, the same bottom bar everywhere: toilets, public transport, settings. */
enum class AppSection(val icon: ImageVector) {
    TOALETY(Icons.Rounded.Wc),
    DOPRAVA(Icons.Rounded.DirectionsBus),
    NASTAVENI(Icons.Rounded.Settings);

    val label: String
        get() = when (this) {
            TOALETY -> t("Toalety")
            DOPRAVA -> t("Doprava")
            NASTAVENI -> t("Nastavení")
        }
}
