package com.sleekydz86.aibackoffice.governance.application

import com.sleekydz86.aibackoffice.common.BusinessException
import com.sleekydz86.aibackoffice.common.ErrorCode
import com.sleekydz86.aibackoffice.framework.security.core.LoginUser
import com.sleekydz86.aibackoffice.framework.web.core.list.ListQuery
import com.sleekydz86.aibackoffice.governance.domain.Message
import com.sleekydz86.aibackoffice.governance.domain.MessageBox
import com.sleekydz86.aibackoffice.governance.domain.Notification
import com.sleekydz86.aibackoffice.governance.domain.NotificationKind
import com.sleekydz86.aibackoffice.governance.domain.Reader
import com.sleekydz86.aibackoffice.governance.infrastructure.persistence.MessageStore
import com.sleekydz86.aibackoffice.governance.infrastructure.persistence.NotificationStore
import io.swagger.v3.oas.annotations.media.Schema
import java.time.Clock
import java.time.LocalDateTime
import java.time.OffsetDateTime
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Schema(description = "다른 직원에게 보내는 메시지입니다.")
data class MessageSendCommand(
    @field:Schema(
        description = "받는 사람의 사용자 번호입니다. 1 이상이어야 하고 자기 자신이면 안 됩니다. 비어 있거나 0 이하면 VALIDATION_FAILED 로 거절합니다.",
        example = "7",
        minimum = "1",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val recipientId: Long?,
    @field:Schema(
        description = "메시지 내용입니다. 앞뒤 공백을 빼고 1자부터 2000자까지 받습니다. 비어 있으면 VALIDATION_FAILED 로 거절합니다.",
        example = "유체이탈자 편성 건 승인 부탁드립니다.",
        maxLength = 2000,
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val body: String?,
)

@Schema(description = "메시지 한 건입니다.")
data class MessageView(
    @field:Schema(description = "메시지 번호입니다.", example = "15")
    val id: Long,
    @field:Schema(description = "보낸 사람의 사용자 번호입니다.", example = "3")
    val senderId: String,
    @field:Schema(description = "보낸 사람 이름입니다. 보낼 때의 이름이 남습니다.", example = "김운영")
    val senderName: String,
    @field:Schema(description = "받는 사람의 사용자 번호입니다.", example = "7")
    val recipientId: String,
    @field:Schema(description = "메시지 내용입니다.", example = "유체이탈자 편성 건 승인 부탁드립니다.")
    val body: String,
    @field:Schema(description = "받는 사람이 읽었는지 여부입니다.", example = "false")
    val read: Boolean,
    @field:Schema(description = "받는 사람이 처음 읽은 시각입니다. 서울 시간 기준입니다. 읽기 전이면 비어 있습니다.", example = "2026-12-02T15:05:00+09:00", nullable = true)
    val readAt: OffsetDateTime?,
    @field:Schema(description = "보낸 시각입니다. 서울 시간 기준입니다.", example = "2026-12-02T15:00:00+09:00")
    val createdAt: OffsetDateTime,
)

@Schema(description = "알림 한 건입니다. 승인 요청과 이슈 처리 기록이 들어올 때 서버가 만듭니다.")
data class NotificationView(
    @field:Schema(description = "알림 번호입니다.", example = "120")
    val id: Long,
    @field:Schema(
        description = "알림 종류입니다. APPROVAL_REQUEST 는 새 승인 요청이 올라옴, APPROVAL_APPROVED 는 내 요청이 승인됨, APPROVAL_REJECTED 는 내 요청이 반려됨, APPROVAL_EXPIRED 는 내 요청이 만료됨, APPROVAL_EXECUTED 는 내 요청의 작업이 실행됨, APPROVAL_FAILED 는 내 요청의 작업 실행이 실패함, ISSUE_ASSIGNED 는 이슈가 나에게 배정됨, ISSUE_RESOLVED 는 내가 등록한 이슈가 해결됨을 뜻합니다.",
        example = "APPROVAL_REQUEST",
    )
    val kind: NotificationKind,
    @field:Schema(description = "알림 문구입니다. 300자를 넘으면 잘립니다.", example = "승인 요청 42번이 올라왔습니다. 툴 schedule_publish_slot, 요청한 사람 김운영. 채널 TVN.")
    val title: String,
    @field:Schema(description = "알림이 가리키는 대상 종류입니다. approval 은 승인 요청, issue 는 이슈입니다.", example = "approval", allowableValues = ["approval", "issue"], nullable = true)
    val resourceType: String?,
    @field:Schema(description = "알림이 가리키는 대상 번호입니다. 승인 요청 번호나 이슈 번호입니다.", example = "42", nullable = true)
    val resourceId: String?,
    @field:Schema(description = "내가 읽었는지 여부입니다. 여러 사람이 받는 알림도 읽음은 사람마다 따로 남습니다.", example = "false")
    val read: Boolean,
    @field:Schema(description = "알림을 만든 바탕이 된 기록의 시각입니다. 서울 시간 기준입니다.", example = "2026-12-02T15:00:00+09:00")
    val createdAt: OffsetDateTime,
)

@Schema(description = "읽지 않은 메시지와 알림 개수입니다.")
data class UnreadCountView(
    @field:Schema(description = "받은 메시지함에서 읽지 않은 메시지 개수입니다.", example = "2")
    val messages: Long,
    @field:Schema(description = "나에게 보이는 알림 가운데 읽지 않은 개수입니다.", example = "5")
    val notifications: Long,
) {
    @get:Schema(description = "읽지 않은 메시지와 알림을 더한 개수입니다.", example = "7")
    val total: Long get() = messages + notifications
}

data class PageOf<T>(val items: List<T>, val total: Long)

@Service
class InboxService(
    private val messages: MessageStore,
    private val notifications: NotificationStore,
    private val clock: Clock,
    private val recipients: RecipientDirectory = RecipientDirectory.ANY,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Transactional
    fun send(user: LoginUser, command: MessageSendCommand): MessageView {
        val me = person(user)
        val recipient = command.recipientId?.takeIf { it > 0 }?.toString()
            ?: throw BusinessException(ErrorCode.VALIDATION_FAILED, "받는 사람을 골라 주세요.")
        if (recipient == me) throw BusinessException(ErrorCode.VALIDATION_FAILED, "자기 자신에게는 메시지를 보낼 수 없습니다.")
        val body = command.body?.trim().orEmpty()
        if (body.isEmpty()) throw BusinessException(ErrorCode.VALIDATION_FAILED, "메시지 내용을 적어 주세요.")
        if (body.length > MAX_BODY) throw BusinessException(ErrorCode.VALIDATION_FAILED, "메시지는 ${MAX_BODY}자를 넘을 수 없습니다.")
        recipients.requireActive(recipient)
        val now = LocalDateTime.now(clock)
        val id = messages.insert(Message(null, me, user.name, recipient, body, null, now))
        log.info("메시지를 보냈습니다. 메시지={} 보낸 사람={} 받는 사람={}", id, me, recipient)
        return view(Message(id, me, user.name, recipient, body, null, now))
    }

    @Transactional(readOnly = true)
    fun messages(user: LoginUser, box: MessageBox, unreadOnly: Boolean, query: ListQuery, keyword: String? = null): PageOf<MessageView> {
        val me = person(user)
        val pattern = Keywords.likePattern(keyword)
        val items = messages.list(me, box, unreadOnly, query.offset, query.limit, pattern).map(::view)
        return PageOf(items, messages.count(me, box, unreadOnly, pattern))
    }

    @Transactional
    fun readMessage(user: LoginUser, messageId: Long): MessageView {
        val me = person(user)
        val message = messages.find(messageId)
        if (message == null || (message.recipientId != me && message.senderId != me)) {
            throw BusinessException(ErrorCode.NOT_FOUND, "메시지를 찾을 수 없습니다.")
        }
        if (message.recipientId == me && message.readAt == null) {
            val now = LocalDateTime.now(clock)
            messages.markRead(messageId, me, now)
            return view(message.copy(readAt = now))
        }
        return view(message)
    }

    @Transactional(readOnly = true)
    fun notifications(user: LoginUser, unreadOnly: Boolean, query: ListQuery, keyword: String? = null): PageOf<NotificationView> {
        val reader = reader(user)
        val pattern = Keywords.likePattern(keyword)
        val items = notifications.list(reader, unreadOnly, query.offset, query.limit, pattern).map(::view)
        return PageOf(items, notifications.count(reader, unreadOnly, pattern))
    }

    @Transactional
    fun readNotification(user: LoginUser, notificationId: Long) {
        val reader = reader(user)
        if (notifications.markRead(reader, notificationId, LocalDateTime.now(clock)) == 0 && !notifications.visibleExists(reader, notificationId)) {
            throw BusinessException(ErrorCode.NOT_FOUND, "알림을 찾을 수 없습니다.")
        }
    }

    @Transactional
    fun readAllNotifications(user: LoginUser): Int = notifications.markAllRead(reader(user), LocalDateTime.now(clock))

    @Transactional(readOnly = true)
    fun unreadCount(user: LoginUser): UnreadCountView {
        val me = person(user)
        return UnreadCountView(messages.count(me, MessageBox.INBOX, true), notifications.count(reader(user), true))
    }

    private fun person(user: LoginUser): String {
        if (user.service) throw BusinessException(ErrorCode.PERMISSION_DENIED, "서비스 토큰으로는 메시지와 알림을 쓸 수 없습니다.")
        return user.effectiveUserId
    }

    private fun reader(user: LoginUser): Reader = Reader(person(user), user.perms, user.scopes)

    private fun view(message: Message) = MessageView(
        id = message.id ?: 0,
        senderId = message.senderId,
        senderName = message.senderName,
        recipientId = message.recipientId,
        body = message.body,
        read = message.readAt != null,
        readAt = message.readAt?.let(SeoulTime::toOffset),
        createdAt = SeoulTime.toOffset(message.createdAt),
    )

    private fun view(notification: Notification) = NotificationView(
        id = notification.id ?: 0,
        kind = notification.kind,
        title = notification.title,
        resourceType = notification.resourceType,
        resourceId = notification.resourceId,
        read = notification.read,
        createdAt = SeoulTime.toOffset(notification.createdAt),
    )

    companion object {
        private const val MAX_BODY = 2000
    }
}
