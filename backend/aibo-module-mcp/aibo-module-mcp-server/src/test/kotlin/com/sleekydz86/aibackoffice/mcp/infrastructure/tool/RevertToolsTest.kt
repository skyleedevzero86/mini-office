package com.sleekydz86.aibackoffice.mcp.infrastructure.tool

import com.sleekydz86.aibackoffice.common.BusinessException
import com.sleekydz86.aibackoffice.common.ErrorCode
import com.sleekydz86.aibackoffice.common.Permissions
import com.sleekydz86.aibackoffice.common.RiskLevel
import com.sleekydz86.aibackoffice.governance.api.ApprovalExecuteRequest
import com.sleekydz86.aibackoffice.mcp.application.ApprovalRecheck
import com.sleekydz86.aibackoffice.mcp.application.ApprovedExecutionService
import com.sleekydz86.aibackoffice.mcp.application.ApprovedExecutionServiceTest.MemoryLedger
import com.sleekydz86.aibackoffice.mcp.application.ChangeRecordStore
import com.sleekydz86.aibackoffice.mcp.application.ChangeRecorder
import com.sleekydz86.aibackoffice.mcp.application.ToolAuditor
import com.sleekydz86.aibackoffice.mcp.application.ToolCatalog
import com.sleekydz86.aibackoffice.mcp.application.tool.ToolArguments
import com.sleekydz86.aibackoffice.mcp.application.tool.ToolCall
import com.sleekydz86.aibackoffice.mcp.infrastructure.client.ContentMetaApi
import com.sleekydz86.aibackoffice.mcp.infrastructure.client.DownstreamClients
import com.sleekydz86.aibackoffice.mcp.infrastructure.client.ExternalIdRequest
import com.sleekydz86.aibackoffice.mcp.infrastructure.client.LocalizationRequest
import com.sleekydz86.aibackoffice.mcp.infrastructure.client.TmdbApplyRevertRequest
import com.sleekydz86.aibackoffice.mcp.support.McpFixtures
import com.sleekydz86.aibackoffice.operation.api.ExposureRestoreRequest
import com.sleekydz86.aibackoffice.operation.api.OperationApi
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class RevertToolsTest {

    private val operation = mock<OperationApi>()
    private val content = mock<ContentMetaApi>()
    private val clients = mock<DownstreamClients> {
        on { operation(any()) } doReturn operation
        on { contentMeta() } doReturn content
        on { worker(any()) } doReturn "worker"
    }
    private val records = McpFixtures.MemoryChangeRecords()
    private val publishTool = SchedulePublishSlotTool(clients)
    private val hideTool = ExposureHideContentTool(clients)
    private val linkTool = ContentLinkExternalIdTool(clients)
    private val localizationTool = ContentUpdateLocalizationTool(clients)
    private val revertTool = RevertChangeTool(records, listOf(publishTool, hideTool, linkTool, localizationTool))
    private val requester = McpFixtures.delegated(perms = setOf(Permissions.SCHEDULE_PUBLISH, Permissions.SCHEDULE_READ, Permissions.EXPOSURE_WRITE, Permissions.CONTENT_WRITE))

    private val draftSlot = mapOf<String, Any?>(
        "id" to 10, "channelCode" to "TVN", "contentId" to 3, "contentRating" to "15",
        "startAt" to "2026-12-05T21:00:00+09:00", "endAt" to "2026-12-05T22:00:00+09:00", "status" to "DRAFT",
        "approvalId" to null, "version" to 0,
    )
    private val publishedSlot = draftSlot + mapOf("status" to "PUBLISHED", "approvalId" to 55, "version" to 1)

    private fun call(arguments: Map<String, Any?>, approvalId: Long? = null) =
        ToolCall(requester, ToolArguments(arguments), approvalId, approvalId?.let { "approval:$it" })

    private fun publishRecord(): Long {
        val recorder = ChangeRecorder(records)
        whenever(operation.slot(10)).thenReturn(draftSlot)
        val publish = call(mapOf("slotId" to 10), 55)
        val before = recorder.capture(publishTool, publish)
        whenever(operation.slot(10)).thenReturn(publishedSlot)
        return requireNotNull(recorder.record(publishTool, publish, before, Permissions.SCHEDULE_PUBLISH, "TVN"))
    }

    private fun revertCall(changeId: Long, approvalId: Long? = 77) =
        call(mapOf("changeId" to changeId, "reason" to "잘못 게시했습니다"), approvalId)

    @Test
    @DisplayName("게시를 되돌리면 operation 의 되돌리기 주소를 부르고 슬롯이 초안이 된다")
    fun revertPublishMakesDraft() {
        // given
        val changeId = publishRecord()
        whenever(operation.unpublish(10, 77, "approval:77")).thenReturn(draftSlot + ("approvalId" to 77))

        // when
        revertTool.precheck(revertCall(changeId))
        val output = revertTool.execute(revertCall(changeId))

        // then
        @Suppress("UNCHECKED_CAST")
        val data = output.data as Map<String, Any?>
        @Suppress("UNCHECKED_CAST")
        assertEquals("DRAFT", (data["result"] as Map<String, Any?>)["status"])
        assertEquals(55L, data["originalApprovalId"])
        assertEquals("schedule_publish_slot", data["toolName"])
        assertEquals("SLOT", data["targetType"])
        assertEquals("10", data["targetId"])
        assertEquals(77L, records.rows.getValue(changeId).revertedByApprovalId)
        assertEquals("TVN", revertTool.scopeChannel(revertCall(changeId)))
    }

    @Test
    @DisplayName("게시한 뒤 다른 작업이 슬롯을 또 바꿨으면 되돌리지 않고 충돌로 답한다")
    fun changedSlotIsConflict() {
        // given
        val changeId = publishRecord()
        whenever(operation.slot(10)).thenReturn(publishedSlot + mapOf("startAt" to "2026-12-05T23:00:00+09:00", "version" to 2))

        // when
        val atRequest = assertThrows<BusinessException> { revertTool.precheck(revertCall(changeId, null)) }
        val atExecute = assertThrows<BusinessException> { revertTool.execute(revertCall(changeId)) }

        // then
        assertEquals(ErrorCode.CONFLICT, atRequest.code)
        assertEquals(ErrorCode.CONFLICT, atExecute.code)
        verify(operation, never()).unpublish(any(), anyOrNull(), anyOrNull())
        assertNull(records.rows.getValue(changeId).revertedByApprovalId)
    }

    @Test
    @DisplayName("같은 되돌리기 승인은 한 번만 실행하고 다시 와도 처음 결과를 돌려준다")
    fun sameRevertApprovalRunsOnce() {
        // given
        val changeId = publishRecord()
        whenever(operation.unpublish(10, 77, "approval:77")).thenReturn(draftSlot + ("approvalId" to 77))
        val service = ApprovedExecutionService(
            ToolCatalog(listOf(publishTool, revertTool)),
            McpFixtures.policies(
                McpFixtures.policy("schedule_publish_slot", RiskLevel.WRITE_HIGH, Permissions.SCHEDULE_PUBLISH),
                McpFixtures.policy("revert_change", RiskLevel.WRITE_HIGH, Permissions.APPROVAL_READ_SELF, domain = "governance"),
            ),
            MemoryLedger(),
            mock<ToolAuditor>(),
            ChangeRecorder(records),
            McpFixtures.jsonMapper,
            ApprovalRecheck { _, _, _ -> },
        )
        val request = ApprovalExecuteRequest(77, "revert_change", mapOf("changeId" to changeId, "reason" to "잘못 게시했습니다"), "approval:77")

        // when
        val first = service.execute(requester, 77, request)
        val second = service.execute(requester, 77, request)

        // then
        assertTrue(first.ok)
        assertEquals(McpFixtures.jsonMapper.writeValueAsString(first), McpFixtures.jsonMapper.writeValueAsString(second))
        assertNull(first.changeId)
        verify(operation, times(1)).unpublish(any(), anyOrNull(), anyOrNull())
    }

    @Test
    @DisplayName("이미 되돌린 변경은 다른 승인으로도 다시 되돌리지 않는다")
    fun revertedRecordIsRejected() {
        // given
        val changeId = publishRecord()
        whenever(operation.unpublish(10, 77, "approval:77")).thenReturn(draftSlot + ("approvalId" to 77))
        revertTool.execute(revertCall(changeId))

        // when
        val error = assertThrows<BusinessException> { revertTool.execute(revertCall(changeId, 78)) }

        // then
        assertEquals(ErrorCode.INVALID_STATE, error.code)
        verify(operation, times(1)).unpublish(any(), anyOrNull(), anyOrNull())
    }

    @Test
    @DisplayName("되돌린 표시를 남기지 못하면 이미 되돌린 변경으로 답한다")
    fun markRevertedRaceIsInvalidState() {
        // given
        val changeId = publishRecord()
        val racing = mock<ChangeRecordStore> {
            on { find(changeId) } doReturn records.rows.getValue(changeId)
            on { markReverted(eq(changeId), eq(77L), any()) } doReturn false
        }
        whenever(operation.unpublish(10, 77, "approval:77")).thenReturn(draftSlot + ("approvalId" to 77))

        // when
        val error = assertThrows<BusinessException> { RevertChangeTool(racing, listOf(publishTool)).execute(revertCall(changeId)) }

        // then
        assertEquals(ErrorCode.INVALID_STATE, error.code)
    }

    @Test
    @DisplayName("처음 바꾼 툴의 권한이 없거나 없는 기록이면 되돌리지 않는다")
    fun permissionAndMissingRecord() {
        // given
        val changeId = publishRecord()
        val reader = McpFixtures.delegated(perms = setOf(Permissions.SCHEDULE_READ))

        // when
        val denied = assertThrows<BusinessException> {
            revertTool.precheck(ToolCall(reader, ToolArguments(mapOf("changeId" to changeId, "reason" to "되돌림")), null, null))
        }
        val missing = assertThrows<BusinessException> { revertTool.precheck(revertCall(999)) }
        val noApproval = assertThrows<BusinessException> { revertTool.execute(revertCall(changeId, null)) }

        // then
        assertEquals(ErrorCode.PERMISSION_DENIED, denied.code)
        assertEquals(ErrorCode.NOT_FOUND, missing.code)
        assertEquals(ErrorCode.APPROVAL_REQUIRED, noApproval.code)
    }

    @Test
    @DisplayName("작품 숨김을 되돌리면 되돌리는 이유를 붙여 다시 보이게 한다")
    fun revertHideRestores() {
        // given
        val recorder = ChangeRecorder(records)
        val hide = call(mapOf("contentId" to 1, "issueId" to 5, "reason" to "오류"), 55)
        whenever(operation.exposure(1)).thenReturn(mapOf("contentId" to 1, "exposed" to true))
        val before = recorder.capture(hideTool, hide)
        val hidden = mapOf<String, Any?>("contentId" to 1, "exposed" to false, "issueId" to 5, "approvalId" to 55, "reason" to "오류")
        whenever(operation.exposure(1)).thenReturn(hidden)
        val changeId = requireNotNull(recorder.record(hideTool, hide, before, Permissions.EXPOSURE_WRITE, null))

        // when
        revertTool.execute(revertCall(changeId))

        // then
        val restore = argumentCaptor<ExposureRestoreRequest>()
        verify(operation).restore(eq(1L), restore.capture(), eq(77L), eq("approval:77"))
        assertTrue(restore.firstValue.reason.contains("55"))
        assertTrue(restore.firstValue.reason.contains("잘못 게시했습니다"))
    }

    @Test
    @DisplayName("외부 ID 연결을 되돌리면 그 연결을 끊고 작품이 아닌 대상은 기록하지 않는다")
    fun revertLinkDeletes() {
        // given
        val recorder = ChangeRecorder(records)
        val link = call(mapOf("entityType" to "TITLE", "entityId" to 3, "provider" to "TMDB_TV", "externalId" to "1399"), 55)
        whenever(content.title(3)).thenReturn(mapOf("externalIds" to emptyList<Any>()))
        val before = recorder.capture(linkTool, link)
        whenever(content.title(3)).thenReturn(mapOf("externalIds" to listOf(mapOf("provider" to "TMDB_TV", "externalId" to "1399"))))
        val changeId = requireNotNull(recorder.record(linkTool, link, before, Permissions.CONTENT_WRITE, null))
        val season = call(mapOf("entityType" to "SEASON", "entityId" to 3, "provider" to "TMDB_TV", "externalId" to "1399"), 56)

        // when
        revertTool.execute(revertCall(changeId))
        val seasonSnapshot = recorder.capture(linkTool, season)

        // then
        verify(content).externalId("worker", ExternalIdRequest("D", "TITLE", 3, "TMDB_TV", "1399"))
        assertNull(seasonSnapshot)
    }

    @Test
    @DisplayName("현지화를 되돌리면 바꾸기 전 제목과 줄거리로 다시 고치고 읽기에 실패하면 기록 없이 넘어간다")
    fun revertLocalizationUpdates() {
        // given
        val recorder = ChangeRecorder(records)
        val update = call(mapOf("operation" to "U", "titleId" to 3, "langCode" to "en", "localTitle" to "New"))
        whenever(content.title(3)).thenReturn(mapOf("localizations" to listOf(mapOf("langCode" to "en", "localTitle" to "Old", "overview" to "story"))))
        val before = recorder.capture(localizationTool, update)
        whenever(content.title(3)).thenReturn(mapOf("localizations" to listOf(mapOf("langCode" to "en", "localTitle" to "New", "overview" to "story"))))
        val changeId = requireNotNull(recorder.record(localizationTool, update, before, Permissions.CONTENT_WRITE, null))
        whenever(content.title(4)).thenThrow(BusinessException(ErrorCode.INVALID_STATE, "읽기 원천이 아직 LEGACY 입니다."))

        // when
        revertTool.execute(revertCall(changeId))
        val failed = recorder.capture(localizationTool, call(mapOf("operation" to "U", "titleId" to 4, "langCode" to "en", "localTitle" to "New")))

        // then
        assertNull(records.rows.getValue(changeId).approvalId)
        assertNotNull(records.rows.getValue(changeId).revertedAt)
        verify(content).localization("worker", LocalizationRequest("U", 3, "en", "Old", "story"))
        assertNull(failed)
    }

    @Test
    @DisplayName("TMDB 반영을 되돌리면 반영하기 전 포스터와 영어 현지화를 넘기고 없던 IMDb 연결은 떼라고 한다")
    fun revertTmdbApplySendsBeforeValues() {
        // given
        val applyTool = ContentApplyTmdbTool(clients)
        val tool = RevertChangeTool(records, listOf(applyTool))
        val recorder = ChangeRecorder(records)
        val beforeDetail = mapOf<String, Any?>(
            "title" to mapOf("posterPath" to "/old.jpg"),
            "externalIds" to emptyList<Any>(),
            "localizations" to listOf(mapOf("langCode" to "en", "localTitle" to "Old", "overview" to null, "source" to "LEGACY")),
        )
        val afterDetail = mapOf<String, Any?>(
            "title" to mapOf("posterPath" to "/new.jpg"),
            "externalIds" to listOf(mapOf("provider" to "IMDB", "externalId" to "tt0944947")),
            "localizations" to listOf(mapOf("langCode" to "en", "localTitle" to "Old", "overview" to "Filled", "source" to "LEGACY")),
        )
        whenever(content.title(9)).thenReturn(beforeDetail)
        val apply = call(mapOf("titleId" to 9), 60)
        val before = recorder.capture(applyTool, apply)
        whenever(content.title(9)).thenReturn(afterDetail)
        val changeId = requireNotNull(recorder.record(applyTool, apply, before, Permissions.CONTENT_WRITE, null))
        whenever(content.revertTmdbApply(eq("worker"), eq(9L), any())).thenReturn(mapOf("note" to "포스터 되돌림; "))

        // when
        tool.precheck(revertCall(changeId))
        tool.execute(revertCall(changeId))

        // then
        val sent = argumentCaptor<TmdbApplyRevertRequest>()
        verify(content).revertTmdbApply(eq("worker"), eq(9L), sent.capture())
        assertEquals(true, sent.firstValue.hadPoster)
        assertEquals("/old.jpg", sent.firstValue.posterPath)
        assertEquals(false, sent.firstValue.hadImdb)
        assertEquals(true, sent.firstValue.hadEnglish)
        assertEquals("Old", sent.firstValue.englishTitle)
        assertNull(sent.firstValue.englishOverview)
        assertEquals("LEGACY", sent.firstValue.englishSource)
        assertEquals(77L, records.rows.getValue(changeId).revertedByApprovalId)
    }

    @Test
    @DisplayName("TMDB 반영 뒤에 다른 작업이 값을 또 바꿨으면 되돌리지 않는다")
    fun changedAfterTmdbApplyIsConflict() {
        // given
        val applyTool = ContentApplyTmdbTool(clients)
        val tool = RevertChangeTool(records, listOf(applyTool))
        val recorder = ChangeRecorder(records)
        whenever(content.title(9)).thenReturn(mapOf("title" to mapOf("posterPath" to "/old.jpg")))
        val apply = call(mapOf("titleId" to 9), 60)
        val before = recorder.capture(applyTool, apply)
        whenever(content.title(9)).thenReturn(mapOf("title" to mapOf("posterPath" to "/new.jpg")))
        val changeId = requireNotNull(recorder.record(applyTool, apply, before, Permissions.CONTENT_WRITE, null))
        whenever(content.title(9)).thenReturn(mapOf("title" to mapOf("posterPath" to "/other.jpg")))

        // when
        val error = assertThrows<BusinessException> { tool.execute(revertCall(changeId)) }

        // then
        assertEquals(ErrorCode.CONFLICT, error.code)
        verify(content, never()).revertTmdbApply(any(), any(), any())
    }
}
