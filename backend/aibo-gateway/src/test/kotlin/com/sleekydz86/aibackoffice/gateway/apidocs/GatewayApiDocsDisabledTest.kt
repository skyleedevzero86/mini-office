package com.sleekydz86.aibackoffice.gateway.apidocs

import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.web.reactive.server.WebTestClient

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = [
        "aibo.gateway.jwk-set-uri=http://127.0.0.1:1/oauth2/jwks",
        "aibo.gateway.issuer=aibo-auth",
        "aibo.api-docs.enabled=false",
    ],
)
class GatewayApiDocsDisabledTest {

    @Value("\${local.server.port}")
    private var port: Int = 0

    private fun client(): WebTestClient = WebTestClient.bindToServer().baseUrl("http://localhost:$port").build()

    @Test
    @DisplayName("문서를 끄면 게이트웨이 문서 주소와 스웨거 화면은 401 로 막힌다")
    fun docsAreClosed() {
        // when
        val docs = client().get().uri("/v3/api-docs/operation").exchange()
        val ui = client().get().uri("/swagger-ui.html").exchange()

        // then
        docs.expectStatus().isUnauthorized
        ui.expectStatus().isUnauthorized
    }
}
