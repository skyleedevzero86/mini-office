package com.sleekydz86.aibackoffice.governance.infrastructure.redis

import com.sleekydz86.aibackoffice.framework.redis.core.RedisKeys
import com.sleekydz86.aibackoffice.governance.application.ToolPolicyCache
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.ObjectProvider
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.stereotype.Component

@Component
class RedisToolPolicyCache(private val redis: ObjectProvider<StringRedisTemplate>) : ToolPolicyCache {

    private val log = LoggerFactory.getLogger(javaClass)

    override fun evict(toolName: String) {
        try {
            redis.getObject().delete(listOf(RedisKeys.toolPolicies(), RedisKeys.toolPolicy(toolName)))
            log.info("mcp가 보관한 툴 정책을 지워 바뀐 정책이 바로 쓰이게 했습니다. 툴={}", toolName)
        } catch (error: Exception) {
            log.warn("mcp가 보관한 툴 정책을 지우지 못했습니다. 보관 시간이 지나면 바뀐 정책이 쓰입니다. 툴={} 이유={}", toolName, error.message)
        }
    }
}
