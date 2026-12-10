package com.sleekydz86.aibackoffice.governance.application

import com.sleekydz86.aibackoffice.common.ActorType
import com.sleekydz86.aibackoffice.common.BusinessException
import com.sleekydz86.aibackoffice.common.ErrorCode
import com.sleekydz86.aibackoffice.common.Zones
import com.sleekydz86.aibackoffice.framework.security.core.LoginUser
import com.sleekydz86.aibackoffice.framework.security.core.TokenType
import com.sleekydz86.aibackoffice.governance.domain.Message
import com.sleekydz86.aibackoffice.governance.domain.MessageBox
import com.sleekydz86.aibackoffice.governance.domain.Reader
import com.sleekydz86.aibackoffice.governance.infrastructure.persistence.MessageStore
import com.sleekydz86.aibackoffice.governance.infrastructure.persistence.NotificationStore
import java.time.Clock
import java.time.LocalDateTime
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class InboxServiceTest {

    private val now = LocalDateTime.of(2026, 11, 29, 10, 0)
    private val clock = Clock.fixed(now.atZone(Zones.SEOUL).toInstant(), Zones.SEOUL)
    private val messages = mock<MessageStore>()
    private val notifications = mock<NotificationStore>()
    private val service = InboxService(messages, notifications, clock)

    private fun user(id: String = "3", type: TokenType = TokenType.USER) =
        LoginUser(id, "승인자", null, emptySet(), setOf("approval:decide"), setOf("TVN"), 0, null, type, null, ActorType.HUMAN, "token")

    @Test
    @DisplayName("메시지는 보낸 사람 이름을 토큰에서 가져와 저장한다")
    fun sendStoresSenderFromToken() {
        // given
        whenever(messages.insert(any())).thenReturn(10)

        // when
        val view = service.send(user(), MessageSendCommand(7, "  확인 부탁드립니다  "))

        // then
        assertEquals(10L, view.id)
        val saved = argumentCaptor<Message>()
        verify(messages).insert(saved.capture())
        assertEquals("3", saved.firstValue.senderId)
        assertEquals("승인자", saved.firstValue.senderName)
        assertEquals("7", saved.firstValue.recipientId)
        assertEquals("확인 부탁드립니다", saved.firstValue.body)
    }

    @Test
    @DisplayName("받는 사람이 없거나 자기 자신이거나 내용이 비면 보내지 않는다")
    fun sendValidates() {
        // when
        val noRecipient = assertThrows<BusinessException> { service.send(user(), MessageSendCommand(null, "안녕")) }
        val self = assertThrows<BusinessException> { service.send(user(), MessageSendCommand(3, "안녕")) }
        val empty = assertThrows<BusinessException> { service.send(user(), MessageSendCommand(7, "   ")) }
        val tooLong = assertThrows<BusinessException> { service.send(user(), MessageSendCommand(7, "가".repeat(2001))) }

        // then
        listOf(noRecipient, self, empty, tooLong).forEach { assertEquals(ErrorCode.VALIDATION_FAILED, it.code) }
        verify(messages, never()).insert(any())
    }

    @Test
    @DisplayName("서비스 토큰으로는 메시지와 알림을 쓸 수 없다")
    fun serviceTokenDenied() {
        // when
        val error = assertThrows<BusinessException> { service.unreadCount(user(type = TokenType.SERVICE)) }

        // then
        assertEquals(ErrorCode.PERMISSION_DENIED, error.code)
    }

    @Test
    @DisplayName("받은 사람이 열면 읽음으로 바뀌고 남의 메시지는 찾을 수 없다고 답한다")
    fun readMessage() {
        // given
        whenever(messages.find(10)).thenReturn(Message(10, "7", "편성 담당", "3", "안녕", null, now))
        whenever(messages.find(11)).thenReturn(Message(11, "7", "편성 담당", "8", "비밀", null, now))

        // when
        val read = service.readMessage(user(), 10)
        val other = assertThrows<BusinessException> { service.readMessage(user(), 11) }

        // then
        assertTrue(read.read)
        verify(messages).markRead(10, "3", now)
        assertEquals(ErrorCode.NOT_FOUND, other.code)
    }

    @Test
    @DisplayName("안 읽은 개수는 받은 메시지와 내 권한과 채널로 보이는 알림을 더한다")
    fun unreadCount() {
        // given
        val reader = Reader("3", setOf("approval:decide"), setOf("TVN"))
        whenever(messages.count("3", MessageBox.INBOX, true)).thenReturn(2)
        whenever(notifications.count(reader, true)).thenReturn(5)

        // when
        val count = service.unreadCount(user())

        // then
        assertEquals(2, count.messages)
        assertEquals(5, count.notifications)
        assertEquals(7, count.total)
    }

    @Test
    @DisplayName("보이지 않는 알림을 읽음으로 바꾸려 하면 찾을 수 없다고 답한다")
    fun readHiddenNotification() {
        // given
        val reader = Reader("3", setOf("approval:decide"), setOf("TVN"))
        whenever(notifications.markRead(eq(reader), eq(99), any())).thenReturn(0)
        whenever(notifications.visibleExists(reader, 99)).thenReturn(false)

        // when
        val error = assertThrows<BusinessException> { service.readNotification(user(), 99) }

        // then
        assertEquals(ErrorCode.NOT_FOUND, error.code)
    }
}
