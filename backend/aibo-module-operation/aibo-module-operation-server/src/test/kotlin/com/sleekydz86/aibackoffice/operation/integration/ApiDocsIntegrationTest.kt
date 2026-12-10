package com.sleekydz86.aibackoffice.operation.integration

import com.jayway.jsonpath.JsonPath
import com.sleekydz86.aibackoffice.operation.support.OperationIntegrationTestSupport
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@Tag("integration")
class ApiDocsIntegrationTest : OperationIntegrationTestSupport() {

    @Test
    @DisplayName("운영 서비스 문서는 토큰 없이 열리고 업무 API 만 담고 내부 API 는 담지 않는다")
    fun operationSpecIsGenerated() {
        // when
        val body = mockMvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk)
            .andReturn().response.getContentAsString(Charsets.UTF_8)

        // then
        val paths = JsonPath.read<Map<String, Any>>(body, "$.paths").keys
        assertTrue("/api/operation/schedule-slots" in paths)
        assertTrue("/api/operation/schedule-slots/{slotId}/publish" in paths)
        assertTrue("/api/operation/channels" in paths)
        assertTrue("/api/operation/issues" in paths)
        assertTrue("/api/operation/exposures" in paths)
        assertFalse(paths.any { it.startsWith("/internal") })
        assertEquals("aibo-operation API", JsonPath.read<String>(body, "$.info.title"))
        assertEquals("bearer", JsonPath.read<String>(body, "$.components.securitySchemes.bearerAuth.scheme"))
    }
}
