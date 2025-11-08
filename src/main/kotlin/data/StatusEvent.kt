package data

import kotlinx.serialization.Serializable

@Serializable
data class StatusEvent(
    val status: String,
    val activeUsers: Int,
    val serverTime: Long
)
