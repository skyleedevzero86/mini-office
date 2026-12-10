plugins { `java-platform` }

javaPlatform { allowDependencies() }

dependencies {
    api(platform("org.springframework.boot:spring-boot-dependencies:4.1.2"))
    api(platform("org.springframework.cloud:spring-cloud-dependencies:2025.1.5"))
    api(platform("org.springframework.ai:spring-ai-bom:2.0.1"))
    api(platform("software.amazon.awssdk:bom:2.57.12"))
    constraints {
        api("io.modelcontextprotocol.sdk:mcp:2.0.0")
        api("org.mybatis.spring.boot:mybatis-spring-boot-starter:4.1.0")
        api("org.springdoc:springdoc-openapi-starter-webmvc-ui:3.2.0")
        api("org.springdoc:springdoc-openapi-starter-webflux-ui:3.2.0")
        api("io.swagger.core.v3:swagger-annotations-jakarta:2.2.55")
    }
}
