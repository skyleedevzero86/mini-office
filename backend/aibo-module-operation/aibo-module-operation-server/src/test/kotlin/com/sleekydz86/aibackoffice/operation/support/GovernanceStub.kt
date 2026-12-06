package com.sleekydz86.aibackoffice.operation.support

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

class GovernanceStub {

    data class Received(val authorization: String?, val body: String)

    private val server: HttpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private val status = AtomicInteger(200)
    private val received = CopyOnWriteArrayList<Received>()
    private val approvals = ConcurrentHashMap<Long, String>()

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
        server.createContext(APPROVAL_PATH) { exchange ->
            val id = exchange.requestURI.path.removePrefix(APPROVAL_PATH).toLongOrNull()
            val body = id?.let(approvals::get)
            if (body == null) {
                exchange.sendResponseHeaders(404, -1)
            } else {
                val bytes = body.toByteArray(Charsets.UTF_8)
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
            }
            exchange.close()
        }
        server.start()
    }

    fun approval(id: Long, toolName: String, arguments: String, status: String = "APPROVED", requesterId: String = "7") {
        approvals[id] = """
            {"id":$id,"toolName":"$toolName","arguments":$arguments,"riskLevel":"WRITE_HIGH","requesterId":"$requesterId",
            "requesterType":"AGENT","status":"$status","expiresAt":"2099-01-01T00:00:00+09:00","createdAt":"2026-12-01T00:00:00+09:00"}
        """.trimIndent()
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
        const val APPROVAL_PATH = "/internal/governance/approvals/"
    }
}
