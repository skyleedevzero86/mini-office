package com.sleekydz86.aibackoffice.mcp.infrastructure.tool

import com.sleekydz86.aibackoffice.common.Permissions
import com.sleekydz86.aibackoffice.mcp.application.tool.ToolArguments
import com.sleekydz86.aibackoffice.mcp.application.tool.ToolCall
import com.sleekydz86.aibackoffice.mcp.infrastructure.client.ContentMetaApi
import com.sleekydz86.aibackoffice.mcp.infrastructure.client.DownstreamClients
import com.sleekydz86.aibackoffice.mcp.support.McpFixtures
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class PersonToolsTest {

    private val content = mock<ContentMetaApi>()
    private val clients = mock<DownstreamClients> {
        on { contentMeta() } doReturn content
        on { worker(any()) } doReturn "worker"
    }
    private val user = McpFixtures.delegated(perms = setOf(Permissions.CONTENT_READ))

    private fun call(arguments: Map<String, Any?>) = ToolCall(user, ToolArguments(arguments), null, null)

    @Test
    @DisplayName("TMDB 견주기는 바뀌는 항목 수를 알려 주고 미리 보기를 그대로 돌려준다")
    fun compareCountsChanges() {
        // given
        val preview = mapOf<String, Any?>("titleId" to 9, "items" to listOf(
            mapOf("field" to "POSTER", "action" to "CHANGE"),
            mapOf("field" to "IMDB", "action" to "SAME"),
            mapOf("field" to "EN_LOCALIZATION", "action" to "KEEP"),
        ))
        whenever(content.tmdbApplyPreview("worker", 9)).thenReturn(preview)

        // when
        val output = ContentCompareTmdbTool(clients).execute(call(mapOf("titleId" to 9)))

        // then
        assertEquals(preview, output.data)
        assertTrue(output.message.contains("1개"))
    }

    @Test
    @DisplayName("함께 출연한 배우는 가져올 수를 50명으로 묶는다")
    fun coStarsLimitIsCapped() {
        // given
        whenever(content.coStars(1253360, 50)).thenReturn(listOf(mapOf("personName" to "김영성", "sharedCount" to 2)))

        // when
        val output = ContentGetCoStarsTool(clients).execute(call(mapOf("tmdbPersonId" to 1253360, "limit" to 500)))

        // then
        verify(content).coStars(1253360, 50)
        assertEquals(1, (output.data as List<*>).size)
    }

    @Test
    @DisplayName("작품 중복 찾기는 가져올 쌍 수를 100으로 묶어 운영 주소를 부른다")
    fun duplicateLimitIsCapped() {
        // given
        whenever(content.duplicateTitles("worker", 100)).thenReturn(listOf(mapOf("leftTitleId" to 1, "rightTitleId" to 2)))

        // when
        val output = ContentFindDuplicateTitlesTool(clients).execute(call(mapOf("limit" to 999)))

        // then
        verify(content).duplicateTitles("worker", 100)
        assertTrue(output.message.contains("1쌍"))
    }

    @Test
    @DisplayName("배우 출연작은 출연작과 제작 참여작을 40편까지만 돌려준다")
    fun personCreditsAreTrimmed() {
        // given
        val works = (1..60).map { mapOf("tmdbId" to it) }
        whenever(content.tmdbPerson(1253360)).thenReturn(mapOf("name" to "손석구", "castWorks" to works, "crewWorks" to works.take(3)))

        // when
        val output = ContentGetPersonCreditsTool(clients).execute(call(mapOf("tmdbPersonId" to 1253360)))

        // then
        @Suppress("UNCHECKED_CAST")
        val data = output.data as Map<String, Any?>
        assertEquals(40, (data["castWorks"] as List<*>).size)
        assertEquals(3, (data["crewWorks"] as List<*>).size)
        assertEquals("손석구", data["name"])
    }
}
