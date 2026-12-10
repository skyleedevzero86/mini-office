package com.sleekydz86.aibackoffice.operation.integration

import com.sleekydz86.aibackoffice.common.Headers
import com.sleekydz86.aibackoffice.common.Permissions
import com.sleekydz86.aibackoffice.operation.support.OperationIntegrationTestSupport
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.hasSize
import org.hamcrest.Matchers.nullValue
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@Tag("integration")
class ScheduleConflictIntegrationTest : OperationIntegrationTestSupport() {

    private val planner = listOf(Permissions.SCHEDULE_READ, Permissions.SCHEDULE_DRAFT)
    private val executor = listOf(Permissions.SCHEDULE_READ, Permissions.SCHEDULE_PUBLISH, Permissions.EXPOSURE_WRITE)

    private fun createDraft(token: String, json: String) =
        mockMvc.perform(
            post("/api/operation/schedule-slots")
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json),
        )

    @Test
    @DisplayName("같은 채널에서 시간이 겹치는 편성은 409 CONFLICT 로 거절하고 충돌 조회는 TIME_OVERLAP 을 돌려준다")
    fun overlappingSlotIsRejected() {
        // given
        val token = bearer("7", planner, listOf("TVN"))
        val day = nextDay()
        val first = createDraft(token, draftJson("TVN", nextContentId(), "15", day.atTime(20, 0), day.atTime(21, 0)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("DRAFT"))
            .andReturn()
        val firstId = idOf(first)
        val otherContent = nextContentId()

        // when
        val rejected = createDraft(token, draftJson("TVN", otherContent, "15", day.atTime(20, 30), day.atTime(21, 30)))

        // then
        rejected.andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("CONFLICT"))
            .andExpect(jsonPath("$.message").value(containsString("시간이 겹칩니다")))
        mockMvc.perform(
            get("/api/operation/schedule-slots/conflicts")
                .header(HttpHeaders.AUTHORIZATION, token)
                .param("channelCode", "TVN")
                .param("contentId", otherContent.toString())
                .param("contentRating", "15")
                .param("startAt", iso(day.atTime(20, 30)))
                .param("endAt", iso(day.atTime(21, 30))),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$", hasSize<Any>(1)))
            .andExpect(jsonPath("$[0].type").value("TIME_OVERLAP"))
            .andExpect(jsonPath("$[0].slotId").value(firstId))
        val count = db.countSlotsByContentId(otherContent)
        assertEquals(0L, count)
    }

    @Test
    @DisplayName("끝나는 시각에 바로 이어 붙이는 편성과 다른 채널의 같은 시간 편성은 받아준다")
    fun adjacentAndOtherChannelSlotsAreAllowed() {
        // given
        val token = bearer("7", planner, listOf("TVN", "OCN"))
        val day = nextDay()
        createDraft(token, draftJson("TVN", nextContentId(), "15", day.atTime(18, 0), day.atTime(19, 0)))
            .andExpect(status().isOk)

        // when
        val adjacent = createDraft(token, draftJson("TVN", nextContentId(), "15", day.atTime(19, 0), day.atTime(20, 0)))
        val otherChannel = createDraft(token, draftJson("OCN", nextContentId(), "15", day.atTime(18, 0), day.atTime(19, 0)))

        // then
        adjacent.andExpect(status().isOk).andExpect(jsonPath("$.channelCode").value("TVN"))
        otherChannel.andExpect(status().isOk).andExpect(jsonPath("$.channelCode").value("OCN"))
    }

    @Test
    @DisplayName("취소된 편성은 겹침 검사에서 빠진다")
    fun canceledSlotDoesNotBlock() {
        // given
        val token = bearer("7", planner, listOf("TVN"))
        val day = nextDay()
        val slotId = idOf(
            createDraft(token, draftJson("TVN", nextContentId(), "12", day.atTime(17, 0), day.atTime(18, 0)))
                .andExpect(status().isOk).andReturn(),
        )
        GOVERNANCE.approval(801, "schedule_cancel_slot", """{"slotId":$slotId}""")
        mockMvc.perform(
            post("/api/operation/schedule-slots/$slotId/cancel")
                .header(HttpHeaders.AUTHORIZATION, serviceBearer(executor, listOf("TVN")))
                .header(Headers.APPROVAL_ID, "801"),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("CANCELED"))
            .andExpect(jsonPath("$.approvalId").value(801))

        // when
        val result = createDraft(token, draftJson("TVN", nextContentId(), "12", day.atTime(17, 0), day.atTime(18, 0)))

        // then
        result.andExpect(status().isOk).andExpect(jsonPath("$.status").value("DRAFT"))
    }

    @Test
    @DisplayName("숨김 처리된 작품은 편성 초안을 만들 수 없고 충돌 조회는 CONTENT_HIDDEN 을 돌려준다")
    fun hiddenContentCannotBeScheduled() {
        // given
        val token = bearer("7", planner, listOf("TVN"))
        val contentId = nextContentId()
        GOVERNANCE.approval(802, "exposure_hide_content", """{"contentId":$contentId}""")
        mockMvc.perform(
            post("/api/operation/exposures/$contentId/hide")
                .header(HttpHeaders.AUTHORIZATION, serviceBearer(executor, listOf("TVN")))
                .header(Headers.APPROVAL_ID, "802")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"issueId":1,"reason":"재생 오류로 잠시 숨깁니다."}"""),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.exposed").value(false))
        val day = nextDay()

        // when
        val result = createDraft(token, draftJson("TVN", contentId, "12", day.atTime(15, 0), day.atTime(16, 0)))

        // then
        result.andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("CONFLICT"))
            .andExpect(jsonPath("$.message").value(containsString("숨김 처리된 작품")))
        mockMvc.perform(
            get("/api/operation/schedule-slots/conflicts")
                .header(HttpHeaders.AUTHORIZATION, token)
                .param("channelCode", "TVN")
                .param("contentId", contentId.toString())
                .param("startAt", iso(day.atTime(15, 0)))
                .param("endAt", iso(day.atTime(16, 0))),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$", hasSize<Any>(1)))
            .andExpect(jsonPath("$[0].type").value("CONTENT_HIDDEN"))
    }

    @Test
    @DisplayName("직접 넣은 숨김 기록도 편성을 막고 숨김을 풀면 다시 편성할 수 있다")
    fun restoredContentCanBeScheduledAgain() {
        // given
        val token = bearer("7", planner, listOf("TVN"))
        val contentId = nextContentId()
        db.insertHiddenExposure(contentId, "권리 문제", 3)
        val day = nextDay()
        createDraft(token, draftJson("TVN", contentId, "ALL", day.atTime(10, 0), day.atTime(11, 0)))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("CONFLICT"))

        GOVERNANCE.approval(803, "exposure_restore_content", """{"contentId":$contentId}""")
        // when
        mockMvc.perform(
            post("/api/operation/exposures/$contentId/restore")
                .header(HttpHeaders.AUTHORIZATION, serviceBearer(executor, listOf("TVN")))
                .header(Headers.APPROVAL_ID, "803")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"reason":"권리 확인이 끝났습니다."}"""),
        ).andExpect(status().isOk).andExpect(jsonPath("$.exposed").value(true))
        val result = createDraft(token, draftJson("TVN", contentId, "ALL", day.atTime(10, 0), day.atTime(11, 0)))

        // then
        result.andExpect(status().isOk).andExpect(jsonPath("$.contentId").value(contentId))
    }

    @Test
    @DisplayName("19세 작품은 밤 10시 전에 편성할 수 없고 밤 10시부터 새벽 6시 사이에는 편성할 수 있다")
    fun nineteenRatedNeedsNightBand() {
        // given
        val token = bearer("7", planner, listOf("TVN"))
        val day = nextDay()

        // when
        val evening = createDraft(token, draftJson("TVN", nextContentId(), "19", day.atTime(20, 0), day.atTime(21, 30)))
        val night = createDraft(token, draftJson("TVN", nextContentId(), "19", day.atTime(22, 0), day.atTime(23, 30)))
        val pastSix = createDraft(token, draftJson("TVN", nextContentId(), "19", day.atTime(23, 30), day.plusDays(1).atTime(6, 30)))

        // then
        evening.andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("CONFLICT"))
            .andExpect(jsonPath("$.message").value(containsString("밤 10시부터 새벽 6시 사이")))
        night.andExpect(status().isOk).andExpect(jsonPath("$.contentRating").value("19"))
        pastSix.andExpect(status().isConflict).andExpect(jsonPath("$.code").value("CONFLICT"))
    }

    @Test
    @DisplayName("밤 시간 제한 등급은 채널마다 다르다. Mnet 은 15세부터 막고 tvN 은 15세를 낮에도 받는다")
    fun ratingLimitFollowsChannel() {
        // given
        val token = bearer("7", planner, listOf("TVN", "MNET"))
        val day = nextDay()

        // when
        val mnet = createDraft(token, draftJson("MNET", nextContentId(), "15", day.atTime(21, 0), day.atTime(21, 50)))
        val tvn = createDraft(token, draftJson("TVN", nextContentId(), "15", day.atTime(21, 0), day.atTime(21, 50)))

        // then
        mnet.andExpect(status().isConflict).andExpect(jsonPath("$.message").value(containsString("15 등급 이상")))
        tvn.andExpect(status().isOk)
        mockMvc.perform(
            get("/api/operation/schedule-slots/conflicts")
                .header(HttpHeaders.AUTHORIZATION, token)
                .param("channelCode", "MNET")
                .param("contentId", nextContentId().toString())
                .param("contentRating", "15")
                .param("startAt", iso(day.atTime(21, 0)))
                .param("endAt", iso(day.atTime(21, 50))),
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].type").value("RATING_TIME_BAND"))
    }

    @Test
    @DisplayName("게시할 때 충돌을 다시 검사해서 초안 뒤에 숨긴 작품은 게시하지 않는다")
    fun publishRechecksConflicts() {
        // given
        val token = bearer("7", planner, listOf("TVN"))
        val contentId = nextContentId()
        val day = nextDay()
        val slotId = idOf(
            createDraft(token, draftJson("TVN", contentId, "12", day.atTime(13, 0), day.atTime(14, 0)))
                .andExpect(status().isOk).andReturn(),
        )
        val service = serviceBearer(executor, listOf("TVN"))
        GOVERNANCE.approval(804, "exposure_hide_content", """{"contentId":$contentId}""")
        GOVERNANCE.approval(805, "schedule_publish_slot", """{"slotId":$slotId}""")
        mockMvc.perform(
            post("/api/operation/exposures/$contentId/hide")
                .header(HttpHeaders.AUTHORIZATION, service)
                .header(Headers.APPROVAL_ID, "804")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"issueId":2,"reason":"정보 오류로 숨깁니다."}"""),
        ).andExpect(status().isOk)

        // when
        val result = mockMvc.perform(
            post("/api/operation/schedule-slots/$slotId/publish")
                .header(HttpHeaders.AUTHORIZATION, service)
                .header(Headers.APPROVAL_ID, "805"),
        )

        // then
        result.andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("CONFLICT"))
            .andExpect(jsonPath("$.message").value(containsString("숨김 처리된 작품")))
        mockMvc.perform(get("/api/operation/schedule-slots/$slotId").header(HttpHeaders.AUTHORIZATION, token))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.status").value("DRAFT"))
            .andExpect(jsonPath("$.approvalId").value(nullValue()))
    }

    @Test
    @DisplayName("충돌이 없는 초안은 승인된 실행으로 게시되고 같은 승인 번호로 다시 불러도 그대로 돌려준다")
    fun publishWithoutConflict() {
        // given
        val token = bearer("7", planner, listOf("TVN"))
        val day = nextDay()
        val slotId = idOf(
            createDraft(token, draftJson("TVN", nextContentId(), "15", day.atTime(19, 0), day.atTime(20, 0)))
                .andExpect(status().isOk).andReturn(),
        )
        val service = serviceBearer(executor, listOf("TVN"))
        GOVERNANCE.approval(806, "schedule_publish_slot", """{"slotId":$slotId}""")

        // when
        val first = mockMvc.perform(
            post("/api/operation/schedule-slots/$slotId/publish").header(HttpHeaders.AUTHORIZATION, service).header(Headers.APPROVAL_ID, "806"),
        )
        val again = mockMvc.perform(
            post("/api/operation/schedule-slots/$slotId/publish").header(HttpHeaders.AUTHORIZATION, service).header(Headers.APPROVAL_ID, "806"),
        )

        // then
        first.andExpect(status().isOk).andExpect(jsonPath("$.status").value("PUBLISHED")).andExpect(jsonPath("$.approvalId").value(806))
        again.andExpect(status().isOk).andExpect(jsonPath("$.status").value("PUBLISHED"))
    }
}
