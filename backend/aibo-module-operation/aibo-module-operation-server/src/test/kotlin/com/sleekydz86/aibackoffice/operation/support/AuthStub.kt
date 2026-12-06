package com.sleekydz86.aibackoffice.operation.support

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentHashMap

class AuthStub {

    private val server: HttpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private val users = ConcurrentHashMap<Long, String>()

    val baseUrl: String get() = "http://127.0.0.1:${server.address.port}"

    fun start() {
        server.createContext(AUTHORITY_PREFIX) { exchange ->
            val id = exchange.requestURI.path.removePrefix(AUTHORITY_PREFIX).removeSuffix(AUTHORITY_SUFFIX).toLongOrNull()
            val body = id?.let(users::get)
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

    fun user(id: Long, active: Boolean, perms: List<String>) {
        val permList = perms.joinToString(",") { "\"$it\"" }
        users[id] = """{"userId":"$id","active":$active,"roles":[],"perms":[$permList],"scopes":["TVN"]}"""
    }

    companion object {
        const val AUTHORITY_PREFIX = "/internal/auth/users/"
        const val AUTHORITY_SUFFIX = "/authority"
    }
}
