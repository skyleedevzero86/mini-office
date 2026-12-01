package com.sleekydz86.aibackoffice.governance.domain

import java.time.LocalDateTime

enum class NotificationKind {
    APPROVAL_REQUEST,
    APPROVAL_APPROVED,
    APPROVAL_REJECTED,
    APPROVAL_EXPIRED,
    APPROVAL_EXECUTED,
    APPROVAL_FAILED,
    ISSUE_ASSIGNED,
    ISSUE_RESOLVED,
}

enum class MessageBox { INBOX, SENT }

data class Message(
    val id: Long?,
    val senderId: String,
    val senderName: String,
    val recipientId: String,
    val body: String,
    val readAt: LocalDateTime?,
    val createdAt: LocalDateTime,
)

data class Notification(
    val id: Long?,
    val kind: NotificationKind,
    val title: String,
    val recipientId: String?,
    val targetPermission: String?,
    val targetChannel: String?,
    val excludeUserId: String?,
    val resourceType: String?,
    val resourceId: String?,
    val createdAt: LocalDateTime,
    val read: Boolean = false,
)

data class Reader(val userId: String, val perms: Set<String>, val scopes: Set<String>)
