package com.sleekydz86.contentmeta.operation.presentation;

import com.sleekydz86.contentmeta.global.config.OpenApiConfig;
import com.sleekydz86.contentmeta.global.error.ApiError;
import com.sleekydz86.contentmeta.global.web.PageResponse;
import com.sleekydz86.contentmeta.operation.application.OperatorTokenService;
import com.sleekydz86.contentmeta.operation.application.OperatorTokenService.IssueCommand;
import com.sleekydz86.contentmeta.operation.application.OperatorTokenService.IssuedToken;
import com.sleekydz86.contentmeta.operation.infrastructure.OperatorTokenRow;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "운영 토큰", description = "관리자가 운영 화면용 토큰을 사람마다 발급하고, 안 쓴 것, 쓰는 중인 것, 끝난 것을 나눠 보고, 폐기합니다. "
        + "이 주소들은 서버에 설정한 관리자 토큰으로만 부를 수 있고, 발급한 운영 토큰으로는 부를 수 없습니다. 토큰 원문은 저장하지 않으며 발급 응답에서 한 번만 보여 줍니다.")
@SecurityRequirement(name = OpenApiConfig.ADMIN_TOKEN_SCHEME)
@RestController
@RequestMapping(OperatorTokenController.PATH)
public class OperatorTokenController {

    public static final String PATH = "/api/admin/operator-tokens";

    private final OperatorTokenService service;

    public OperatorTokenController(OperatorTokenService service) {
        this.service = service;
    }

    @Operation(summary = "운영 토큰 목록", description = "발급한 운영 토큰을 최근 발급 순으로 봅니다. 상태 UNUSED 는 안 쓴 것, IN_USE 는 쓰는 중, ENDED 는 기간이 끝났거나 폐기한 것입니다. "
            + "검색어는 받는 사람, 발급 사유, 토큰 끝 네 글자, 발급한 관리자에서 찾습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "운영 토큰 목록을 돌려줍니다."),
            @ApiResponse(responseCode = "400", description = "C001 상태 값이 잘못되면 납니다.", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "401", description = "C401 관리자 토큰이 없거나 맞지 않으면 납니다.", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping
    public PageResponse<OperatorTokenRow> list(
            @Parameter(description = "상태입니다. UNUSED, IN_USE, ENDED, EXPIRED, REVOKED 중 하나이며 비우면 모두 봅니다.", example = "IN_USE")
            @RequestParam(required = false) String status,
            @Parameter(description = "검색어입니다. 앞뒤 공백을 빼고 100자까지 씁니다.", example = "김하나")
            @RequestParam(required = false) String q,
            @Parameter(description = "쪽 번호입니다. 0부터 셉니다.", example = "0")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "한 쪽 크기입니다. 1부터 100까지입니다.", example = "10")
            @RequestParam(defaultValue = "10") int size) {
        return service.list(status, q, page, size);
    }

    @Operation(summary = "운영 토큰 상태별 개수", description = "UNUSED, IN_USE, EXPIRED, REVOKED 상태별 토큰 개수를 돌려줍니다.")
    @GetMapping("/summary")
    public Map<String, Long> summary() {
        return service.summary();
    }

    @Operation(summary = "운영 토큰 발급", description = "받는 사람에게 줄 운영 토큰을 새로 만듭니다. 쓸 수 있는 날수는 1일부터 90일까지이고 비우면 30일입니다. "
            + "응답의 token 이 토큰 원문이며 다시 볼 수 없으니 받는 사람에게 바로 전달해야 합니다. 발급 기록은 작업 로그에 남습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "발급한 토큰과 원문을 돌려줍니다."),
            @ApiResponse(responseCode = "400", description = "C001 받는 사람이 비었으면 납니다.", content = @Content(schema = @Schema(implementation = ApiError.class))),
            @ApiResponse(responseCode = "409", description = "P001 프로시저가 날수가 범위를 벗어났다고 거절하면 납니다.", content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public IssuedToken issue(@RequestBody IssueCommand command) {
        return service.issue(command);
    }

    @Operation(summary = "운영 토큰 폐기", description = "아직 끝나지 않은 토큰을 바로 쓸 수 없게 합니다. 이미 폐기했거나 기간이 끝난 토큰이면 거절합니다. 폐기 기록은 작업 로그에 남습니다.")
    @PostMapping("/{tokenId}/revoke")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@Parameter(description = "폐기할 토큰 번호입니다.", example = "3") @PathVariable long tokenId) {
        service.revoke(tokenId);
    }
}
