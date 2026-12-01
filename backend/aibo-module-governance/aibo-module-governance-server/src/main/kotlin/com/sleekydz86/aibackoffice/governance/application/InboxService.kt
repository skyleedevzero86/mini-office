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
import java.time.Clock
import java.time.LocalDateTime
import java.time.OffsetDateTime
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

data class MessageSendCommand(val recipientId: Long?, val body: String?)

data class MessageView(
    val id: Long,
    val senderId: String,
    val senderName: String,
    val recipientId: String,
    val body: String,
    val read: Boolean,
    val readAt: OffsetDateTime?,
    val createdAt: OffsetDateTime,
)

data class NotificationView(
    val id: Long,
    val kind: NotificationKind,
    val title: String,
    val resourceType: String?,
    val resourceId: String?,
    val read: Boolean,
    val createdAt: OffsetDateTime,
)

data class UnreadCountView(val messages: Long, val notifications: Long) {
    val total: Long get() = messages + notifications
}

data class PageOf<T>(val items: List<T>, val total: Long)

@Service
class InboxService(
    private val messages: MessageStore,
    private val notifications: NotificationStore,
    private val clock: Clock,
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
        val now = LocalDateTime.now(clock)
        val id = messages.insert(Message(null, me, user.name, recipient, body, null, now))
        log.info("메시지를 보냈습니다. 메시지={} 보낸 사람={} 받는 사람={}", id, me, recipient)
        return view(Message(id, me, user.name, recipient, body, null, now))
    }

    @Transactional(readOnly = true)
    fun messages(user: LoginUser, box: MessageBox, unreadOnly: Boolean, query: ListQuery): PageOf<MessageView> {
        val me = person(user)
        val items = messages.list(me, box, unreadOnly, query.offset, query.limit).map(::view)
        return PageOf(items, messages.count(me, box, unreadOnly))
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
    fun notifications(user: LoginUser, unreadOnly: Boolean, query: ListQuery): PageOf<NotificationView> {
        val reader = reader(user)
        val items = notifications.list(reader, unreadOnly, query.offset, query.limit).map(::view)
        return PageOf(items, notifications.count(reader, unreadOnly))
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
