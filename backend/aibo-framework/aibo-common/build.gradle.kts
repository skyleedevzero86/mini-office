plugins {
    `java-library`
    id("aibo.kotlin-module")
}

dependencies {
    api("tools.jackson.core:jackson-databind")
    api("io.swagger.core.v3:swagger-annotations-jakarta")
}
