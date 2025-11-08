import data.MessageEvent
import io.ktor.http.CacheControl
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.request.receiveParameters
import io.ktor.server.response.cacheControl
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytesWriter
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
//import io.ktor.util.cio.write
import io.ktor.utils.io.close
import io.ktor.utils.io.writeFully
//import io.ktor.utils.io.write
import io.ktor.utils.io.writeStringUtf8
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.nio.file.Files.write
import java.util.UUID
import kotlin.collections.mapOf

//
//fun main() {
//
//    val sseManager = SSEManager()
//
//
//    embeddedServer(Netty, port = 8080, host = "0.0.0.0") {
//        install(ContentNegotiation) { json() }
////        install(SSE)
//        install(CORS) {
//            anyHost()
//            allowMethod(HttpMethod.Options)
//            allowMethod(HttpMethod.Get)
//            allowMethod(HttpMethod.Post)
//            allowHeader(HttpHeaders.Authorization)
//            allowHeader(HttpHeaders.ContentType)
//            allowHeader("Last-Event-ID")
//        }
//
//        routing {
//
//            get("/") {
//                call.respondText("SSE Server is running. Use /events for SSE connection")
//            }
//
//            //Основной эндпоинт для SSE
//            get("/events") {
//                val clientId = call.request.queryParameters["clientId"] ?: UUID.randomUUID().toString()
//                val lastEventId = call.request.headers["Last_Event-ID"]
//                call.respondSSE(clientId, lastEventId, sseManager)
//            }
//
//            //Эндпоинт с авторизацией
//            get("/auth/events") {
//                val authHeader = call.request.headers["Authorization"]
//                if (authHeader == null || !authHeader.startsWith("Bearer ")) {
//                    call.respond(HttpStatusCode.Unauthorized, "Missing or invalid authorization header")
//                    return@get
//                }
//                val token = authHeader.removePrefix("Bearer ")
//                //Здесь должна быть проверка токена
//                if (token != "test-token-123") {
//                    call.respond(HttpStatusCode.Unauthorized, "Invalid token")
//                    return@get
//                }
//                val clientId = call.request.queryParameters["clientId"] ?: "auth-user-${UUID.randomUUID()}"
//                call.respondSSE(clientId, null, sseManager)
//            }
//
//            //Отправка сообщений всем клиентам
//            post("/broadcast") {
//                try {
//                    val message = call.receiveParameters()
//                    val text = message["message"] ?: "Hello from server!"
//                    val eventType = message["eventType"] ?: "message"
//                    val messageEvent = MessageEvent(
//                        id = UUID.randomUUID().toString(),
//                        text = text,
//                        timestamp = System.currentTimeMillis(),
//                        user = "server"
//                    )
//                    val jsonMessage = Json.encodeToString(MessageEvent.serializer(), messageEvent)
//                    sseManager.broadcastMessage(jsonMessage, eventType)
//                    call.respond(
//                        mapOf(
//                            "status" to "Message broadcasted",
//                            "recipients" to sseManager.getActivityConnections()
//                        )
//                    )
//                } catch (e: Exception) {
//                    call.respond(HttpStatusCode.BadRequest, mapOf("error" to e.message))
//                }
//            }
//
//
//            //Статус сервера
//            get("/status") {
//                val statusContent = """
//                    event: status
//                    activeConnections: ${sseManager.getActivityConnections()}
//                    status: running
//                    timestamp: ${System.currentTimeMillis()}
//                """.trimIndent()
//                call.respondText(statusContent)
//            }
//        }
//    }.start(wait = true)
//}

suspend fun ApplicationCall.respondSSE(clientId: String, lastEventId: String?, sseManager: SSEManager) {
    val channel = sseManager.addConnection(clientId)
    response.cacheControl(CacheControl.NoCache(null))
    respondBytesWriter(contentType = ContentType.Text.EventStream) {
        try {
            //Отправляем переподключение события если есть lastEventId
            lastEventId?.toIntOrNull()?.let { lastId ->
                val replayEvent = """
                    event: replay
                    id: ${lastId + 1}
                    data: {"message": 
                    "Replaying from id $lastId",
                    "missedEvents" : 5}
                    
                """.trimIndent()
                writeFully(replayEvent.toByteArray())
//                writeStringUtf8(replayEvent)
            }
            //Пинг каждые 30 секунд
            val pingJob = CoroutineScope(Dispatchers.IO).launch {
                while (true) {
                    delay(30_000)
                    val pingEvent = """
                        event: ping
                        id: ${System.currentTimeMillis()}
                        data: {"timestamp": ${System.currentTimeMillis()}}
                        
                    """.trimIndent()

                    try {
                        writeFully(pingEvent.toByteArray())
//                        writeStringUtf8(pingEvent)
                    } catch (e: Exception) {
                        break
                    }
                }
            }
            //Чтение из канала и отправка клиенту
            for (event in channel) {
                try {
                    writeFully(event.toByteArray())
//                    writeStringUtf8(event)
                } catch (e: Exception) {
                    break
                }
            }
            pingJob.cancel()
        } catch (e: Exception) {
            println("Connection closed for client $clientId: ${e.message}")
        } finally {
            sseManager.removeConnection(clientId)
            flushAndClose()
        }
    }
}