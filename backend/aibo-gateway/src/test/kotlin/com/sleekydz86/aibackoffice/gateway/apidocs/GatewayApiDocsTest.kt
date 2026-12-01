package com.sleekydz86.aibackoffice.gateway.apidocs

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicReference
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.HttpHeaders
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.web.reactive.server.WebTestClient
import tools.jackson.databind.json.JsonMapper

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = [
        "aibo.gateway.jwk-set-uri=http://127.0.0.1:1/oauth2/jwks",
        "aibo.gateway.issuer=aibo-auth",
    ],
)
class GatewayApiDocsTest {

    @Value("\${local.server.port}")
    private var port: Int = 0

    private val jsonMapper = JsonMapper.builder().build()

    private fun client(): WebTestClient = WebTestClient.bindToServer().baseUrl("http://localhost:$port").build()

    @Test
    @DisplayName("게이트웨이 문서 주소는 토큰 없이 서비스의 문서를 그대로 전달한다")
    fun proxiesServiceDocs() {
        // when
        val result = client().get().uri("/v3/api-docs/operation")
            .exchange()
            .expectStatus().isOk
            .expectBody().returnResult()

        // then
        val body = jsonMapper.readValue(result.responseBody, Map::class.java)
        assertEquals("aibo-operation API", (body["info"] as Map<*, *>)["title"])
        assertEquals("/v3/api-docs", STUB_PATH.get())
        assertNull(STUB_AUTHORIZATION.get())
    }

    @Test
    @DisplayName("스웨거 화면 설정에 다섯 서비스 문서 주소가 모두 들어 있다")
    fun swaggerConfigListsAllServices() {
        // when
        val result = client().get().uri("/v3/api-docs/swagger-config")
            .exchange()
            .expectStatus().isOk
            .expectBody().returnResult()

        // then
        val body = jsonMapper.readValue(result.responseBody, Map::class.java)
        val urls = (body["urls"] as List<*>).map { (it as Map<*, *>)["url"] }.toSet()
        assertEquals(ApiDocsServices.ALL.map { it.gatewayDocsPath }.toSet(), urls)
    }

    @Test
    @DisplayName("스웨거 화면은 토큰 없이 열린다")
    fun swaggerUiIsPublic() {
        // when
        val result = client().get().uri("/swagger-ui.html").exchange()

        // then
        result.expectStatus().is3xxRedirection
    }

    @Test
    @DisplayName("업무 API 는 여전히 토큰이 필요하다")
    fun businessApiStillNeedsToken() {
        // when
        val result = client().get().uri("/api/operation/channels").exchange()

        // then
        result.expectStatus().isUnauthorized
    }

    companion object {
        private val STUB_PATH = AtomicReference<String?>()
        private val STUB_AUTHORIZATION = AtomicReference<String?>()

        private val STUB: HttpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/") { exchange ->
                STUB_PATH.set(exchange.requestURI.path)
                STUB_AUTHORIZATION.set(exchange.requestHeaders.getFirst(HttpHeaders.AUTHORIZATION))
                val bytes = """{"openapi":"3.1.0","info":{"title":"aibo-operation API","version":"v1"},"paths":{}}"""
                    .toByteArray(Charsets.UTF_8)
                exchange.responseHeaders.add(HttpHeaders.CONTENT_TYPE, "application/json")
                exchange.sendResponseHeaders(200, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
            }
            start()
        }

        @JvmStatic
        @DynamicPropertySource
        fun properties(registry: DynamicPropertyRegistry) {
            registry.add("OPERATION_URL") { "http://127.0.0.1:${STUB.address.port}" }
        }

        @JvmStatic
        @AfterAll
        fun stop() {
            STUB.stop(0)
        }
    }
}
