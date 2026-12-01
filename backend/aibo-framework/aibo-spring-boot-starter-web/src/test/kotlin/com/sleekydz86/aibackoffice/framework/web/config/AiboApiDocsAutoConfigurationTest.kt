package com.sleekydz86.aibackoffice.framework.web.config

import com.jayway.jsonpath.JsonPath
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.SpringBootConfiguration
import org.springframework.boot.autoconfigure.EnableAutoConfiguration
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.context.WebApplicationContext

@SpringBootConfiguration
@EnableAutoConfiguration
@Import(ApiDocsSampleController::class, ApiDocsSampleInternalController::class)
class ApiDocsSampleApplication

@RestController
class ApiDocsSampleController {
    @GetMapping("/api/sample/items")
    fun items(): List<String> = listOf("a")
}

@RestController
class ApiDocsSampleInternalController {
    @GetMapping("/internal/sample/items")
    fun internalItems(): List<String> = listOf("b")
}

@SpringBootTest(classes = [ApiDocsSampleApplication::class], properties = ["spring.application.name=aibo-sample"])
class AiboApiDocsAutoConfigurationTest {

    @Autowired
    lateinit var context: WebApplicationContext

    private fun mockMvc(): MockMvc = MockMvcBuilders.webAppContextSetup(context).build()

    @Test
    @DisplayName("문서를 켜면 공개 API 는 문서에 나오고 내부 API 는 빠진다")
    fun specListsPublicPathsOnly() {
        // when
        val body = mockMvc().perform(get("/v3/api-docs"))
            .andExpect(status().isOk)
            .andReturn().response.getContentAsString(Charsets.UTF_8)

        // then
        val paths = JsonPath.read<Map<String, Any>>(body, "$.paths").keys
        assertTrue("/api/sample/items" in paths)
        assertFalse(paths.any { it.startsWith("/internal") })
        assertEquals("aibo-sample API", JsonPath.read<String>(body, "$.info.title"))
        assertEquals("http", JsonPath.read<String>(body, "$.components.securitySchemes.bearerAuth.type"))
        assertEquals("bearer", JsonPath.read<String>(body, "$.components.securitySchemes.bearerAuth.scheme"))
        assertEquals("JWT", JsonPath.read<String>(body, "$.components.securitySchemes.bearerAuth.bearerFormat"))
        assertEquals("/", JsonPath.read<String>(body, "$.servers[0].url"))
    }

    @Test
    @DisplayName("문서를 켜면 스웨거 화면 설정도 내려준다")
    fun swaggerConfigIsServed() {
        // when
        val result = mockMvc().perform(get("/v3/api-docs/swagger-config"))

        // then
        result.andExpect(status().isOk)
    }
}

@SpringBootTest(classes = [ApiDocsSampleApplication::class], properties = ["aibo.api-docs.enabled=false"])
class AiboApiDocsDisabledTest {

    @Autowired
    lateinit var context: WebApplicationContext

    @Test
    @DisplayName("문서를 끄면 문서 주소는 404 를 돌려준다")
    fun specIsNotServed() {
        // given
        val mockMvc = MockMvcBuilders.webAppContextSetup(context).build()

        // when
        val result = mockMvc.perform(get("/v3/api-docs"))

        // then
        result.andExpect(status().isNotFound)
        assertFalse(context.containsBean("aiboOpenApi"))
    }
}
