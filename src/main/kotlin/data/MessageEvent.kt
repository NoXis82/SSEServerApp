package data

import kotlinx.serialization.Serializable

@Serializable
data class MessageEvent(
    val id: String,
    val text: String,
    val timestamp: Long,
    val user: String
)
