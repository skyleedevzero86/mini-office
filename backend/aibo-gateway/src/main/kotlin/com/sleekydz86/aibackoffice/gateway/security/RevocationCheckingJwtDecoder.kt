package com.sleekydz86.aibackoffice.gateway.security

import com.sleekydz86.aibackoffice.common.TokenKeys
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.ObjectProvider
import org.springframework.data.redis.core.ReactiveStringRedisTemplate
import org.springframework.security.oauth2.jwt.BadJwtException
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder
import reactor.core.publisher.Mono
import reactor.util.function.Tuples
import java.time.Duration

class RevocationCheckingJwtDecoder(
    private val delegate: ReactiveJwtDecoder,
    private val redis: ObjectProvider<ReactiveStringRedisTemplate>,
) : ReactiveJwtDecoder {

    private val log = LoggerFactory.getLogger(javaClass)

    override fun decode(token: String): Mono<Jwt> = delegate.decode(token).flatMap(::check)

    private fun check(jwt: Jwt): Mono<Jwt> {
        val template = redis.getIfAvailable() ?: return Mono.just(jwt)
        val revoked = jwt.id?.let { template.hasKey(TokenKeys.revokedToken(it)) } ?: Mono.just(false)
        val subject = jwt.subject
        val outdated = if (jwt.getClaimAsString(TOKEN_TYPE) == SERVICE || subject == null) {
            Mono.just(false)
        } else {
            val issued = (jwt.getClaim<Any>(PERMISSION_VERSION) as? Number)?.toLong() ?: 0L
            template.opsForValue().get(TokenKeys.permissionVersion(subject))
                .map { (it.toLongOrNull() ?: 0L) > issued }
                .defaultIfEmpty(false)
        }
        return Mono.zip(revoked, outdated)
            .timeout(CHECK_TIMEOUT)
            .onErrorResume { error ->
                log.warn("Redis에서 토큰 폐기 여부를 제때 확인하지 못해 서명 검사만으로 통과시킵니다. 이유={}", error.message ?: error.javaClass.simpleName)
                Mono.just(Tuples.of(false, false))
            }
            .flatMap { result ->
                when {
                    result.t1 -> Mono.error(BadJwtException("로그아웃했거나 폐기된 토큰입니다."))
                    result.t2 -> Mono.error(BadJwtException("권한이 바뀌었습니다. 다시 로그인하세요."))
                    else -> Mono.just(jwt)
                }
            }
    }

    companion object {
        private const val TOKEN_TYPE = "typ"
        private const val SERVICE = "service"
        private const val PERMISSION_VERSION = "pv"
        private val CHECK_TIMEOUT: Duration = Duration.ofMillis(300)
    }
}
