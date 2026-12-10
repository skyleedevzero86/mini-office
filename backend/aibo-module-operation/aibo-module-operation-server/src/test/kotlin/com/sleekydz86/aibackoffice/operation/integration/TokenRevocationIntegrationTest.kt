package com.sleekydz86.aibackoffice.operation.integration

import com.sleekydz86.aibackoffice.common.Permissions
import com.sleekydz86.aibackoffice.framework.security.test.TestTokenAuthority
import com.sleekydz86.aibackoffice.operation.support.OperationIntegrationTestSupport
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@Tag("integration")
class TokenRevocationIntegrationTest : OperationIntegrationTestSupport() {

    private val readPerms = listOf(Permissions.SCHEDULE_READ)

    private fun channels(bearer: String): ResultActions =
        mockMvc.perform(get("/api/operation/channels").header(HttpHeaders.AUTHORIZATION, bearer))

    @Test
    @DisplayName("auth 공개키로 서명한 RS256 토큰은 통과하고 로그아웃으로 폐기한 토큰은 401 이다")
    fun revokedTokenIsRejected() {
        // given
        val kept = token("31", readPerms, listOf("TVN"))
        val revoked = token("32", readPerms, listOf("TVN"))
        revoke(revoked)

        // when
        val keptResult = channels(kept.bearer)
        val revokedResult = channels(revoked.bearer)

        // then
        keptResult.andExpect(status().isOk)
        revokedResult.andExpect(status().isUnauthorized)
    }

    @Test
    @DisplayName("권한이 바뀐 사용자의 옛 토큰은 401 이고 서비스 토큰은 권한 버전과 상관없이 통과한다")
    fun oldPermissionVersionIsRejected() {
        // given
        val old = token("33", readPerms, listOf("TVN"))
        val service = token("svc:mcp", readPerms, listOf("TVN"), service = true, onBehalfOf = "33")
        bumpPermissionVersion("33")
        val renewed = token("33", readPerms, listOf("TVN"), permissionVersion = 1)

        // when
        val oldResult = channels(old.bearer)
        val serviceResult = channels(service.bearer)
        val renewedResult = channels(renewed.bearer)

        // then
        oldResult.andExpect(status().isUnauthorized)
        serviceResult.andExpect(status().isOk)
        renewedResult.andExpect(status().isOk)
    }

    @Test
    @DisplayName("다른 키로 서명한 토큰은 내용이 같아도 401 이다")
    fun foreignKeyIsRejected() {
        // given
        val foreign = TestTokenAuthority().use { it.user("34", readPerms, listOf("TVN")) }

        // when
        val result = channels(foreign.bearer)

        // then
        result.andExpect(status().isUnauthorized)
    }
}
