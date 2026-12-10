package com.sleekydz86.aibackoffice.auth.presentation

import com.sleekydz86.aibackoffice.auth.application.AuthService
import com.sleekydz86.aibackoffice.auth.application.RoleView
import com.sleekydz86.aibackoffice.auth.application.TokenResponse
import com.sleekydz86.aibackoffice.auth.application.UserAdminService
import com.sleekydz86.aibackoffice.auth.application.UserView
import com.sleekydz86.aibackoffice.common.ErrorResponse
import com.sleekydz86.aibackoffice.framework.security.core.SecurityFrameworkUtils
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.ArraySchema
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.security.SecurityRequirements
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@Schema(description = "로그인 요청입니다. 이메일과 비밀번호를 보냅니다.")
data class LoginRequest(
    @field:Schema(
        description = "가입한 이메일입니다. 앞뒤 공백을 지우고 소문자로 바꿔 비교합니다. 비어 있으면 BAD_CREDENTIALS 로 거절합니다.",
        example = "admin@demo.local",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val email: String?,
    @field:Schema(
        description = "비밀번호입니다. 비어 있으면 BAD_CREDENTIALS 로 거절합니다.",
        example = "********",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val password: String?,
)

@Schema(description = "리프레시 토큰을 담는 요청입니다. 토큰 재발급과 로그아웃에 씁니다.")
data class RefreshRequest(
    @field:Schema(
        description = "로그인이나 재발급 때 받은 리프레시 토큰입니다. 재발급 주소에서는 비어 있으면 UNAUTHORIZED 로 거절하고, 로그아웃 주소에서는 비워도 됩니다.",
        example = "********",
    )
    val refreshToken: String?,
)

@Schema(description = "사용자 역할을 통째로 바꾸는 요청입니다.")
data class RolesRequest(
    @field:ArraySchema(
        arraySchema = Schema(
            description = "새로 줄 역할 코드 목록입니다. 기존 역할은 모두 지우고 이 목록으로 바꿉니다. 빈 목록이거나 생략하면 역할이 모두 빠집니다. 같은 코드가 여러 번 오면 하나로 셉니다. 없는 코드가 섞이면 VALIDATION_FAILED 로 거절합니다.",
            example = "[\"SCHEDULER\", \"APPROVER\"]",
        ),
        schema = Schema(
            description = "역할 코드입니다. VIEWER 조회, CONTENT_OPERATOR 콘텐츠 운영, SCHEDULER 편성, ISSUE_MANAGER 이슈 대응, APPROVER 승인, ADMIN 관리자 중 하나입니다.",
            allowableValues = ["VIEWER", "CONTENT_OPERATOR", "SCHEDULER", "ISSUE_MANAGER", "APPROVER", "ADMIN"],
            example = "SCHEDULER",
        ),
    )
    val roles: List<String> = emptyList(),
)

@Schema(description = "사용자의 담당 채널을 통째로 바꾸는 요청입니다.")
data class ChannelsRequest(
    @field:ArraySchema(
        arraySchema = Schema(
            description = "새로 줄 담당 채널 코드 목록입니다. 기존 담당 채널은 모두 지우고 이 목록으로 바꿉니다. 앞뒤 공백을 지우고 대문자로 바꾸며, 빈 값은 버리고 같은 값은 하나로 셉니다. 빈 목록이거나 생략하면 담당 채널이 모두 빠집니다. 서버는 채널 코드가 실제로 있는지 따로 확인하지 않습니다.",
            example = "[\"TVN\", \"OCN\"]",
        ),
        schema = Schema(description = "채널 코드입니다. 기본 데이터에는 TVN, OCN, JTBC, MNET 이 있습니다.", example = "TVN"),
    )
    val channels: List<String> = emptyList(),
)

@Tag(
    name = "로그인과 사용자 권한",
    description = "로그인, 토큰 재발급, 로그아웃, 내 정보 조회를 맡습니다. 관리자가 사용자 목록을 보고 역할과 담당 채널을 바꾸는 일도 여기서 합니다. 역할이나 담당 채널을 바꾸면 그 사용자의 기존 토큰은 더 쓸 수 없어 다시 로그인해야 합니다.",
)
@RestController
@RequestMapping("/api/auth")
class AuthController(
    private val authService: AuthService,
    private val userAdminService: UserAdminService,
) {

    @Operation(
        summary = "로그인",
        description = "이메일과 비밀번호로 로그인하고 액세스 토큰과 리프레시 토큰을 받습니다. 로그인 없이 부를 수 있습니다. " +
            "액세스 토큰은 기본 30분, 리프레시 토큰은 기본 7일 동안 쓸 수 있습니다. " +
            "같은 이메일로 비밀번호를 기본 다섯 번 틀리면 처음 틀린 때부터 기본 10분 동안 맞는 비밀번호를 넣어도 잠금 오류가 납니다. " +
            "로그인에 성공하면 틀린 횟수를 지웁니다. 계정 상태가 ACTIVE 가 아니면 비밀번호가 맞아도 로그인할 수 없습니다. " +
            "감사 기록은 남기지 않고 서버 로그만 남깁니다.",
    )
    @SecurityRequirements
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "로그인에 성공해 토큰과 사용자 정보를 돌려줍니다."),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED 요청 본문을 읽을 수 없을 때 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "401",
                description = "BAD_CREDENTIALS 이메일이나 비밀번호가 비었거나, 가입하지 않은 이메일이거나, 비밀번호가 틀리면 납니다. 없는 이메일과 틀린 비밀번호는 같은 오류로 돌려줍니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "423",
                description = "ACCOUNT_LOCKED 비밀번호를 여러 번 틀려 잠시 잠긴 경우에 납니다. 계정이 승인 대기 PENDING, 정지 SUSPENDED, 잠김 LOCKED, 탈퇴 WITHDRAWN 상태일 때도 상태에 맞는 안내 문구와 함께 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "500",
                description = "INTERNAL_ERROR 예상하지 못한 오류가 나면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @PostMapping("/login")
    fun login(@RequestBody request: LoginRequest): TokenResponse = authService.login(request.email, request.password)

    @Operation(
        summary = "토큰 재발급",
        description = "리프레시 토큰으로 새 액세스 토큰과 새 리프레시 토큰을 받습니다. 액세스 토큰이 끝났을 때 씁니다. 로그인 없이 부를 수 있습니다. " +
            "보낸 리프레시 토큰은 바로 폐기되므로 같은 토큰으로 두 번 재발급할 수 없습니다. " +
            "새 토큰에는 지금 시점의 역할, 권한, 담당 채널이 담깁니다. 계정 상태가 ACTIVE 가 아니면 재발급하지 않습니다.",
    )
    @SecurityRequirements
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "새 토큰과 사용자 정보를 돌려줍니다."),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED 요청 본문을 읽을 수 없을 때 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 리프레시 토큰이 비었거나, 없는 토큰이거나, 이미 폐기되었거나 기한이 지났으면 납니다. 사용자가 없거나 ACTIVE 상태가 아니어도 납니다. 이때는 다시 로그인해야 합니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "500",
                description = "INTERNAL_ERROR 예상하지 못한 오류가 나면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @PostMapping("/refresh")
    fun refresh(@RequestBody request: RefreshRequest): TokenResponse = authService.refresh(request.refreshToken)

    @Operation(
        summary = "로그아웃",
        description = "지금 쓰는 액세스 토큰을 폐기하고, 본문에 리프레시 토큰을 보내면 그 토큰도 폐기합니다. 로그인이 필요합니다. " +
            "본문은 생략할 수 있습니다. 보낸 리프레시 토큰이 다른 사용자 것이거나 없는 토큰이면 오류 없이 넘어갑니다. " +
            "폐기한 액세스 토큰은 액세스 토큰 유효 시간인 기본 30분 동안 폐기 목록에 남아 다시 쓸 수 없습니다. " +
            "성공하면 본문 없이 204 를 돌려줍니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "204", description = "로그아웃했습니다. 응답 본문은 없습니다."),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED 요청 본문을 읽을 수 없을 때 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나, 기한이 지났거나, 이미 폐기된 토큰이면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "500",
                description = "INTERNAL_ERROR 예상하지 못한 오류가 나면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @PostMapping("/logout")
    fun logout(@RequestBody(required = false) request: RefreshRequest?): ResponseEntity<Void> {
        authService.logout(SecurityFrameworkUtils.loginUser(), request?.refreshToken)
        return ResponseEntity.noContent().build()
    }

    @Operation(
        summary = "내 정보 조회",
        description = "로그인한 사용자 자신의 계정 정보와 역할, 권한, 담당 채널을 데이터베이스에서 다시 읽어 돌려줍니다. 로그인이 필요합니다. 따로 필요한 권한은 없습니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "내 계정 정보를 돌려줍니다."),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나, 기한이 지났거나, 폐기되었거나, 권한이 바뀌어 다시 로그인해야 하면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "NOT_FOUND 토큰의 사용자 번호로 사용자를 찾을 수 없으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "500",
                description = "INTERNAL_ERROR 예상하지 못한 오류가 나면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @GetMapping("/me")
    fun me(): UserView = authService.me(SecurityFrameworkUtils.loginUser())

    @Operation(
        summary = "역할 목록 조회",
        description = "모든 역할과 각 역할이 가진 권한 코드를 역할 번호 순서로 돌려줍니다. 역할 바꾸기 화면에서 고를 값을 보여 줄 때 씁니다. 로그인이 필요합니다. 따로 필요한 권한은 없습니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "역할 목록을 돌려줍니다."),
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
    @GetMapping("/roles")
    fun roles(): List<RoleView> = userAdminService.roles()

    @Operation(
        summary = "사용자 목록 조회",
        description = "가입한 모든 사용자를 사용자 번호 순서로 돌려줍니다. 승인 대기, 정지, 탈퇴한 사용자도 함께 나옵니다. 페이지 나눔은 없습니다. " +
            "필요한 권한은 policy:write 입니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "사용자 목록을 돌려줍니다."),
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
                responseCode = "500",
                description = "INTERNAL_ERROR 예상하지 못한 오류가 나면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @GetMapping("/users")
    @PreAuthorize("@ss.hasPermission('policy:write')")
    fun users(): List<UserView> = userAdminService.users()

    @Operation(
        summary = "사용자 역할 바꾸기",
        description = "한 사용자의 역할을 보낸 목록으로 통째로 바꿉니다. 필요한 권한은 policy:write 입니다. 계정 상태와 상관없이 바꿀 수 있고, 자기 계정도 바꿀 수 있습니다. " +
            "바꾸고 나면 그 사용자의 리프레시 토큰을 모두 폐기하고 권한 버전을 올립니다. 그래서 그 사용자가 이미 받은 액세스 토큰도 다음 요청부터 거절되어 다시 로그인해야 합니다. " +
            "감사 기록은 남기지 않고 서버 로그만 남깁니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "바뀐 사용자 정보를 돌려줍니다."),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED 없는 역할 코드가 섞였거나, 사용자 번호가 숫자가 아니거나, 요청 본문을 읽을 수 없으면 납니다.",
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
                responseCode = "500",
                description = "INTERNAL_ERROR 예상하지 못한 오류가 나면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @PutMapping("/users/{userId}/roles")
    @PreAuthorize("@ss.hasPermission('policy:write')")
    fun replaceRoles(
        @Parameter(description = "역할을 바꿀 사용자 번호입니다.", example = "3", required = true)
        @PathVariable userId: Long,
        @RequestBody request: RolesRequest,
    ): UserView =
        userAdminService.replaceRoles(userId, request.roles)

    @Operation(
        summary = "사용자 담당 채널 바꾸기",
        description = "한 사용자의 담당 채널을 보낸 목록으로 통째로 바꿉니다. 담당 채널은 편성 같은 작업에서 그 채널 대상만 다룰 수 있게 막는 데 씁니다. 필요한 권한은 policy:write 입니다. " +
            "바꾸고 나면 그 사용자의 리프레시 토큰을 모두 폐기하고 권한 버전을 올립니다. 그래서 그 사용자가 이미 받은 액세스 토큰도 다음 요청부터 거절되어 다시 로그인해야 합니다. " +
            "감사 기록은 남기지 않고 서버 로그만 남깁니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "바뀐 사용자 정보를 돌려줍니다."),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED 사용자 번호가 숫자가 아니거나 요청 본문을 읽을 수 없으면 납니다.",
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
                responseCode = "500",
                description = "INTERNAL_ERROR 예상하지 못한 오류가 나면 납니다. 채널 코드가 데이터베이스 길이 50자를 넘을 때도 이 오류가 날 수 있습니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @PutMapping("/users/{userId}/scopes")
    @PreAuthorize("@ss.hasPermission('policy:write')")
    fun replaceChannels(
        @Parameter(description = "담당 채널을 바꿀 사용자 번호입니다.", example = "2", required = true)
        @PathVariable userId: Long,
        @RequestBody request: ChannelsRequest,
    ): UserView =
        userAdminService.replaceChannels(userId, request.channels)
}
