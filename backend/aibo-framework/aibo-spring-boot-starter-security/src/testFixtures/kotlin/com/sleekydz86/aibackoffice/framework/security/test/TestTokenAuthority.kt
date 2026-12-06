package com.sleekydz86.aibackoffice.framework.security.test

import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.KeyUse
import com.nimbusds.jose.jwk.RSAKey
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator
import com.nimbusds.jose.jwk.source.ImmutableJWKSet
import com.nimbusds.jose.proc.SecurityContext
import com.sleekydz86.aibackoffice.framework.security.core.JwtClaimNames
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.time.Duration
import java.time.Instant
import java.util.UUID
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm
import org.springframework.security.oauth2.jwt.JwsHeader
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder

data class TestToken(val value: String, val tokenId: String) {
    val bearer: String get() = "Bearer $value"
}

class TestTokenAuthority(private val issuer: String = DEFAULT_ISSUER) : AutoCloseable {

    private val key: RSAKey = RSAKeyGenerator(2048).keyID("test-${UUID.randomUUID()}").keyUse(KeyUse.SIGNATURE).generate()
    private val encoder = NimbusJwtEncoder(ImmutableJWKSet<SecurityContext>(JWKSet(key)))
    private val server: HttpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)

    init {
        val body = JWKSet(key.toPublicJWK()).toString().toByteArray(Charsets.UTF_8)
        server.createContext(JWKS_PATH) { exchange ->
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
            exchange.close()
        }
        server.start()
    }

    val jwkSetUri: String get() = "http://127.0.0.1:${server.address.port}$JWKS_PATH"

    fun user(
        userId: String,
        perms: Collection<String>,
        scopes: Collection<String> = emptyList(),
        permissionVersion: Long = 0,
        roles: Collection<String> = emptyList(),
        team: String? = null,
    ): TestToken = issue(userId, perms, scopes, false, null, permissionVersion, roles, team)

    fun service(
        onBehalfOf: String?,
        perms: Collection<String>,
        scopes: Collection<String> = emptyList(),
        serviceId: String = "svc:mcp",
    ): TestToken = issue(serviceId, perms, scopes, true, onBehalfOf, 0, emptyList(), null)

    fun issue(
        subject: String,
        perms: Collection<String>,
        scopes: Collection<String>,
        service: Boolean,
        onBehalfOf: String?,
        permissionVersion: Long,
        roles: Collection<String>,
        team: String?,
        ttl: Duration = Duration.ofHours(1),
    ): TestToken {
        val now = Instant.now()
        val tokenId = UUID.randomUUID().toString()
        val claims = JwtClaimsSet.builder()
            .issuer(issuer)
            .subject(subject)
            .id(tokenId)
            .issuedAt(now)
            .expiresAt(now.plus(ttl))
            .claim(JwtClaimNames.NAME, "테스트 사용자 $subject")
            .claim(JwtClaimNames.ROLES, roles.toList())
            .claim(JwtClaimNames.PERMS, perms.toList())
            .claim(JwtClaimNames.SCOPES, scopes.toList())
            .claim(JwtClaimNames.PERMISSION_VERSION, permissionVersion)
            .claim(JwtClaimNames.TOKEN_TYPE, if (service) "service" else "user")
            .apply {
                team?.let { claim(JwtClaimNames.TEAM, it) }
                onBehalfOf?.let { claim(JwtClaimNames.ON_BEHALF_OF, it) }
            }
            .build()
        val header = JwsHeader.with(SignatureAlgorithm.RS256).keyId(key.keyID).build()
        return TestToken(encoder.encode(JwtEncoderParameters.from(header, claims)).tokenValue, tokenId)
    }

    override fun close() {
        server.stop(0)
    }

    companion object {
        const val DEFAULT_ISSUER = "aibo-auth"
        const val JWKS_PATH = "/oauth2/jwks"
    }
}
