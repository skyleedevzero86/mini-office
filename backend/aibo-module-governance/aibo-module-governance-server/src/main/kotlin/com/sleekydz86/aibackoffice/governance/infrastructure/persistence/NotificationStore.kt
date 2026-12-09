package com.sleekydz86.aibackoffice.governance.infrastructure.persistence

import com.sleekydz86.aibackoffice.governance.domain.Notification
import com.sleekydz86.aibackoffice.governance.domain.Reader
import java.time.LocalDateTime
import org.springframework.stereotype.Component

@Component
class NotificationStore(private val mapper: NotificationMapper) {

    fun insertAll(notifications: List<Notification>) {
        if (notifications.isEmpty()) return
        mapper.insertAll(notifications)
    }

    fun list(reader: Reader, unreadOnly: Boolean, offset: Int, limit: Int, keyword: String? = null): List<Notification> =
        mapper.selectList(reader.userId, reader.perms.sorted(), reader.scopes.sorted(), unreadOnly, keyword, offset, limit)

    fun count(reader: Reader, unreadOnly: Boolean, keyword: String? = null): Long =
        mapper.count(reader.userId, reader.perms.sorted(), reader.scopes.sorted(), unreadOnly, keyword)

    fun visibleExists(reader: Reader, id: Long): Boolean =
        mapper.countVisible(reader.userId, reader.perms.sorted(), reader.scopes.sorted(), id) > 0

    fun markRead(reader: Reader, id: Long, at: LocalDateTime): Int =
        mapper.markRead(reader.userId, reader.perms.sorted(), reader.scopes.sorted(), id, at)

    fun markAllRead(reader: Reader, at: LocalDateTime): Int =
        mapper.markAllRead(reader.userId, reader.perms.sorted(), reader.scopes.sorted(), at)
}
