package com.sleekydz86.aibackoffice.operation.presentation

import com.sleekydz86.aibackoffice.common.ErrorResponse
import com.sleekydz86.aibackoffice.common.Headers
import com.sleekydz86.aibackoffice.framework.security.core.SecurityFrameworkUtils
import com.sleekydz86.aibackoffice.operation.application.AttachmentService
import com.sleekydz86.aibackoffice.operation.application.AttachmentUpload
import com.sleekydz86.aibackoffice.operation.application.AttachmentView
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.MediaType
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile

@Tag(
    name = "이슈 첨부",
    description = "운영 이슈에 화면 캡처나 기록 파일 같은 첨부 파일을 올리고 목록을 봅니다. " +
        "파일 본문은 파일 저장소에 두고, 이 서비스에는 파일 이름과 종류와 크기만 남깁니다. " +
        "파일 저장소 설정이 없으면 두 주소 모두 SERVICE_NOT_CONFIGURED 로 거절합니다.",
)
@RestController
@RequestMapping("/api/operation/issues/{issueId}/attachments")
class AttachmentController(private val attachmentService: AttachmentService) {

    @Operation(
        summary = "이슈 첨부 올리기",
        description = "이슈에 파일 하나를 올립니다. 요청은 multipart/form-data 형식이고 파일 부분 이름은 file 입니다. " +
            "필요한 권한은 issue:write 입니다. 승인은 필요 없습니다. 이슈에 담당 채널이 적혀 있으면 그 채널을 맡은 사람만 할 수 있고, 채널이 없는 공통 이슈는 권한만 있으면 됩니다. " +
            "이슈 하나에 첨부는 20개까지 올릴 수 있습니다. 빈 파일은 올릴 수 없고, 파일 하나는 기본 설정으로 10메가바이트, 요청 전체는 11메가바이트를 넘을 수 없습니다. " +
            "올릴 수 있는 파일 종류는 기본 설정으로 image/png, image/jpeg, image/gif, application/pdf, text/plain, text/csv, application/json, application/zip 입니다. " +
            "파일 이름은 경로를 떼고, 영문, 숫자, 한글, 점, 밑줄, 붙임표 밖의 글자는 밑줄로 바꾸고, 150자까지만 남깁니다. " +
            "파일 저장소 설정이 없으면 SERVICE_NOT_CONFIGURED 로 거절하며 환경변수 FILE_BUCKET 을 확인해야 합니다. " +
            "파일을 저장소에 먼저 올리고 첨부 정보를 저장하며, 정보 저장에 실패하면 올린 파일을 지웁니다. " +
            "성공하면 issue.attachment.upload 감사 기록을 남깁니다. " +
            "Idempotency-Key 머리글은 넣지 않아도 됩니다. 넣으면 앞뒤 공백을 지운 값이 64자를 넘으면 안 되고, 실제 사용자 기준으로 따로 저장합니다. " +
            "같은 키로 같은 이슈에 같은 파일을 다시 보내면 새로 올리지 않고 처음 결과를 그대로 돌려줍니다. 같은 파일인지는 파일 이름, 종류, 크기, 내용의 SHA-256 값으로 봅니다. " +
            "같은 키로 다른 파일이나 다른 이슈를 보내면 IDEMPOTENCY_MISMATCH 로 거절합니다. 키를 비우면 보낼 때마다 새 첨부가 생깁니다. " +
            "응답의 downloadUrl 과 downloadExpiresAt 은 비어 있으니 내려받을 주소는 첨부 목록 조회로 받습니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "올린 첨부 정보를 돌려줍니다. 같은 멱등 키로 다시 보낸 요청이면 처음 결과를 돌려줍니다."),
            ApiResponse(
                responseCode = "422",
                description = "IDEMPOTENCY_MISMATCH 같은 멱등 키로 다른 파일이나 다른 이슈에 올리려 하면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED file 부분이 빠졌거나, 파일이 비었거나, 파일 크기가 업로드 한도나 파일 크기 설정을 넘었거나, 파일 종류를 알 수 없거나 허용되지 않은 종류이거나, " +
                    "파일 이름이 올바르지 않거나, 이슈에 첨부가 이미 20개 있으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나, 만료되었거나, 폐기되었거나, 권한이 바뀌어 다시 로그인해야 하면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "403",
                description = "PERMISSION_DENIED issue:write 권한이 없으면 납니다. SCOPE_DENIED 이슈에 담당 채널이 적혀 있는데 내가 그 채널을 맡지 않았으면 납니다. 목록에서는 channelCode 로 내가 맡지 않은 채널을 고르면 납니다. 이슈를 만들 때는 channelCode 로 내가 맡지 않은 채널을 적으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "NOT_FOUND 이슈를 찾을 수 없으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "500",
                description = "INTERNAL_ERROR 파일 저장소에 올리다 실패하거나 예상하지 못한 오류가 나면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "503",
                description = "SERVICE_NOT_CONFIGURED 파일 저장소 설정이 없으면 납니다. 환경변수 FILE_BUCKET 이 비어 있는 경우입니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @PostMapping(consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @PreAuthorize("@ss.hasPermission('issue:write')")
    fun upload(
        @Parameter(description = "첨부를 올릴 이슈 번호입니다.", example = "1", required = true)
        @PathVariable issueId: Long,
        @Parameter(description = "올릴 파일입니다. 비어 있으면 안 되고 기본 설정으로 10메가바이트를 넘을 수 없습니다.", required = true)
        @RequestPart("file") file: MultipartFile,
        @Parameter(
            name = Headers.IDEMPOTENCY_KEY,
            description = "같은 파일이 두 번 올라가지 않게 하는 키입니다. 앞뒤 공백을 지운 값이 64자를 넘으면 안 됩니다. 비우면 매번 새로 올립니다.",
            example = "attach-3-20261202-01",
        )
        @RequestHeader(Headers.IDEMPOTENCY_KEY, required = false) idempotencyKey: String?,
    ): AttachmentView =
        attachmentService.upload(
            SecurityFrameworkUtils.loginUser(),
            issueId,
            AttachmentUpload(file.originalFilename, file.contentType, file.size) { file.inputStream },
            idempotencyKey,
        )

    @Operation(
        summary = "이슈 첨부 목록 조회",
        description = "이슈에 올린 첨부를 먼저 올린 순서로 돌려줍니다. 첨부마다 바로 내려받을 수 있는 임시 주소와 그 주소가 끝나는 시각을 함께 줍니다. " +
            "임시 주소는 기본 설정으로 10분 동안 쓸 수 있습니다. " +
            "필요한 권한은 issue:read 입니다. 이슈에 담당 채널이 적혀 있으면 그 채널을 맡은 사람만 할 수 있고, 채널이 없는 공통 이슈는 권한만 있으면 됩니다. " +
            "파일 저장소 설정이 없으면 SERVICE_NOT_CONFIGURED 로 거절합니다. 조회만 하므로 상태를 바꾸지 않습니다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "첨부 목록을 돌려줍니다. 첨부가 없으면 빈 목록입니다."),
            ApiResponse(
                responseCode = "400",
                description = "VALIDATION_FAILED issueId 가 숫자가 아니면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "401",
                description = "UNAUTHORIZED 액세스 토큰이 없거나, 만료되었거나, 폐기되었거나, 권한이 바뀌어 다시 로그인해야 하면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "403",
                description = "PERMISSION_DENIED issue:read 권한이 없으면 납니다. SCOPE_DENIED 이슈에 담당 채널이 적혀 있는데 내가 그 채널을 맡지 않았으면 납니다. 목록에서는 channelCode 로 내가 맡지 않은 채널을 고르면 납니다. 이슈를 만들 때는 channelCode 로 내가 맡지 않은 채널을 적으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "404",
                description = "NOT_FOUND 이슈를 찾을 수 없으면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
            ApiResponse(
                responseCode = "503",
                description = "SERVICE_NOT_CONFIGURED 파일 저장소 설정이 없으면 납니다. 환경변수 FILE_BUCKET 이 비어 있는 경우입니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @GetMapping
    @PreAuthorize("@ss.hasPermission('issue:read')")
    fun attachments(
        @Parameter(description = "첨부를 볼 이슈 번호입니다.", example = "1", required = true)
        @PathVariable issueId: Long,
    ): List<AttachmentView> =
        attachmentService.attachments(SecurityFrameworkUtils.loginUser(), issueId)
}
