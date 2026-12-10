package com.sleekydz86.aibackoffice.operation.integration

import com.sleekydz86.aibackoffice.common.Permissions
import com.sleekydz86.aibackoffice.operation.support.OperationIntegrationTestSupport
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import tools.jackson.databind.json.JsonMapper

@Tag("integration")
class IssueChannelIntegrationTest : OperationIntegrationTestSupport() {

    private val perms = listOf(Permissions.ISSUE_READ, Permissions.ISSUE_WRITE)
    private val jsonMapper = JsonMapper.builder().build()

    private fun create(token: String, title: String, channelCode: String?): Long {
        val channel = channelCode?.let { ""","channelCode":"$it"""" }.orEmpty()
        return idOf(
            mockMvc.perform(
                post("/api/operation/issues")
                    .header(HttpHeaders.AUTHORIZATION, token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"type":"RIGHTS","severity":"LOW","title":"$title","description":"채널 확인"$channel}"""),
            ).andExpect(status().isOk).andReturn(),
        )
    }

    private fun listedIds(token: String, query: String = ""): Set<Long> {
        val body = mockMvc.perform(get("/api/operation/issues?_start=0&_end=200$query").header(HttpHeaders.AUTHORIZATION, token))
            .andExpect(status().isOk)
            .andReturn().response.contentAsString
        return (jsonMapper.readValue(body, List::class.java) as List<*>).map { ((it as Map<*, *>)["id"] as Number).toLong() }.toSet()
    }

    @Test
    @DisplayName("채널이 적힌 이슈는 그 채널 담당만 목록과 상세에서 보고 공통 이슈는 모두 본다")
    fun channelIssueVisibleOnlyInScope() {
        // given
        val tvn = bearer("31", perms, listOf("TVN"))
        val jtbc = bearer("32", perms, listOf("JTBC"))
        val noChannel = bearer("33", perms, emptyList())
        val tvnIssue = create(tvn, "TVN 이슈", "tvn")
        val common = create(noChannel, "공통 이슈", null)

        // when
        val seenByTvn = listedIds(tvn)
        val seenByJtbc = listedIds(jtbc)
        val seenByNoChannel = listedIds(noChannel)

        // then
        assertTrue(tvnIssue in seenByTvn)
        assertFalse(tvnIssue in seenByJtbc)
        assertFalse(tvnIssue in seenByNoChannel)
        assertTrue(common in seenByTvn && common in seenByJtbc && common in seenByNoChannel)
        mockMvc.perform(get("/api/operation/issues/$tvnIssue").header(HttpHeaders.AUTHORIZATION, tvn))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.channelCode").value("TVN"))
        mockMvc.perform(get("/api/operation/issues/$tvnIssue").header(HttpHeaders.AUTHORIZATION, jtbc))
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value("SCOPE_DENIED"))
    }

    @Test
    @DisplayName("맡지 않은 채널로 이슈를 만들거나 목록을 거르면 SCOPE_DENIED 로 거절하고 맡은 채널로 거르면 그 채널 이슈만 나온다")
    fun foreignChannelIsDenied() {
        // given
        val tvn = bearer("34", perms, listOf("TVN", "OCN"))
        val ocnIssue = create(tvn, "OCN 이슈", "OCN")
        val tvnIssue = create(tvn, "TVN 이슈 둘", "TVN")

        // when
        val createForeign = mockMvc.perform(
            post("/api/operation/issues")
                .header(HttpHeaders.AUTHORIZATION, tvn)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"type":"RIGHTS","severity":"LOW","title":"남의 채널","description":"거절","channelCode":"JTBC"}"""),
        )
        val filterForeign = mockMvc.perform(get("/api/operation/issues?_start=0&_end=20&channelCode=JTBC").header(HttpHeaders.AUTHORIZATION, tvn))
        val onlyOcn = listedIds(tvn, "&channelCode=ocn")

        // then
        createForeign.andExpect(status().isForbidden).andExpect(jsonPath("$.code").value("SCOPE_DENIED"))
        filterForeign.andExpect(status().isForbidden).andExpect(jsonPath("$.code").value("SCOPE_DENIED"))
        assertTrue(ocnIssue in onlyOcn)
        assertFalse(tvnIssue in onlyOcn)
    }
}
