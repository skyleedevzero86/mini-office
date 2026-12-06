package com.sleekydz86.aibackoffice.operation.application

import com.sleekydz86.aibackoffice.common.AuditResult
import com.sleekydz86.aibackoffice.common.BusinessException
import com.sleekydz86.aibackoffice.common.ErrorCode
import com.sleekydz86.aibackoffice.common.Permissions
import com.sleekydz86.aibackoffice.framework.audit.core.AuditRecorder
import com.sleekydz86.aibackoffice.framework.file.core.FileRules
import com.sleekydz86.aibackoffice.framework.file.core.FileStorage
import com.sleekydz86.aibackoffice.framework.security.core.LoginUser
import com.sleekydz86.aibackoffice.framework.security.core.SecurityFrameworkUtils
import com.sleekydz86.aibackoffice.operation.domain.IssueAttachment
import com.sleekydz86.aibackoffice.operation.infrastructure.persistence.IssueAttachmentRepository
import com.sleekydz86.aibackoffice.operation.infrastructure.persistence.IssueRepository
import io.swagger.v3.oas.annotations.media.Schema
import java.io.InputStream
import java.time.Clock
import java.security.MessageDigest
import java.time.LocalDateTime
import java.util.HexFormat
import java.time.OffsetDateTime
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.ObjectProvider
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate

data class AttachmentUpload(
    val fileName: String?,
    val contentType: String?,
    val sizeBytes: Long,
    val open: () -> InputStream,
)

@Schema(description = "이슈에 올린 첨부 파일 한 개입니다.")
data class AttachmentView(
    @field:Schema(description = "첨부 번호입니다.", example = "7")
    val id: Long,
    @field:Schema(description = "첨부가 걸린 이슈 번호입니다.", example = "1")
    val issueId: Long,
    @field:Schema(
        description = "저장한 파일 이름입니다. 경로를 떼고, 영문, 숫자, 한글, 점, 밑줄, 붙임표 밖의 글자는 밑줄로 바꾸고, 150자까지만 남긴 이름입니다.",
        example = "유체이탈자_재생오류_화면.png",
    )
    val fileName: String,
    @field:Schema(
        description = "파일 종류입니다. 허용 목록 설정에 있는 값만 들어가며, 기본 설정은 image/png, image/jpeg, image/gif, application/pdf, text/plain, text/csv, application/json, application/zip 입니다.",
        example = "image/png",
    )
    val contentType: String,
    @field:Schema(description = "파일 크기입니다. 바이트 단위입니다.", example = "204800")
    val sizeBytes: Long,
    @field:Schema(description = "파일을 올린 사용자 번호입니다. 에이전트가 사용자를 대신해 올렸으면 그 사용자 번호입니다.", example = "2")
    val uploadedBy: String,
    @field:Schema(description = "파일을 올린 시각입니다. 서울 시간대로 돌려줍니다.", example = "2026-12-02T15:00:00+09:00")
    val createdAt: OffsetDateTime,
    @field:Schema(
        description = "파일을 바로 내려받을 수 있는 임시 주소입니다. 첨부 목록 조회에서만 들어가고, 올리기 응답에서는 비어 있습니다.",
        example = "https://files.example.com/issues/1/3f2a9c0d5e7b4a1c9d8e6f5a4b3c2d1e-유체이탈자_재생오류_화면.png?X-Amz-Expires=600",
    )
    val downloadUrl: String?,
    @field:Schema(
        description = "임시 주소를 더 쓸 수 없게 되는 시각입니다. 기본 설정으로 조회 뒤 10분입니다. 올리기 응답에서는 비어 있습니다.",
        example = "2026-12-02T15:10:00+09:00",
    )
    val downloadExpiresAt: OffsetDateTime?,
)

