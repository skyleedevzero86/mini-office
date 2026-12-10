package com.sleekydz86.aibackoffice.auth.presentation

import com.sleekydz86.aibackoffice.auth.infrastructure.security.RsaKeyHolder
import com.sleekydz86.aibackoffice.common.ErrorResponse
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.security.SecurityRequirements
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

@Tag(
    name = "토큰 서명 공개키",
    description = "로그인 서비스가 액세스 토큰에 서명할 때 쓰는 키의 공개키를 내어 줍니다. 게이트웨이와 다른 서비스는 이 공개키로 토큰이 진짜인지 확인합니다.",
)
@RestController
class JwksController(private val keys: RsaKeyHolder) {

    @Operation(
        summary = "토큰 서명 공개키 조회",
        description = "액세스 토큰 서명을 확인할 공개키 묶음을 JSON Web Key Set 표준 모양으로 돌려줍니다. 로그인 없이 부를 수 있습니다. " +
            "응답은 keys 배열 하나를 가진 객체이고, 배열에는 공개키가 하나 들어 있습니다. 각 키에는 kty 값 RSA, use 값 sig, kid 키 이름, n 과 e 공개키 숫자가 들어 있습니다. " +
            "kid 는 환경변수 JWT_KEY_ID 값이고 기본값은 aibo-auth-1 입니다. 개인키는 절대 담기지 않습니다. " +
            "서명 키 환경변수가 없어 임시 키로 뜬 서버라면 서버를 다시 띄울 때마다 공개키가 바뀝니다.",
    )
    @SecurityRequirements
    @ApiResponses(
        value = [
            ApiResponse(responseCode = "200", description = "공개키 묶음을 돌려줍니다. 예: keys 배열 안에 kty RSA, use sig, kid aibo-auth-1, n, e 가 있는 객체 하나."),
            ApiResponse(
                responseCode = "500",
                description = "INTERNAL_ERROR 예상하지 못한 오류가 나면 납니다.",
                content = [Content(schema = Schema(implementation = ErrorResponse::class))],
            ),
        ],
    )
    @GetMapping("/oauth2/jwks")
    fun jwks(): Map<String, Any> = keys.publicJwkSet()
}
