package com.sleekydz86.aibackoffice.operation.integration

import com.sleekydz86.aibackoffice.common.Headers
import com.sleekydz86.aibackoffice.common.Permissions
import com.sleekydz86.aibackoffice.common.Zones
import com.sleekydz86.aibackoffice.operation.support.OperationIntegrationTestSupport
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import org.hamcrest.Matchers.containsString
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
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
class DirectCallPermissionIntegrationTest : OperationIntegrationTestSupport() {

    private val allWrite = listOf(
        Permissions.SCHEDULE_READ,
        Permissions.SCHEDULE_DRAFT,
        Permissions.SCHEDULE_PUBLISH,
        Permissions.ISSUE_READ,
        Permissions.EXPOSURE_WRITE,
    )
    private val viewerPerms = listOf(Permissions.SCHEDULE_READ, Permissions.ISSUE_READ)

    private var slotId: Long = 0
    private var contentId: Long = 0

    @BeforeEach
    fun createDraftSlot() {
        val day = nextDay()
        contentId = nextContentId()
        slotId = idOf(
            mockMvc.perform(
                post("/api/operation/schedule-slots")
                    .header(HttpHeaders.AUTHORIZATION, bearer("7", allWrite, listOf("TVN")))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(draftJson("TVN", contentId, "12", day.atTime(14, 0), day.atTime(15, 0))),
            ).andExpect(status().isOk).andReturn(),
        )
    }

    private fun slotStatus(): String =
        db.selectSlotStatus(slotId)!!

    private fun postAction(path: String, token: String, approvalId: String? = "901", body: String? = null): ResultActions {
        val request = post(path).header(HttpHeaders.AUTHORIZATION, token)
        approvalId?.let { request.header(Headers.APPROVAL_ID, it) }
        body?.let { request.contentType(MediaType.APPLICATION_JSON).content(it) }
        return mockMvc.perform(request)
    }

    private fun ResultActions.permissionDenied(): ResultActions =
        andExpect(status().isForbidden).andExpect(jsonPath("$.code").value("PERMISSION_DENIED"))

    private fun ResultActions.scopeDenied(): ResultActions =
        andExpect(status().isForbidden).andExpect(jsonPath("$.code").value("SCOPE_DENIED"))

    @Test
    @DisplayName("토큰 없이 부르면 401 UNAUTHORIZED 로 막는다")
    fun noTokenIsUnauthorized() {
        // when
        val result = mockMvc.perform(get("/api/operation/schedule-slots"))

        // then
        result.andExpect(status().isUnauthorized).andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
    }

    @Test
    @DisplayName("schedule:draft 권한이 없으면 초안을 만들 수 없다")
    fun draftNeedsDraftPermission() {
        // given
        val token = bearer("8", listOf(Permissions.SCHEDULE_READ, Permissions.SCHEDULE_PUBLISH), listOf("TVN"))
        val day = nextDay()

        // when
        val result = mockMvc.perform(
            post("/api/operation/schedule-slots")
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(draftJson("TVN", nextContentId(), "12", day.atTime(14, 0), day.atTime(15, 0))),
        )

        // then
        result.permissionDenied()
    }

    @Test
    @DisplayName("schedule:publish 권한이 없는 서비스 토큰은 게시, 게시 취소, 편성 취소를 모두 할 수 없다")
    fun publishFamilyNeedsPublishPermission() {
        // given
        val token = serviceBearer(listOf(Permissions.SCHEDULE_READ, Permissions.SCHEDULE_DRAFT, Permissions.EXPOSURE_WRITE), listOf("TVN"))

        // when
        val publish = postAction("/api/operation/schedule-slots/$slotId/publish", token)
        val unpublish = postAction("/api/operation/schedule-slots/$slotId/unpublish", token)
        val cancel = postAction("/api/operation/schedule-slots/$slotId/cancel", token)

        // then
        publish.permissionDenied()
        unpublish.permissionDenied()
        cancel.permissionDenied()
        assertEquals("DRAFT", slotStatus())
    }

    @Test
    @DisplayName("exposure:write 권한이 없는 서비스 토큰은 작품을 숨기거나 숨김을 풀 수 없다")
    fun exposureNeedsExposurePermission() {
        // given
        val token = serviceBearer(listOf(Permissions.SCHEDULE_READ, Permissions.SCHEDULE_PUBLISH, Permissions.ISSUE_READ), listOf("TVN"))

        // when
        val hide = postAction("/api/operation/exposures/$contentId/hide", token, body = """{"issueId":1,"reason":"숨김"}""")
        val restore = postAction("/api/operation/exposures/$contentId/restore", token, body = """{"reason":"해제"}""")

        // then
        hide.permissionDenied()
        restore.permissionDenied()
        val rows = db.countExposureByContentId(contentId)
        assertEquals(0L, rows)
    }

