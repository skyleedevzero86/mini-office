package com.sleekydz86.aibackoffice.mcp.support

import com.sleekydz86.aibackoffice.common.Headers
import com.sleekydz86.aibackoffice.common.TokenKeys
import com.sleekydz86.aibackoffice.framework.security.test.TestToken
import com.sleekydz86.aibackoffice.framework.security.test.TestTokenAuthority
import com.sleekydz86.aibackoffice.governance.api.ApprovalExecuteRequest
import com.sleekydz86.aibackoffice.governance.api.ApprovalResponse
import com.sleekydz86.aibackoffice.governance.api.GovernanceInternalApi
import com.sleekydz86.aibackoffice.governance.api.ToolPolicyResponse
import com.sleekydz86.aibackoffice.mcp.application.ApprovalGateway
import com.sleekydz86.aibackoffice.mcp.application.ApprovalRecheck
import com.sleekydz86.aibackoffice.mcp.infrastructure.client.DownstreamClients
import com.sleekydz86.aibackoffice.operation.api.OperationApi
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.OffsetDateTime
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.http.HttpHeaders
import org.springframework.http.ResponseEntity
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.testcontainers.containers.GenericContainer
import org.testcontainers.mysql.MySQLContainer
import org.testcontainers.utility.DockerImageName
import tools.jackson.databind.json.JsonMapper

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
abstract class McpIntegrationSupport {

    @LocalServerPort
    protected var port: Int = 0

    @MockitoBean
    protected lateinit var clients: DownstreamClients

    @MockitoBean
    protected lateinit var governance: GovernanceInternalApi

    @MockitoBean
    protected lateinit var approvals: ApprovalGateway

    @MockitoBean
    protected lateinit var recheck: ApprovalRecheck

    @Autowired
    protected lateinit var db: McpTestMapper

    @Autowired
    protected lateinit var redis: StringRedisTemplate

    @Autowired
    protected lateinit var jsonMapper: JsonMapper

    protected val operation: OperationApi = mock()

    private val http: HttpClient = HttpClient.newHttpClient()

    @BeforeEach
    fun resetState() {
        db.deleteAuditOutbox()
        db.deleteChangeRecords()
        val keys = redis.keys("aibo:*")
        if (keys.isNotEmpty()) redis.delete(keys)
        whenever(governance.toolPolicies()).thenReturn(POLICIES)
        whenever(clients.operation(any())).thenReturn(operation)
    }

    protected fun issuedUserToken(userId: String, perms: Collection<String>, scopes: Collection<String>, permissionVersion: Long = 0): TestToken =
        TOKENS.user(userId, perms, scopes, permissionVersion)

    protected fun userToken(userId: String, perms: Collection<String>, scopes: Collection<String>): String =
        issuedUserToken(userId, perms, scopes).value

    protected fun issuedServiceToken(onBehalfOf: String, perms: Collection<String>, scopes: Collection<String>): TestToken =
        TOKENS.service(onBehalfOf, perms, scopes, serviceId = "svc:governance")

    protected fun serviceToken(onBehalfOf: String, perms: Collection<String>, scopes: Collection<String>): String =
        issuedServiceToken(onBehalfOf, perms, scopes).value

    protected fun revoke(token: TestToken) {
        redis.opsForValue().set(TokenKeys.revokedToken(token.tokenId), "1")
    }

    protected fun bumpPermissionVersion(userId: String) {
        redis.opsForValue().increment(TokenKeys.permissionVersion(userId))
    }

