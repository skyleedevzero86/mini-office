package com.sleekydz86.aibackoffice.governance.integration

import com.jayway.jsonpath.JsonPath
import com.sleekydz86.aibackoffice.common.Permissions
import com.sleekydz86.aibackoffice.governance.support.GovernanceIntegrationTestSupport
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@Tag("integration")
class TokenRevocationIntegrationTest : GovernanceIntegrationTestSupport() {

    private val requesterPerms = listOf(Permissions.SCHEDULE_READ, Permissions.SCHEDULE_PUBLISH)

    private fun approvals(bearer: String): ResultActions =
        mockMvc.perform(get("/api/governance/approvals").header(HttpHeaders.AUTHORIZATION, bearer))

    private fun submit(bearer: String): Long {
        val result = mockMvc.perform(
            post("/api/governance/approvals")
                .header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"toolName":"schedule_publish_slot","arguments":{"slotId":77,"channelCode":"TVN"},"reason":"토큰 확인"}"""),
        ).andExpect(status().isOk).andReturn()
        return JsonPath.read<Number>(result.response.getContentAsString(Charsets.UTF_8), "$.id").toLong()
    }

    @Test
    @DisplayName("RS256 토큰은 통과하고 로그아웃으로 폐기한 토큰과 권한이 바뀐 옛 토큰은 401 이다")
    fun revokedAndOldTokensAreRejected() {
        // given
        val kept = token("41", requesterPerms, listOf("TVN"))
        val revoked = token("42", requesterPerms, listOf("TVN"))
        val old = token("43", requesterPerms, listOf("TVN"))
        revoke(revoked)
        bumpPermissionVersion("43")

        // when
        val keptResult = approvals(kept.bearer)
        val revokedResult = approvals(revoked.bearer)
        val oldResult = approvals(old.bearer)

        // then
        keptResult.andExpect(status().isOk)
        revokedResult.andExpect(status().isUnauthorized)
        oldResult.andExpect(status().isUnauthorized)
    }

    @Test
    @DisplayName("승인 상태 재확인 내부 주소는 서비스 토큰만 읽고 사람 토큰은 403 이며 폐기한 서비스 토큰은 401 이다")
    fun internalApprovalLookupNeedsLiveServiceToken() {
        // given
        val requester = token("44", requesterPerms, listOf("TVN"))
        val approvalId = submit(requester.bearer)
        val service = serviceToken("44", requesterPerms, listOf("TVN"))
        val revokedService = serviceToken("44", requesterPerms, listOf("TVN"))
        revoke(revokedService)
        val path = "/internal/governance/approvals/$approvalId"

        // when
        val byService = mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, service.bearer))
        val byHuman = mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, requester.bearer))
        val byRevoked = mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, revokedService.bearer))

        // then
        byService.andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andExpect(jsonPath("$.toolName").value("schedule_publish_slot"))
        byHuman.andExpect(status().isForbidden)
        byRevoked.andExpect(status().isUnauthorized)
    }
}
