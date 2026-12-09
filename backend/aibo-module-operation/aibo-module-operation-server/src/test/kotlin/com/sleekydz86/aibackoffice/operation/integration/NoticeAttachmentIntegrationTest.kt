package com.sleekydz86.aibackoffice.operation.integration

import com.sleekydz86.aibackoffice.common.Permissions
import com.sleekydz86.aibackoffice.framework.file.core.DownloadLink
import com.sleekydz86.aibackoffice.framework.file.core.FileStorage
import com.sleekydz86.aibackoffice.framework.file.core.StoredFile
import com.sleekydz86.aibackoffice.operation.support.OperationIntegrationTestSupport
import java.net.URI
import java.time.Instant
import org.hamcrest.Matchers.hasSize
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argThat
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@Tag("integration")
class NoticeAttachmentIntegrationTest : OperationIntegrationTestSupport() {

    @MockitoBean
    private lateinit var files: FileStorage

    private val admin = listOf(Permissions.POLICY_WRITE)

    private fun notice(token: String, audience: String): Long =
        idOf(
            mockMvc.perform(
                post("/api/operation/notices")
                    .header(HttpHeaders.AUTHORIZATION, token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"title":"첨부 공지","body":"파일 확인","audience":"$audience"}"""),
            ).andExpect(status().isCreated).andReturn(),
        )

    private fun upload(token: String, noticeId: Long) =
        mockMvc.perform(
            multipart("/api/operation/notices/$noticeId/attachments")
                .file(MockMultipartFile("file", "guide.pdf", MediaType.APPLICATION_PDF_VALUE, byteArrayOf(1, 2, 3)))
                .header(HttpHeaders.AUTHORIZATION, token),
        )

    @Test
    @DisplayName("관리자가 올린 첨부는 내려받을 주소와 함께 보이고 지우면 저장소에서도 지운다")
    fun uploadListDelete() {
        // given
        whenever(files.put(any(), any(), any(), any())).thenAnswer { StoredFile(it.getArgument(0), it.getArgument(1), it.getArgument(2)) }
        whenever(files.downloadLink(any(), any(), anyOrNull())).thenReturn(DownloadLink(URI("http://files.local/guide.pdf").toURL(), Instant.now().plusSeconds(600)))
        val token = bearer("51", admin, emptyList())
        val viewer = bearer("52", emptyList(), emptyList())
        val noticeId = notice(token, "BACKOFFICE")

        // when
        val uploaded = upload(token, noticeId).andExpect(status().isCreated).andReturn()
        val listed = mockMvc.perform(get("/api/operation/notices/$noticeId/attachments").header(HttpHeaders.AUTHORIZATION, viewer))
        val attachmentId = idOf(uploaded)
        val removed = mockMvc.perform(delete("/api/operation/notices/$noticeId/attachments/$attachmentId").header(HttpHeaders.AUTHORIZATION, token))

        // then
        listed.andExpect(status().isOk)
            .andExpect(jsonPath("$", hasSize<Any>(1)))
            .andExpect(jsonPath("$[0].fileName").value("guide.pdf"))
            .andExpect(jsonPath("$[0].downloadUrl").value("http://files.local/guide.pdf"))
        removed.andExpect(status().isNoContent)
        verify(files).delete(argThat { startsWith("notices/$noticeId/") })
    }

    @Test
    @DisplayName("관리 권한이 없으면 올리지 못하고 로그인 없는 첨부 목록은 content-meta 화면까지 보이는 공지만 열린다")
    fun permissionAndPublic() {
        // given
        whenever(files.put(any(), any(), any(), any())).thenAnswer { StoredFile(it.getArgument(0), it.getArgument(1), it.getArgument(2)) }
        whenever(files.downloadLink(any(), any(), anyOrNull())).thenReturn(DownloadLink(URI("http://files.local/a.pdf").toURL(), Instant.now().plusSeconds(600)))
        val token = bearer("53", admin, emptyList())
        val viewer = bearer("54", emptyList(), emptyList())
        val open = notice(token, "ALL")
        val closed = notice(token, "BACKOFFICE")
        upload(token, open).andExpect(status().isCreated)

        // when
        val denied = upload(viewer, open)
        val publicOpen = mockMvc.perform(get("/api/operation/notices/public/$open/attachments"))
        val publicClosed = mockMvc.perform(get("/api/operation/notices/public/$closed/attachments"))

        // then
        denied.andExpect(status().isForbidden)
        publicOpen.andExpect(status().isOk).andExpect(jsonPath("$", hasSize<Any>(1)))
        publicClosed.andExpect(status().isNotFound)
    }
}
