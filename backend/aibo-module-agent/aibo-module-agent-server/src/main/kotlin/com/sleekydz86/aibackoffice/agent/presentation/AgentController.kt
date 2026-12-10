package com.sleekydz86.aibackoffice.agent.presentation

import com.sleekydz86.aibackoffice.agent.application.AgentAvailability
import com.sleekydz86.aibackoffice.agent.application.AgentAvailabilityView
import com.sleekydz86.aibackoffice.agent.application.AgentLoop
import com.sleekydz86.aibackoffice.agent.application.AgentToolView
import com.sleekydz86.aibackoffice.agent.application.ConversationService
import com.sleekydz86.aibackoffice.agent.application.ConversationView
import com.sleekydz86.aibackoffice.agent.application.MessageView
import com.sleekydz86.aibackoffice.agent.infrastructure.config.AgentProperties
import com.sleekydz86.aibackoffice.common.ErrorCode
import com.sleekydz86.aibackoffice.common.ErrorResponse
import com.sleekydz86.aibackoffice.framework.security.core.SecurityFrameworkUtils
import com.sleekydz86.aibackoffice.framework.web.core.trace.TraceIds
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.servlet.http.HttpServletResponse
import java.util.concurrent.ExecutorService
import org.slf4j.LoggerFactory
import org.springframework.http.MediaType
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import tools.jackson.databind.json.JsonMapper

@Schema(description = "새 대화를 만드는 요청입니다. 본문은 생략할 수 있습니다.")
data class CreateConversationRequest(
    @field:Schema(
        description = "대화 제목입니다. 앞뒤 공백을 지우고 200자를 넘으면 앞의 200자만 씁니다. 비었거나 생략하면 새 대화 라는 제목을 씁니다.",
        example = "유체이탈자 편성 확인",
        maxLength = 200,
        nullable = true,
    )
    val title: String? = null,
)

