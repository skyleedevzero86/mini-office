package com.sleekydz86.aibackoffice.operation.support

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

class GovernanceStub {

    data class Received(val authorization: String?, val body: String)

    private val server: HttpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private val status = AtomicInteger(200)
    private val received = CopyOnWriteArrayList<Received>()

    val baseUrl: String get() = "http://127.0.0.1:${server.address.port}"

    val requests: List<Received> get() = received.toList()

    fun start() {
        server.createContext(INGEST_PATH) { exchange ->
            exchange.requestBody.use { input ->
                received += Received(exchange.requestHeaders.getFirst("Authorization"), input.readBytes().toString(Charsets.UTF_8))
            }
            exchange.sendResponseHeaders(status.get(), -1)
            exchange.close()
        }
        server.start()
    }

    fun respondWith(code: Int) {
        status.set(code)
    }

    fun reset() {
        received.clear()
        status.set(200)
    }

    companion object {
        const val INGEST_PATH = "/internal/governance/audit-events"
    }
}
