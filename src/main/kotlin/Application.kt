import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.routing.routing
import io.ktor.server.sse.SSE
import io.ktor.server.sse.heartbeat
import io.ktor.server.sse.send
import io.ktor.server.sse.sse
import io.ktor.sse.ServerSentEvent
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import kotlin.time.Duration.Companion.milliseconds

@Serializable
data class Customer(val id: Int, val firstName: String, val lastName: String)

@Serializable
data class Product(val id: Int, val prices: List<Int>)


fun main() {
    embeddedServer(Netty, port = 8085, host = "192.168.0.104") {
        install(SSE)

        routing {
            sse("/events") {
                repeat(20) {
                    send(ServerSentEvent("this is SSE #$it"))
                    delay(1000)
                }
            }

            // example with serialization
            sse("/json", serialize = { typeInfo, it ->
                val serializer = Json.serializersModule.serializer(typeInfo.kotlinType!!)
                Json.encodeToString(serializer, it)
            }) {
                repeat(20) {
                    send(Customer(0, "Jet", "Brains"))
                    delay(5000)
                }
//                send(Product(0, listOf(100, 200)))
            }

            // example with heartbeat
            sse("/heartbeat") {
                heartbeat {
                    period = 10.milliseconds
                    event = ServerSentEvent("heartbeat")
                }
                // ...
                repeat(4) {
                    send(ServerSentEvent("Hello"))
                    delay(100.milliseconds)
                }
            }
        }
    }.start(wait = true)
}