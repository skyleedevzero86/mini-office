package com.sleekydz86.aibackoffice.operation.api

import com.sleekydz86.aibackoffice.common.Headers
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.service.annotation.HttpExchange
import org.springframework.web.service.annotation.PostExchange

@HttpExchange("/internal/operation")
interface OperationInternalApi {

    @PostExchange("/issues")
    fun createIssue(
        @RequestBody request: IssueCreateRequest,
        @RequestHeader(Headers.IDEMPOTENCY_KEY, required = false) idempotencyKey: String?,
    ): Map<String, Any?>
}
