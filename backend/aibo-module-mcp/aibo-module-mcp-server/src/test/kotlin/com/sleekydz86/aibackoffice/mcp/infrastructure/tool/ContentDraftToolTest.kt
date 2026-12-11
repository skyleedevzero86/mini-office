package com.sleekydz86.aibackoffice.mcp.infrastructure.tool

import com.sleekydz86.aibackoffice.common.BusinessException
import com.sleekydz86.aibackoffice.common.ErrorCode
import com.sleekydz86.aibackoffice.common.Permissions
import com.sleekydz86.aibackoffice.mcp.application.ChangeRecorder
import com.sleekydz86.aibackoffice.mcp.application.tool.ToolArguments
import com.sleekydz86.aibackoffice.mcp.application.tool.ToolCall
import com.sleekydz86.aibackoffice.mcp.infrastructure.client.ContentMetaApi
import com.sleekydz86.aibackoffice.mcp.infrastructure.client.DownstreamClients
import com.sleekydz86.aibackoffice.mcp.infrastructure.client.LocalizationRequest
import com.sleekydz86.aibackoffice.mcp.support.McpFixtures
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class ContentDraftToolTest {

    private val content = mock<ContentMetaApi>()
    private val clients = mock<DownstreamClients> {
        on { contentMeta() } doReturn content
        on { worker(any()) } doReturn "worker"
    }
    private val records = McpFixtures.MemoryChangeRecords()
    private val draftTool = ContentDraftLocalizationTool(clients)
    private val revertTool = RevertChangeTool(records, listOf(draftTool))
    private val requester = McpFixtures.delegated(perms = setOf(Permissions.CONTENT_WRITE))

    private fun call(arguments: Map<String, Any?>, approvalId: Long? = null) =
        ToolCall(requester, ToolArguments(arguments), approvalId, approvalId?.let { "approval:$it" })

    @Test
    @DisplayName("현지화 변경 초안은 승인 이유를 꼭 받는다")
    fun reasonIsRequired() {
        // given
        val schema = draftTool.definition.inputSchema

        // when
        val required = schema["required"] as List<*>

        // then
        assertTrue("reason" in required)
        assertEquals("content_draft_localization", draftTool.definition.name)
    }

    @Test
    @DisplayName("바뀐 뒤의 제목이 없는 등록 초안은 승인 요청 전에 거절하고 content-meta에 쓰지 않는다")
    fun emptyDraftIsRejected() {
        // given
        val empty = call(mapOf("operation" to "C", "titleId" to 3, "langCode" to "en", "overview" to "줄거리만", "reason" to "영어 제목 추가"))

        // when
        val error = assertThrows<BusinessException> { draftTool.precheck(empty) }

        // then
        assertEquals(ErrorCode.VALIDATION_FAILED, error.code)
        verify(content, never()).localization(any(), any())
    }

    @Test
    @DisplayName("없는 작품의 초안은 작품 읽기에서 실패해 승인 요청을 만들지 않는다")
    fun missingTitleIsRejected() {
        // given
        whenever(content.title(99)).thenThrow(BusinessException(ErrorCode.NOT_FOUND, "작품이 없습니다."))

        // when
        val error = assertThrows<BusinessException> {
            draftTool.precheck(call(mapOf("operation" to "U", "titleId" to 99, "langCode" to "en", "localTitle" to "New", "reason" to "제목 수정")))
        }

        // then
        assertEquals(ErrorCode.NOT_FOUND, error.code)
    }

    @Test
    @DisplayName("승인된 초안은 현지화를 반영하고 되돌리면 바꾸기 전 값으로 돌아간다")
    fun approvedDraftAppliesAndReverts() {
        // given
        val recorder = ChangeRecorder(records)
        val approved = call(mapOf("operation" to "U", "titleId" to 3, "langCode" to "en", "localTitle" to "New", "expectedLocalTitle" to "Old", "expectedOverview" to "story", "reason" to "제목 수정"), 41)
        whenever(content.title(3)).thenReturn(mapOf("localizations" to listOf(mapOf("langCode" to "en", "localTitle" to "Old", "overview" to "story"))))
        draftTool.precheck(approved)
        val before = recorder.capture(draftTool, approved)
        val output = draftTool.execute(approved)
        whenever(content.title(3)).thenReturn(mapOf("localizations" to listOf(mapOf("langCode" to "en", "localTitle" to "New", "overview" to "story"))))
        val changeId = requireNotNull(recorder.record(draftTool, approved, before, Permissions.CONTENT_WRITE, null))

        // when
        revertTool.execute(call(mapOf("changeId" to changeId, "reason" to "되돌림"), 42))

        // then
        assertTrue(output.message.startsWith("승인을 거쳐"))
        verify(content).localization("worker", LocalizationRequest("U", 3, "en", "New", null))
        verify(content).localization("worker", LocalizationRequest("U", 3, "en", "Old", "story"))
        assertNotNull(records.rows.getValue(changeId).revertedAt)
    }

    @Test
    @DisplayName("승인을 기다리는 사이 현지화가 바뀌었으면 실행 직전 확인에서 막고 content-meta에 쓰지 않는다")
    fun changedWhileWaitingIsRejected() {
        // given
        val approved = call(mapOf("operation" to "U", "titleId" to 3, "langCode" to "en", "localTitle" to "New", "expectedLocalTitle" to "Old", "expectedOverview" to "story", "reason" to "제목 수정"), 41)
        whenever(content.title(3)).thenReturn(mapOf("localizations" to listOf(mapOf("langCode" to "en", "localTitle" to "Changed by person", "overview" to "story"))))

        // when
        val error = assertThrows<BusinessException> { draftTool.precheck(approved) }

        // then
        assertEquals(ErrorCode.CONFLICT, error.code)
        verify(content, never()).localization(any(), any())
    }

    @Test
    @DisplayName("이미 있는 언어의 등록 초안과 없는 언어의 수정 초안은 승인 요청 전에 거절한다")
    fun wrongOperationIsRejected() {
        // given
        whenever(content.title(3)).thenReturn(mapOf("localizations" to listOf(mapOf("langCode" to "en", "localTitle" to "Old", "overview" to "story"))))

        // when
        val create = assertThrows<BusinessException> {
            draftTool.precheck(call(mapOf("operation" to "C", "titleId" to 3, "langCode" to "en", "localTitle" to "New", "reason" to "등록")))
        }
        val update = assertThrows<BusinessException> {
            draftTool.precheck(call(mapOf("operation" to "U", "titleId" to 3, "langCode" to "ja", "localTitle" to "New", "reason" to "수정")))
        }

        // then
        assertEquals(ErrorCode.CONFLICT, create.code)
        assertEquals(ErrorCode.CONFLICT, update.code)
    }
}
