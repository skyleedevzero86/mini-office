package com.sleekydz86.aibackoffice.governance.presentation

import com.sleekydz86.aibackoffice.common.BusinessException
import com.sleekydz86.aibackoffice.common.ErrorCode
import com.sleekydz86.aibackoffice.common.ErrorResponse
import com.sleekydz86.aibackoffice.framework.security.core.SecurityFrameworkUtils
import com.sleekydz86.aibackoffice.framework.web.core.list.ListQuery
import com.sleekydz86.aibackoffice.framework.web.core.list.ListResponses
import com.sleekydz86.aibackoffice.governance.application.InboxService
import com.sleekydz86.aibackoffice.governance.application.MessageSendCommand
import com.sleekydz86.aibackoffice.governance.application.MessageView
import com.sleekydz86.aibackoffice.governance.application.NotificationView
import com.sleekydz86.aibackoffice.governance.application.UnreadCountView
import com.sleekydz86.aibackoffice.governance.domain.MessageBox
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.Parameters
import io.swagger.v3.oas.annotations.enums.ParameterIn
import io.swagger.v3.oas.annotations.headers.Header
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@Tag(
    name = "메시지와 알림",
    description = "직원끼리 주고받는 메시지와, 승인 요청과 이슈 처리에서 생기는 알림을 다룹니다. " +
        "알림은 감사 기록이 governance 에 들어올 때 서버가 만들고, 읽음 표시는 사람마다 따로 남습니다. " +
        "모든 주소는 사람 로그인 토큰으로만 쓸 수 있고 서비스 토큰으로 부르면 거절합니다.",
)
@RestController
@RequestMapping("/api/governance")
class InboxController(private val inboxService: InboxService) {