    @Test
    @DisplayName("권한이 다 있어도 담당 채널 밖이면 SCOPE_DENIED 로 막는다")
    fun outsideChannelIsScopeDenied() {
        // given
        val human = bearer("9", allWrite, listOf("OCN"))
        val service = serviceBearer(allWrite, listOf("OCN"))
        val day = nextDay()

        // when
        val draft = mockMvc.perform(
            post("/api/operation/schedule-slots")
                .header(HttpHeaders.AUTHORIZATION, human)
                .contentType(MediaType.APPLICATION_JSON)
                .content(draftJson("TVN", nextContentId(), "12", day.atTime(14, 0), day.atTime(15, 0))),
        )
        val read = mockMvc.perform(get("/api/operation/schedule-slots/$slotId").header(HttpHeaders.AUTHORIZATION, human))
        val conflicts = mockMvc.perform(
            get("/api/operation/schedule-slots/conflicts")
                .header(HttpHeaders.AUTHORIZATION, human)
                .param("channelCode", "TVN")
                .param("contentId", "1")
                .param("startAt", iso(day.atTime(14, 0)))
                .param("endAt", iso(day.atTime(15, 0))),
        )
        val publish = postAction("/api/operation/schedule-slots/$slotId/publish", service)
        val unpublish = postAction("/api/operation/schedule-slots/$slotId/unpublish", service)
        val cancel = postAction("/api/operation/schedule-slots/$slotId/cancel", service)

        // then
        draft.scopeDenied().andExpect(jsonPath("$.message").value(containsString("TVN")))
        read.scopeDenied()
        conflicts.scopeDenied()
        publish.scopeDenied()
        unpublish.scopeDenied()
        cancel.scopeDenied()
        assertEquals("DRAFT", slotStatus())
    }

