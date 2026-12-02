package com.sleekydz86.aibackoffice.framework.redis.core

import com.sleekydz86.aibackoffice.common.TokenKeys

object RedisKeys {
    private const val PREFIX = "aibo"

    fun revokedToken(tokenId: String) = TokenKeys.revokedToken(tokenId)

    fun permissionVersion(userId: String) = TokenKeys.permissionVersion(userId)

    fun loginFailure(email: String) = "$PREFIX:auth:login-fail:${email.lowercase()}"

    fun rateLimit(name: String, subject: String, windowStartEpochSecond: Long) =
        "$PREFIX:rate:$name:$subject:$windowStartEpochSecond"

    fun toolPolicy(toolName: String) = "$PREFIX:mcp:tool-policy:$toolName"

    fun toolPolicies() = "$PREFIX:mcp:tool-policies"

    fun approvalExecution(approvalId: Long) = "$PREFIX:mcp:approval-exec:$approvalId"
}
