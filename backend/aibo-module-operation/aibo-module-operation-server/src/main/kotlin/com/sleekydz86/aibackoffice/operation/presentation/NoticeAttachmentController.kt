package com.sleekydz86.aibackoffice.operation.presentation

import com.sleekydz86.aibackoffice.common.ErrorResponse
import com.sleekydz86.aibackoffice.framework.security.core.SecurityFrameworkUtils
import com.sleekydz86.aibackoffice.operation.application.AttachmentUpload
import com.sleekydz86.aibackoffice.operation.application.NoticeAttachmentService
import com.sleekydz86.aibackoffice.operation.application.NoticeAttachmentView
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile

@Tag(
    name = "공지 첨부",
    description = "공지에 파일을 올리고, 내려받을 임시 주소를 받고, 지웁니다. 파일은 파일 저장소에 두고 공지 하나에 10개까지 올립니다. " +
        "올리기와 지우기는 policy:write 권한이 있어야 하고 감사 기록을 남깁니다. 목록은 로그인한 사람 누구나 보고, content-meta 화면까지 보이는 공지의 첨부는 로그인 없이도 봅니다.",
)
@RestController
class NoticeAttachmentController(private val service: NoticeAttachmentService) {

    @Operation(summary = "공지 첨부 올리기", description = "공지에 파일 하나를 올립니다. 파일 크기와 종류는 이슈 첨부와 같은 기준으로 검사합니다. 필요한 권한은 policy:write 입니다.")
    @ApiResponses(
        ApiResponse(responseCode = "201", description = "올린 첨부를 돌려줍니다."),
        ApiResponse(responseCode = "400", description = "VALIDATION_FAILED 파일이 비었거나 너무 크거나 허용하지 않는 종류이거나 이미 10개를 올렸으면 납니다.", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ApiResponse(responseCode = "404", description = "NOT_FOUND 공지가 없거나 지웠으면 납니다.", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
    )
    @PostMapping("/api/operation/notices/{noticeId}/attachments", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@ss.hasPermission('policy:write')")
    fun upload(
        @Parameter(description = "공지 번호입니다.", example = "1") @PathVariable noticeId: Long,
        @Parameter(description = "올릴 파일입니다.", required = true) @RequestPart("file") file: MultipartFile,
    ): NoticeAttachmentView =
        service.upload(SecurityFrameworkUtils.loginUser(), noticeId, AttachmentUpload(file.originalFilename, file.contentType, file.size) { file.inputStream })

    @Operation(summary = "공지 첨부 목록", description = "공지에 올린 첨부를 올린 순서로 돌려줍니다. 첨부마다 바로 내려받을 수 있는 임시 주소를 함께 줍니다. 로그인만 하면 부를 수 있습니다.")
    @GetMapping("/api/operation/notices/{noticeId}/attachments")
    fun attachments(@Parameter(description = "공지 번호입니다.", example = "1") @PathVariable noticeId: Long): List<NoticeAttachmentView> =
        service.attachments(noticeId)

    @Operation(summary = "content-meta 화면용 공지 첨부", description = "content-meta 화면까지 보이는 공지의 첨부를 로그인 없이 돌려줍니다. 백오피스에만 보이는 공지면 NOT_FOUND 로 답합니다.")
    @GetMapping("/api/operation/notices/public/{noticeId}/attachments")
    fun publicAttachments(@Parameter(description = "공지 번호입니다.", example = "1") @PathVariable noticeId: Long): List<NoticeAttachmentView> =
        service.publicAttachments(noticeId)

    @Operation(summary = "공지 첨부 지우기", description = "첨부를 목록과 파일 저장소에서 지웁니다. 필요한 권한은 policy:write 입니다.")
    @DeleteMapping("/api/operation/notices/{noticeId}/attachments/{attachmentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@ss.hasPermission('policy:write')")
    fun delete(
        @Parameter(description = "공지 번호입니다.", example = "1") @PathVariable noticeId: Long,
        @Parameter(description = "첨부 번호입니다.", example = "3") @PathVariable attachmentId: Long,
    ) = service.delete(SecurityFrameworkUtils.loginUser(), noticeId, attachmentId)
}
