package com.sleekydz86.aibackoffice.operation.presentation.internal

import com.sleekydz86.aibackoffice.common.Headers
import com.sleekydz86.aibackoffice.framework.security.core.SecurityFrameworkUtils
import com.sleekydz86.aibackoffice.operation.application.IssueCreateCommand
import com.sleekydz86.aibackoffice.operation.application.IssueService
import com.sleekydz86.aibackoffice.operation.application.IssueView
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/internal/operation")
class OperationInternalController(private val issueService: IssueService) {

    @PostMapping("/issues")
    fun createIssue(
        @RequestBody command: IssueCreateCommand,
        @RequestHeader(Headers.IDEMPOTENCY_KEY, required = false) idempotencyKey: String?,
    ): IssueView = issueService.createByService(SecurityFrameworkUtils.loginUser(), command, idempotencyKey)
}
