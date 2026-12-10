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
import com.sleekydz86.aibackoffice.operation.domain.Notice
import com.sleekydz86.aibackoffice.operation.domain.NoticeAttachment
import com.sleekydz86.aibackoffice.operation.domain.NoticeAudience
import com.sleekydz86.aibackoffice.operation.infrastructure.persistence.NoticeAttachmentRepository
import com.sleekydz86.aibackoffice.operation.infrastructure.persistence.NoticeRepository
import io.swagger.v3.oas.annotations.media.Schema
import java.time.Clock
import java.time.LocalDateTime
import java.time.OffsetDateTime
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.ObjectProvider
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate

@Schema(description = "공지에 올린 첨부 파일 한 개입니다.")
data class NoticeAttachmentView(
    @field:Schema(description = "첨부 번호입니다.", example = "3") val id: Long,
    @field:Schema(description = "첨부가 걸린 공지 번호입니다.", example = "1") val noticeId: Long,
    @field:Schema(description = "저장한 파일 이름입니다.", example = "점검_안내.pdf") val fileName: String,
    @field:Schema(description = "파일 종류입니다.", example = "application/pdf") val contentType: String,
    @field:Schema(description = "파일 크기입니다. 바이트 단위입니다.", example = "204800") val sizeBytes: Long,
    @field:Schema(description = "올린 시각입니다. 서울 시간입니다.") val createdAt: OffsetDateTime,
    @field:Schema(description = "바로 내려받을 수 있는 임시 주소입니다. 목록 조회에서만 들어갑니다.") val downloadUrl: String?,
    @field:Schema(description = "임시 주소를 더 쓸 수 없게 되는 시각입니다.") val downloadExpiresAt: OffsetDateTime?,
)

@Service
class NoticeAttachmentService(
    private val notices: NoticeRepository,
    private val attachments: NoticeAttachmentRepository,
    private val storage: ObjectProvider<FileStorage>,
    private val rules: FileRules,
    private val audit: AuditRecorder,
    private val transactions: TransactionTemplate,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun upload(user: LoginUser, noticeId: Long, upload: AttachmentUpload): NoticeAttachmentView {
        SecurityFrameworkUtils.requirePermission(user, Permissions.POLICY_WRITE)
        val files = requireStorage()
        requireNotice(noticeId)
        if (attachments.countByNoticeId(noticeId) >= MAX_PER_NOTICE) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED, "공지 하나에 첨부는 ${MAX_PER_NOTICE}개까지 올릴 수 있습니다.")
        }
        val checked = rules.check(upload.fileName, upload.contentType, upload.sizeBytes)
        val key = rules.key("notices/$noticeId", checked.fileName)
        upload.open().use { files.put(key, checked.contentType, checked.sizeBytes, it) }
        try {
            val view = transactions.execute {
                val saved = attachments.saveAndFlush(
                    NoticeAttachment(noticeId, key, checked.fileName, checked.contentType, checked.sizeBytes, user.effectiveUserId, LocalDateTime.now(clock)),
                )
                val result = toView(saved, null)
                record(user, "notice.attachment.upload", noticeId, null, result)
                result
            } ?: throw BusinessException(ErrorCode.INTERNAL_ERROR)
            log.info("공지 첨부를 올렸습니다. 공지={} 첨부={} 크기={}", noticeId, view.id, view.sizeBytes)
            return view
        } catch (exception: RuntimeException) {
            removeQuietly(files, key)
            throw exception
        }
    }

    fun attachments(noticeId: Long): List<NoticeAttachmentView> {
        val files = requireStorage()
        requireNotice(noticeId)
        return attachments.findByNoticeIdOrderByCreatedAtAscIdAsc(noticeId).map { toView(it, files) }
    }

    fun publicAttachments(noticeId: Long): List<NoticeAttachmentView> {
        val notice = requireNotice(noticeId)
        if (notice.audience != NoticeAudience.ALL) throw BusinessException(ErrorCode.NOT_FOUND, "공지를 찾을 수 없습니다.")
        val files = requireStorage()
        return attachments.findByNoticeIdOrderByCreatedAtAscIdAsc(noticeId).map { toView(it, files) }
    }

    fun delete(user: LoginUser, noticeId: Long, attachmentId: Long) {
        SecurityFrameworkUtils.requirePermission(user, Permissions.POLICY_WRITE)
        val files = requireStorage()
        requireNotice(noticeId)
        val attachment = attachments.findByIdAndNoticeId(attachmentId, noticeId)
            ?: throw BusinessException(ErrorCode.NOT_FOUND, "첨부를 찾을 수 없습니다.")
        val before = toView(attachment, null)
        transactions.executeWithoutResult {
            attachments.delete(attachment)
            attachments.flush()
            record(user, "notice.attachment.delete", noticeId, before, null)
        }
        removeQuietly(files, attachment.objectKey)
        log.info("공지 첨부를 지웠습니다. 공지={} 첨부={}", noticeId, attachmentId)
    }

    private fun requireNotice(noticeId: Long): Notice =
        notices.findByIdAndDeletedAtIsNull(noticeId) ?: throw BusinessException(ErrorCode.NOT_FOUND, "공지를 찾을 수 없습니다.")

    private fun toView(attachment: NoticeAttachment, files: FileStorage?): NoticeAttachmentView {
        val link = files?.downloadLink(attachment.objectKey, attachment.fileName)
        return NoticeAttachmentView(
            id = attachment.requireId(),
            noticeId = attachment.noticeId,
            fileName = attachment.fileName,
            contentType = attachment.contentType,
            sizeBytes = attachment.sizeBytes,
            createdAt = SeoulTime.toOffset(attachment.createdAt),
            downloadUrl = link?.url?.toString(),
            downloadExpiresAt = link?.expiresAt?.atZone(clock.zone)?.toOffsetDateTime(),
        )
    }

    private fun record(user: LoginUser, action: String, noticeId: Long, before: Any?, after: Any?) {
        audit.record(
            user,
            action = action,
            result = AuditResult.SUCCESS,
            resourceType = RESOURCE_TYPE,
            resourceId = noticeId.toString(),
            beforeValue = before,
            afterValue = after,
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
            log.error("공지 첨부 파일을 저장소에서 지우지 못했습니다. 키={}", key, exception)
        }
    }

    companion object {
        private const val RESOURCE_TYPE = "notice_attachment"
        private const val MAX_PER_NOTICE = 10L
    }
}
