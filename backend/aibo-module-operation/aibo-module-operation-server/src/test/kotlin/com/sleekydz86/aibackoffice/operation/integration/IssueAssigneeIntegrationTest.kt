package com.sleekydz86.aibackoffice.operation.integration

import com.sleekydz86.aibackoffice.common.Permissions
import com.sleekydz86.aibackoffice.operation.support.OperationIntegrationTestSupport
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.mockito.kotlin.whenever
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@Tag("integration")
class IssueAssigneeIntegrationTest : OperationIntegrationTestSupport() {

    private val perms = listOf(Permissions.ISSUE_READ, Permissions.ISSUE_WRITE)

    @BeforeEach
    fun setUp() {
        whenever(serviceTokenProvider.token()).thenReturn("operation-service-token")
        AUTH.user(601, active = true, perms = listOf(Permissions.ISSUE_READ))
        AUTH.user(602, active = false, perms = listOf(Permissions.ISSUE_READ))
        AUTH.user(603, active = true, perms = listOf(Permissions.SCHEDULE_READ))
    }

    private fun create(token: String): Long = idOf(
        mockMvc.perform(
            post("/api/operation/issues")
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"type":"RIGHTS","severity":"LOW","title":"담당자 확인","description":"배정 확인","channelCode":"TVN"}"""),
        ).andExpect(status().isOk).andReturn(),
    )

    private fun assign(token: String, issueId: Long, assigneeId: Long): ResultActions =
        mockMvc.perform(
            post("/api/operation/issues/$issueId/assign")
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"assigneeId":$assigneeId}"""),
        )

    @Test
    @DisplayName("auth 에 있고 사용 중이며 이슈를 볼 수 있는 계정만 담당자로 배정한다")
    fun onlyActiveAssigneeWithIssueReadIsAssigned() {
        // given
        val token = bearer("61", perms, listOf("TVN"))
        val issueId = create(token)

        // when
        val missing = assign(token, issueId, 699)
        val inactive = assign(token, issueId, 602)
        val noIssueRead = assign(token, issueId, 603)
        val ok = assign(token, issueId, 601)

        // then
        listOf(missing, inactive, noIssueRead).forEach {
            it.andExpect(status().isBadRequest).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        }
        ok.andExpect(status().isOk)
            .andExpect(jsonPath("$.assigneeId").value(601))
            .andExpect(jsonPath("$.status").value("ASSIGNED"))
        mockMvc.perform(get("/api/operation/issues/$issueId").header(HttpHeaders.AUTHORIZATION, token))
            .andExpect(jsonPath("$.assigneeId").value(601))
    }
}
