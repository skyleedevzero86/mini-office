package com.sleekydz86.aibackoffice.agent.application

import com.sleekydz86.aibackoffice.agent.domain.Conversation
import com.sleekydz86.aibackoffice.agent.domain.MessageRole
import com.sleekydz86.aibackoffice.common.BusinessException
import com.sleekydz86.aibackoffice.common.ErrorCode
import com.sleekydz86.aibackoffice.common.Zones
import com.sleekydz86.aibackoffice.framework.security.core.LoginUser
import io.swagger.v3.oas.annotations.media.Schema
import java.time.Clock
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.util.UUID
import tools.jackson.databind.json.JsonMapper

@Schema(description = "대화 하나입니다.")
data class ConversationView(
    @field:Schema(description = "대화 번호입니다. 서버가 만든 UUID 입니다.", example = "3f2b8c1e-7a4d-4e1b-9c2a-5d6e7f8a9b0c")
    val id: String,
    @field:Schema(description = "대화 제목입니다. 만들 때 제목을 주지 않았으면 새 대화 입니다.", example = "유체이탈자 편성 확인")
    val title: String,
    @field:Schema(description = "대화를 만든 시각입니다. 서울 시간대 기준입니다.", example = "2026-12-02T15:00:00+09:00")
    val createdAt: OffsetDateTime,
)

@Schema(description = "에이전트가 답을 만들며 부른 툴 한 번의 기록입니다.")
data class ToolInvocationView(
    @field:Schema(description = "부른 툴 이름입니다.", example = "content_search_titles")
    val toolName: String,
    @field:Schema(
        description = "툴에 넘긴 인자 객체입니다. 저장된 값이 JSON 으로 읽히지 않으면 원래 문자열을 그대로 돌려줍니다.",
        example = "{\"query\": \"유체이탈자\"}",
        nullable = true,
    )
    val arguments: Any?,
    @field:Schema(
        description = "툴 호출 결과 상태입니다. OK 성공, DENIED 권한, 담당 채널, 툴 꺼짐, 승인 규칙 때문에 거절됨, PENDING_APPROVAL 승인 요청만 만들고 실행은 미룸, ERROR 그 밖의 실패입니다.",
        allowableValues = ["OK", "DENIED", "PENDING_APPROVAL", "ERROR"],
        example = "OK",
    )
    val status: String,
    @field:Schema(description = "승인 요청 번호입니다. 승인 요청이 만들어진 호출에만 있고 나머지는 null 입니다.", example = "42", nullable = true)
    val approvalId: Long?,
    @field:Schema(description = "툴 호출에 걸린 시간입니다. 단위는 밀리초입니다.", example = "184")
    val latencyMs: Int,
    @field:Schema(description = "실패했을 때의 결과 코드입니다. 성공이면 null 입니다.", example = "PERMISSION_DENIED", nullable = true)
    val errorCode: String?,
)

@Schema(description = "대화 안의 메시지 하나입니다.")
data class MessageView(
    @field:Schema(description = "메시지 번호입니다.", example = "128")
    val id: Long,
    @field:Schema(
        description = "누가 쓴 메시지인지입니다. USER 사용자가 보낸 메시지, ASSISTANT 에이전트 답, TOOL 툴 결과입니다. 지금 코드는 USER 와 ASSISTANT 만 저장합니다.",
        allowableValues = ["USER", "ASSISTANT", "TOOL"],
        example = "ASSISTANT",
    )
    val role: String,
    @field:Schema(description = "메시지 내용입니다. 에이전트가 툴만 부르고 글을 쓰지 않은 답이면 빈 문자열일 수 있습니다.", example = "유체이탈자 작품을 찾았습니다.")
    val content: String,
    @field:Schema(description = "답을 만든 모델 이름입니다. 사용자 메시지와 툴 호출 한도 안내 메시지는 null 입니다.", example = "fake", nullable = true)
    val model: String?,
    @field:Schema(description = "이 답을 만들 때 모델이 쓴 입력 토큰 수입니다. 사용자 메시지는 null 입니다.", example = "512", nullable = true)
    val inputTokens: Int?,
    @field:Schema(description = "이 답을 만들 때 모델이 쓴 출력 토큰 수입니다. 사용자 메시지는 null 입니다.", example = "64", nullable = true)
    val outputTokens: Int?,
    @field:Schema(description = "메시지를 저장한 시각입니다. 서울 시간대 기준입니다.", example = "2026-12-02T15:01:10+09:00")
    val createdAt: OffsetDateTime,
    @field:Schema(description = "이 메시지에서 부른 툴 기록 목록입니다. 툴을 부르지 않았으면 빈 목록입니다.")
    val toolInvocations: List<ToolInvocationView>,
)