    @Operation(
        summary = "메시지 목록 조회",
        description = "내 받은 메시지함이나 보낸 메시지함을 최근 메시지부터 돌려줍니다. 로그인만 하면 부를 수 있고 따로 필요한 권한은 없습니다. 서비스 토큰으로는 부를 수 없습니다. " +
            "unread 를 true 로 주면 받은 메시지함에서 읽지 않은 메시지만 봅니다. 보낸 메시지함에서는 unread 값을 쓰지 않습니다. " +
            "정렬은 항상 보낸 시각의 최근 순서입니다. 전체 건수는 응답 머리글 x-total-count 에 담깁니다. 조회만 하므로 읽음 상태가 바뀌지 않습니다.",
    )
    @Parameters(
        Parameter(
            name = "_start",
            `in` = ParameterIn.QUERY,
            description = "몇 번째 건부터 줄지 정하는 시작 위치입니다. 0부터 셉니다. 기본값은 0 입니다.",
            example = "0",
            schema = Schema(type = "integer", defaultValue = "0", minimum = "0"),
        ),
        Parameter(
            name = "_end",
            `in` = ParameterIn.QUERY,
            description = "끝 위치입니다. 이 위치는 빼고 줍니다. 한 번에 1건부터 100건까지 주며 기본값은 20 입니다.",
            example = "20",
            schema = Schema(type = "integer", defaultValue = "20"),
        ),
    )
    @ApiResponses(
        ApiResponse(
            responseCode = "200",
            description = "메시지 목록을 돌려줍니다.",
            headers = [Header(name = "x-total-count", description = "조건에 맞는 전체 건수입니다.", schema = Schema(type = "integer"))],
        ),
        ApiResponse(
            responseCode = "400",
            description = "VALIDATION_FAILED box 가 inbox 나 sent 가 아니거나, unread 값 형식이 올바르지 않으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "401",
            description = "UNAUTHORIZED 액세스 토큰이 없거나 올바르지 않으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "403",
            description = "PERMISSION_DENIED 서비스 토큰으로 부르면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "502",
            description = "UPSTREAM_FAILED auth 서비스가 응답하지 않아 받는 사람을 확인하지 못하면 납니다. 메시지는 저장되지 않으니 잠시 뒤 다시 보내면 됩니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "503",
            description = "SERVICE_NOT_CONFIGURED governance가 auth에 받는 사람을 물을 때 쓰는 서비스 계정 설정이 비어 있으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
    )
    @GetMapping("/messages")
    fun messages(
        @Parameter(
            description = "볼 메시지함입니다. inbox 는 받은 메시지함, sent 는 보낸 메시지함입니다. 앞뒤 공백을 빼고 대소문자를 가리지 않습니다. 기본값은 inbox 입니다.",
            example = "inbox",
            schema = Schema(type = "string", allowableValues = ["inbox", "sent"], defaultValue = "inbox"),
        )
        @RequestParam(defaultValue = "inbox") box: String,
        @Parameter(description = "true 면 받은 메시지함에서 읽지 않은 메시지만 봅니다. 보낸 메시지함에서는 쓰지 않습니다. 기본값은 false 입니다.", example = "false")
        @RequestParam(defaultValue = "false") unread: Boolean,
        @Parameter(description = "이 글자가 본문이나 보낸 사람 이름에 들어간 메시지만 봅니다. 앞뒤 공백을 빼고 100자까지 쓰며 비우면 모두 봅니다.", example = "편성")
        @RequestParam(required = false) q: String?,
        @Parameter(hidden = true) query: ListQuery,
    ): ResponseEntity<List<MessageView>> {
        val page = inboxService.messages(SecurityFrameworkUtils.loginUser(), box(box), unread, query, q)
        return ListResponses.of(page.items, page.total)
    }

    @Operation(
        summary = "메시지 보내기",
        description = "다른 직원 한 명에게 메시지를 보냅니다. 로그인만 하면 부를 수 있고 따로 필요한 권한은 없습니다. 서비스 토큰으로는 보낼 수 없습니다. " +
            "자기 자신에게는 보낼 수 없고, 내용은 앞뒤 공백을 빼고 1자부터 2000자까지입니다. 보낸 사람 이름은 내 로그인 이름으로 남습니다. " +
            "보내기 전에 auth에 물어 받는 사람이 실제로 있고 사용 중인 계정인지 확인합니다. 승인 대기, 정지, 탈퇴 계정에게는 보낼 수 없습니다. 새 메시지는 읽지 않은 상태로 저장되고 감사 기록은 남지 않습니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "201", description = "보낸 메시지를 돌려줍니다."),
        ApiResponse(
            responseCode = "400",
            description = "VALIDATION_FAILED 받는 사람이 비었거나 0 이하이거나, 자기 자신이거나, 없는 사용자이거나, 승인 대기, 정지, 탈퇴 계정이거나, 내용이 비었거나 2000자를 넘거나, 본문을 읽을 수 없으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "401",
            description = "UNAUTHORIZED 액세스 토큰이 없거나 올바르지 않으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "403",
            description = "PERMISSION_DENIED 서비스 토큰으로 부르면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
    )
    @PostMapping("/messages")
    @ResponseStatus(HttpStatus.CREATED)
    fun send(@RequestBody command: MessageSendCommand): MessageView = inboxService.send(SecurityFrameworkUtils.loginUser(), command)

    @Operation(
        summary = "메시지 읽기",
        description = "메시지 한 건을 열어 봅니다. 로그인만 하면 부를 수 있고, 내가 받았거나 보낸 메시지만 볼 수 있습니다. 서비스 토큰으로는 부를 수 없습니다. " +
            "내가 받은 메시지를 처음 열면 읽은 시각을 남기고 읽음으로 바꿉니다. 이미 읽었거나 내가 보낸 메시지면 상태를 바꾸지 않고 그대로 돌려줍니다. 여러 번 불러도 결과가 같습니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "메시지를 돌려줍니다."),
        ApiResponse(
            responseCode = "400",
            description = "VALIDATION_FAILED 메시지 번호가 숫자가 아니면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "401",
            description = "UNAUTHORIZED 액세스 토큰이 없거나 올바르지 않으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "403",
            description = "PERMISSION_DENIED 서비스 토큰으로 부르면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "404",
            description = "NOT_FOUND 메시지가 없거나, 내가 받거나 보낸 메시지가 아니면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
    )
    @PostMapping("/messages/{messageId}/read")
    fun readMessage(
        @Parameter(description = "읽을 메시지 번호입니다.", example = "15", required = true)
        @PathVariable messageId: Long,
    ): MessageView = inboxService.readMessage(SecurityFrameworkUtils.loginUser(), messageId)

    @Operation(
        summary = "알림 목록 조회",
        description = "나에게 보이는 알림을 최근 알림부터 돌려줍니다. 로그인만 하면 부를 수 있고 따로 필요한 권한은 없습니다. 서비스 토큰으로는 부를 수 없습니다. " +
            "알림 종류와 받는 사람은 이렇습니다. APPROVAL_REQUEST 는 새 승인 요청이 올라오면 approval:decide 권한을 가진 사람에게 가며, 요청에 대상 채널이 있으면 그 채널을 맡은 사람에게만 가고 요청한 본인은 받지 않습니다. " +
            "APPROVAL_APPROVED, APPROVAL_REJECTED, APPROVAL_EXPIRED, APPROVAL_EXECUTED, APPROVAL_FAILED 는 승인, 반려, 만료, 실행 성공, 실행 실패를 요청한 사람에게 알립니다. 요청한 사람이 그 일을 직접 했으면 보내지 않습니다. " +
            "ISSUE_ASSIGNED 는 이슈가 만들어지거나 배정될 때 담당자에게, ISSUE_RESOLVED 는 이슈가 해결될 때 등록한 사람에게 갑니다. 이 둘도 본인이 한 일이면 보내지 않습니다. 거절된 기록으로는 알림을 만들지 않습니다. " +
            "unread 를 true 로 주면 읽지 않은 알림만 봅니다. 정렬은 항상 최근 순서입니다. 전체 건수는 응답 머리글 x-total-count 에 담깁니다.",
    )
    @Parameters(
        Parameter(
            name = "_start",
            `in` = ParameterIn.QUERY,
            description = "몇 번째 건부터 줄지 정하는 시작 위치입니다. 0부터 셉니다. 기본값은 0 입니다.",
            example = "0",
            schema = Schema(type = "integer", defaultValue = "0", minimum = "0"),
        ),
        Parameter(
            name = "_end",
            `in` = ParameterIn.QUERY,
            description = "끝 위치입니다. 이 위치는 빼고 줍니다. 한 번에 1건부터 100건까지 주며 기본값은 20 입니다.",
            example = "20",
            schema = Schema(type = "integer", defaultValue = "20"),
        ),
    )
    @ApiResponses(
        ApiResponse(
            responseCode = "200",
            description = "알림 목록을 돌려줍니다.",
            headers = [Header(name = "x-total-count", description = "조건에 맞는 전체 건수입니다.", schema = Schema(type = "integer"))],
        ),
        ApiResponse(
            responseCode = "400",
            description = "VALIDATION_FAILED unread 값 형식이 올바르지 않으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "401",
            description = "UNAUTHORIZED 액세스 토큰이 없거나 올바르지 않으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "403",
            description = "PERMISSION_DENIED 서비스 토큰으로 부르면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
    )
    @GetMapping("/notifications")
    fun notifications(
        @Parameter(description = "true 면 읽지 않은 알림만 봅니다. 기본값은 false 입니다.", example = "false")
        @RequestParam(defaultValue = "false") unread: Boolean,
        @Parameter(description = "이 글자가 제목에 들어간 알림만 봅니다. 앞뒤 공백을 빼고 100자까지 쓰며 비우면 모두 봅니다.", example = "승인")
        @RequestParam(required = false) q: String?,
        @Parameter(hidden = true) query: ListQuery,
    ): ResponseEntity<List<NotificationView>> {
        val page = inboxService.notifications(SecurityFrameworkUtils.loginUser(), unread, query, q)
        return ListResponses.of(page.items, page.total)
    }

    @Operation(
        summary = "알림 하나 읽음 표시",
        description = "나에게 보이는 알림 한 건을 읽음으로 표시합니다. 로그인만 하면 부를 수 있고, 서비스 토큰으로는 부를 수 없습니다. " +
            "여러 사람이 받는 알림이어도 내 읽음만 남고 다른 사람의 읽음 상태는 바뀌지 않습니다. 이미 읽은 알림이면 아무것도 바꾸지 않고 같은 성공 응답을 줍니다. 응답 본문은 없습니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "204", description = "읽음으로 표시했거나 이미 읽은 알림입니다. 본문은 없습니다."),
        ApiResponse(
            responseCode = "400",
            description = "VALIDATION_FAILED 알림 번호가 숫자가 아니면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "401",
            description = "UNAUTHORIZED 액세스 토큰이 없거나 올바르지 않으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "403",
            description = "PERMISSION_DENIED 서비스 토큰으로 부르면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "404",
            description = "NOT_FOUND 알림이 없거나 나에게 보이지 않는 알림이면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
    )
    @PostMapping("/notifications/{notificationId}/read")
    fun readNotification(
        @Parameter(description = "읽음으로 표시할 알림 번호입니다.", example = "120", required = true)
        @PathVariable notificationId: Long,
    ): ResponseEntity<Void> {
        inboxService.readNotification(SecurityFrameworkUtils.loginUser(), notificationId)
        return ResponseEntity.noContent().build()
    }

    @Operation(
        summary = "알림 모두 읽음 표시",
        description = "나에게 보이는 알림 가운데 아직 읽지 않은 것을 모두 읽음으로 표시합니다. 로그인만 하면 부를 수 있고, 서비스 토큰으로는 부를 수 없습니다. " +
            "다른 사람의 읽음 상태는 바뀌지 않습니다. 응답은 read 하나를 가진 객체이며, 이번에 새로 읽음으로 바뀐 알림 수가 들어 있습니다. 예를 들면 read 가 3 입니다. 읽을 알림이 없으면 0 입니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "이번에 읽음으로 바뀐 알림 수를 read 에 담아 돌려줍니다."),
        ApiResponse(
            responseCode = "401",
            description = "UNAUTHORIZED 액세스 토큰이 없거나 올바르지 않으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "403",
            description = "PERMISSION_DENIED 서비스 토큰으로 부르면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
    )
    @PostMapping("/notifications/read-all")
    fun readAll(): Map<String, Int> = mapOf("read" to inboxService.readAllNotifications(SecurityFrameworkUtils.loginUser()))

    @Operation(
        summary = "안 읽은 개수 조회",
        description = "받은 메시지함에서 읽지 않은 메시지 수와, 나에게 보이는 알림 가운데 읽지 않은 수, 그리고 둘을 더한 수를 돌려줍니다. 화면 위쪽 배지에 숫자를 띄울 때 씁니다. " +
            "로그인만 하면 부를 수 있고, 서비스 토큰으로는 부를 수 없습니다. 조회만 하므로 읽음 상태가 바뀌지 않습니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "읽지 않은 메시지와 알림 개수를 돌려줍니다."),
        ApiResponse(
            responseCode = "401",
            description = "UNAUTHORIZED 액세스 토큰이 없거나 올바르지 않으면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
        ApiResponse(
            responseCode = "403",
            description = "PERMISSION_DENIED 서비스 토큰으로 부르면 납니다.",
            content = [Content(schema = Schema(implementation = ErrorResponse::class))],
        ),
    )
    @GetMapping("/inbox/unread-count")
    fun unreadCount(): UnreadCountView = inboxService.unreadCount(SecurityFrameworkUtils.loginUser())

    private fun box(value: String): MessageBox = MessageBox.entries.firstOrNull { it.name.equals(value.trim(), ignoreCase = true) }
        ?: throw BusinessException(ErrorCode.VALIDATION_FAILED, "메시지함은 inbox 나 sent 중 하나여야 합니다.")
}
