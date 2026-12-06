package com.sleekydz86.aibackoffice.mcp.integration

import com.sleekydz86.aibackoffice.common.Permissions
import com.sleekydz86.aibackoffice.mcp.support.McpIntegrationSupport
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test

@Tag("integration")
class TokenRevocationIntegrationTest : McpIntegrationSupport() {

    private val viewerPerms = listOf(Permissions.CONTENT_READ, Permissions.SCHEDULE_READ, Permissions.ISSUE_READ)

    @Test
    @DisplayName("RS256 토큰은 tools/list 를 받고 로그아웃으로 폐기한 토큰과 권한이 바뀐 옛 토큰은 401 이다")
    fun revokedAndOldTokensAreRejected() {
        // given
        val kept = issuedUserToken("51", viewerPerms, listOf("TVN"))
        val revoked = issuedUserToken("52", viewerPerms, listOf("TVN"))
        val old = issuedUserToken("53", viewerPerms, listOf("TVN"))
        revoke(revoked)
        bumpPermissionVersion("53")

        // when
        val keptResponse = rpc(kept.value, "tools/list")
        val revokedResponse = rpc(revoked.value, "tools/list")
        val oldResponse = rpc(old.value, "tools/list")

        // then
        assertEquals(200, keptResponse.statusCode())
        assertEquals(401, revokedResponse.statusCode())
        assertEquals(401, oldResponse.statusCode())
    }

    @Test
    @DisplayName("governance 가 위임한 서비스 토큰도 폐기되면 승인 실행 주소에서 401 이다")
    fun revokedServiceTokenCannotExecute() {
        // given
        val service = issuedServiceToken("7", listOf(Permissions.SCHEDULE_PUBLISH), listOf("TVN"))
        revoke(service)

        // when
        val response = execute(service.value, 9001, "schedule_publish_slot", mapOf("slotId" to 10))

        // then
        assertEquals(401, response.statusCode())
    }
}
