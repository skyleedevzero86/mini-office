package com.sleekydz86.aibackoffice.governance.support

import com.sleekydz86.aibackoffice.common.TokenKeys
import com.sleekydz86.aibackoffice.framework.security.test.TestToken
import com.sleekydz86.aibackoffice.framework.security.test.TestTokenAuthority
import com.sleekydz86.aibackoffice.governance.application.RecipientDirectory
import com.sleekydz86.aibackoffice.governance.application.SlotChannelResolver
import com.sleekydz86.aibackoffice.governance.infrastructure.client.ApprovalExecutor
import com.sleekydz86.aibackoffice.governance.infrastructure.client.ConsistencyIssueReporter
import com.sleekydz86.aibackoffice.governance.infrastructure.client.DelegatedTokenIssuer
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Tag
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import org.testcontainers.containers.GenericContainer
import org.testcontainers.mysql.MySQLContainer
import org.testcontainers.utility.DockerImageName

@SpringBootTest
@Tag("integration")
abstract class GovernanceIntegrationTestSupport {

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

    @Autowired
    protected lateinit var redis: StringRedisTemplate

    protected lateinit var mockMvc: MockMvc

    @BeforeEach
    fun setUpMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply<DefaultMockMvcBuilder>(springSecurity()).build()
    }

    protected fun token(userId: String, perms: Collection<String>, scopes: Collection<String>, permissionVersion: Long = 0): TestToken =
        TOKENS.user(userId, perms, scopes, permissionVersion)

    protected fun bearer(userId: String, perms: Collection<String>, scopes: Collection<String>): String =
        token(userId, perms, scopes).bearer

    protected fun serviceToken(onBehalfOf: String?, perms: Collection<String>, scopes: Collection<String>): TestToken =
        TOKENS.service(onBehalfOf, perms, scopes)

    protected fun revoke(token: TestToken) {
        redis.opsForValue().set(TokenKeys.revokedToken(token.tokenId), "1")
    }

    protected fun bumpPermissionVersion(userId: String) {
        redis.opsForValue().increment(TokenKeys.permissionVersion(userId))
    }

    companion object {
        val MYSQL: MySQLContainer = MySQLContainer("mysql:8.0.40")
            .withDatabaseName("governance_db")
            .withUsername("governance_app")
            .withPassword("governance_app")
            .withCommand("--character-set-server=utf8mb4", "--collation-server=utf8mb4_0900_ai_ci", "--log-bin-trust-function-creators=1")
            .apply { start() }

        val REDIS: GenericContainer<Nothing> = GenericContainer<Nothing>(DockerImageName.parse("redis:7.4-alpine"))
            .apply { withExposedPorts(6379) }
            .apply { start() }

        val TOKENS: TestTokenAuthority = TestTokenAuthority()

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
            registry.add("aibo.security.jwk-set-uri") { TOKENS.jwkSetUri }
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
