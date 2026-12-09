package com.sleekydz86.aibackoffice.operation.presentation

import com.sleekydz86.aibackoffice.common.ErrorResponse
import com.sleekydz86.aibackoffice.framework.security.core.SecurityFrameworkUtils
import com.sleekydz86.aibackoffice.framework.web.core.list.ListQuery
import com.sleekydz86.aibackoffice.framework.web.core.list.ListResponses
import com.sleekydz86.aibackoffice.framework.web.core.list.toPageable
import com.sleekydz86.aibackoffice.operation.application.NoticeCommand
import com.sleekydz86.aibackoffice.operation.application.NoticeService
import com.sleekydz86.aibackoffice.operation.application.NoticeView
import com.sleekydz86.aibackoffice.operation.application.PublicNoticeView
import com.sleekydz86.aibackoffice.operation.domain.NoticeAudience
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.data.domain.Sort
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@Tag(
    name = "공지사항",
    description = "관리자가 공지를 쓰고 고치고 지웁니다. 로그인한 사람은 누구나 목록과 본문을 봅니다. " +
        "공지마다 백오피스에만 보일지 BACKOFFICE, content-meta 화면까지 보일지 ALL 을 고릅니다. 쓰기, 고치기, 지우기는 policy:write 권한이 있어야 하고 감사 기록을 남깁니다.",
)
@RestController
@RequestMapping("/api/operation/notices")
class NoticeController(private val noticeService: NoticeService) {

    @Operation(summary = "공지 목록", description = "지우지 않은 공지를 고정한 공지 먼저, 그다음 최근에 쓴 순서로 돌려줍니다. 로그인만 하면 부를 수 있습니다.")
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "공지 목록을 돌려줍니다. 전체 개수는 X-Total-Count 머리글에 들어 있습니다."),
        ApiResponse(responseCode = "401", description = "UNAUTHORIZED 액세스 토큰이 없거나 올바르지 않으면 납니다.", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
    )
    @GetMapping
    fun notices(
        @Parameter(description = "보이는 곳으로 거릅니다. BACKOFFICE 나 ALL 이며 비우면 모두 봅니다.", example = "ALL")
        @RequestParam(required = false) audience: NoticeAudience?,
        @Parameter(description = "제목이나 본문에서 찾을 글자입니다. 앞뒤 공백을 지우고 앞 100자까지만 씁니다.", example = "점검")
        @RequestParam(required = false) q: String?,
        @Parameter(hidden = true) query: ListQuery,
    ): ResponseEntity<List<NoticeView>> {
        val page = noticeService.notices(audience, q, query.toPageable(SORTABLE, DEFAULT_SORT))
        return ListResponses.of(page.items, page.total)
    }

    @Operation(
        summary = "content-meta 화면용 공지",
        description = "보이는 곳이 ALL 인 공지를 고정한 공지 먼저, 최근 순서로 돌려줍니다. 로그인 없이 부를 수 있고 쓴 사람 정보는 빼고 보냅니다.",
    )
    @ApiResponses(ApiResponse(responseCode = "200", description = "공지 목록을 돌려줍니다."))
    @GetMapping("/public")
    fun publicNotices(
        @Parameter(description = "가져올 개수입니다. 1부터 20까지이며 기본값은 10입니다.", example = "10")
        @RequestParam(required = false, defaultValue = "10") limit: Int,
    ): List<PublicNoticeView> = noticeService.publicNotices(limit)

    @Operation(summary = "공지 한 건", description = "지우지 않은 공지 한 건을 돌려줍니다. 로그인만 하면 부를 수 있습니다.")
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "공지를 돌려줍니다."),
        ApiResponse(responseCode = "404", description = "NOT_FOUND 공지가 없거나 지웠으면 납니다.", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
    )
    @GetMapping("/{noticeId}")
    fun notice(@Parameter(description = "공지 번호입니다.", example = "1") @PathVariable noticeId: Long): NoticeView =
        noticeService.notice(noticeId)

    @Operation(summary = "공지 쓰기", description = "새 공지를 올립니다. 필요한 권한은 policy:write 입니다. 성공하면 notice.create 감사 기록을 남깁니다.")
    @ApiResponses(
        ApiResponse(responseCode = "201", description = "올린 공지를 돌려줍니다."),
        ApiResponse(responseCode = "400", description = "VALIDATION_FAILED 제목이나 본문이 비었거나 너무 길면 납니다.", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ApiResponse(responseCode = "403", description = "PERMISSION_DENIED policy:write 권한이 없으면 납니다.", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
    )
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@ss.hasPermission('policy:write')")
    fun create(@RequestBody command: NoticeCommand): NoticeView =
        noticeService.create(SecurityFrameworkUtils.loginUser(), command)

    @Operation(summary = "공지 고치기", description = "공지의 제목, 본문, 보이는 곳을 고칩니다. 보이는 곳을 비우면 그대로 둡니다. 필요한 권한은 policy:write 이고 바뀌기 전과 후를 notice.update 감사 기록에 남깁니다.")
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "고친 공지를 돌려줍니다."),
        ApiResponse(responseCode = "404", description = "NOT_FOUND 공지가 없거나 지웠으면 납니다.", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
    )
    @PutMapping("/{noticeId}")
    @PreAuthorize("@ss.hasPermission('policy:write')")
    fun update(
        @Parameter(description = "공지 번호입니다.", example = "1") @PathVariable noticeId: Long,
        @RequestBody command: NoticeCommand,
    ): NoticeView = noticeService.update(SecurityFrameworkUtils.loginUser(), noticeId, command)

    @Operation(
        summary = "공지 맨 위 고정",
        description = "공지를 목록 맨 위에 고정하거나 풉니다. 고정은 지우지 않은 공지 중 세 개까지입니다. 필요한 권한은 policy:write 이고 notice.pin 이나 notice.unpin 감사 기록을 남깁니다.",
    )
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "바뀐 공지를 돌려줍니다."),
        ApiResponse(responseCode = "409", description = "INVALID_STATE 이미 세 개를 고정했는데 더 고정하려 하면 납니다.", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
    )
    @PutMapping("/{noticeId}/pin")
    @PreAuthorize("@ss.hasPermission('policy:write')")
    fun pin(
        @Parameter(description = "공지 번호입니다.", example = "1") @PathVariable noticeId: Long,
        @Parameter(description = "true 면 고정하고 false 면 풉니다.", example = "true") @RequestParam pinned: Boolean,
    ): NoticeView = noticeService.pin(SecurityFrameworkUtils.loginUser(), noticeId, pinned)

    @Operation(summary = "공지 지우기", description = "공지를 목록에서 뺍니다. 기록은 남기고 지운 일시만 적습니다. 필요한 권한은 policy:write 이고 notice.delete 감사 기록을 남깁니다.")
    @ApiResponses(
        ApiResponse(responseCode = "204", description = "지웠습니다."),
        ApiResponse(responseCode = "404", description = "NOT_FOUND 공지가 없거나 이미 지웠으면 납니다.", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
    )
    @DeleteMapping("/{noticeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@ss.hasPermission('policy:write')")
    fun delete(@Parameter(description = "공지 번호입니다.", example = "1") @PathVariable noticeId: Long) {
        noticeService.delete(SecurityFrameworkUtils.loginUser(), noticeId)
    }

    companion object {
        private val SORTABLE = emptySet<String>()
        private val DEFAULT_SORT: Sort = Sort.by(Sort.Order.desc("pinned"), Sort.Order.desc("createdAt"), Sort.Order.desc("id"))
    }
}