@Service
class AttachmentService(
    private val issues: IssueRepository,
    private val attachments: IssueAttachmentRepository,
    private val storage: ObjectProvider<FileStorage>,
    private val rules: FileRules,
    private val audit: AuditRecorder,
    private val transactions: TransactionTemplate,
    private val clock: Clock,
    private val idempotency: IdempotencyService? = null,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun upload(user: LoginUser, issueId: Long, upload: AttachmentUpload, idempotencyKey: String? = null): AttachmentView {
        val service = idempotency
        if (service == null || idempotencyKey.isNullOrBlank()) return store(user, issueId, upload)
        val request = mapOf(
            "issueId" to issueId,
            "fileName" to upload.fileName,
            "contentType" to upload.contentType,
            "sizeBytes" to upload.sizeBytes,
            "sha256" to sha256(upload),
        )
        return requireNotNull(
            transactions.execute {
                service.execute(user, idempotencyKey, "issue.attachment.upload", request, AttachmentView::class.java) {
                    store(user, issueId, upload)
                }
            },
        )
    }

    private fun sha256(upload: AttachmentUpload): String {
        val digest = MessageDigest.getInstance("SHA-256")
        upload.open().use { input ->
            val buffer = ByteArray(BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return HexFormat.of().formatHex(digest.digest())
    }

    private fun store(user: LoginUser, issueId: Long, upload: AttachmentUpload): AttachmentView {
        SecurityFrameworkUtils.requirePermission(user, Permissions.ISSUE_WRITE)
        val files = requireStorage()
        requireVisibleIssue(user, issueId)
        if (attachments.countByIssueId(issueId) >= MAX_PER_ISSUE) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED, "이슈 하나에 첨부는 ${MAX_PER_ISSUE}개까지 올릴 수 있습니다.")
        }
        val checked = rules.check(upload.fileName, upload.contentType, upload.sizeBytes)
        val key = rules.key("issues/$issueId", checked.fileName)
        upload.open().use { files.put(key, checked.contentType, checked.sizeBytes, it) }
        try {
            val view = transactions.execute {
                val saved = attachments.save(
                    IssueAttachment(issueId, key, checked.fileName, checked.contentType, checked.sizeBytes, user.effectiveUserId, LocalDateTime.now(clock)),
                )
                attachments.flush()
                val result = toView(saved, null)
                audit.record(
                    user,
                    action = "issue.attachment.upload",
                    result = AuditResult.SUCCESS,
                    resourceType = RESOURCE_TYPE,
                    resourceId = issueId.toString(),
                    afterValue = result,
                )
                result
            } ?: throw BusinessException(ErrorCode.INTERNAL_ERROR)
            log.info("이슈 첨부를 올렸습니다. 이슈={} 첨부={} 크기={}", issueId, view.id, view.sizeBytes)
            return view
        } catch (exception: RuntimeException) {
            removeQuietly(files, key)
            throw exception
        }
    }

    fun attachments(user: LoginUser, issueId: Long): List<AttachmentView> {
        SecurityFrameworkUtils.requirePermission(user, Permissions.ISSUE_READ)
        val files = requireStorage()
        requireVisibleIssue(user, issueId)
        return attachments.findByIssueIdOrderByCreatedAtAscIdAsc(issueId).map { toView(it, files) }
    }

    private fun toView(attachment: IssueAttachment, files: FileStorage?): AttachmentView {
        val link = files?.downloadLink(attachment.objectKey, attachment.fileName)
        return AttachmentView(
            id = attachment.requireId(),
            issueId = attachment.issueId,
            fileName = attachment.fileName,
            contentType = attachment.contentType,
            sizeBytes = attachment.sizeBytes,
            uploadedBy = attachment.uploadedBy,
            createdAt = SeoulTime.toOffset(attachment.createdAt),
            downloadUrl = link?.url?.toString(),
            downloadExpiresAt = link?.expiresAt?.atZone(clock.zone)?.toOffsetDateTime(),
        )
    }

    private fun requireStorage(): FileStorage =
        storage.ifAvailable ?: throw BusinessException(
            ErrorCode.SERVICE_NOT_CONFIGURED,
            "파일 저장소 설정이 없습니다. 환경변수 FILE_BUCKET 을 확인하세요.",
        )

    private fun removeQuietly(files: FileStorage, key: String) {
        try {
            files.delete(key)
        } catch (exception: RuntimeException) {
            log.error("첨부 정보 저장에 실패해 올린 파일을 지우려 했지만 지우지 못했습니다. 키={}", key, exception)
        }
    }

    private fun requireVisibleIssue(user: LoginUser, issueId: Long) {
        val issue = issues.findById(issueId).orElse(null) ?: throw BusinessException(ErrorCode.NOT_FOUND, "이슈를 찾을 수 없습니다.")
        if (!issue.visibleTo(user.scopes)) {
            throw BusinessException(ErrorCode.SCOPE_DENIED, "담당하는 채널 밖의 이슈입니다: ${issue.channelCode}")
        }
    }

    companion object {
        private const val BUFFER_SIZE = 8192
        private const val RESOURCE_TYPE = "issue_attachment"
        private const val MAX_PER_ISSUE = 20L
    }
}
