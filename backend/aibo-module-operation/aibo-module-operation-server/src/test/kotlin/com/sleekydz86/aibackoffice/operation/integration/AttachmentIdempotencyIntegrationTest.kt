package com.sleekydz86.aibackoffice.operation.integration

import com.sleekydz86.aibackoffice.common.Headers
import com.sleekydz86.aibackoffice.common.Permissions
import com.sleekydz86.aibackoffice.framework.file.core.FileStorage
import com.sleekydz86.aibackoffice.framework.file.core.StoredFile
import com.sleekydz86.aibackoffice.operation.support.OperationIntegrationTestSupport
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@Tag("integration")
class AttachmentIdempotencyIntegrationTest : OperationIntegrationTestSupport() {

    @MockitoBean
    private lateinit var files: FileStorage

    private val perms = listOf(Permissions.ISSUE_READ, Permissions.ISSUE_WRITE)

    private fun upload(token: String, issueId: Long, key: String, bytes: ByteArray): ResultActions =
        mockMvc.perform(
            multipart("/api/operation/issues/$issueId/attachments")
                .file(MockMultipartFile("file", "capture.png", MediaType.IMAGE_PNG_VALUE, bytes))
                .header(HttpHeaders.AUTHORIZATION, token)
                .header(Headers.IDEMPOTENCY_KEY, key),
        )

    @Test
    @DisplayName("화면처럼 멱등 키를 붙여 첨부를 올리면 저장되고 같은 키로 다시 올리면 처음 결과를 돌려주며 파일은 한 번만 올린다")
    fun uploadWithIdempotencyKey() {
        // given
        whenever(files.put(any(), any(), any(), any())).thenAnswer { StoredFile(it.getArgument(0), it.getArgument(1), it.getArgument(2)) }
        val token = bearer("62", perms, listOf("TVN"))
        val issueId = idOf(
            mockMvc.perform(
                post("/api/operation/issues")
                    .header(HttpHeaders.AUTHORIZATION, token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""{"type":"RIGHTS","severity":"LOW","title":"첨부 확인","description":"멱등 키 확인","channelCode":"TVN"}"""),
            ).andExpect(status().isOk).andReturn(),
        )

        // when
        val first = upload(token, issueId, "attach-it-1", byteArrayOf(1, 2, 3)).andReturn()
        val again = upload(token, issueId, "attach-it-1", byteArrayOf(1, 2, 3))
        val other = upload(token, issueId, "attach-it-1", byteArrayOf(1, 2, 3, 4, 5))

        // then
        val firstId = idOf(first)
        again.andExpect(status().isOk).andExpect(jsonPath("$.id").value(firstId.toInt()))
        other.andExpect(status().isUnprocessableEntity).andExpect(jsonPath("$.code").value("IDEMPOTENCY_MISMATCH"))
        verify(files, times(1)).put(any(), any(), any(), any())
    }
}
