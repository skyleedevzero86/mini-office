package com.sleekydz86.aibackoffice.governance.integration

import com.jayway.jsonpath.JsonPath
import com.sleekydz86.aibackoffice.auth.api.ServiceTokenResponse
import com.sleekydz86.aibackoffice.common.Permissions
import com.sleekydz86.aibackoffice.common.Zones
import com.sleekydz86.aibackoffice.governance.api.ApprovalExecuteRequest
import com.sleekydz86.aibackoffice.governance.application.ApprovalService
import com.sleekydz86.aibackoffice.governance.support.GovernanceIntegrationTestSupport
import java.time.LocalDateTime
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.hasSize
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@Tag("integration")
class ApprovalFlowIntegrationTest : GovernanceIntegrationTestSupport() {

    @Autowired
    private lateinit var approvalService: ApprovalService

    private val requesterPerms = listOf(Permissions.SCHEDULE_READ, Permissions.SCHEDULE_PUBLISH)
    private val deciderPerms = listOf(Permissions.SCHEDULE_READ, Permissions.SCHEDULE_PUBLISH, Permissions.APPROVAL_DECIDE)

    @BeforeEach
    fun setUp() {
        whenever(tokenIssuer.issueFor(any(), any())).thenReturn(
            ServiceTokenResponse("delegated-token", 300, "21", requesterPerms, listOf("TVN")),
        )
        whenever(executor.execute(any(), any())).thenReturn(mapOf("ok" to true, "slotId" to 10))
    }

    private fun submit(token: String, slotId: Long = 10, reason: String = "주말 편성 게시"): Long {
        val result = mockMvc.perform(
            post("/api/governance/approvals")
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"toolName":"schedule_publish_slot","arguments":{"slotId":$slotId,"channelCode":"TVN"},"reason":"$reason"}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andReturn()
        return JsonPath.read<Number>(result.response.getContentAsString(Charsets.UTF_8), "$.id").toLong()
    }