@Schema(description = "대화에 보낼 사용자 메시지입니다.")
data class SendMessageRequest(
    @field:Schema(
        description = "보낼 내용입니다. 앞뒤 공백을 지운 뒤 비어 있으면 거절하고, 기본 4000자를 넘으면 거절합니다.",
        example = "유체이탈자 작품 정보를 찾아 줘",
        maxLength = 4000,
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val content: String? = null,
)

@Tag(
    name = "운영 에이전트 대화",
    description = "사람이 말로 요청하면 에이전트가 툴 서버의 툴을 불러 일을 처리하는 대화를 맡습니다. 대화를 만들고, 지난 메시지를 보고, 메시지를 보내 답을 실시간으로 받습니다. " +
        "모든 주소는 사람 사용자 토큰으로만 부를 수 있고 서비스 토큰은 거절합니다. 툴은 그 사용자의 권한 안에서만 실행되고, 위험한 툴은 바로 실행되지 않고 승인 요청만 만들어집니다.",
)
@RestController
@RequestMapping("/api/agent")
class AgentController(
    private val conversations: ConversationService,
    private val loop: AgentLoop,
    private val executor: ExecutorService,
    private val jsonMapper: JsonMapper,
    private val properties: AgentProperties,
    private val availability: AgentAvailability,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Operation(
        summary = "AI 상담 상태 조회",
        description = "지금 AI 상담을 쓸 수 있는지 돌려줍니다. 채팅 화면은 열릴 때 이 주소를 불러, 닫혀 있으면 안내를 띄우고 입력창을 잠급니다. " +
            "닫히는 경우는 두 가지입니다. 환경변수 AIBO_AGENT_OPEN 이 false 로 스위치가 꺼져 있거나, AIBO_AGENT_SERVICEHOURS 에 적은 운영 시간 밖인 경우입니다. 운영 시간은 서울 시각 기준이고 비어 있으면 시간 제한이 없습니다. " +
            "로그인이 필요하고 따로 필요한 권한은 없습니다. 조회만 하므로 기록은 남기지 않습니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "지금 상태를 돌려줍니다."),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나 올바르지 않으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @GetMapping("/status")
    fun status(): AgentAvailabilityView = availability.status()

    @Operation(
        summary = "대화 만들기",
        description = "로그인한 사용자의 새 대화를 만듭니다. 대화 번호는 서버가 무작위 UUID 로 정합니다. 만들 때 쓰고 있는 기본 에이전트 지시 ops-agent 를 대화에 묶어 두어, 나중에 지시가 바뀌어도 이 대화는 처음 지시를 씁니다. " +
            "로그인이 필요하고 사람 사용자 토큰이어야 합니다. 따로 필요한 권한은 없습니다. 본문은 생략할 수 있습니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "만든 대화를 돌려줍니다."),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED 요청 본문을 읽을 수 없을 때 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나 쓸 수 없는 토큰이면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "403",
                description = "PERMISSION_DENIED 서비스 토큰으로 부르면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "500",
                description = "INTERNAL_ERROR 예상하지 못한 오류가 나면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @PostMapping("/conversations")
    fun create(@RequestBody(required = false) request: CreateConversationRequest?): ConversationView =
        conversations.create(SecurityFrameworkUtils.loginUser(), request?.title)

    @Operation(
        summary = "내 대화 목록 조회",
        description = "로그인한 사용자가 만든 대화만 돌려줍니다. 다른 사람의 대화는 보이지 않습니다. 최대 100개까지 돌려줍니다. " +
            "로그인이 필요하고 사람 사용자 토큰이어야 합니다. 따로 필요한 권한은 없습니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "대화 목록을 돌려줍니다."),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나 쓸 수 없는 토큰이면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "403",
                description = "PERMISSION_DENIED 서비스 토큰으로 부르면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "500",
                description = "INTERNAL_ERROR 예상하지 못한 오류가 나면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @GetMapping("/conversations")
    fun list(): List<ConversationView> = conversations.list(SecurityFrameworkUtils.loginUser())

    @Operation(
        summary = "대화 메시지 조회",
        description = "한 대화의 지난 메시지를 모두 돌려줍니다. 에이전트 답 메시지에는 그 답을 만들며 부른 툴 기록이 함께 붙습니다. " +
            "본인이 만든 대화만 볼 수 있고, 남의 대화는 없는 대화와 똑같이 NOT_FOUND 로 거절합니다. 로그인이 필요하고 사람 사용자 토큰이어야 합니다. 따로 필요한 권한은 없습니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "메시지 목록을 돌려줍니다."),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나 쓸 수 없는 토큰이면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "403",
                description = "PERMISSION_DENIED 서비스 토큰으로 부르면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "NOT_FOUND 대화가 없거나 본인 대화가 아니면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "500",
                description = "INTERNAL_ERROR 예상하지 못한 오류가 나면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @GetMapping("/conversations/{id}/messages")
    fun messages(
        @Parameter(description = "대화 번호입니다. 대화 만들기에서 받은 UUID 입니다.", example = "3f2b8c1e-7a4d-4e1b-9c2a-5d6e7f8a9b0c", required = true)
        @PathVariable id: String,
    ): List<MessageView> = conversations.messages(SecurityFrameworkUtils.loginUser(), id)

    @Operation(
        summary = "메시지 보내고 답 실시간으로 받기",
        description = "대화에 사용자 메시지를 보내고 에이전트의 답을 text/event-stream 형식의 실시간 이벤트로 받습니다. 본인이 만든 대화에만 보낼 수 있습니다. 로그인이 필요하고 사람 사용자 토큰이어야 합니다. 따로 필요한 권한은 없지만, 에이전트가 부르는 툴은 보낸 사람의 권한과 담당 채널 안에서만 실행됩니다. " +
            "보내기 전에 내용 길이, 대화 주인, 사용자별 요청 횟수를 확인하고, 통과하면 사용자 메시지를 먼저 저장한 뒤 흐름을 엽니다. 사용자별로 기본 1분에 20번까지 보낼 수 있습니다. 이 확인에서 걸리면 흐름을 열지 않고 아래 오류 응답을 돌려줍니다. " +
            "흐름이 열리면 응답 상태는 200 이고, 에이전트가 모델을 부르고 툴을 부르는 동안 이벤트가 차례로 옵니다. 각 이벤트의 data 는 한 줄짜리 JSON 문자열입니다. " +
            "이벤트 token 은 모델이 만든 답 글의 조각입니다. data 는 text 필드 하나이고, 순서대로 이어 붙이면 답 전체가 됩니다. 툴 호출 한도에 걸렸을 때 안내 문구도 token 으로 옵니다. " +
            "이벤트 tool_call 은 에이전트가 툴을 부르기 직전에 옵니다. data 는 callId 모델이 붙인 호출 번호, name 툴 이름, arguments 툴에 넘기는 인자 객체입니다. 인자가 JSON 으로 읽히지 않으면 arguments 는 원래 문자열입니다. " +
            "이벤트 tool_result 는 툴 실행이 끝나면 옵니다. data 는 callId, name, ok 성공 여부, code 결과 코드, message 결과 설명이고, 승인 요청이 만들어진 경우에만 approvalId 가 더 붙습니다. 성공이면 code 는 OK 이고, 실패면 PERMISSION_DENIED, SCOPE_DENIED, TOOL_DISABLED, NOT_FOUND, VALIDATION_FAILED, UPSTREAM_FAILED 같은 오류 코드가 옵니다. " +
            "이벤트 approval_pending 은 위험도가 WRITE_HIGH 인 툴을 불러 바로 실행되지 않고 승인 요청만 만들어졌을 때 tool_result 바로 뒤에 옵니다. data 는 approvalId 승인 요청 번호, toolName 툴 이름, reason 안내 문구입니다. 승인자가 승인 화면에서 승인해야 실제로 실행됩니다. " +
            "이벤트 done 은 답이 끝났을 때 한 번 옵니다. data 는 messageId 저장한 마지막 에이전트 메시지 번호, inputTokens 와 outputTokens 이번 요청에서 모델이 쓴 입력과 출력 토큰 수 합계, toolCalls 실제로 부른 툴 횟수입니다. " +
            "이벤트 error 는 처리 중 실패했을 때 옵니다. data 는 code 와 message 입니다. code 는 툴 서버에 연결하지 못했거나 툴 목록을 받지 못했거나 모델 호출이 두 번 실패하거나 시간이 지났을 때 UPSTREAM_FAILED, 예상하지 못한 오류일 때 INTERNAL_ERROR 입니다. " +
            "흐름은 done 이나 error 뒤에 닫힙니다. 한 요청에서 툴은 기본 여덟 번까지만 부르고, 넘으면 안내 문구를 token 으로 보낸 뒤 done 으로 끝냅니다. 흐름은 기본 5분이 지나면 끊깁니다. 사용자가 연결을 끊으면 남은 처리를 멈춥니다. " +
            "에이전트 답 메시지와 툴 호출 기록은 대화에 저장되어 대화 메시지 조회에서 다시 볼 수 있습니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(
                responseCode = "200",
                description = "실시간 이벤트 흐름을 엽니다. 이벤트 종류는 token, tool_call, tool_result, approval_pending, done, error 이고 각 data 모양은 위 설명과 같습니다.",
                content = [Content(mediaType = MediaType.TEXT_EVENT_STREAM_VALUE, schema = Schema(type = "string"))],
            ),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED 내용이 비었거나 기본 4000자를 넘거나 요청 본문을 읽을 수 없으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나 쓸 수 없는 토큰이면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "403",
                description = "PERMISSION_DENIED 서비스 토큰으로 부르면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "NOT_FOUND 대화가 없거나 본인 대화가 아니면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "429",
                description = "TOO_MANY_REQUESTS 사용자별 메시지 횟수 한도인 기본 1분에 20번을 넘거나, 쓰고 있는 AI 모델의 하루 토큰 한도를 다 쓰면 납니다. 하루 한도는 서울 날짜로 0시에 새로 셉니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "503",
                description = "SERVICE_NOT_CONFIGURED 대화에 묶인 에이전트 지시도, 쓰고 있는 기본 지시 ops-agent 도 prompt_templates 에 없으면 납니다. " +
                    "SERVICE_CLOSED AI 상담 스위치가 꺼져 있거나 운영 시간 밖이면 납니다. 이때는 AI 모델을 부르지 않아 비용이 들지 않고, message 에 운영 시간 안내가 들어 있습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "500",
                description = "INTERNAL_ERROR 흐름을 열기 전에 예상하지 못한 오류가 나면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @PostMapping("/conversations/{id}/messages", produces = [MediaType.TEXT_EVENT_STREAM_VALUE])
    fun send(
        @Parameter(description = "메시지를 보낼 대화 번호입니다. 대화 만들기에서 받은 UUID 입니다.", example = "3f2b8c1e-7a4d-4e1b-9c2a-5d6e7f8a9b0c", required = true)
        @PathVariable id: String,
        @RequestBody request: SendMessageRequest,
        @Parameter(hidden = true)
        response: HttpServletResponse,
    ): SseEmitter {
        val user = SecurityFrameworkUtils.loginUser()
        val traceId = TraceIds.current()
        val plan = conversations.prepareSend(user, id, request.content)
        response.setHeader("Cache-Control", "no-cache")
        response.setHeader("X-Accel-Buffering", "no")
        val emitter = SseEmitter(properties.streamTimeout.toMillis())
        val sink = SseAgentEventSink(emitter, jsonMapper)
        executor.execute {
            TraceIds.runWith(traceId) {
                try {
                    loop.run(user, plan.conversationId, plan.systemPrompt, traceId, sink)
                } catch (e: RuntimeException) {
                    log.error("에이전트 응답 중 오류가 났습니다. 대화 {}", plan.conversationId, e)
                    sink.error(ErrorCode.INTERNAL_ERROR.name, ErrorCode.INTERNAL_ERROR.defaultMessage)
                } finally {
                    sink.complete()
                }
            }
        }
        return emitter
    }

    @Operation(
        summary = "내가 쓸 수 있는 툴 목록 조회",
        description = "툴 서버에 로그인한 사용자 토큰으로 연결해, 그 사용자에게 보이는 툴 목록을 받아 돌려줍니다. 툴 정책에서 꺼진 툴과 필요한 권한이 없는 툴은 빠지고, 승인과 반려 툴은 언제나 빠집니다. " +
            "로그인이 필요하고 사람 사용자 토큰이어야 합니다. 따로 필요한 권한은 없습니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "툴 목록을 돌려줍니다."),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나 쓸 수 없는 토큰이면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "403",
                description = "PERMISSION_DENIED 서비스 토큰으로 부르면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "502",
                description = "UPSTREAM_FAILED 툴 서버에 연결하지 못했거나 툴 목록을 받지 못하면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "500",
                description = "INTERNAL_ERROR 예상하지 못한 오류가 나면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @GetMapping("/tools")
    fun tools(): List<AgentToolView> = conversations.tools(SecurityFrameworkUtils.loginUser(), TraceIds.current())
}
