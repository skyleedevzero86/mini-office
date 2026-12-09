package com.sleekydz86.aibackoffice.operation.infrastructure.persistence

import com.sleekydz86.aibackoffice.operation.domain.Notice
import com.sleekydz86.aibackoffice.operation.domain.NoticeAttachment
import com.sleekydz86.aibackoffice.operation.domain.NoticeAudience
import org.springframework.data.jpa.domain.Specification
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor

interface NoticeRepository : JpaRepository<Notice, Long>, JpaSpecificationExecutor<Notice> {
    fun findByIdAndDeletedAtIsNull(id: Long): Notice?

    fun countByPinnedTrueAndDeletedAtIsNull(): Long
}

interface NoticeAttachmentRepository : JpaRepository<NoticeAttachment, Long> {
    fun findByNoticeIdOrderByCreatedAtAscIdAsc(noticeId: Long): List<NoticeAttachment>

    fun countByNoticeId(noticeId: Long): Long

    fun findByIdAndNoticeId(id: Long, noticeId: Long): NoticeAttachment?
}

object NoticeSpecs {

    fun alive(): Specification<Notice> =
        Specification { root, _, builder -> builder.isNull(root.get<Any>("deletedAt")) }

    fun audience(audience: NoticeAudience): Specification<Notice> =
        Specification { root, _, builder -> builder.equal(root.get<NoticeAudience>("audience"), audience) }

    fun keyword(keyword: String): Specification<Notice> {
        val pattern = "%" + keyword.lowercase().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
        return Specification { root, _, builder ->
            builder.or(
                builder.like(builder.lower(root.get("title")), pattern, '\\'),
                builder.like(builder.lower(root.get("body")), pattern, '\\'),
            )
        }
    }
}
