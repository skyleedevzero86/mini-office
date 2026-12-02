package com.sleekydz86.aibackoffice.gateway.apidocs

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicReference
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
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
    @DisplayName("스웨거 화면 설정에 전체 문서와 모든 서비스 문서 주소가 들어 있고 전체 문서가 먼저 열린다")
    fun swaggerConfigListsAllServices() {
        // when
        val result = client().get().uri("/v3/api-docs/swagger-config")
            .exchange()
            .expectStatus().isOk
            .expectBody().returnResult()

        // then
        val body = jsonMapper.readValue(result.responseBody, Map::class.java)
        val urls = (body["urls"] as List<*>).map { (it as Map<*, *>)["url"] }.toSet()
        assertEquals(ApiDocsServices.ALL.map { it.gatewayDocsPath }.toSet() + ApiDocsServices.ALL_DOCS_PATH, urls)
        assertEquals(ApiDocsServices.ALL_NAME, body["urls.primaryName"])
    }

    @Test
    @DisplayName("전체 문서는 서비스 문서를 합치고 태그와 데이터 이름 앞에 서비스 이름을 붙인다")
    fun mergesAllServiceDocs() {
        // when
        val result = client().get().uri(ApiDocsServices.ALL_DOCS_PATH)
            .exchange()
            .expectStatus().isOk
            .expectBody().returnResult()

        // then
        val body = jsonMapper.readValue(result.responseBody, Map::class.java)
        val paths = body["paths"] as Map<*, *>
        val channels = (paths["/api/operation/channels"] as Map<*, *>)["get"] as Map<*, *>
        assertEquals(listOf("operation · 편성"), channels["tags"])
        assertEquals("Operation_channels", channels["operationId"])
        val schemaRef = (((((channels["responses"] as Map<*, *>)["200"] as Map<*, *>)["content"] as Map<*, *>)["application/json"] as Map<*, *>)["schema"] as Map<*, *>)["\$ref"]
        assertEquals("#/components/schemas/OperationChannelView", schemaRef)
        val schemas = (body["components"] as Map<*, *>)["schemas"] as Map<*, *>
        assertTrue(schemas.containsKey("OperationChannelView"))
        assertTrue(schemas.containsKey("ContentMetaTitleView"))
        assertTrue(paths.containsKey("/api/content/catalog/titles"))
        assertFalse(paths.containsKey("/api/catalog/titles"))
        assertTrue((body["info"] as Map<*, *>)["description"].toString().contains("aibo 인증 서비스"))
    }

    @Test
    @DisplayName("content-meta 문서는 gateway 주소와 로그인 토큰 방식으로 바꿔 보여 준다")
    fun rewritesContentMetaDocs() {
        // when
        val result = client().get().uri("/v3/api-docs/content-meta")
            .exchange()
            .expectStatus().isOk
            .expectBody().returnResult()

        // then
        val body = jsonMapper.readValue(result.responseBody, Map::class.java)
        val paths = body["paths"] as Map<*, *>
        assertTrue(paths.containsKey("/api/content/admin/migration/runs"))
        val run = (paths["/api/content/admin/migration/runs"] as Map<*, *>)["post"] as Map<*, *>
        assertEquals(listOf(mapOf("bearerAuth" to emptyList<String>())), run["security"])
        val schemes = (body["components"] as Map<*, *>)["securitySchemes"] as Map<*, *>
        assertEquals(setOf("bearerAuth"), schemes.keys)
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
                val bytes = OPERATION_DOCS.toByteArray(Charsets.UTF_8)
                exchange.responseHeaders.add(HttpHeaders.CONTENT_TYPE, "application/json")
                exchange.sendResponseHeaders(200, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
            }
            start()
        }

        private val CONTENT_META_STUB: HttpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/") { exchange ->
                val bytes = CONTENT_META_DOCS.toByteArray(Charsets.UTF_8)
                exchange.responseHeaders.add(HttpHeaders.CONTENT_TYPE, "application/json")
                exchange.sendResponseHeaders(200, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
            }
            start()
        }

        private val OPERATION_DOCS = """{"openapi":"3.1.0","info":{"title":"aibo-operation API","version":"v1"},
            "tags":[{"name":"편성","description":"편성 주소"}],
            "paths":{"/api/operation/channels":{"get":{"tags":["편성"],"operationId":"channels",
            "responses":{"200":{"description":"성공","content":{"application/json":{"schema":{"${'$'}ref":"#/components/schemas/ChannelView"}}}}}}}},
            "components":{"schemas":{"ChannelView":{"type":"object"}}}}"""

        private val CONTENT_META_DOCS = """{"openapi":"3.1.0","info":{"title":"content-meta API","version":"v1"},
            "paths":{"/api/catalog/titles":{"get":{"operationId":"titles","responses":{"200":{"description":"성공",
            "content":{"application/json":{"schema":{"${'$'}ref":"#/components/schemas/TitleView"}}}}}}},
            "/api/admin/migration/runs":{"post":{"operationId":"createRun","security":[{"adminToken":[]}],
            "responses":{"200":{"description":"성공"}}}}},
            "components":{"schemas":{"TitleView":{"type":"object"}},
            "securitySchemes":{"adminToken":{"type":"apiKey","in":"header","name":"X-Admin-Token"}}}}"""

        @JvmStatic
        @DynamicPropertySource
        fun properties(registry: DynamicPropertyRegistry) {
            registry.add("OPERATION_URL") { "http://127.0.0.1:${STUB.address.port}" }
            registry.add("CONTENT_META_URL") { "http://127.0.0.1:${CONTENT_META_STUB.address.port}" }
            listOf("AUTH_URL", "GOVERNANCE_URL", "AGENT_URL", "MCP_URL").forEach { name ->
                registry.add(name) { "http://127.0.0.1:1" }
            }
        }

        @JvmStatic
        @AfterAll
        fun stop() {
            STUB.stop(0)
            CONTENT_META_STUB.stop(0)
        }
    }
}