    private fun approve(token: String, approvalId: Long): ResultActions =
        mockMvc.perform(
            post("/api/governance/approvals/$approvalId/approve")
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"comment":"확인했습니다."}"""),
        )

    private fun statusOf(approvalId: Long): String =
        db.selectApprovalStatus(approvalId)!!

    @Test
    @DisplayName("승인 요청을 올리면 PENDING 으로 저장되고 요청자와 대상 채널과 만료 시각이 남는다")
    fun submitCreatesPendingRequest() {
        // given
        val requester = bearer("21", requesterPerms, listOf("TVN"))

        // when
        val id = submit(requester)

        // then
        mockMvc.perform(get("/api/governance/approvals/$id").header(HttpHeaders.AUTHORIZATION, requester))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andExpect(jsonPath("$.requesterId").value("21"))
            .andExpect(jsonPath("$.scopeChannel").value("TVN"))
            .andExpect(jsonPath("$.riskLevel").value("WRITE_HIGH"))
            .andExpect(jsonPath("$.arguments.slotId").value(10))
        val expiresAt = db.selectApprovalExpiresAt(id)!!
        assertTrue(expiresAt.isAfter(LocalDateTime.now(Zones.SEOUL).plusHours(23)))
        verify(executor, never()).execute(any(), any())
    }

    @Test
    @DisplayName("요청한 사람은 결정 권한이 있어도 자기 요청을 승인할 수 없다")
    fun selfApprovalIsRejected() {
        // given
        val requester = bearer("22", deciderPerms, listOf("TVN"))
        val id = submit(requester)

        // when
        val result = approve(requester, id)

        // then
        result.andExpect(status().isForbidden).andExpect(jsonPath("$.code").value("SELF_APPROVAL"))
        assertEquals("PENDING", statusOf(id))
        verify(executor, never()).execute(any(), any())
    }

    @Test
    @DisplayName("다른 사람이 승인하면 요청자 대신 받은 토큰으로 한 번 실행하고 EXECUTED 로 끝난다")
    fun approvalExecutesOnceWithApprovalKey() {
        // given
        val id = submit(bearer("21", requesterPerms, listOf("TVN")))
        val approver = bearer("31", deciderPerms, listOf("TVN"))

        // when
        val result = approve(approver, id)

        // then
        result.andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("EXECUTED"))
            .andExpect(jsonPath("$.approverId").value("31"))
            .andExpect(jsonPath("$.result.ok").value(true))
        verify(tokenIssuer, times(1)).issueFor("21", id)
        val captor = argumentCaptor<ApprovalExecuteRequest>()
        verify(executor, times(1)).execute(eq("delegated-token"), captor.capture())
        assertEquals(id, captor.firstValue.approvalId)
        assertEquals("approval:$id", captor.firstValue.idempotencyKey)
        assertEquals("schedule_publish_slot", captor.firstValue.toolName)
        assertEquals(10, (captor.firstValue.arguments["slotId"] as Number).toInt())
        assertEquals("EXECUTED", statusOf(id))
    }

    @Test
    @DisplayName("이미 실행한 요청을 다시 승인하면 INVALID_STATE 이고 실행은 한 번뿐이다")
    fun secondApprovalDoesNotExecuteAgain() {
        // given
        val id = submit(bearer("21", requesterPerms, listOf("TVN")))
        val approver = bearer("31", deciderPerms, listOf("TVN"))
        val otherApprover = bearer("32", deciderPerms, listOf("TVN"))
        approve(approver, id).andExpect(status().isOk).andExpect(jsonPath("$.status").value("EXECUTED"))

        // when
        val again = approve(approver, id)
        val byOther = approve(otherApprover, id)

        // then
        again.andExpect(status().isConflict).andExpect(jsonPath("$.code").value("INVALID_STATE"))
        byOther.andExpect(status().isConflict).andExpect(jsonPath("$.code").value("INVALID_STATE"))
        verify(executor, times(1)).execute(any(), any())
        assertEquals("EXECUTED", statusOf(id))
    }

    @Test
    @DisplayName("대상 채널을 맡지 않은 사람은 승인할 수 없고 결정 권한이 없으면 403 이다")
    fun approverNeedsScopeAndPermission() {
        // given
        val id = submit(bearer("21", requesterPerms, listOf("TVN")))
        val outsider = bearer("33", deciderPerms, listOf("OCN"))
        val noDecide = bearer("34", requesterPerms, listOf("TVN"))

        // when
        val scope = approve(outsider, id)
        val permission = approve(noDecide, id)

        // then
        scope.andExpect(status().isForbidden).andExpect(jsonPath("$.code").value("SCOPE_DENIED"))
        permission.andExpect(status().isForbidden).andExpect(jsonPath("$.code").value("PERMISSION_DENIED"))
        assertEquals("PENDING", statusOf(id))
        verify(executor, never()).execute(any(), any())
    }

    @Test
    @DisplayName("실행 서비스가 실패를 돌려주면 FAILED 로 남고 다시 승인해도 실행하지 않는다")
    fun failedExecutionIsNotRetriedByApproval() {
        // given
        whenever(executor.execute(any(), any())).thenReturn(mapOf("ok" to false, "code" to "CONFLICT", "message" to "시간이 겹칩니다."))
        val id = submit(bearer("21", requesterPerms, listOf("TVN")))
        val approver = bearer("31", deciderPerms, listOf("TVN"))

        // when
        val first = approve(approver, id)
        val again = approve(approver, id)

        // then
        first.andExpect(status().isOk).andExpect(jsonPath("$.status").value("FAILED"))
        again.andExpect(status().isConflict).andExpect(jsonPath("$.code").value("INVALID_STATE"))
        verify(executor, times(1)).execute(any(), any())
    }

    @Test
    @DisplayName("만료 시각이 지난 대기 요청은 승인할 수 없고 만료 작업이 EXPIRED 로 바꾼다")
    fun pendingRequestPastDeadlineExpires() {
        // given
        val requester = bearer("21", requesterPerms, listOf("TVN"))
        val id = submit(requester)
        db.updateApprovalExpiresAt(id, LocalDateTime.now(Zones.SEOUL).minusMinutes(1))
        val approver = bearer("31", deciderPerms, listOf("TVN"))
        approve(approver, id)
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("INVALID_STATE"))
            .andExpect(jsonPath("$.message").value(containsString("기다리는 시간이 지난")))
        assertEquals("PENDING", statusOf(id))

        // when
        val expired = approvalService.expireDue()

        // then
        assertTrue(expired >= 1)
        assertEquals("EXPIRED", statusOf(id))
        mockMvc.perform(get("/api/governance/approvals/$id").header(HttpHeaders.AUTHORIZATION, requester))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("EXPIRED"))
        approve(approver, id).andExpect(status().isConflict).andExpect(jsonPath("$.code").value("INVALID_STATE"))
        val audits = db.countOutboxByAction("approval.expire", id.toString())
        assertEquals(1L, audits)
        verify(executor, never()).execute(any(), any())
    }

    @Test
    @DisplayName("만료 시각이 남은 대기 요청은 만료 작업이 건드리지 않는다")
    fun pendingRequestBeforeDeadlineStays() {
        // given
        val id = submit(bearer("21", requesterPerms, listOf("TVN")))

        // when
        approvalService.expireDue()

        // then
        assertEquals("PENDING", statusOf(id))
    }

    @Test
    @DisplayName("승인 요청 목록은 검색어가 사유나 툴 이름에 들어간 요청만 돌려주고 퍼센트 기호는 글자 그대로 찾는다")
    fun listFiltersByKeyword() {
        // given
        val requester = bearer("21", requesterPerms, listOf("TVN"))
        val decider = bearer("31", deciderPerms, listOf("TVN"))
        submit(requester, slotId = 41, reason = "검색확인 연말 특집")
        submit(requester, slotId = 42, reason = "다른 사유")

        // when
        val found = mockMvc.perform(get("/api/governance/approvals").param("q", "검색확인").header(HttpHeaders.AUTHORIZATION, decider))
        val literal = mockMvc.perform(get("/api/governance/approvals").param("q", "%").header(HttpHeaders.AUTHORIZATION, decider))

        // then
        found.andExpect(status().isOk)
            .andExpect(jsonPath("$", hasSize<Any>(1)))
            .andExpect(jsonPath("$[0].reason").value("검색확인 연말 특집"))
        literal.andExpect(status().isOk).andExpect(jsonPath("$", hasSize<Any>(0)))
    }

    @Test
    @DisplayName("승인 집계는 결정 권한이 있으면 모든 요청을, 없으면 내 요청만 세고 날짜별로 요청과 승인 수를 채운다")
    fun statsCountsByStatusAndDay() {
        // given
        val requester = bearer("21", requesterPerms, listOf("TVN"))
        val other = bearer("23", requesterPerms, listOf("TVN"))
        val decider = bearer("31", deciderPerms, listOf("TVN"))
        val first = submit(requester, slotId = 51)
        submit(requester, slotId = 52)
        submit(other, slotId = 53)
        approve(decider, first).andExpect(status().isOk)

        // when
        val all = mockMvc.perform(get("/api/governance/approvals/stats").header(HttpHeaders.AUTHORIZATION, decider))
        val mine = mockMvc.perform(get("/api/governance/approvals/stats").param("days", "3").header(HttpHeaders.AUTHORIZATION, requester))

        // then
        all.andExpect(status().isOk)
            .andExpect(jsonPath("$.byStatus.PENDING").value(2))
            .andExpect(jsonPath("$.byStatus.REJECTED").value(0))
            .andExpect(jsonPath("$.daily", hasSize<Any>(14)))
            .andExpect(jsonPath("$.daily[13].requested").value(3))
            .andExpect(jsonPath("$.daily[13].approved").value(1))
        mine.andExpect(status().isOk)
            .andExpect(jsonPath("$.byStatus.PENDING").value(1))
            .andExpect(jsonPath("$.daily", hasSize<Any>(7)))
            .andExpect(jsonPath("$.daily[6].requested").value(2))
    }
}
