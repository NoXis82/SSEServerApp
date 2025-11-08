import data.StatusEvent
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class SSEManager {

    private val connections = ConcurrentHashMap<String, Channel<String>>()
    private val messageId = AtomicInteger(1)


    suspend fun addConnection(clientId: String): Channel<String> {
        val channel = Channel<String>(Channel.UNLIMITED)
        connections[clientId] = channel

        //Отправляем приветственное сообщение
        val welcomeEvent = """
            event: connected
            id: ${messageId.getAndIncrement()}
            
        """.trimIndent()


        channel.send(welcomeEvent)
        broadcastUserCount()
        return channel
    }

    private suspend fun broadcastUserCount() {
        val status = StatusEvent(
            status = "online",
            activeUsers = connections.size,
            serverTime = System.currentTimeMillis()
        )

        val statusJson = Json.encodeToString(StatusEvent.serializer(),status)
        broadcastMessage(statusJson, "status")
    }

    suspend fun broadcastMessage(message: String, eventType: String = "message") {
        val event = """
            event: $eventType
            id: ${messageId.getAndIncrement()}
            data: $message
            
        """.trimIndent()
        connections.values.forEach { channel ->
            try {
                channel.send(event)
            } catch (e: Exception) {
                //Канал закрыт, удаляем соединение
                connections.entries.removeIf {
                    it.value == channel
                }
            }
        }
    }

    fun removeConnection(clientId: String) {
        connections.remove(clientId)
        runBlocking {
            broadcastUserCount()
        }
    }

    suspend fun sendToClient(clientId: String, message: String, eventType: String = "message") {
        val event = """
            event: $eventType
            id: ${messageId.getAndIncrement()}
            data: $message
            
        """.trimIndent()

        connections[clientId]?.send(event)
    }

    fun getActivityConnections(): Int = connections.size

}