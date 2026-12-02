package com.sleekydz86.aibackoffice.auth.presentation

import com.sleekydz86.aibackoffice.auth.application.DirectoryEntry
import com.sleekydz86.aibackoffice.auth.application.MemberAction
import com.sleekydz86.aibackoffice.auth.application.MemberService
import com.sleekydz86.aibackoffice.auth.application.SignupCommand
import com.sleekydz86.aibackoffice.auth.application.SignupGuard
import com.sleekydz86.aibackoffice.auth.application.SignupView
import com.sleekydz86.aibackoffice.auth.application.TeamView
import com.sleekydz86.aibackoffice.auth.application.UserView
import com.sleekydz86.aibackoffice.common.ErrorResponse
import com.sleekydz86.aibackoffice.framework.security.core.SecurityFrameworkUtils
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.security.SecurityRequirements
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@Schema(description = "스스로 탈퇴할 때 본인 확인을 위해 비밀번호를 보내는 요청입니다.")
data class WithdrawRequest(
    @field:Schema(
        description = "지금 쓰는 비밀번호입니다. 비었거나 맞지 않으면 BAD_CREDENTIALS 로 거절합니다.",
        example = "********",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val password: String?,
)

@Tag(
    name = "회원 가입과 회원 관리",
    description = "회원 가입 신청, 팀 목록, 사내 사용자 명부, 스스로 탈퇴를 맡습니다. 관리자가 가입 신청을 승인하고 계정을 정지, 다시 사용, 탈퇴 처리하는 일도 여기서 합니다. 가입 신청한 계정은 승인 대기 상태로 만들어지고 관리자가 승인해야 로그인할 수 있습니다.",
)
@RestController
@RequestMapping("/api/auth")
class MemberController(
    private val memberService: MemberService,
    private val signupGuard: SignupGuard,
) {

    @Operation(
        summary = "회원 가입 신청",
        description = "새 계정을 승인 대기 PENDING 상태로 만듭니다. 로그인 없이 부를 수 있습니다. 관리자가 승인하기 전까지는 로그인할 수 없습니다. " +
            "만들어진 계정에는 역할과 담당 채널이 없으므로 승인 뒤 관리자가 역할을 줘야 합니다. " +
            "이메일은 형식이 맞고 200자 이하여야 하며, 비밀번호는 8자 이상 72자 이하이고 글자와 숫자가 모두 들어가야 합니다. " +
            "이메일과 사원번호는 다른 계정과 겹칠 수 없습니다. 성공하면 201 을 돌려줍니다. 감사 기록은 남기지 않고 서버 로그만 남깁니다. " +
            "같은 접속 주소에서는 기본 1시간에 10번까지만 신청할 수 있고 gateway가 붙인 X-Forwarded-For 의 첫 주소를 접속 주소로 씁니다. " +
            "서비스 알림이 켜져 있으면 가입 신청이 들어왔다는 알림을 Discord로 보냅니다.",
    )
    @SecurityRequirements
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "201", description = "가입 신청을 받았습니다. 만든 계정의 번호, 이메일, 이름, 상태를 돌려줍니다."),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED 이메일 형식이 틀렸거나, 비밀번호 길이나 구성이 맞지 않거나, 이름, 사원번호, 연락처, 직급이 비었거나 너무 길거나, 연락처에 숫자와 하이픈 말고 다른 글자가 있거나, 팀을 고르지 않았거나 없는 팀이거나, 요청 본문을 읽을 수 없으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "409",
                description = "CONFLICT 이미 가입한 이메일이나 사원번호면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "429",
                description = "TOO_MANY_REQUESTS 같은 접속 주소에서 가입 신청 한도인 기본 1시간에 10번을 넘으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "500",
                description = "INTERNAL_ERROR 예상하지 못한 오류가 나면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    fun signup(@RequestBody command: SignupCommand, request: HttpServletRequest): SignupView {
        signupGuard.requireAllowed(SignupGuard.clientAddress(request.getHeader(FORWARDED_FOR), request.remoteAddr))
        return memberService.signup(command)
    }

    @Operation(
        summary = "팀 목록 조회",
        description = "가입 화면에서 고를 팀 목록을 팀 번호 순서로 돌려줍니다. 로그인 없이 부를 수 있습니다.",
    )
    @SecurityRequirements
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "팀 목록을 돌려줍니다."),
            ApiResponse(
                responseCode = "500",
                description = "INTERNAL_ERROR 예상하지 못한 오류가 나면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @GetMapping("/teams")
    fun teams(): List<TeamView> = memberService.teams()

    @Operation(
        summary = "사내 사용자 명부 조회",
        description = "사용 중인 ACTIVE 상태의 사용자만 이름 순서로 돌려줍니다. 담당자를 고르는 화면에서 씁니다. 이메일과 연락처는 담지 않습니다. 로그인이 필요합니다. 따로 필요한 권한은 없습니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "사용자 명부를 돌려줍니다."),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나 쓸 수 없는 토큰이면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "500",
                description = "INTERNAL_ERROR 예상하지 못한 오류가 나면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @GetMapping("/directory")
    fun directory(): List<DirectoryEntry> = memberService.directory()

    @Operation(
        summary = "스스로 탈퇴",
        description = "로그인한 사용자가 비밀번호를 확인한 뒤 자기 계정을 탈퇴 WITHDRAWN 상태로 바꿉니다. 로그인이 필요하고 본인 계정만 탈퇴할 수 있습니다. " +
            "탈퇴하면 역할과 담당 채널을 모두 지우고 탈퇴 일시를 남깁니다. 그 사용자의 리프레시 토큰을 모두 폐기하고 권한 버전을 올리며, 지금 쓰는 액세스 토큰도 폐기합니다. " +
            "탈퇴한 계정은 다시 로그인할 수 없습니다. 성공하면 본문 없이 204 를 돌려줍니다. 감사 기록은 남기지 않고 서버 로그만 남깁니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "204", description = "탈퇴했습니다. 응답 본문은 없습니다."),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED 요청 본문을 읽을 수 없을 때 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "401",
                description = "BAD_CREDENTIALS 비밀번호가 비었거나 맞지 않으면 납니다. UNAUTHORIZED 액세스 토큰이 없거나 쓸 수 없는 토큰이면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "NOT_FOUND 토큰의 사용자 번호로 사용자를 찾을 수 없으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "409",
                description = "INVALID_STATE 이미 탈퇴한 계정이면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "500",
                description = "INTERNAL_ERROR 예상하지 못한 오류가 나면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @PostMapping("/me/withdraw")
    fun withdrawSelf(@RequestBody request: WithdrawRequest): ResponseEntity<Void> {
        memberService.withdrawSelf(SecurityFrameworkUtils.loginUser(), request.password)
        return ResponseEntity.noContent().build()
    }

    @Operation(
        summary = "가입 신청 승인",
        description = "승인 대기 PENDING 상태인 계정을 사용 중 ACTIVE 상태로 바꾸고 승인 일시를 남깁니다. 필요한 권한은 policy:write 입니다. " +
            "승인만 하고 역할은 주지 않으므로 필요하면 역할 바꾸기 주소를 따로 불러야 합니다. 감사 기록은 남기지 않고 서버 로그만 남깁니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "승인한 사용자 정보를 돌려줍니다."),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED 사용자 번호가 숫자가 아니면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나 쓸 수 없는 토큰이면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "403",
                description = "PERMISSION_DENIED policy:write 권한이 없으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "NOT_FOUND 사용자를 찾을 수 없으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "409",
                description = "INVALID_STATE 승인 대기 상태가 아닌 계정이면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "500",
                description = "INTERNAL_ERROR 예상하지 못한 오류가 나면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @PostMapping("/users/{userId}/approve")
    @PreAuthorize("@ss.hasPermission('policy:write')")
    fun approve(
        @Parameter(description = "승인할 사용자 번호입니다.", example = "8", required = true)
        @PathVariable userId: Long,
    ): UserView = change(userId, MemberAction.APPROVE)

    @Operation(
        summary = "계정 정지",
        description = "사용 중 ACTIVE 이거나 잠김 LOCKED 상태인 계정을 정지 SUSPENDED 상태로 바꿉니다. 필요한 권한은 policy:write 입니다. 자기 계정은 정지할 수 없습니다. " +
            "정지하면 그 사용자의 리프레시 토큰을 모두 폐기하고 권한 버전을 올려, 이미 받은 액세스 토큰도 다음 요청부터 거절됩니다. 역할과 담당 채널은 그대로 둡니다. " +
            "감사 기록은 남기지 않고 서버 로그만 남깁니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "정지한 사용자 정보를 돌려줍니다."),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED 사용자 번호가 숫자가 아니면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나 쓸 수 없는 토큰이면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "403",
                description = "PERMISSION_DENIED policy:write 권한이 없으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "NOT_FOUND 사용자를 찾을 수 없으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "409",
                description = "INVALID_STATE 자기 계정을 정지하려 했거나, 계정이 ACTIVE 나 LOCKED 상태가 아니면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "500",
                description = "INTERNAL_ERROR 예상하지 못한 오류가 나면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @PostMapping("/users/{userId}/suspend")
    @PreAuthorize("@ss.hasPermission('policy:write')")
    fun suspend(
        @Parameter(description = "정지할 사용자 번호입니다.", example = "4", required = true)
        @PathVariable userId: Long,
    ): UserView = change(userId, MemberAction.SUSPEND)

    @Operation(
        summary = "계정 다시 사용",
        description = "정지 SUSPENDED 이거나 잠김 LOCKED 상태인 계정을 사용 중 ACTIVE 상태로 되돌립니다. 필요한 권한은 policy:write 입니다. 자기 계정에는 쓸 수 없습니다. " +
            "토큰은 따로 폐기하지 않으며, 되돌린 사용자는 다시 로그인해 새 토큰을 받으면 됩니다. 감사 기록은 남기지 않고 서버 로그만 남깁니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "다시 사용하게 된 사용자 정보를 돌려줍니다."),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED 사용자 번호가 숫자가 아니면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나 쓸 수 없는 토큰이면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "403",
                description = "PERMISSION_DENIED policy:write 권한이 없으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "NOT_FOUND 사용자를 찾을 수 없으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "409",
                description = "INVALID_STATE 자기 계정에 썼거나, 계정이 SUSPENDED 나 LOCKED 상태가 아니면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "500",
                description = "INTERNAL_ERROR 예상하지 못한 오류가 나면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @PostMapping("/users/{userId}/reactivate")
    @PreAuthorize("@ss.hasPermission('policy:write')")
    fun reactivate(
        @Parameter(description = "다시 사용하게 할 사용자 번호입니다.", example = "4", required = true)
        @PathVariable userId: Long,
    ): UserView = change(userId, MemberAction.REACTIVATE)

    @Operation(
        summary = "계정 탈퇴 처리",
        description = "관리자가 다른 사용자의 계정을 탈퇴 WITHDRAWN 상태로 바꿉니다. 이미 탈퇴한 계정이 아니면 어떤 상태에서도 할 수 있습니다. 필요한 권한은 policy:write 입니다. 자기 계정은 이 주소로 탈퇴 처리할 수 없습니다. " +
            "탈퇴하면 역할과 담당 채널을 모두 지우고 탈퇴 일시를 남깁니다. 그 사용자의 리프레시 토큰을 모두 폐기하고 권한 버전을 올려, 이미 받은 액세스 토큰도 다음 요청부터 거절됩니다. " +
            "되돌리는 주소는 없습니다. 감사 기록은 남기지 않고 서버 로그만 남깁니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "탈퇴 처리한 사용자 정보를 돌려줍니다."),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED 사용자 번호가 숫자가 아니면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나 쓸 수 없는 토큰이면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "403",
                description = "PERMISSION_DENIED policy:write 권한이 없으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "NOT_FOUND 사용자를 찾을 수 없으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "409",
                description = "INVALID_STATE 자기 계정을 탈퇴 처리하려 했거나 이미 탈퇴한 계정이면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "500",
                description = "INTERNAL_ERROR 예상하지 못한 오류가 나면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @PostMapping("/users/{userId}/withdraw")
    @PreAuthorize("@ss.hasPermission('policy:write')")
    fun withdraw(
        @Parameter(description = "탈퇴 처리할 사용자 번호입니다.", example = "7", required = true)
        @PathVariable userId: Long,
    ): UserView = change(userId, MemberAction.WITHDRAW)

    private fun change(userId: Long, action: MemberAction): UserView =
        memberService.change(SecurityFrameworkUtils.loginUser(), userId, action)

    companion object {
        private const val FORWARDED_FOR = "X-Forwarded-For"
    }
}