@Schema(description = "에이전트가 이 사용자로 부를 수 있는 툴 하나입니다.")
data class AgentToolView(
    @field:Schema(description = "툴 이름입니다.", example = "content_search_titles")
    val name: String,
    @field:Schema(description = "화면에 보일 툴 제목입니다. 툴 서버가 주지 않으면 null 입니다.", example = "작품 검색", nullable = true)
    val title: String?,
    @field:Schema(description = "툴이 하는 일 설명입니다.", example = "content-meta 신규 메타에서 작품을 제목으로 찾는다. 읽기 원천이 NEW 일 때만 열린다.")
    val description: String,
    @field:Schema(
        description = "툴 인자 모양을 적은 JSON Schema 객체입니다. JSON 으로 읽히지 않으면 원래 문자열을 그대로 돌려줍니다.",
        example = "{\"type\": \"object\", \"properties\": {\"query\": {\"type\": \"string\", \"description\": \"찾을 제목\", \"maxLength\": 200}}}",
        nullable = true,
    )
    val inputSchema: Any?,
)

data class SendPlan(val conversationId: String, val systemPrompt: String)

class ConversationService(
    private val store: ConversationStore,
    private val prompts: PromptStore,
    private val limiter: RequestLimiter,
    private val tools: ToolGateway,
    private val jsonMapper: JsonMapper,
    private val promptName: String,
    private val maxMessageChars: Int,
    private val clock: Clock = Zones.SEOUL_CLOCK,
) {

    fun create(user: LoginUser, title: String?): ConversationView {
        val prompt = prompts.active(promptName)
        val conversation = Conversation(
            id = UUID.randomUUID().toString(),
            userId = user.userId,
            title = Conversation.titleOf(title),
            promptTemplateId = prompt?.id,
            createdAt = LocalDateTime.now(clock),
        )
        store.insert(conversation)
        return view(conversation)
    }

    fun list(user: LoginUser): List<ConversationView> = store.listByUser(user.userId, MAX_CONVERSATIONS).map(::view)

    fun messages(user: LoginUser, conversationId: String): List<MessageView> {
        owned(user, conversationId)
        val messages = store.messages(conversationId)
        val invocations = store.invocations(messages.map { it.id }).groupBy { it.messageId }
        return messages.map { message ->
            MessageView(
                id = message.id,
                role = message.role.name,
                content = message.content,
                model = message.model,
                inputTokens = message.inputTokens,
                outputTokens = message.outputTokens,
                createdAt = offset(message.createdAt),
                toolInvocations = invocations[message.id].orEmpty().map { stored ->
                    ToolInvocationView(
                        toolName = stored.toolName,
                        arguments = stored.argumentsJson?.let(::readJson),
                        status = stored.status,
                        approvalId = stored.approvalId,
                        latencyMs = stored.latencyMs,
                        errorCode = stored.errorCode,
                    )
                },
            )
        }
    }

    fun prepareSend(user: LoginUser, conversationId: String, content: String?): SendPlan {
        val text = content?.trim().orEmpty()
        if (text.isEmpty()) throw BusinessException(ErrorCode.VALIDATION_FAILED, "보낼 내용을 입력하세요.")
        if (text.length > maxMessageChars) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED, "메시지는 ${maxMessageChars}자까지 보낼 수 있습니다.")
        }
        val conversation = owned(user, conversationId)
        limiter.acquire(user.userId)
        val prompt = conversation.promptTemplateId?.let(prompts::find) ?: prompts.active(promptName)
            ?: throw BusinessException(ErrorCode.SERVICE_NOT_CONFIGURED, "에이전트 기본 지시가 없습니다. prompt_templates를 확인하세요.")
        store.insertMessage(conversation.id, MessageRole.USER, text, null)
        return SendPlan(conversation.id, prompt.systemPrompt)
    }

    fun tools(user: LoginUser, traceId: String?): List<AgentToolView> = try {
        tools.open(user, null, traceId).use { session ->
            session.tools().map { AgentToolView(it.name, it.title, it.description, readJson(it.inputSchemaJson)) }
        }
    } catch (e: BusinessException) {
        throw e
    } catch (e: RuntimeException) {
        throw BusinessException(ErrorCode.UPSTREAM_FAILED, AgentLoop.TOOL_SERVER_FAILED)
    }

    private fun owned(user: LoginUser, conversationId: String): Conversation {
        val conversation = store.find(conversationId)
        if (conversation == null || !conversation.ownedBy(user.userId)) {
            throw BusinessException(ErrorCode.NOT_FOUND, "대화를 찾을 수 없습니다.")
        }
        return conversation
    }

    private fun readJson(json: String): Any? = try {
        jsonMapper.readTree(json)
    } catch (e: RuntimeException) {
        json
    }

    private fun view(conversation: Conversation) = ConversationView(conversation.id, conversation.title, offset(conversation.createdAt))

    private fun offset(value: LocalDateTime): OffsetDateTime = value.atZone(Zones.SEOUL).toOffsetDateTime()

    companion object {
        const val MAX_CONVERSATIONS = 100
    }
}
