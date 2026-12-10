package com.sleekydz86.aibackoffice.mcp.application

import com.sleekydz86.aibackoffice.common.Permissions
import com.sleekydz86.aibackoffice.governance.api.ApprovalExecuteRequest
import com.sleekydz86.aibackoffice.governance.api.ApprovalResponse
import com.sleekydz86.aibackoffice.mcp.support.McpFixtures
import java.time.OffsetDateTime
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

class ApprovalMatchTest {

    private val requester = McpFixtures.delegated(onBehalfOf = "7", perms = setOf(Permissions.CONTENT_WRITE))
    private val arguments = mapOf<String, Any?>("titleId" to 12, "source" to "TMDB", "externalId" to "603", "options" to mapOf("b" to 2, "a" to 1))
    private val request = ApprovalExecuteRequest(70, "content_link_external_id", arguments, "approval:70")

    private fun approval(
        status: String = "APPROVED",
        requesterId: String = "7",
        toolName: String = "content_link_external_id",
        args: Map<String, Any?> = arguments,
    ) = ApprovalResponse(
        id = 70,
        toolName = toolName,
        arguments = args,
        riskLevel = "WRITE_HIGH",
        requesterId = requesterId,
        requesterName = "사용자7",
        requesterType = "AGENT",
        conversationId = null,
        reason = null,
        scopeChannel = null,
        status = status,
        approverId = "9",
        decisionComment = null,
        expiresAt = OffsetDateTime.parse("2099-01-01T00:00:00+09:00"),
        decidedAt = null,
        result = null,
        traceId = null,
        createdAt = OffsetDateTime.parse("2026-12-06T00:00:00+09:00"),
    )

    @Test
    @DisplayName("승인 상태, 요청자, 툴, 인자가 모두 같으면 통과하고 인자 순서와 숫자 크기 표현은 따지지 않는다")
    fun matchingApprovalPasses() {
        // given
        val reordered = mapOf<String, Any?>("options" to mapOf("a" to 1L, "b" to 2L), "externalId" to "603", "source" to "TMDB", "titleId" to 12L)

        // when
        val result = ApprovalMatch.mismatch(approval(args = reordered), requester, request, McpFixtures.jsonMapper)

        // then
        assertNull(result)
    }

    @Test
    @DisplayName("승인되지 않았거나 요청자, 툴, 인자 중 하나라도 다르면 이유를 돌려준다")
    fun anyDifferenceIsReported() {
        // given
        val cases = listOf(
            approval(status = "PENDING"),
            approval(status = "EXECUTED"),
            approval(requesterId = "8"),
            approval(toolName = "content_apply_tmdb"),
            approval(args = arguments + ("externalId" to "604")),
            approval(args = arguments - "source"),
        )

        // when
        val results = cases.map { ApprovalMatch.mismatch(it, requester, request, McpFixtures.jsonMapper) }

        // then
        results.forEach { assertNotNull(it) }
    }
}
