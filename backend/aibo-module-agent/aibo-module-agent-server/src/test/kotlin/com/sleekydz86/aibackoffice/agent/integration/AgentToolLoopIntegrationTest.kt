package com.sleekydz86.aibackoffice.agent.integration

import com.sleekydz86.aibackoffice.agent.application.AgentLimits
import com.sleekydz86.aibackoffice.agent.application.AgentLoop
import com.sleekydz86.aibackoffice.agent.application.AgentToolSpec
import com.sleekydz86.aibackoffice.agent.application.ConversationService
import com.sleekydz86.aibackoffice.agent.application.ConversationStore
import com.sleekydz86.aibackoffice.agent.application.LlmReply
import com.sleekydz86.aibackoffice.agent.application.LlmToolCall
import com.sleekydz86.aibackoffice.agent.application.LlmUsage
import com.sleekydz86.aibackoffice.agent.application.ToolGateway
import com.sleekydz86.aibackoffice.agent.support.AgentFixtures
import com.sleekydz86.aibackoffice.agent.support.AgentFixtures.FakeSession
import com.sleekydz86.aibackoffice.agent.support.AgentFixtures.RecordingSink
import com.sleekydz86.aibackoffice.agent.support.AgentFixtures.ScriptedLlm
import com.sleekydz86.aibackoffice.agent.support.AgentTestMapper
import com.sleekydz86.aibackoffice.common.TokenKeys
import com.sleekydz86.aibackoffice.framework.security.core.LoginUser
import com.sleekydz86.aibackoffice.framework.security.core.LoginUserJwtConverter
import com.sleekydz86.aibackoffice.framework.security.test.TestTokenAuthority
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.http.HttpHeaders
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.testcontainers.containers.GenericContainer
import org.testcontainers.mysql.MySQLContainer
import org.testcontainers.utility.DockerImageName
import tools.jackson.databind.json.JsonMapper

