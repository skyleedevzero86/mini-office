package com.sleekydz86.aibackoffice.governance.presentation

import com.sleekydz86.aibackoffice.common.BusinessException
import com.sleekydz86.aibackoffice.common.ErrorCode
import com.sleekydz86.aibackoffice.framework.security.core.SecurityFrameworkUtils
import com.sleekydz86.aibackoffice.framework.web.core.list.ListQuery
import com.sleekydz86.aibackoffice.framework.web.core.list.ListResponses
import com.sleekydz86.aibackoffice.governance.application.InboxService
import com.sleekydz86.aibackoffice.governance.application.MessageSendCommand
import com.sleekydz86.aibackoffice.governance.application.MessageView
import com.sleekydz86.aibackoffice.governance.application.NotificationView
import com.sleekydz86.aibackoffice.governance.application.UnreadCountView
import com.sleekydz86.aibackoffice.governance.domain.MessageBox
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/governance")
class InboxController(private val inboxService: InboxService) {

    @GetMapping("/messages")
    fun messages(
        @RequestParam(defaultValue = "inbox") box: String,
        @RequestParam(defaultValue = "false") unread: Boolean,
        query: ListQuery,
    ): ResponseEntity<List<MessageView>> {
        val page = inboxService.messages(SecurityFrameworkUtils.loginUser(), box(box), unread, query)
        return ListResponses.of(page.items, page.total)
    }

    @PostMapping("/messages")
    @ResponseStatus(HttpStatus.CREATED)
    fun send(@RequestBody command: MessageSendCommand): MessageView = inboxService.send(SecurityFrameworkUtils.loginUser(), command)

    @PostMapping("/messages/{messageId}/read")
    fun readMessage(@PathVariable messageId: Long): MessageView = inboxService.readMessage(SecurityFrameworkUtils.loginUser(), messageId)

    @GetMapping("/notifications")
    fun notifications(
        @RequestParam(defaultValue = "false") unread: Boolean,
        query: ListQuery,
    ): ResponseEntity<List<NotificationView>> {
        val page = inboxService.notifications(SecurityFrameworkUtils.loginUser(), unread, query)
        return ListResponses.of(page.items, page.total)
    }

    @PostMapping("/notifications/{notificationId}/read")
    fun readNotification(@PathVariable notificationId: Long): ResponseEntity<Void> {
        inboxService.readNotification(SecurityFrameworkUtils.loginUser(), notificationId)
        return ResponseEntity.noContent().build()
    }

    @PostMapping("/notifications/read-all")
    fun readAll(): Map<String, Int> = mapOf("read" to inboxService.readAllNotifications(SecurityFrameworkUtils.loginUser()))

    @GetMapping("/inbox/unread-count")
    fun unreadCount(): UnreadCountView = inboxService.unreadCount(SecurityFrameworkUtils.loginUser())

    private fun box(value: String): MessageBox = MessageBox.entries.firstOrNull { it.name.equals(value.trim(), ignoreCase = true) }
        ?: throw BusinessException(ErrorCode.VALIDATION_FAILED, "메시지함은 inbox 나 sent 중 하나여야 합니다.")
}
