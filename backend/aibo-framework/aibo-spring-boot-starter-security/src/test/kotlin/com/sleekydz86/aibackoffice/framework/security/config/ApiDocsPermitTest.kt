package com.sleekydz86.aibackoffice.framework.security.config

import com.jayway.jsonpath.JsonPath
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.SpringBootConfiguration
import org.springframework.boot.autoconfigure.EnableAutoConfiguration
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.context.WebApplicationContext

@SpringBootConfiguration
@EnableAutoConfiguration
@Import(PermitSampleController::class, PermitSampleInternalController::class)
class PermitSampleApplication

@RestController
class PermitSampleController {
    @GetMapping("/api/sample/items")
    fun items(): List<String> = listOf("a")
}

@RestController
class PermitSampleInternalController {
    @GetMapping("/internal/sample/items")
    fun internalItems(): List<String> = listOf("b")
}

private fun securedMockMvc(context: WebApplicationContext): MockMvc =
    MockMvcBuilders.webAppContextSetup(context).apply<DefaultMockMvcBuilder>(springSecurity()).build()

@SpringBootTest(classes = [PermitSampleApplication::class])
class ApiDocsPermitTest {

    @Autowired
    lateinit var context: WebApplicationContext

    @MockitoBean
    lateinit var jwtDecoder: JwtDecoder

    @Test
    @DisplayName("문서를 켜면 토큰 없이 문서를 받을 수 있고 내부 API 는 문서에 없다")
    fun docsArePublic() {
        // when
        val body = securedMockMvc(context).perform(get("/v3/api-docs"))
            .andExpect(status().isOk)
            .andReturn().response.getContentAsString(Charsets.UTF_8)

        // then
        val paths = JsonPath.read<Map<String, Any>>(body, "$.paths").keys
        assertTrue("/api/sample/items" in paths)
        assertFalse(paths.any { it.startsWith("/internal") })
    }

    @Test
    @DisplayName("문서를 켜도 업무 API 와 내부 API 는 여전히 토큰이 필요하다")
    fun businessApiStillNeedsToken() {
        // given
        val mockMvc = securedMockMvc(context)

        // when
        val config = mockMvc.perform(get("/v3/api-docs/swagger-config"))
        val business = mockMvc.perform(get("/api/sample/items"))
        val internal = mockMvc.perform(get("/internal/sample/items"))

        // then
        config.andExpect(status().isOk)
        business.andExpect(status().isUnauthorized)
        internal.andExpect(status().isUnauthorized)
    }
}

@SpringBootTest(classes = [PermitSampleApplication::class], properties = ["aibo.api-docs.enabled=false"])
class ApiDocsDisabledPermitTest {

    @Autowired
    lateinit var context: WebApplicationContext

    @MockitoBean
    lateinit var jwtDecoder: JwtDecoder

    @Test
    @DisplayName("문서를 끄면 토큰 없는 문서 요청은 401 로 막힌다")
    fun docsNeedTokenWhenDisabled() {
        // given
        val mockMvc = securedMockMvc(context)

        // when
        val docs = mockMvc.perform(get("/v3/api-docs"))
        val ui = mockMvc.perform(get("/swagger-ui.html"))

        // then
        docs.andExpect(status().isUnauthorized)
        ui.andExpect(status().isUnauthorized)
    }
}