@Tag("integration")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AgentToolLoopIntegrationTest {

    @LocalServerPort
    private var port: Int = 0

    @Autowired
    private lateinit var jwtDecoder: JwtDecoder

    @MockitoBean
    private lateinit var toolGateway: ToolGateway

    @Autowired
    private lateinit var db: AgentTestMapper

    @Autowired
    private lateinit var redis: StringRedisTemplate

    @Autowired
    private lateinit var jsonMapper: JsonMapper

    @Autowired
    private lateinit var store: ConversationStore

    @Autowired
    private lateinit var conversations: ConversationService

    private val http: HttpClient = HttpClient.newHttpClient()

    private val specs = listOf(
        AgentToolSpec("issue_search", "이슈 찾기", "이슈를 찾는다", "{\"type\":\"object\"}"),
        AgentToolSpec("exposure_hide_content", "작품 숨기기", "작품을 숨긴다", "{\"type\":\"object\"}"),
    )

    @BeforeEach
    fun resetState() {
        db.deleteToolInvocations()
        db.deleteMessages()
        db.deleteConversations()
        val keys = redis.keys("aibo:*")
        if (keys.isNotEmpty()) redis.delete(keys)
    }

    private fun jwt(userId: String): Jwt =
        jwtDecoder.decode(TOKENS.user(userId, listOf("issue:read", "exposure:write"), listOf("TVN")).value)

    private fun post(token: String, path: String, body: Any): HttpResponse<String> {
        val request = HttpRequest.newBuilder(URI.create("http://localhost:$port$path"))
            .header(HttpHeaders.AUTHORIZATION, "Bearer $token")
            .header(HttpHeaders.CONTENT_TYPE, "application/json")
            .header(HttpHeaders.ACCEPT, "application/json, text/event-stream")
            .POST(HttpRequest.BodyPublishers.ofString(jsonMapper.writeValueAsString(body)))
            .build()
        return http.send(request, HttpResponse.BodyHandlers.ofString())
    }

    private fun get(token: String, path: String): HttpResponse<String> {
        val request = HttpRequest.newBuilder(URI.create("http://localhost:$port$path"))
            .header(HttpHeaders.AUTHORIZATION, "Bearer $token")
            .GET()
            .build()
        return http.send(request, HttpResponse.BodyHandlers.ofString())
    }

    private fun startConversation(token: String): String {
        val response = post(token, "/api/agent/conversations", mapOf("title" to "툴 반복"))
        assertEquals(200, response.statusCode(), response.body())
        return jsonMapper.readTree(response.body())["id"].asString()
    }

    private fun send(token: String, conversationId: String, content: String): String {
        val response = post(token, "/api/agent/conversations/$conversationId/messages", mapOf("content" to content))
        assertEquals(200, response.statusCode(), response.body())
        return response.body()
    }

    private fun events(sse: String): List<String> =
        sse.lines().filter { it.startsWith("event:") }.map { it.removePrefix("event:").trim() }

    private fun messageRows(conversationId: String): List<Map<String, Any?>> =
        db.selectMessageRows(conversationId)

    private fun invocationRows(conversationId: String): List<Map<String, Any?>> =
        db.selectInvocationRows(conversationId)

    @Test
    @DisplayName("모델이 툴을 부르면 결과를 받아 마지막 답을 만들고 메시지와 툴 호출이 DB에 남는다")
    fun toolCallThenFinalAnswer() {
        // given
        val user = jwt("31")
        val session = FakeSession(specs) { _, _ -> AgentFixtures.ok(message = "열린 이슈 2건") }
        whenever(toolGateway.open(any(), anyOrNull(), anyOrNull())).thenReturn(session)
        val conversationId = startConversation(user.tokenValue)

        // when
        val sse = send(user.tokenValue, conversationId, "/tool issue_search {\"status\":\"OPEN\"}")

        // then
        assertEquals(listOf("tool_call", "tool_result", "done"), events(sse).filter { it != "token" })
        assertEquals(listOf("issue_search" to "{\"status\":\"OPEN\"}"), session.calls)
        assertTrue(session.closed)
        val opened = argumentCaptor<LoginUser>()
        verify(toolGateway).open(opened.capture(), eq(conversationId), anyOrNull())
        assertEquals(user.tokenValue, opened.firstValue.rawToken)
        val messages = messageRows(conversationId)
        assertEquals(listOf("USER", "ASSISTANT", "ASSISTANT"), messages.map { it["role"] })
        assertEquals("issue_search 결과는 OK 입니다. 열린 이슈 2건", messages.last()["content"])
        assertEquals("fake", messages.last()["model"])
        val invocation = invocationRows(conversationId).single()
        assertEquals((messages[1]["id"] as Number).toLong(), (invocation["message_id"] as Number).toLong())
        assertEquals("issue_search", invocation["tool_name"])
        assertEquals("OK", invocation["status"])
        assertEquals("OPEN", jsonMapper.readTree(invocation["arguments"].toString())["status"].asString())
        assertNull(invocation["error_code"])
        val history = jsonMapper.readTree(get(user.tokenValue, "/api/agent/conversations/$conversationId/messages").body())
        assertEquals("issue_search", history[1]["toolInvocations"][0]["toolName"].asString())
    }

    @Test
    @DisplayName("툴 결과가 승인 대기면 사용자에게 approval_pending 을 보내고 승인 번호를 저장한다")
    fun pendingApprovalIsSurfacedAndStored() {
        // given
        val user = jwt("32")
        val session = FakeSession(specs) { _, _ -> AgentFixtures.pending(91) }
        whenever(toolGateway.open(any(), anyOrNull(), anyOrNull())).thenReturn(session)
        val conversationId = startConversation(user.tokenValue)

        // when
        val sse = send(user.tokenValue, conversationId, "/tool exposure_hide_content {\"contentId\":1,\"issueId\":3,\"reason\":\"권리 문제\"}")

        // then
        assertEquals(listOf("tool_call", "tool_result", "approval_pending", "done"), events(sse).filter { it != "token" })
        assertTrue(sse.contains("\"approvalId\":91"))
        val invocation = invocationRows(conversationId).single()
        assertEquals("exposure_hide_content", invocation["tool_name"])
        assertEquals("PENDING_APPROVAL", invocation["status"])
        assertEquals(91L, (invocation["approval_id"] as Number).toLong())
        assertEquals("PENDING_APPROVAL", invocation["error_code"])
        assertTrue(messageRows(conversationId).last()["content"].toString().contains("PENDING_APPROVAL"))
        val history = jsonMapper.readTree(get(user.tokenValue, "/api/agent/conversations/$conversationId/messages").body())
        val stored = history[1]["toolInvocations"][0]
        assertEquals("PENDING_APPROVAL", stored["status"].asString())
        assertEquals(91L, stored["approvalId"].asLong())
    }

    @Test
    @DisplayName("한 번에 열 개를 부르게 해도 여덟 개만 실행하고 여덟 줄만 저장한다")
    fun fakeModelRunsAtMostEight() {
        // given
        val user = jwt("33")
        val session = FakeSession(specs)
        whenever(toolGateway.open(any(), anyOrNull(), anyOrNull())).thenReturn(session)
        val conversationId = startConversation(user.tokenValue)
        val content = (1..10).joinToString("\n") { "/tool issue_search {\"q\":\"$it\"}" }

        // when
        val sse = send(user.tokenValue, conversationId, content)

        // then
        assertEquals(8, session.calls.size)
        assertEquals(8, events(sse).count { it == "tool_call" })
        assertTrue(sse.contains("\"toolCalls\":8"))
        val rows = invocationRows(conversationId)
        assertEquals(8, rows.size)
        assertTrue(rows.all { it["status"] == "OK" })
        assertEquals((1..8).map { it.toString() }, rows.map { jsonMapper.readTree(it["arguments"].toString())["q"].asString() })
    }

    @Test
    @DisplayName("모델이 계속 툴을 부르면 여덟 번째 뒤에 멈추고 멈춘 안내를 DB에 남긴다")
    fun loopStopsAtEightToolCalls() {
        // given
        val user = LoginUserJwtConverter.toLoginUser(jwt("34"))
        val conversation = conversations.create(user, "계속 찾기")
        val plan = conversations.prepareSend(user, conversation.id, "계속 찾아 줘")
        val session = FakeSession(specs)
        whenever(toolGateway.open(any(), anyOrNull(), anyOrNull())).thenReturn(session)
        var sequence = 0
        val llm = ScriptedLlm(
            listOf({ _, _ ->
                sequence++
                LlmReply("", listOf(LlmToolCall("call-$sequence", "issue_search", "{\"page\":$sequence}")), LlmUsage(10, 5, "scripted"))
            }),
        )
        val loop = AgentLoop(llm, toolGateway, store, jsonMapper, AgentLimits())
        val sink = RecordingSink()

        // when
        loop.run(user, plan.conversationId, plan.systemPrompt, "trace-34", sink)

        // then
        assertEquals(8, session.calls.size)
        assertEquals(9, llm.requests.size)
        assertEquals("done" to 8, sink.events.last())
        val rows = invocationRows(conversation.id)
        assertEquals(8, rows.size)
        assertEquals(8, rows.map { it["message_id"] }.distinct().size)
        val trace = db.selectDistinctTraceIds()
        assertEquals(listOf("trace-34"), trace)
        val messages = messageRows(conversation.id)
        assertEquals(1 + 9 + 1, messages.size)
        assertEquals("USER", messages.first()["role"])
        assertEquals(AgentLoop.LIMIT_MESSAGE, messages.last()["content"])
        assertEquals("scripted", messages[1]["model"])
    }

    @Test
    @DisplayName("RS256 토큰은 대화를 열고 로그아웃으로 폐기한 토큰과 권한이 바뀐 옛 토큰은 401 이다")
    fun revokedAndOldTokensAreRejected() {
        // given
        val kept = TOKENS.user("35", listOf("issue:read"), listOf("TVN"))
        val revoked = TOKENS.user("36", listOf("issue:read"), listOf("TVN"))
        val old = TOKENS.user("37", listOf("issue:read"), listOf("TVN"))
        redis.opsForValue().set(TokenKeys.revokedToken(revoked.tokenId), "1")
        redis.opsForValue().increment(TokenKeys.permissionVersion("37"))

        // when
        val keptResponse = post(kept.value, "/api/agent/conversations", mapOf("title" to "토큰 확인"))
        val revokedResponse = post(revoked.value, "/api/agent/conversations", mapOf("title" to "토큰 확인"))
        val oldResponse = post(old.value, "/api/agent/conversations", mapOf("title" to "토큰 확인"))

        // then
        assertEquals(200, keptResponse.statusCode(), keptResponse.body())
        assertEquals(401, revokedResponse.statusCode())
        assertEquals(401, oldResponse.statusCode())
    }

    companion object {
        private val TOKENS = TestTokenAuthority()

        private val MYSQL = MySQLContainer("mysql:8.0.40")
            .withDatabaseName("agent_db")
            .withUsername("agent_app")
            .withPassword("agent_app")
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
            registry.add("aibo.agent.provider") { "fake" }
            registry.add("spring.ai.model.chat") { "fake" }
            registry.add("spring.application.name") { "aibo-agent" }
            registry.add("spring.ai.anthropic.api-key") { "test-key" }
            registry.add("spring.ai.openai.api-key") { "test-key" }
        }
    }
}
