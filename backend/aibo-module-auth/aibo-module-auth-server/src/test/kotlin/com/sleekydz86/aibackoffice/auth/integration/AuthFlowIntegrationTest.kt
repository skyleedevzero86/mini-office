package com.sleekydz86.aibackoffice.auth.integration

import com.jayway.jsonpath.JsonPath
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import org.testcontainers.containers.GenericContainer
import org.testcontainers.mysql.MySQLContainer
import org.testcontainers.utility.DockerImageName

@SpringBootTest
@Tag("integration")
class AuthFlowIntegrationTest {

    @Autowired
    private lateinit var context: WebApplicationContext

    private lateinit var mockMvc: MockMvc

    @BeforeEach
    fun setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply<DefaultMockMvcBuilder>(springSecurity()).build()
    }

    private fun login(email: String, password: String = SEED_PASSWORD): ResultActions =
        mockMvc.perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"email":"$email","password":"$password"}"""),
        )

    private fun tokens(email: String): Pair<String, String> {
        val body = login(email).andExpect(status().isOk).andReturn().response.getContentAsString(Charsets.UTF_8)
        return JsonPath.read<String>(body, "$.accessToken") to JsonPath.read<String>(body, "$.refreshToken")
    }

    private fun me(accessToken: String): ResultActions =
        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer $accessToken"))

    private fun refresh(refreshToken: String): ResultActions =
        mockMvc.perform(
            post("/api/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"refreshToken":"$refreshToken"}"""),
        )

    private fun userId(adminToken: String, email: String): Long {
        val body = mockMvc.perform(get("/api/auth/users").header(HttpHeaders.AUTHORIZATION, "Bearer $adminToken"))
            .andExpect(status().isOk)
            .andReturn().response.getContentAsString(Charsets.UTF_8)
        return JsonPath.read<List<Number>>(body, "$[?(@.email == '$email')].id").single().toLong()
    }

    @Test
    @DisplayName("로그인한 토큰으로 내 정보를 읽고 로그아웃하면 같은 토큰을 거절한다")
    fun loginMeLogout() {
        // given
        val (access, refreshToken) = tokens("viewer@demo.local")

        // when
        val before = me(access)
        mockMvc.perform(
            post("/api/auth/logout")
                .header(HttpHeaders.AUTHORIZATION, "Bearer $access")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"refreshToken":"$refreshToken"}"""),
        ).andExpect(status().isNoContent)
        val after = me(access)
        val refreshAfterLogout = refresh(refreshToken)

        // then
        before.andExpect(status().isOk).andExpect(jsonPath("$.email").value("viewer@demo.local"))
        after.andExpect(status().isUnauthorized)
        refreshAfterLogout.andExpect(status().isUnauthorized)
    }

    @Test
    @DisplayName("리프레시 토큰은 한 번 쓰면 새것으로 바뀌고 쓴 토큰은 다시 쓸 수 없다")
    fun refreshRotates() {
        // given
        val (_, first) = tokens("operator@demo.local")

        // when
        val rotated = refresh(first).andExpect(status().isOk).andReturn().response.getContentAsString(Charsets.UTF_8)
        val reused = refresh(first)

        // then
        assertNotEquals(first, JsonPath.read<String>(rotated, "$.refreshToken"))
        me(JsonPath.read(rotated, "$.accessToken")).andExpect(status().isOk)
        reused.andExpect(status().isUnauthorized)
    }

    @Test
    @DisplayName("관리자가 담당 채널을 바꾸면 이전 토큰은 바로 거절되고 다시 로그인하면 새 채널이 담긴다")
    fun channelChangeRevokesOldToken() {
        // given
        val (admin, _) = tokens("admin@demo.local")
        val (oldToken, _) = tokens("approver@demo.local")
        val approverId = userId(admin, "approver@demo.local")

        // when
        mockMvc.perform(
            put("/api/auth/users/$approverId/scopes")
                .header(HttpHeaders.AUTHORIZATION, "Bearer $admin")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"channels":["JTBC"]}"""),
        ).andExpect(status().isOk)
        val withOldToken = me(oldToken)
        val (newToken, _) = tokens("approver@demo.local")

        // then
        withOldToken.andExpect(status().isUnauthorized)
        me(newToken).andExpect(status().isOk).andExpect(jsonPath("$.scopes[0]").value("JTBC"))
    }

    @Test
    @DisplayName("비밀번호를 다섯 번 틀리면 맞는 비밀번호로도 로그인할 수 없다")
    fun lockAfterFiveFailures() {
        // given
        repeat(5) { login("issue@demo.local", "wrong-password").andExpect(status().isUnauthorized) }

        // when
        val result = login("issue@demo.local")

        // then
        result.andExpect(status().`is`(423)).andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"))
    }

    @Test
    @DisplayName("없는 계정과 틀린 비밀번호는 같은 오류 코드로 답한다")
    fun sameErrorForUnknownAccount() {
        // when
        val unknown = login("nobody@demo.local", "wrong-password").andReturn().response.getContentAsString(Charsets.UTF_8)
        val wrong = login("scheduler2@demo.local", "wrong-password").andReturn().response.getContentAsString(Charsets.UTF_8)

        // then
        assertEquals(JsonPath.read<String>(unknown, "$.code"), JsonPath.read<String>(wrong, "$.code"))
        assertEquals(JsonPath.read<String>(unknown, "$.message"), JsonPath.read<String>(wrong, "$.message"))
    }

    @Test
    @DisplayName("같은 접속 주소의 가입 신청은 한도까지만 받고 넘으면 429 로 거절한다")
    fun signupIsRateLimited() {
        // given
        val teams = mockMvc.perform(get("/api/auth/teams")).andExpect(status().isOk).andReturn().response.getContentAsString(Charsets.UTF_8)
        val teamId = JsonPath.read<Number>(teams, "$[0].id").toLong()
        fun signup(index: Int, address: String): ResultActions = mockMvc.perform(
            post("/api/auth/signup")
                .header("X-Forwarded-For", "$address, 10.0.0.1")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """{"email":"rate$index@demo.local","password":"Abcd1234","name":"가입 $index","employeeNo":"R2026$index",""" +
                        """"phone":"010-0000-000$index","position":"사원","teamId":$teamId}""",
                ),
        )

        // when
        val first = signup(1, "203.0.113.7")
        val second = signup(2, "203.0.113.7")
        val third = signup(3, "203.0.113.7")
        val otherAddress = signup(4, "203.0.113.8")

        // then
        first.andExpect(status().isCreated).andExpect(jsonPath("$.status").value("PENDING"))
        second.andExpect(status().isCreated)
        third.andExpect(status().isTooManyRequests).andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"))
        otherAddress.andExpect(status().isCreated)
    }

    companion object {
        private const val SEED_PASSWORD = "Seed-Pass-For-Test-2026"

        private val MYSQL = MySQLContainer("mysql:8.0.40")
            .withDatabaseName("auth_db")
            .withUsername("auth_app")
            .withPassword("auth_app")
            .withCommand("--character-set-server=utf8mb4", "--collation-server=utf8mb4_0900_ai_ci")

        private val REDIS = GenericContainer<Nothing>(DockerImageName.parse("redis:7.4-alpine")).apply { withExposedPorts(6379) }

        init {
            MYSQL.start()
            REDIS.start()
        }

        @JvmStatic
        @DynamicPropertySource
        fun properties(registry: DynamicPropertyRegistry) {
            val separator = if (MYSQL.jdbcUrl.contains("?")) "&" else "?"
            registry.add("spring.datasource.url") { MYSQL.jdbcUrl + separator + "serverTimezone=Asia/Seoul&characterEncoding=UTF-8" }
            registry.add("spring.datasource.username") { MYSQL.username }
            registry.add("spring.datasource.password") { MYSQL.password }
            registry.add("spring.data.redis.host") { REDIS.host }
            registry.add("spring.data.redis.port") { REDIS.getMappedPort(6379) }
            registry.add("spring.data.redis.password") { "" }
            registry.add("aibo.audit.relay-enabled") { false }
            registry.add("aibo.auth.allow-ephemeral-key") { true }
            registry.add("aibo.auth.private-key-pem") { "" }
            registry.add("aibo.auth.public-key-pem") { "" }
            registry.add("aibo.auth.seed-password") { SEED_PASSWORD }
            registry.add("aibo.auth.signup-rate-limit") { 2 }
            registry.add("spring.application.name") { "aibo-auth" }
            registry.add("aibo.security.permit-all-urls[0]") { "/api/auth/login" }
            registry.add("aibo.security.permit-all-urls[1]") { "/api/auth/refresh" }
            registry.add("aibo.security.permit-all-urls[2]") { "/oauth2/jwks" }
            registry.add("aibo.security.permit-all-urls[3]") { "/internal/auth/service-tokens" }
        }
    }
}
