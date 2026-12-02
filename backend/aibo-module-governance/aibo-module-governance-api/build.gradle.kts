plugins {
    `java-library`
    id("aibo.kotlin-module")
}

dependencies {
    api(project(":aibo-framework:aibo-common"))
    api("org.springframework:spring-web")
    api("io.swagger.core.v3:swagger-annotations-jakarta")
}
