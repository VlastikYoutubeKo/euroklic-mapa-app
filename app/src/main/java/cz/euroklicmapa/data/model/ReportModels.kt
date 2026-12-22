package cz.euroklicmapa.data.model

import cz.euroklicmapa.util.t
import kotlinx.serialization.Serializable

/** The 7 reasons `POST /api_report.php` accepts — exact wire values, do not localize the enum
 *  itself; [ReportReason.label] carries the Czech text shown in the UI. */
enum class ReportReason(val wireValue: String, val label: String) {
    NOT_FOUND("not_found", t("Místo už neexistuje")),
    KEY_BROKEN("key_broken", t("Euroklíč nefunguje")),
    OUT_OF_ORDER("out_of_order", t("Mimo provoz")),
    WRONG_LOCATION("wrong_location", t("Špatná poloha")),
    WRONG_INFO("wrong_info", t("Špatné informace")),
    BAD_PHOTO("bad_photo", t("Nevhodná fotografie")),
    OTHER("other", t("Jiné")),
    ;

    /** These three show at the place right after sending (no name, 30 days); the rest go to moderators only. */
    val isPublic: Boolean get() = this == NOT_FOUND || this == KEY_BROKEN || this == OUT_OF_ORDER

    companion object {
        /** Text of a public report, or null for a reason this version doesn't know. */
        fun publicText(wire: String?): String? = when (entries.firstOrNull { it.wireValue == wire }) {
            KEY_BROKEN -> t("Euroklíč tu nefungoval")
            OUT_OF_ORDER -> t("Mimo provoz")
            NOT_FOUND -> t("Místo tu není")
            else -> null
        }
    }
}

@Serializable
data class PostReportRequest(
    val location_id: Int,
    val reason: String,
    val note: String? = null,
)