    @Test
    @DisplayName("조회 권한만 가진 사용자는 읽을 수 있지만 쓰기는 모두 403 이다")
    fun viewerCanReadButNotWrite() {
        // given
        val viewer = bearer("10", viewerPerms, listOf("TVN"))
        val day = nextDay()

        // when
        val channels = mockMvc.perform(get("/api/operation/channels").header(HttpHeaders.AUTHORIZATION, viewer))
        val slots = mockMvc.perform(get("/api/operation/schedule-slots").param("channelCode", "TVN").header(HttpHeaders.AUTHORIZATION, viewer))
        val slot = mockMvc.perform(get("/api/operation/schedule-slots/$slotId").header(HttpHeaders.AUTHORIZATION, viewer))
        val exposures = mockMvc.perform(get("/api/operation/exposures").header(HttpHeaders.AUTHORIZATION, viewer))
        val draft = mockMvc.perform(
            post("/api/operation/schedule-slots")
                .header(HttpHeaders.AUTHORIZATION, viewer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(draftJson("TVN", nextContentId(), "12", day.atTime(14, 0), day.atTime(15, 0))),
        )
        val publish = postAction("/api/operation/schedule-slots/$slotId/publish", viewer)
        val cancel = postAction("/api/operation/schedule-slots/$slotId/cancel", viewer)
        val hide = postAction("/api/operation/exposures/$contentId/hide", viewer, body = """{"issueId":1,"reason":"숨김"}""")

        // then
        channels.andExpect(status().isOk)
        slots.andExpect(status().isOk)
        slot.andExpect(status().isOk).andExpect(jsonPath("$.id").value(slotId))
        exposures.andExpect(status().isOk)
        draft.permissionDenied()
        publish.permissionDenied()
        cancel.permissionDenied()
        hide.permissionDenied()
        assertEquals("DRAFT", slotStatus())
    }

    @Test
    @DisplayName("사람 토큰은 권한과 승인 번호가 있어도 MCP 실행을 거치지 않으면 게시, 취소, 숨김을 할 수 없다")
    fun humanTokenCannotSkipApprovedExecution() {
        // given
        val human = bearer("7", allWrite, listOf("TVN"))

        // when
        val publish = postAction("/api/operation/schedule-slots/$slotId/publish", human)
        val cancel = postAction("/api/operation/schedule-slots/$slotId/cancel", human)
        val hide = postAction("/api/operation/exposures/$contentId/hide", human, body = """{"issueId":1,"reason":"숨김"}""")

        // then
        publish.andExpect(status().isForbidden).andExpect(jsonPath("$.code").value("APPROVAL_REQUIRED"))
        cancel.andExpect(status().isForbidden).andExpect(jsonPath("$.code").value("APPROVAL_REQUIRED"))
        hide.andExpect(status().isForbidden).andExpect(jsonPath("$.code").value("APPROVAL_REQUIRED"))
        assertEquals("DRAFT", slotStatus())
    }

    @Test
    @DisplayName("서비스 토큰이어도 승인 번호 헤더가 없으면 APPROVAL_REQUIRED 로 막는다")
    fun serviceTokenNeedsApprovalId() {
        // given
        val service = serviceBearer(allWrite, listOf("TVN"))

        // when
        val publish = postAction("/api/operation/schedule-slots/$slotId/publish", service, approvalId = null)
        val unpublish = postAction("/api/operation/schedule-slots/$slotId/unpublish", service, approvalId = null)
        val restore = postAction("/api/operation/exposures/$contentId/restore", service, approvalId = null, body = """{"reason":"해제"}""")

        // then
        publish.andExpect(status().isForbidden).andExpect(jsonPath("$.code").value("APPROVAL_REQUIRED"))
        unpublish.andExpect(status().isForbidden).andExpect(jsonPath("$.code").value("APPROVAL_REQUIRED"))
        restore.andExpect(status().isForbidden).andExpect(jsonPath("$.code").value("APPROVAL_REQUIRED"))
    }

    @Test
    @DisplayName("권한과 채널과 승인 번호가 다 맞는 서비스 토큰은 게시하고 되돌리고 취소할 수 있다")
    fun approvedServiceCallPasses() {
        // given
        val service = serviceBearer(allWrite, listOf("TVN"))
        GOVERNANCE.approval(911, "schedule_publish_slot", """{"slotId":$slotId}""")
        GOVERNANCE.approval(912, "revert_change", """{"changeId":1}""")
        GOVERNANCE.approval(913, "schedule_cancel_slot", """{"slotId":$slotId}""")

        // when
        val publish = postAction("/api/operation/schedule-slots/$slotId/publish", service, approvalId = "911")
        val unpublish = postAction("/api/operation/schedule-slots/$slotId/unpublish", service, approvalId = "912")
        val cancel = postAction("/api/operation/schedule-slots/$slotId/cancel", service, approvalId = "913")

        // then
        publish.andExpect(status().isOk).andExpect(jsonPath("$.status").value("PUBLISHED"))
        unpublish.andExpect(status().isOk).andExpect(jsonPath("$.status").value("DRAFT"))
        cancel.andExpect(status().isOk).andExpect(jsonPath("$.status").value("CANCELED"))
        assertEquals("CANCELED", slotStatus())
    }

    @Test
    @DisplayName("서비스 토큰이어도 governance 에서 승인되지 않았거나 다른 대상이나 대상 번호가 없거나 다른 사람의 승인이면 실행하지 않는다")
    fun unapprovedOrMismatchedApprovalIsRejected() {
        // given
        val service = serviceBearer(allWrite, listOf("TVN"))
        GOVERNANCE.approval(921, "schedule_publish_slot", """{"slotId":$slotId}""", status = "PENDING")
        GOVERNANCE.approval(922, "schedule_publish_slot", """{"slotId":${slotId + 100000}}""")
        GOVERNANCE.approval(923, "schedule_cancel_slot", """{"slotId":$slotId}""")
        GOVERNANCE.approval(924, "schedule_publish_slot", """{"slotId":$slotId}""", requesterId = "99")
        GOVERNANCE.approval(925, "schedule_publish_slot", "{}")

        // when
        val pending = postAction("/api/operation/schedule-slots/$slotId/publish", service, approvalId = "921")
        val otherSlot = postAction("/api/operation/schedule-slots/$slotId/publish", service, approvalId = "922")
        val otherTool = postAction("/api/operation/schedule-slots/$slotId/publish", service, approvalId = "923")
        val otherRequester = postAction("/api/operation/schedule-slots/$slotId/publish", service, approvalId = "924")
        val missing = postAction("/api/operation/schedule-slots/$slotId/publish", service, approvalId = "929")
        val noTarget = postAction("/api/operation/schedule-slots/$slotId/publish", service, approvalId = "925")

        // then
        listOf(pending, otherSlot, otherTool, otherRequester, missing, noTarget).forEach {
            it.andExpect(status().isForbidden).andExpect(jsonPath("$.code").value("APPROVAL_REQUIRED"))
        }
        assertEquals("DRAFT", slotStatus())
    }

    @Test
    @DisplayName("시작까지 두 시간이 안 남은 초안은 급한 초안 툴로 승인된 서비스 호출만 만들고 다른 툴 승인이나 사람 토큰은 막는다")
    fun urgentDraftNeedsUrgentDraftApproval() {
        // given
        val start = LocalDateTime.now(Zones.SEOUL).plusMinutes(15).truncatedTo(ChronoUnit.MINUTES)
        val urgentContent = nextContentId()
        val body = draftJson("TVN", urgentContent, "12", start, start.plusMinutes(30))
        val service = serviceBearer(allWrite, listOf("TVN"))
        GOVERNANCE.approval(931, "schedule_create_urgent_draft", """{"channelCode":"TVN","contentId":$urgentContent}""")
        GOVERNANCE.approval(932, "schedule_publish_slot", """{"slotId":$slotId}""")

        // when
        val human = postAction("/api/operation/schedule-slots", bearer("7", allWrite, listOf("TVN")), approvalId = "931", body = body)
        val otherTool = postAction("/api/operation/schedule-slots", service, approvalId = "932", body = body)
        val approved = postAction("/api/operation/schedule-slots", service, approvalId = "931", body = body)

        // then
        listOf(human, otherTool).forEach {
            it.andExpect(status().isForbidden).andExpect(jsonPath("$.code").value("APPROVAL_REQUIRED"))
        }
        approved.andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("DRAFT"))
            .andExpect(jsonPath("$.contentId").value(urgentContent))
    }
}
