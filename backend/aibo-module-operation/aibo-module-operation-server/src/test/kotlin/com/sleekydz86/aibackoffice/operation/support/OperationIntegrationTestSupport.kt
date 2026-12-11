package com.sleekydz86.aibackoffice.operation.support

import com.jayway.jsonpath.JsonPath
import com.sleekydz86.aibackoffice.common.Zones
import com.sleekydz86.aibackoffice.common.TokenKeys
import com.sleekydz86.aibackoffice.framework.audit.core.ServiceTokenProvider
import com.sleekydz86.aibackoffice.framework.security.test.TestTokenAuthority
import com.sleekydz86.aibackoffice.framework.security.test.TestToken
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicLong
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
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import org.testcontainers.containers.GenericContainer
import org.testcontainers.mysql.MySQLContainer
import org.testcontainers.utility.DockerImageName

@SpringBootTest
@Tag("integration")
abstract class OperationIntegrationTestSupport {

    @MockitoBean
    protected lateinit var serviceTokenProvider: ServiceTokenProvider

    @Autowired
    protected lateinit var context: WebApplicationContext

    @Autowired
    protected lateinit var db: OperationTestMapper

    @Autowired
    protected lateinit var redis: StringRedisTemplate

    protected lateinit var mockMvc: MockMvc

    @BeforeEach
    fun setUpMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply<DefaultMockMvcBuilder>(springSecurity()).build()
    }

    protected fun token(
        userId: String,
        perms: Collection<String>,
        scopes: Collection<String>,
        service: Boolean = false,
        onBehalfOf: String? = null,
        permissionVersion: Long = 0,
    ): TestToken = if (service) {
        TOKENS.service(onBehalfOf, perms, scopes, serviceId = userId)
    } else {
        TOKENS.user(userId, perms, scopes, permissionVersion)
    }

    protected fun bearer(
        userId: String,
        perms: Collection<String>,
        scopes: Collection<String>,
        service: Boolean = false,
        onBehalfOf: String? = null,
    ): String = token(userId, perms, scopes, service, onBehalfOf).bearer

    protected fun revoke(token: TestToken) {
        redis.opsForValue().set(TokenKeys.revokedToken(token.tokenId), "1")
    }

    protected fun bumpPermissionVersion(userId: String) {
        redis.opsForValue().increment(TokenKeys.permissionVersion(userId))
    }

    protected fun serviceBearer(perms: Collection<String>, scopes: Collection<String>, onBehalfOf: String = "7"): String =
        bearer("svc:mcp", perms, scopes, service = true, onBehalfOf = onBehalfOf)

    protected fun idOf(result: MvcResult): Long =
        JsonPath.read<Number>(result.response.getContentAsString(Charsets.UTF_8), "$.id").toLong()

    protected fun draftJson(channelCode: String, contentId: Long, rating: String?, startAt: LocalDateTime, endAt: LocalDateTime): String {
        val ratingValue = rating?.let { "\"$it\"" } ?: "null"
        return """
            {"channelCode":"$channelCode","contentId":$contentId,"contentRating":$ratingValue,
             "startAt":"${iso(startAt)}","endAt":"${iso(endAt)}"}
        """.trimIndent()
    }

    protected fun iso(value: LocalDateTime): String = value.atZone(Zones.SEOUL).format(ISO_OFFSET)

    protected fun nextDay(): LocalDate = LocalDate.now(Zones.SEOUL).plusDays(DAY_OFFSET + DAYS.incrementAndGet())

    protected fun nextContentId(): Long = CONTENT_IDS.incrementAndGet()

    companion object {
        private val ISO_OFFSET: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX")
        private const val DAY_OFFSET = 400L
        private val DAYS = AtomicLong()
        private val CONTENT_IDS = AtomicLong(700_000)

        val MYSQL: MySQLContainer = MySQLContainer("mysql:8.0.40")
            .withDatabaseName("operation_db")
            .withUsername("operation_app")
            .withPassword("operation_app")
            .withCommand("--character-set-server=utf8mb4", "--collation-server=utf8mb4_0900_ai_ci")
            .apply { start() }

        val REDIS: GenericContainer<Nothing> = GenericContainer<Nothing>(DockerImageName.parse("redis:7.4-alpine"))
            .apply { withExposedPorts(6379) }
            .apply { start() }

        val TOKENS: TestTokenAuthority = TestTokenAuthority()

        val GOVERNANCE: GovernanceStub = GovernanceStub().apply { start() }

        val AUTH: AuthStub = AuthStub().apply { start() }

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
            registry.add("aibo.audit.governance-url") { GOVERNANCE.baseUrl }
            registry.add("aibo.audit.auth-url") { AUTH.baseUrl }
            registry.add("aibo.audit.client-secret") { "" }
            registry.add("aibo.file.bucket") { "" }
            registry.add("spring.application.name") { "aibo-operation" }
        }
    }
}
