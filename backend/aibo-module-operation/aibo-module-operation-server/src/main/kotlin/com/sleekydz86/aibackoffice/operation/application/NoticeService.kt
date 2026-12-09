package com.sleekydz86.aibackoffice.operation.application

import com.sleekydz86.aibackoffice.common.AuditResult
import com.sleekydz86.aibackoffice.common.BusinessException
import com.sleekydz86.aibackoffice.common.ErrorCode
import com.sleekydz86.aibackoffice.common.Permissions
import com.sleekydz86.aibackoffice.framework.audit.core.AuditRecorder
import com.sleekydz86.aibackoffice.framework.security.core.LoginUser
import com.sleekydz86.aibackoffice.framework.security.core.SecurityFrameworkUtils
import com.sleekydz86.aibackoffice.operation.domain.Notice
import com.sleekydz86.aibackoffice.operation.domain.NoticeAudience
import com.sleekydz86.aibackoffice.operation.infrastructure.persistence.NoticeRepository
import com.sleekydz86.aibackoffice.operation.infrastructure.persistence.NoticeSpecs
import io.swagger.v3.oas.annotations.media.Schema
import java.time.Clock
import java.time.LocalDateTime
import java.time.OffsetDateTime
import org.slf4j.LoggerFactory
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Sort
import org.springframework.data.jpa.domain.Specification
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Schema(description = "공지를 쓰거나 고칠 때 보내는 값입니다.")
data class NoticeCommand(
    @field:Schema(description = "제목입니다. 앞뒤 공백을 지우고 200자까지 씁니다.", example = "12월 10일 점검 안내")
    val title: String?,
    @field:Schema(description = "본문입니다. 앞뒤 공백을 지우고 10000자까지 씁니다.", example = "오후 2시부터 30분 동안 화면이 느릴 수 있습니다.")
    val body: String?,
    @field:Schema(description = "보이는 곳입니다. BACKOFFICE 는 백오피스에만, ALL 은 content-meta 화면까지 보입니다. 비우면 BACKOFFICE 입니다.", example = "ALL")
    val audience: NoticeAudience?,
)

@Schema(description = "공지 한 건입니다.")
data class NoticeView(
    @field:Schema(description = "공지 번호입니다.", example = "1") val id: Long,
    @field:Schema(description = "제목입니다.") val title: String,
    @field:Schema(description = "본문입니다.") val body: String,
    @field:Schema(description = "보이는 곳입니다. BACKOFFICE 는 백오피스에만, ALL 은 content-meta 화면까지 보입니다.", example = "ALL") val audience: NoticeAudience,
    @field:Schema(description = "맨 위 고정 여부입니다.", example = "false") val pinned: Boolean,
    @field:Schema(description = "쓴 사람 이름입니다.", example = "관리자") val authorName: String,
    @field:Schema(description = "쓴 일시입니다. 서울 시간입니다.") val createdAt: OffsetDateTime,
    @field:Schema(description = "마지막으로 고친 일시입니다. 서울 시간입니다.") val updatedAt: OffsetDateTime,
) {
    companion object {
        fun from(notice: Notice) = NoticeView(
            id = notice.requireId(),
            title = notice.title,
            body = notice.body,
            audience = notice.audience,
            pinned = notice.pinned,
            authorName = notice.authorName,
            createdAt = SeoulTime.toOffset(notice.createdAt),
            updatedAt = SeoulTime.toOffset(notice.updatedAt),
        )
    }
}

@Schema(description = "content-meta 화면에 보여 주는 공지 한 건입니다. 쓴 사람 정보는 빼고 보냅니다.")
data class PublicNoticeView(
    @field:Schema(description = "공지 번호입니다.", example = "1") val id: Long,
    @field:Schema(description = "제목입니다.") val title: String,
    @field:Schema(description = "본문입니다.") val body: String,
    @field:Schema(description = "맨 위 고정 여부입니다.", example = "true") val pinned: Boolean,
    @field:Schema(description = "쓴 일시입니다. 서울 시간입니다.") val createdAt: OffsetDateTime,
)

