package com.sleekydz86.aibackoffice.mcp.infrastructure.tool

import com.sleekydz86.aibackoffice.common.BusinessException
import com.sleekydz86.aibackoffice.common.ErrorCode
import com.sleekydz86.aibackoffice.common.Permissions
import com.sleekydz86.aibackoffice.mcp.application.ChangeRecorder
import com.sleekydz86.aibackoffice.mcp.application.tool.ToolArguments
import com.sleekydz86.aibackoffice.mcp.application.tool.ToolCall
import com.sleekydz86.aibackoffice.mcp.infrastructure.client.ContentMetaApi
import com.sleekydz86.aibackoffice.mcp.infrastructure.client.DownstreamClients
import com.sleekydz86.aibackoffice.mcp.infrastructure.client.EpisodeRequest
import com.sleekydz86.aibackoffice.mcp.support.McpFixtures
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.http.ResponseEntity

class EpisodeToolsTest {

    private val content = mock<ContentMetaApi>()
    private val clients = mock<DownstreamClients> {
        on { contentMeta() } doReturn content
        on { worker(any()) } doReturn "worker"
    }
    private val records = McpFixtures.MemoryChangeRecords()
    private val findTool = ContentFindMissingEpisodesTool(clients)
    private val addTool = ContentAddMissingEpisodesTool(clients)
    private val revertTool = RevertChangeTool(records, listOf(addTool))
    private val requester = McpFixtures.delegated(perms = setOf(Permissions.CONTENT_READ, Permissions.CONTENT_WRITE))

    private val tmdb = listOf(1, 2, 3)
    private val stored = sortedSetOf<Int>()
    private var seasonExists = false

    private fun call(arguments: Map<String, Any?>, approvalId: Long? = null) =
        ToolCall(requester, ToolArguments(arguments), approvalId, approvalId?.let { "approval:$it" })

    @BeforeEach
    fun fakeContentMeta() {
        whenever(content.episodeGap("worker", 9, 1)).thenAnswer {
            mapOf(
                "titleId" to 9, "tmdbId" to 1399, "seasonNo" to 1, "seasonName" to "Season 1", "seasonAirDate" to "2011-04-17",
                "seasonExists" to seasonExists, "tmdbEpisodes" to tmdb.size, "internalEpisodes" to stored.size,
                "missing" to tmdb.filter { it !in stored }.map { mapOf("episodeNo" to it, "episodeName" to "회차 $it", "airDate" to "2011-04-17", "runtimeMin" to 60) },
                "extra" to emptyList<Int>(),
            )
        }
        whenever(content.episodes("worker", 9, 1)).thenAnswer {
            mapOf("seasonExists" to seasonExists, "episodes" to stored.map { mapOf("episodeNo" to it) })
        }
        whenever(content.episode(any(), any())).thenAnswer {
            val request = it.getArgument<EpisodeRequest>(1)
            if (request.operation == "C") {
                seasonExists = true
                stored += request.episodeNo
            } else {
                stored -= request.episodeNo
                if (request.dropEmptySeason && stored.isEmpty()) seasonExists = false
            }
            ResponseEntity.noContent().build<Void>()
        }
    }

    @Test
    @DisplayName("빠진 회차 찾기는 TMDB 에만 있는 회차 번호를 알려 준다")
    fun findMissing() {
        // given
        stored += 2
        seasonExists = true

        // when
        val output = findTool.execute(call(mapOf("titleId" to 9, "seasonNo" to 1)))

        // then
        @Suppress("UNCHECKED_CAST")
        val data = output.data as Map<String, Any?>
        assertEquals(listOf(1, 3), data["missingNos"])
    }

    @Test
    @DisplayName("빠진 회차가 아닌 번호가 있으면 승인 요청 전에 거절한다")
    fun rejectsNotMissing() {
        // given
        stored += 2

        // when
        val error = assertThrows<BusinessException> {
            addTool.precheck(call(mapOf("titleId" to 9, "seasonNo" to 1, "episodeNos" to listOf(1, 2), "reason" to "빠진 회차")))
        }

        // then
        assertEquals(ErrorCode.VALIDATION_FAILED, error.code)
        verify(content, never()).episode(any(), any())
    }

    @Test
    @DisplayName("승인 뒤 넣은 회차는 변경 기록에 남고 되돌리면 넣은 회차와 함께 만든 시즌까지 지운다")
    fun addThenRevert() {
        // given
        val recorder = ChangeRecorder(records)
        val add = call(mapOf("titleId" to 9, "seasonNo" to 1, "episodeNos" to listOf(1, 2, 3), "reason" to "빠진 회차"), 81)
        addTool.precheck(add)
        val before = recorder.capture(addTool, add)
        addTool.execute(add)
        val changeId = requireNotNull(recorder.record(addTool, add, before, Permissions.CONTENT_WRITE, null))
        val revert = call(mapOf("changeId" to changeId, "reason" to "잘못 넣었습니다"), 82)

        // when
        revertTool.precheck(revert)
        revertTool.execute(revert)

        // then
        assertTrue(stored.isEmpty())
        assertEquals(false, seasonExists)
    }

    @Test
    @DisplayName("넣은 뒤 다른 작업이 회차를 또 바꿨으면 되돌리지 않는다")
    fun revertRefusesWhenChanged() {
        // given
        val recorder = ChangeRecorder(records)
        val add = call(mapOf("titleId" to 9, "seasonNo" to 1, "episodeNos" to listOf(1, 2), "reason" to "빠진 회차"), 83)
        val before = recorder.capture(addTool, add)
        addTool.execute(add)
        val changeId = requireNotNull(recorder.record(addTool, add, before, Permissions.CONTENT_WRITE, null))
        stored -= 2

        // when
        val error = assertThrows<BusinessException> { revertTool.precheck(call(mapOf("changeId" to changeId, "reason" to "되돌리기"), 84)) }

        // then
        assertEquals(ErrorCode.CONFLICT, error.code)
    }
}
