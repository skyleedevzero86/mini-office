package com.sleekydz86.aibackoffice.gateway.security

import java.time.Duration
import java.time.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.ObjectProvider
import org.springframework.data.redis.core.ReactiveStringRedisTemplate
import org.springframework.data.redis.core.ReactiveValueOperations
import org.springframework.security.oauth2.jwt.BadJwtException
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder
import reactor.core.publisher.Mono

class RevocationCheckingJwtDecoderTest {

    private val values = mock<ReactiveValueOperations<String, String>>()
    private val template = mock<ReactiveStringRedisTemplate>().also { whenever(it.opsForValue()).thenReturn(values) }
    private val provider = mock<ObjectProvider<ReactiveStringRedisTemplate>>().also { whenever(it.getIfAvailable()).thenReturn(template) }

    private fun jwt(version: Long = 2, type: String = "user") = Jwt.withTokenValue("t")
        .header("alg", "RS256").subject("7").jti("token-1").claim("pv", version).claim("typ", type)
        .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(600)).build()

    private fun decoder(token: Jwt): RevocationCheckingJwtDecoder {
        val delegate = ReactiveJwtDecoder { Mono.just(token) }
        return RevocationCheckingJwtDecoder(delegate, provider)
    }

    @Test
    @DisplayName("로그아웃해 폐기된 토큰은 gateway 에서 막는다")
    fun rejectsRevoked() {
        // given
        whenever(template.hasKey("aibo:auth:revoked:token-1")).thenReturn(Mono.just(true))
        whenever(values.get("aibo:auth:perm-version:7")).thenReturn(Mono.empty())

        // when
        val error = assertThrows<BadJwtException> { decoder(jwt()).decode("t").block() }

        // then
        assertTrue(error.message!!.contains("폐기된 토큰"))
    }

    @Test
    @DisplayName("권한이 바뀐 뒤의 옛 토큰은 막고 권한 버전이 같으면 통과시킨다")
    fun checksPermissionVersion() {
        // given
        whenever(template.hasKey(any())).thenReturn(Mono.just(false))
        whenever(values.get("aibo:auth:perm-version:7")).thenReturn(Mono.just("3"))

        // when
        val outdated = assertThrows<BadJwtException> { decoder(jwt(version = 2)).decode("t").block() }
        val current = decoder(jwt(version = 3)).decode("t").block()

        // then
        assertTrue(outdated.message!!.contains("권한이 바뀌었습니다"))
        assertEquals("7", current!!.subject)
    }

    @Test
    @DisplayName("Redis 에 닿지 못하면 서명 검사만으로 통과시켜 서비스를 멈추지 않는다")
    fun passesWhenRedisFails() {
        // given
        whenever(template.hasKey(any())).thenReturn(Mono.error(IllegalStateException("연결 실패")))
        whenever(values.get(any())).thenReturn(Mono.error(IllegalStateException("연결 실패")))

        // when
        val passed = decoder(jwt()).decode("t").block()

        // then
        assertEquals("token-1", passed!!.id)
    }

    @Test
    @DisplayName("Redis 가 응답하지 않고 붙잡고 있어도 짧은 시간 안에 서명 검사만으로 통과시킨다")
    fun passesWhenRedisHangs() {
        // given
        whenever(template.hasKey(any())).thenReturn(Mono.never())
        whenever(values.get(any())).thenReturn(Mono.never())

        // when
        val started = System.nanoTime()
        val passed = decoder(jwt()).decode("t").block(Duration.ofSeconds(5))
        val elapsed = Duration.ofNanos(System.nanoTime() - started)

        // then
        assertEquals("token-1", passed!!.id)
        assertTrue(elapsed < Duration.ofSeconds(2), "걸린 시간: $elapsed")
    }
}