@Service
class NoticeService(
    private val notices: NoticeRepository,
    private val audit: AuditRecorder,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Transactional(readOnly = true)
    fun notices(audience: NoticeAudience?, keyword: String?, pageable: Pageable): ListPage<NoticeView> {
        val specs = buildList {
            add(NoticeSpecs.alive())
            audience?.let { add(NoticeSpecs.audience(it)) }
            keyword?.trim()?.takeIf { it.isNotEmpty() }?.let { add(NoticeSpecs.keyword(it.take(MAX_KEYWORD))) }
        }
        val page = notices.findAll(Specification.allOf(specs), pageable)
        return ListPage(page.content.map(NoticeView::from), page.totalElements)
    }

    @Transactional(readOnly = true)
    fun publicNotices(limit: Int): List<PublicNoticeView> {
        val page = notices.findAll(
            Specification.allOf(NoticeSpecs.alive(), NoticeSpecs.audience(NoticeAudience.ALL)),
            PageRequest.of(0, limit.coerceIn(1, MAX_PUBLIC), PUBLIC_SORT),
        )
        return page.content.map { PublicNoticeView(it.requireId(), it.title, it.body, it.pinned, SeoulTime.toOffset(it.createdAt)) }
    }

    @Transactional
    fun pin(user: LoginUser, noticeId: Long, pinned: Boolean): NoticeView {
        SecurityFrameworkUtils.requirePermission(user, Permissions.POLICY_WRITE)
        val notice = requireNotice(noticeId)
        if (notice.pinned == pinned) return NoticeView.from(notice)
        if (pinned && notices.countByPinnedTrueAndDeletedAtIsNull() >= MAX_PINNED) {
            throw BusinessException(ErrorCode.INVALID_STATE, "맨 위 고정은 ${MAX_PINNED}개까지만 할 수 있습니다. 다른 공지의 고정을 먼저 풀어 주세요.")
        }
        val before = NoticeView.from(notice)
        notice.pinned = pinned
        val after = NoticeView.from(notices.saveAndFlush(notice))
        record(user, if (pinned) "notice.pin" else "notice.unpin", noticeId, before, after)
        log.info("공지 고정을 바꿨습니다. 공지={} 고정={}", noticeId, pinned)
        return after
    }

    @Transactional(readOnly = true)
    fun notice(noticeId: Long): NoticeView = NoticeView.from(requireNotice(noticeId))

    @Transactional
    fun create(user: LoginUser, command: NoticeCommand): NoticeView {
        SecurityFrameworkUtils.requirePermission(user, Permissions.POLICY_WRITE)
        val notice = notices.save(
            Notice(
                title = requireText(command.title, "제목 title", MAX_TITLE),
                body = requireText(command.body, "본문 body", MAX_BODY),
                audience = command.audience ?: NoticeAudience.BACKOFFICE,
                authorId = user.effectiveUserId,
                authorName = user.name,
                createdAt = LocalDateTime.now(clock),
            ),
        )
        val view = NoticeView.from(notice)
        record(user, "notice.create", view.id, null, view)
        log.info("공지를 올렸습니다. 공지={} 보이는 곳={}", view.id, view.audience)
        return view
    }

    @Transactional
    fun update(user: LoginUser, noticeId: Long, command: NoticeCommand): NoticeView {
        SecurityFrameworkUtils.requirePermission(user, Permissions.POLICY_WRITE)
        val notice = requireNotice(noticeId)
        val before = NoticeView.from(notice)
        notice.title = requireText(command.title, "제목 title", MAX_TITLE)
        notice.body = requireText(command.body, "본문 body", MAX_BODY)
        notice.audience = command.audience ?: notice.audience
        notice.updatedAt = LocalDateTime.now(clock)
        val after = NoticeView.from(notices.saveAndFlush(notice))
        record(user, "notice.update", noticeId, before, after)
        log.info("공지를 고쳤습니다. 공지={}", noticeId)
        return after
    }

    @Transactional
    fun delete(user: LoginUser, noticeId: Long) {
        SecurityFrameworkUtils.requirePermission(user, Permissions.POLICY_WRITE)
        val notice = requireNotice(noticeId)
        val before = NoticeView.from(notice)
        notice.deletedAt = LocalDateTime.now(clock)
        notices.save(notice)
        record(user, "notice.delete", noticeId, before, null)
        log.info("공지를 지웠습니다. 공지={}", noticeId)
    }

    private fun requireNotice(noticeId: Long): Notice =
        notices.findByIdAndDeletedAtIsNull(noticeId) ?: throw BusinessException(ErrorCode.NOT_FOUND, "공지를 찾을 수 없습니다.")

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

    private fun requireText(value: String?, label: String, max: Int): String {
        val text = value?.trim()?.takeIf { it.isNotEmpty() }
            ?: throw BusinessException(ErrorCode.VALIDATION_FAILED, "$label 이 필요합니다.")
        if (text.length > max) throw BusinessException(ErrorCode.VALIDATION_FAILED, "$label 은 ${max}자를 넘을 수 없습니다.")
        return text
    }

    companion object {
        private const val RESOURCE_TYPE = "notice"
        private const val MAX_TITLE = 200
        private const val MAX_BODY = 10_000
        private const val MAX_KEYWORD = 100
        private const val MAX_PINNED = 3
        private const val MAX_PUBLIC = 20
        private val PUBLIC_SORT: Sort = Sort.by(Sort.Order.desc("pinned"), Sort.Order.desc("createdAt"), Sort.Order.desc("id"))
    }
}
