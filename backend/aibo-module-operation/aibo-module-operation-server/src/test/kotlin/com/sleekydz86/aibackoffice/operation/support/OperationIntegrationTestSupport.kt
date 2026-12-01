package com.sleekydz86.aibackoffice.operation.support

import com.jayway.jsonpath.JsonPath
import com.sleekydz86.aibackoffice.common.Zones
import com.sleekydz86.aibackoffice.framework.audit.core.ServiceTokenProvider
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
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
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import org.testcontainers.mysql.MySQLContainer

@SpringBootTest
@Tag("integration")
abstract class OperationIntegrationTestSupport {

    @MockitoBean
    protected lateinit var jwtDecoder: JwtDecoder

    @MockitoBean
    protected lateinit var serviceTokenProvider: ServiceTokenProvider

    @Autowired
    protected lateinit var context: WebApplicationContext

    @Autowired
    protected lateinit var db: OperationTestMapper

    protected lateinit var mockMvc: MockMvc

    @BeforeEach
    fun setUpMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply<DefaultMockMvcBuilder>(springSecurity()).build()
    }

    protected fun bearer(
        userId: String,
        perms: Collection<String>,
        scopes: Collection<String>,
        service: Boolean = false,
        onBehalfOf: String? = null,
    ): String {
        val value = "token-${UUID.randomUUID()}"
        val now = Instant.now()
        val builder = Jwt.withTokenValue(value)
            .header("alg", "RS256")
            .subject(userId)
            .issuer("aibo-auth")
            .issuedAt(now)
            .expiresAt(now.plusSeconds(3600))
            .claim("name", "테스트 사용자 $userId")
            .claim("perms", perms.toList())
            .claim("scopes", scopes.toList())
            .claim("roles", emptyList<String>())
            .claim("typ", if (service) "service" else "user")
        onBehalfOf?.let { builder.claim("on_behalf_of", it) }
        whenever(jwtDecoder.decode(value)).thenReturn(builder.build())
        return "Bearer $value"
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

        val GOVERNANCE: GovernanceStub = GovernanceStub().apply { start() }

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
            registry.add("aibo.audit.governance-url") { GOVERNANCE.baseUrl }
            registry.add("aibo.audit.auth-url") { "http://127.0.0.1:1" }
            registry.add("aibo.audit.client-secret") { "" }
            registry.add("aibo.file.bucket") { "" }
        }
    }
}
