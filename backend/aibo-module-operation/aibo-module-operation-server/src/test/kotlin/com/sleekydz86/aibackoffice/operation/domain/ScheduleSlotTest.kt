package com.sleekydz86.aibackoffice.operation.domain

import com.sleekydz86.aibackoffice.common.BusinessException
import com.sleekydz86.aibackoffice.common.ErrorCode
import java.time.LocalDateTime
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class ScheduleSlotTest {

    private val now = LocalDateTime.of(2026, 12, 4, 10, 0)

    private fun slot(status: SlotStatus, approvalId: Long? = null) = ScheduleSlot(
        channelId = 1,
        contentId = 3,
        episodeId = null,
        contentRating = "15",
        startAt = now.plusDays(1),
        endAt = now.plusDays(1).plusHours(1),
        createdBy = "7",
        createdAt = now,
    ).apply {
        id = 10
        this.status = status
        this.approvalId = approvalId
    }

    @Test
    @DisplayName("게시된 편성은 초안으로 되돌리고 되돌린 승인 번호를 남긴다")
    fun publishedGoesBackToDraft() {
        // given
        val slot = slot(SlotStatus.PUBLISHED, 55)

        // when
        slot.unpublish(77)

        // then
        assertEquals(SlotStatus.DRAFT, slot.status)
        assertEquals(77L, slot.approvalId)
    }

    @Test
    @DisplayName("초안이나 취소된 편성은 초안으로 되돌리지 않는다")
    fun onlyPublishedCanGoBack() {
        // given
        val draft = slot(SlotStatus.DRAFT)
        val canceled = slot(SlotStatus.CANCELED, 55)

        // when
        val fromDraft = assertThrows<BusinessException> { draft.unpublish(77) }
        val fromCanceled = assertThrows<BusinessException> { canceled.unpublish(77) }

        // then
        assertEquals(ErrorCode.INVALID_STATE, fromDraft.code)
        assertEquals(ErrorCode.INVALID_STATE, fromCanceled.code)
        assertEquals(SlotStatus.CANCELED, canceled.status)
        assertEquals(55L, canceled.approvalId)
    }
}
