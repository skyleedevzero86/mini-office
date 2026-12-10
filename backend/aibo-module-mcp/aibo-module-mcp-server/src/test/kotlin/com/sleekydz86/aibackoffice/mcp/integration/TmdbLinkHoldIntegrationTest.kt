package com.sleekydz86.aibackoffice.mcp.integration

import com.sleekydz86.aibackoffice.common.Permissions
import com.sleekydz86.aibackoffice.mcp.infrastructure.client.ContentMetaApi
import com.sleekydz86.aibackoffice.mcp.support.McpIntegrationSupport
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@Tag("integration")
class TmdbLinkHoldIntegrationTest : McpIntegrationSupport() {

    private val content: ContentMetaApi = mock()

    private fun candidate(id: Long) = mapOf<String, Any?>(
        "provider" to "TMDB_MOVIE", "tmdbId" to id, "title" to "마녀 Part2", "originalTitle" to "마녀 Part2",
        "date" to "2022-06-15", "overview" to "줄거리", "linkedTitleId" to null,
    )

    @Test
    @DisplayName("맞는 TMDB 후보가 둘이면 연결 요청을 보류하고 승인 요청을 만들지 않는다")
    fun twoCandidatesAreHeld() {
        // given
        val token = userToken("21", listOf(Permissions.CONTENT_READ, Permissions.CONTENT_WRITE), listOf("TVN"))
        whenever(clients.contentMeta()).thenReturn(content)
        whenever(clients.worker(any())).thenReturn("worker")
        whenever(content.title(3)).thenReturn(
            mapOf(
                "title" to mapOf("titleId" to 3, "titleType" to "MOVIE", "originalTitle" to "마녀 Part2", "releaseDate" to "2022-06-15", "runtimeMin" to 137),
                "externalIds" to emptyList<Any>(),
                "localizations" to emptyList<Any>(),
            ),
        )
        whenever(content.tmdbSearch("worker", "MOVIE", "마녀 Part2", 2022)).thenReturn(listOf(candidate(1), candidate(2)))

        // when
        val result = callTool(
            token,
            "content_link_external_id",
            mapOf("entityType" to "TITLE", "entityId" to 3, "provider" to "TMDB_MOVIE", "externalId" to "1", "reason" to "신규 작품 연결"),
        )

        // then
        assertEquals(false, result["ok"])
        assertEquals("INVALID_STATE", result["code"])
        verify(approvals, never()).request(any(), any())
        verify(content, never()).externalId(any(), any())
        assertEquals(listOf("FAILED"), auditPayloads().map { it["result"] })
    }
}
