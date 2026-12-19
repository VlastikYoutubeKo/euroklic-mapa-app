package cz.euroklicmapa.data.model

import kotlinx.serialization.Serializable

/** `GET /api_announcements.php?platform=android` — notices the author posts from the admin. */
@Serializable
data class AnnouncementsResponse(
    val success: Boolean = false,
    val announcements: List<Announcement> = emptyList(),
)

@Serializable
data class Announcement(
    val id: Int,
    val title: String = "",
    val text: String = "",
    val text_en: String? = null,
    val url: String? = null,
    /** `info` | `warning` | `critical` */
    val severity: String = "info",
)
