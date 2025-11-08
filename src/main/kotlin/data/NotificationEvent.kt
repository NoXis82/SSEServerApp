package data

import kotlinx.serialization.Serializable

@Serializable
data class NotificationEvent(
    val id: String,
    val title: String,
    val message: String,
    val type: String
)
