package com.sleekydz86.aibackoffice.framework.redis.core

import com.sleekydz86.aibackoffice.framework.security.core.TokenRevocationChecker
import java.time.Duration
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.ObjectProvider
import org.springframework.dao.DataAccessException
import org.springframework.data.redis.core.StringRedisTemplate

class RedisTokenRevocationChecker(private val redis: ObjectProvider<StringRedisTemplate>) : TokenRevocationChecker {

    private val log = LoggerFactory.getLogger(javaClass)

    override fun isRevoked(tokenId: String): Boolean =
        readOrSkip(false) { redis.getObject().hasKey(RedisKeys.revokedToken(tokenId)) }

    override fun currentPermissionVersion(userId: String): Long? =
        readOrSkip(null) { redis.getObject().opsForValue().get(RedisKeys.permissionVersion(userId))?.toLongOrNull() }

    fun revoke(tokenId: String, remaining: Duration) {
        if (remaining.isNegative || remaining.isZero) return
        redis.getObject().opsForValue().set(RedisKeys.revokedToken(tokenId), "1", remaining)
    }

    fun bumpPermissionVersion(userId: String): Long =
        redis.getObject().opsForValue().increment(RedisKeys.permissionVersion(userId)) ?: 1L

    private fun <T> readOrSkip(fallback: T, read: () -> T): T =
        try {
            read()
        } catch (exception: DataAccessException) {
            log.warn("Redis에서 토큰 폐기 여부를 확인하지 못해 서명 검사만으로 통과시킵니다. 이유={}", exception.message)
            fallback
        }
}
