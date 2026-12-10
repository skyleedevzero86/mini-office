package com.sleekydz86.aibackoffice.mcp.presentation

import com.sleekydz86.aibackoffice.common.ErrorResponse
import com.sleekydz86.aibackoffice.framework.security.core.SecurityFrameworkUtils
import com.sleekydz86.aibackoffice.mcp.application.ToolVisibilityService
import com.sleekydz86.aibackoffice.mcp.application.VisibleTool
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@Tag(
    name = "에이전트 툴 목록",
    description = "툴 서버가 가진 툴 가운데 로그인한 사용자에게 보이는 툴을 알려 줍니다. 에이전트가 받는 툴 목록과 같은 규칙으로 걸러 내므로, 화면에서 어떤 툴을 쓸 수 있는지 미리 보여 줄 때 씁니다.",
)
@RestController
@RequestMapping("/api/mcp")
class McpToolController(private val visibility: ToolVisibilityService) {

    @Operation(
        summary = "내게 보이는 툴 목록 조회",
        description = "로그인한 사용자가 쓸 수 있는 툴을 툴 이름 순서로 돌려줍니다. 툴 정책은 governance 서비스에서 읽고 Redis 에 잠시 담아 둡니다. " +
            "툴 정책이 없는 툴, 정책에서 꺼진 툴, 정책이 요구하는 권한이 없는 툴은 빠집니다. 승인과 반려 툴은 사람만 화면에서 할 수 있어 언제나 빠집니다. " +
            "필요 권한이 approval:read:self 인 툴은 실제 권한 코드가 아니어서 누구에게나 보입니다. 위험도가 WRITE_HIGH 인 툴은 needsApproval 이 true 이고, 부르면 바로 실행되지 않고 승인 요청이 만들어집니다. " +
            "로그인이 필요하고 사람 사용자 토큰이어야 합니다. 따로 필요한 권한은 없습니다. 목록 조회만 하므로 감사 기록은 남기지 않습니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "보이는 툴 목록을 돌려줍니다. 쓸 수 있는 툴이 없으면 빈 목록입니다."),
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
                description = "UPSTREAM_FAILED Redis 에 담아 둔 정책이 없고 governance 서비스에서도 툴 정책을 읽지 못하면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "503",
                description = "SERVICE_NOT_CONFIGURED governance 서비스 주소 설정 aibo.mcp.governance-url 이 비어 있으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "500",
                description = "INTERNAL_ERROR 예상하지 못한 오류가 나면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @GetMapping("/tools/visible")
    fun visibleTools(): List<VisibleTool> = visibility.visible(SecurityFrameworkUtils.loginUser())
}