    protected fun rpc(token: String?, method: String, params: Map<String, Any?>? = null): HttpResponse<String> {
        val body = buildMap<String, Any?> {
            put("jsonrpc", "2.0")
            put("id", 1)
            put("method", method)
            params?.let { put("params", it) }
        }
        val request = HttpRequest.newBuilder(URI.create("http://localhost:$port/mcp"))
            .header(HttpHeaders.CONTENT_TYPE, "application/json")
            .header(HttpHeaders.ACCEPT, "application/json, text/event-stream")
            .POST(HttpRequest.BodyPublishers.ofString(jsonMapper.writeValueAsString(body)))
        token?.let { request.header(HttpHeaders.AUTHORIZATION, "Bearer $it") }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString())
    }

    protected fun listTools(token: String): List<String> {
        val response = rpc(token, "tools/list")
        assertEquals(200, response.statusCode(), response.body())
        val result = read(response.body())["result"] as Map<*, *>
        return (result["tools"] as List<*>).map { (it as Map<*, *>)["name"].toString() }
    }

    protected fun callTool(token: String, name: String, arguments: Map<String, Any?>): Map<String, Any?> {
        val response = rpc(token, "tools/call", mapOf("name" to name, "arguments" to arguments))
        assertEquals(200, response.statusCode(), response.body())
        val result = read(response.body())["result"] as Map<*, *>
        val text = ((result["content"] as List<*>).first() as Map<*, *>)["text"].toString()
        return read(text)
    }

    protected fun execute(token: String, approvalId: Long, toolName: String, arguments: Map<String, Any?>): HttpResponse<String> {
        val body = ApprovalExecuteRequest(approvalId, toolName, arguments, "approval:$approvalId")
        val request = HttpRequest.newBuilder(URI.create("http://localhost:$port/internal/approvals/$approvalId/execute"))
            .header(HttpHeaders.CONTENT_TYPE, "application/json")
            .header(HttpHeaders.AUTHORIZATION, "Bearer $token")
            .POST(HttpRequest.BodyPublishers.ofString(jsonMapper.writeValueAsString(body)))
            .build()
        return http.send(request, HttpResponse.BodyHandlers.ofString())
    }

    protected fun executeResult(token: String, approvalId: Long, toolName: String, arguments: Map<String, Any?>): Map<String, Any?> {
        val response = execute(token, approvalId, toolName, arguments)
        assertEquals(200, response.statusCode(), response.body())
        return read(response.body())
    }

    protected fun auditPayloads(): List<Map<String, Any?>> =
        db.selectAuditPayloads().map { read(it) }

    @Suppress("UNCHECKED_CAST")
    protected fun read(json: String): Map<String, Any?> = jsonMapper.readValue(json, Map::class.java) as Map<String, Any?>

    protected fun slot(id: Long, channel: String, status: String = "DRAFT"): Map<String, Any?> = mapOf(
        "id" to id,
        "channelCode" to channel,
        "contentId" to 300,
        "contentRating" to "15",
        "status" to status,
        "startAt" to "2026-12-10T21:00:00+09:00",
        "endAt" to "2026-12-10T22:00:00+09:00",
        "version" to 1,
    )

    protected fun listed(vararg items: Map<String, Any?>): ResponseEntity<List<Map<String, Any?>>> =
        ResponseEntity.ok().header(Headers.TOTAL_COUNT, items.size.toString()).body(items.toList())

    protected fun pendingApproval(id: Long, toolName: String, channel: String?): ApprovalResponse = ApprovalResponse(
        id = id,
        toolName = toolName,
        arguments = emptyMap(),
        riskLevel = "WRITE_HIGH",
        requesterId = "7",
        requesterName = "사용자7",
        requesterType = "HUMAN",
        conversationId = null,
        reason = null,
        scopeChannel = channel,
        status = "PENDING",
        approverId = null,
        decisionComment = null,
        decidedAt = null,
        expiresAt = OffsetDateTime.now().plusDays(1),
        result = null,
        traceId = null,
        createdAt = OffsetDateTime.now(),
    )

    companion object {
        private val TOKENS = TestTokenAuthority()

        private val MYSQL = MySQLContainer("mysql:8.0.40")
            .withDatabaseName("mcp_db")
            .withUsername("mcp_app")
            .withPassword("mcp_app")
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
            registry.add("aibo.security.jwk-set-uri") { TOKENS.jwkSetUri }
            registry.add("aibo.audit.relay-enabled") { false }
            registry.add("spring.application.name") { "aibo-mcp" }
            registry.add("aibo.mcp.auth-url") { "http://localhost:1" }
            registry.add("aibo.mcp.governance-url") { "http://localhost:1" }
            registry.add("aibo.mcp.operation-url") { "http://localhost:1" }
            registry.add("aibo.mcp.content-meta-url") { "http://localhost:1" }
            registry.add("aibo.mcp.content-meta-admin-token") { "test-admin-token" }
            registry.add("aibo.mcp.client-secret") { "test-client-secret" }
        }

        private val UPDATED = OffsetDateTime.parse("2026-12-01T00:00:00+09:00")

        private fun policy(name: String, domain: String, risk: String, permission: String) =
            ToolPolicyResponse(name, domain, risk, permission, true, if (risk == "WRITE_HIGH") 1440 else 0, UPDATED)

        val POLICIES: List<ToolPolicyResponse> = listOf(
            policy("content_search_titles", "content", "READ", "content:read"),
            policy("content_get_title", "content", "READ", "content:read"),
            policy("content_find_by_external_id", "content", "READ", "content:read"),
            policy("content_search_tmdb_candidates", "content", "READ", "content:read"),
            policy("content_link_external_id", "content", "WRITE_HIGH", "content:write"),
            policy("content_update_localization", "content", "WRITE_HIGH", "content:write"),
            policy("content_draft_localization", "content", "WRITE_HIGH", "content:write"),
            policy("content_apply_tmdb", "content", "WRITE_LOW", "content:write"),
            policy("content_get_quality_report", "content", "READ", "content:read"),
            policy("content_get_migration_status", "content", "READ", "content:read"),
            policy("content_find_missing_episodes", "content", "READ", "content:read"),
            policy("content_add_missing_episodes", "content", "WRITE_HIGH", "content:write"),
            policy("content_compare_tmdb", "content", "READ", "content:read"),
            policy("content_get_co_stars", "content", "READ", "content:read"),
            policy("content_get_person_credits", "content", "READ", "content:read"),
            policy("content_find_duplicate_titles", "content", "READ", "content:read"),
            policy("schedule_list_slots", "schedule", "READ", "schedule:read"),
            policy("schedule_find_conflicts", "schedule", "READ", "schedule:read"),
            policy("schedule_create_draft", "schedule", "WRITE_LOW", "schedule:draft"),
            policy("schedule_create_urgent_draft", "schedule", "WRITE_HIGH", "schedule:draft"),
            policy("schedule_publish_slot", "schedule", "WRITE_HIGH", "schedule:publish"),
            policy("schedule_cancel_slot", "schedule", "WRITE_HIGH", "schedule:publish"),
            policy("issue_search", "issue", "READ", "issue:read"),
            policy("issue_get", "issue", "READ", "issue:read"),
            policy("issue_create", "issue", "WRITE_LOW", "issue:write"),
            policy("issue_assign", "issue", "WRITE_LOW", "issue:write"),
            policy("issue_add_comment", "issue", "WRITE_LOW", "issue:write"),
            policy("issue_resolve", "issue", "WRITE_LOW", "issue:write"),
            policy("exposure_hide_content", "issue", "WRITE_HIGH", "exposure:write"),
            policy("exposure_restore_content", "issue", "WRITE_HIGH", "exposure:write"),
            policy("approval_list_pending", "governance", "READ", "approval:read:self"),
            policy("approval_get", "governance", "READ", "approval:read:self"),
            policy("audit_search", "governance", "READ", "audit:read"),
            policy("automation_list_candidates", "governance", "READ", "audit:read"),
            policy("revert_change", "governance", "WRITE_HIGH", "approval:read:self"),
        )
    }
}
