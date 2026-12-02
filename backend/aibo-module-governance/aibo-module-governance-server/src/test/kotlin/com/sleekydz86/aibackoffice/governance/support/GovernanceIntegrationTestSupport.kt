package com.sleekydz86.aibackoffice.governance.support

import com.sleekydz86.aibackoffice.governance.application.RecipientDirectory
import com.sleekydz86.aibackoffice.governance.application.SlotChannelResolver
import com.sleekydz86.aibackoffice.governance.infrastructure.client.ApprovalExecutor
import com.sleekydz86.aibackoffice.governance.infrastructure.client.ConsistencyIssueReporter
import com.sleekydz86.aibackoffice.governance.infrastructure.client.DelegatedTokenIssuer
import java.time.Instant
import java.util.UUID
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Tag
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import org.testcontainers.mysql.MySQLContainer

@SpringBootTest
@Tag("integration")
abstract class GovernanceIntegrationTestSupport {

    @MockitoBean
    protected lateinit var jwtDecoder: JwtDecoder

    @MockitoBean
    protected lateinit var executor: ApprovalExecutor

    @MockitoBean
    protected lateinit var tokenIssuer: DelegatedTokenIssuer

    @MockitoBean
    protected lateinit var issueReporter: ConsistencyIssueReporter

    @MockitoBean
    protected lateinit var slotChannels: SlotChannelResolver

    @MockitoBean
    protected lateinit var recipients: RecipientDirectory

    @Autowired
    protected lateinit var context: WebApplicationContext

    @Autowired
    protected lateinit var db: GovernanceTestMapper

    protected lateinit var mockMvc: MockMvc

    @BeforeEach
    fun setUpMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply<DefaultMockMvcBuilder>(springSecurity()).build()
    }

    protected fun bearer(userId: String, perms: Collection<String>, scopes: Collection<String>): String {
        val value = "token-${UUID.randomUUID()}"
        val now = Instant.now()
        val jwt = Jwt.withTokenValue(value)
            .header("alg", "RS256")
            .subject(userId)
            .issuer("aibo-auth")
            .issuedAt(now)
            .expiresAt(now.plusSeconds(3600))
            .claim("name", "사용자 $userId")
            .claim("perms", perms.toList())
            .claim("scopes", scopes.toList())
            .claim("roles", emptyList<String>())
            .claim("typ", "user")
            .build()
        whenever(jwtDecoder.decode(value)).thenReturn(jwt)
        return "Bearer $value"
    }

    companion object {
        val MYSQL: MySQLContainer = MySQLContainer("mysql:8.0.40")
            .withDatabaseName("governance_db")
            .withUsername("governance_app")
            .withPassword("governance_app")
            .withCommand("--character-set-server=utf8mb4", "--collation-server=utf8mb4_0900_ai_ci", "--log-bin-trust-function-creators=1")
            .apply { start() }

        @JvmStatic
        @DynamicPropertySource
        fun properties(registry: DynamicPropertyRegistry) {
            val separator = if (MYSQL.jdbcUrl.contains("?")) "&" else "?"
            registry.add("spring.datasource.url") { MYSQL.jdbcUrl + separator + "serverTimezone=Asia/Seoul&characterEncoding=UTF-8" }
            registry.add("spring.datasource.username") { MYSQL.username }
            registry.add("spring.datasource.password") { MYSQL.password }
            registry.add("spring.data.redis.host") { "127.0.0.1" }
            registry.add("spring.data.redis.port") { "1" }
            registry.add("aibo.security.jwk-set-uri") { "http://127.0.0.1:1/oauth2/jwks" }
            registry.add("aibo.audit.relay-enabled") { "false" }
            registry.add("aibo.audit.governance-url") { "http://127.0.0.1:1" }
            registry.add("aibo.audit.auth-url") { "http://127.0.0.1:1" }
            registry.add("aibo.audit.client-secret") { "" }
            registry.add("aibo.governance.auth-url") { "http://127.0.0.1:1" }
            registry.add("aibo.governance.mcp-url") { "http://127.0.0.1:1" }
            registry.add("aibo.governance.client-secret") { "" }
            registry.add("aibo.governance.expire-delay") { "1h" }
            registry.add("aibo.file.bucket") { "" }
        }
    }
}
