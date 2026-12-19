package cz.euroklicmapa.util

/**
 * The feed mixes wheelchair platforms, lifts and accessible entrances in with the toilets
 * (`amenity` = `wheelchair_platform` / `lift` / `accessible_entrance`; the newer `kind` field is
 * only on `api_app_places.php`). They are not toilets, so the app lists them apart and never
 * offers one as the "nearest toilet".
 */
private val ACCESS_AID_AMENITIES = setOf("wheelchair_platform", "lift", "accessible_entrance")

fun isAccessAid(amenity: String?): Boolean = amenity != null && amenity in ACCESS_AID_AMENITIES

/** Czech label of the aid, used as the fallback title and the type line. */
fun accessAidLabel(amenity: String?): String = when (amenity) {
    "lift" -> t("Výtah")
    "accessible_entrance" -> t("Bezbariérový vstup")
    else -> t("Plošina")
}
