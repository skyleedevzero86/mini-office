package com.sleekydz86.contentmeta.global.config;

import com.sleekydz86.contentmeta.global.security.AdminTokenInterceptor;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    public static final String ADMIN_TOKEN_SCHEME = "adminToken";

    @Bean
    public OpenAPI contentMetaOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("content-meta API")
                        .description("""
                                2022년 movieMbti 구시스템 작품 데이터를 TMDB, IMDb, KOBIS에 맞춘 작품, 시즌, 회차, 인물, 언어, 지역 구조로 옮기는 서비스의 API 문서입니다.
                                /api/catalog 아래 주소는 작품 읽기 주소이고 누구나 부를 수 있습니다. 읽기 원천이 LEGACY인 동안 새 작품 목록 주소는 M005 오류로 닫혀 있습니다.
                                /api/admin 아래 주소는 운영 주소이고 X-Admin-Token 머리글에 운영 토큰을 넣어야 부를 수 있습니다. 서버에 운영 토큰이 비어 있으면 모든 운영 주소를 거절합니다.
                                aibo gateway를 거쳐 부를 때는 주소 앞에 /api/content를 붙이고 gateway가 운영 토큰과 작업자 이름을 대신 붙입니다.
                                """)
                        .version("v1"))
                .servers(List.of(new Server().url("/")))
                .components(new Components().addSecuritySchemes(ADMIN_TOKEN_SCHEME, new SecurityScheme()
                        .type(SecurityScheme.Type.APIKEY)
                        .in(SecurityScheme.In.HEADER)
                        .name(AdminTokenInterceptor.HEADER)
                        .description("운영 주소를 부를 때 넣는 운영 토큰입니다. 값은 환경변수 ADMIN_TOKEN 에 들어 있습니다.")));
    }
}
