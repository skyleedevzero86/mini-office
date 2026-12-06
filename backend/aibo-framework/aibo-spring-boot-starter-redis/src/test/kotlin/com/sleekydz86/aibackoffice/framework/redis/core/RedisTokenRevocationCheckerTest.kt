package com.sleekydz86.aibackoffice.framework.redis.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.ObjectProvider
import org.springframework.data.redis.RedisConnectionFailureException
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.data.redis.core.ValueOperations

class RedisTokenRevocationCheckerTest {

    private val values = mock<ValueOperations<String, String>>()
    private val template = mock<StringRedisTemplate>().also { whenever(it.opsForValue()).thenReturn(values) }
    private val provider = mock<ObjectProvider<StringRedisTemplate>>().also { whenever(it.getObject()).thenReturn(template) }
    private val checker = RedisTokenRevocationChecker(provider)

    @Test
    @DisplayName("Redis 가 살아 있으면 폐기 여부와 권한 버전을 그대로 읽는다")
    fun readsWhenRedisIsUp() {
        // given
        whenever(template.hasKey("aibo:auth:revoked:token-1")).thenReturn(true)
        whenever(values.get("aibo:auth:perm-version:7")).thenReturn("4")

        // when
        val revoked = checker.isRevoked("token-1")
        val version = checker.currentPermissionVersion("7")

        // then
        assertTrue(revoked)
        assertEquals(4L, version)
    }

    @Test
    @DisplayName("Redis 에 닿지 못하면 폐기되지 않은 것으로 보고 권한 버전은 비워 서명 검사만으로 통과시킨다")
    fun skipsWhenRedisIsDown() {
        // given
        whenever(template.hasKey(any())).thenThrow(RedisConnectionFailureException("연결 실패"))
        whenever(values.get(any())).thenThrow(RedisConnectionFailureException("연결 실패"))

        // when
        val revoked = checker.isRevoked("token-1")
        val version = checker.currentPermissionVersion("7")

        // then
        assertFalse(revoked)
        assertNull(version)
    }
}
