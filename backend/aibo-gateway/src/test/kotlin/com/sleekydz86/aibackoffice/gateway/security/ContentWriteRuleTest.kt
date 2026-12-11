package com.sleekydz86.aibackoffice.gateway.security

import com.sleekydz86.aibackoffice.common.Permissions
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.ApplicationContext
import org.springframework.http.MediaType
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt
import org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity
import org.springframework.test.web.reactive.server.WebTestClient

@SpringBootTest(
    properties = [
        "aibo.gateway.jwk-set-uri=http://127.0.0.1:1/oauth2/jwks",
        "aibo.gateway.issuer=aibo-auth",
    ],
)
class ContentWriteRuleTest {

    @Autowired
    private lateinit var context: ApplicationContext

    private fun client(): WebTestClient = WebTestClient.bindToApplicationContext(context)
        .apply(springSecurity())
        .configureClient()
        .build()

    @ParameterizedTest
    @ValueSource(strings = ["episodes", "external-ids", "localizations"])
    @DisplayName("작품 수정 권한이 있어도 회차, 외부 ID, 현지화는 관문으로 바로 바꾸지 못한다")
    fun directCatalogWriteIsDenied(path: String) {
        // given
        val writer = mockJwt().authorities(
            SimpleGrantedAuthority(Permissions.CONTENT_READ),
            SimpleGrantedAuthority(Permissions.CONTENT_WRITE),
        )

        // when
        val response = client().mutateWith(writer)
            .post().uri("/api/content/admin/catalog/$path")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue("{}")
            .exchange()

        // then
        response.expectStatus().isForbidden
    }

    @ParameterizedTest
    @ValueSource(strings = ["9", "130"])
    @DisplayName("작품 수정 권한이 있어도 TMDB 반영 되돌리기는 관문으로 바로 부르지 못하고 승인한 변경 되돌리기로만 한다")
    fun directApplyRevertIsDenied(titleId: String) {
        // given
        val writer = mockJwt().authorities(
            SimpleGrantedAuthority(Permissions.CONTENT_READ),
            SimpleGrantedAuthority(Permissions.CONTENT_WRITE),
        )

        // when
        val response = client().mutateWith(writer)
            .post().uri("/api/content/admin/tmdb/titles/$titleId/apply-revert")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue("{}")
            .exchange()

        // then
        response.expectStatus().isForbidden
    }
}
