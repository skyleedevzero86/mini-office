package com.sleekydz86.aibackoffice.governance.infrastructure.persistence

import com.sleekydz86.aibackoffice.governance.domain.Message
import com.sleekydz86.aibackoffice.governance.domain.MessageBox
import java.time.LocalDateTime
import org.springframework.stereotype.Component

@Component
class MessageStore(private val mapper: MessageMapper) {

    fun insert(message: Message): Long {
        val key = GeneratedKey()
        mapper.insert(message, key)
        return key.id ?: throw IllegalStateException("쪽지 번호를 받지 못했습니다.")
    }

    fun find(id: Long): Message? = mapper.selectById(id)

    fun list(userId: String, box: MessageBox, unreadOnly: Boolean, offset: Int, limit: Int, keyword: String? = null): List<Message> =
        mapper.selectList(userId, box == MessageBox.INBOX, unreadOnly, keyword, offset, limit)

    fun count(userId: String, box: MessageBox, unreadOnly: Boolean, keyword: String? = null): Long =
        mapper.count(userId, box == MessageBox.INBOX, unreadOnly, keyword)

    fun markRead(id: Long, recipientId: String, at: LocalDateTime): Boolean = mapper.markRead(id, recipientId, at) == 1
}
