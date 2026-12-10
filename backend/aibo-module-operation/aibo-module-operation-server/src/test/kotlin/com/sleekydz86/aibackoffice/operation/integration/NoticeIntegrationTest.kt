package com.sleekydz86.aibackoffice.operation.integration

import com.sleekydz86.aibackoffice.common.Permissions
import com.sleekydz86.aibackoffice.operation.infrastructure.persistence.NoticeRepository
import com.sleekydz86.aibackoffice.operation.support.OperationIntegrationTestSupport
import java.util.UUID
import org.hamcrest.Matchers.hasSize
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@Tag("integration")
class NoticeIntegrationTest : OperationIntegrationTestSupport() {

    private val admin = listOf(Permissions.POLICY_WRITE)

    @Autowired
    private lateinit var notices: NoticeRepository

    private fun write(token: String, title: String, audience: String) =
        mockMvc.perform(
            post("/api/operation/notices")
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"title":"$title","body":"본문입니다","audience":"$audience"}"""),
        )

    @Test
    @DisplayName("관리자가 쓴 공지는 누구나 보고 보이는 곳과 검색어로 거를 수 있다")
    fun adminWritesAndEveryoneReads() {
        // given
        val tag = UUID.randomUUID().toString().take(8)
        val adminToken = bearer("41", admin, emptyList())
        val viewer = bearer("42", emptyList(), emptyList())
        write(adminToken, "백오피스 공지 $tag", "BACKOFFICE").andExpect(status().isCreated)
        write(adminToken, "전체 공지 $tag", "ALL").andExpect(status().isCreated)

        // when
        val all = mockMvc.perform(get("/api/operation/notices").param("q", tag).header(HttpHeaders.AUTHORIZATION, viewer))
        val onlyAll = mockMvc.perform(get("/api/operation/notices").param("q", tag).param("audience", "ALL").header(HttpHeaders.AUTHORIZATION, viewer))

        // then
        all.andExpect(status().isOk).andExpect(jsonPath("$", hasSize<Any>(2)))
        onlyAll.andExpect(status().isOk)
            .andExpect(jsonPath("$", hasSize<Any>(1)))
            .andExpect(jsonPath("$[0].title").value("전체 공지 $tag"))
            .andExpect(jsonPath("$[0].authorName").exists())
    }

    @Test
    @DisplayName("관리 권한이 없으면 공지를 쓰지 못하고 비어 있는 제목은 거절한다")
    fun writeNeedsPermissionAndTitle() {
        // given
        val viewer = bearer("43", emptyList(), emptyList())
        val adminToken = bearer("44", admin, emptyList())

        // when
        val denied = write(viewer, "권한 없음", "ALL")
        val blank = write(adminToken, "  ", "ALL")

        // then
        denied.andExpect(status().isForbidden)
        blank.andExpect(status().isBadRequest).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
    }

    @Test
    @DisplayName("고친 공지는 바뀐 내용으로 보이고 지운 공지는 목록과 상세에서 사라진다")
    fun updateAndDelete() {
        // given
        val tag = UUID.randomUUID().toString().take(8)
        val adminToken = bearer("45", admin, emptyList())
        val id = idOf(write(adminToken, "고칠 공지 $tag", "BACKOFFICE").andExpect(status().isCreated).andReturn())

        // when
        val updated = mockMvc.perform(
            put("/api/operation/notices/$id")
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"title":"고친 공지 $tag","body":"새 본문","audience":"ALL"}"""),
        )
        val deleted = mockMvc.perform(delete("/api/operation/notices/$id").header(HttpHeaders.AUTHORIZATION, adminToken))

        // then
        updated.andExpect(status().isOk).andExpect(jsonPath("$.title").value("고친 공지 $tag")).andExpect(jsonPath("$.audience").value("ALL"))
        deleted.andExpect(status().isNoContent)
        mockMvc.perform(get("/api/operation/notices/$id").header(HttpHeaders.AUTHORIZATION, adminToken)).andExpect(status().isNotFound)
        mockMvc.perform(get("/api/operation/notices").param("q", tag).header(HttpHeaders.AUTHORIZATION, adminToken))
            .andExpect(jsonPath("$", hasSize<Any>(0)))
    }

    @Test
    @DisplayName("고정은 세 개까지만 되고 네 번째는 거절하며 풀면 다시 고정할 수 있다")
    fun pinUpToThree() {
        // given
        notices.findAll().filter { it.pinned }.forEach { it.pinned = false; notices.save(it) }
        val adminToken = bearer("46", admin, emptyList())
        val ids = (1..4).map { idOf(write(adminToken, "고정 공지 $it", "BACKOFFICE").andReturn()) }

        // when
        ids.take(3).forEach { pin(adminToken, it, true).andExpect(status().isOk) }
        val fourth = pin(adminToken, ids[3], true)
        pin(adminToken, ids[0], false).andExpect(status().isOk)
        val retry = pin(adminToken, ids[3], true)

        // then
        fourth.andExpect(status().isConflict).andExpect(jsonPath("$.code").value("INVALID_STATE"))
        retry.andExpect(status().isOk).andExpect(jsonPath("$.pinned").value(true))
    }

    @Test
    @DisplayName("content-meta 화면용 공지는 로그인 없이 열리고 content-meta 화면까지 보이는 공지만 고정한 것부터 준다")
    fun publicNoticesWithoutLogin() {
        // given
        notices.findAll().filter { it.pinned }.forEach { it.pinned = false; notices.save(it) }
        val tag = UUID.randomUUID().toString().take(8)
        val adminToken = bearer("47", admin, emptyList())
        write(adminToken, "백오피스만 $tag", "BACKOFFICE")
        idOf(write(adminToken, "전체 보통 $tag", "ALL").andReturn())
        val pinnedId = idOf(write(adminToken, "전체 고정 $tag", "ALL").andReturn())
        idOf(write(adminToken, "전체 최신 $tag", "ALL").andReturn())
        pin(adminToken, pinnedId, true).andExpect(status().isOk)

        // when
        val result = mockMvc.perform(get("/api/operation/notices/public").param("limit", "20"))

        // then
        result.andExpect(status().isOk)
            .andExpect(jsonPath("$[0].title").value("전체 고정 $tag"))
            .andExpect(jsonPath("$[0].pinned").value(true))
            .andExpect(jsonPath("$[?(@.title == '백오피스만 $tag')]", hasSize<Any>(0)))
            .andExpect(jsonPath("$[0].authorName").doesNotExist())
    }

    private fun pin(token: String, id: Long, pinned: Boolean) =
        mockMvc.perform(put("/api/operation/notices/$id/pin").param("pinned", pinned.toString()).header(HttpHeaders.AUTHORIZATION, token))
}
