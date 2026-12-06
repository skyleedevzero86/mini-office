plugins {
    id("aibo.kotlin-module")
    id("org.springframework.boot")
}

dependencies {
    implementation(project(":aibo-module-auth:aibo-module-auth-api"))
    implementation(project(":aibo-module-operation:aibo-module-operation-api"))
    implementation(project(":aibo-module-governance:aibo-module-governance-api"))
    implementation(project(":aibo-framework:aibo-spring-boot-starter-audit"))
    implementation(project(":aibo-framework:aibo-spring-boot-starter-redis"))
    implementation("io.modelcontextprotocol.sdk:mcp")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("org.flywaydb:flyway-mysql")
    runtimeOnly("com.mysql:mysql-connector-j")
    testImplementation("org.springframework.boot:spring-boot-starter-security-test")
    testImplementation(testFixtures(project(":aibo-framework:aibo-spring-boot-starter-security")))
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.testcontainers:testcontainers-mysql")
}
