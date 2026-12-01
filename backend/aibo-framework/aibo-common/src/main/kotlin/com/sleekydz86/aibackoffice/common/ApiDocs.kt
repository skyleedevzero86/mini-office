package com.sleekydz86.aibackoffice.common

object ApiDocs {
    const val ENABLED_PROPERTY = "aibo.api-docs.enabled"
    const val DOCS_PATH = "/v3/api-docs"
    const val SECURITY_SCHEME = "bearerAuth"
    const val INTERNAL_PATH_PREFIX = "/internal"

    val PUBLIC_PATHS: List<String> = listOf(
        DOCS_PATH,
        "$DOCS_PATH/**",
        "/swagger-ui.html",
        "/swagger-ui/**",
        "/webjars/swagger-ui/**",
    )

    fun isInternalPath(path: String): Boolean =
        path == INTERNAL_PATH_PREFIX || path.startsWith("$INTERNAL_PATH_PREFIX/")
}
