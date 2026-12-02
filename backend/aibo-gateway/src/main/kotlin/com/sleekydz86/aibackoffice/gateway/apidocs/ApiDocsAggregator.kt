package com.sleekydz86.aibackoffice.gateway.apidocs

import com.sleekydz86.aibackoffice.common.ApiDocs
import java.time.Duration
import org.slf4j.LoggerFactory
import org.springframework.core.env.Environment
import org.springframework.web.reactive.function.client.WebClient
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import tools.jackson.databind.json.JsonMapper

class ApiDocsAggregator(
    private val environment: Environment,
    private val webClient: WebClient = WebClient.create(),
    private val timeout: Duration = Duration.ofSeconds(5),
) {

    private val jsonMapper = JsonMapper.builder().build()

    fun serviceDocs(service: ApiDocsService): Mono<Map<String, Any?>> =
        fetch(service).map { toGatewayView(service, it) }

    fun mergedDocs(): Mono<Map<String, Any?>> =
        Flux.fromIterable(ApiDocsServices.ALL)
            .concatMap { service ->
                fetch(service)
                    .map { LoadedDocs(service, toGatewayView(service, it)) }
                    .onErrorResume { error ->
                        log.warn("{} 문서를 가져오지 못해 전체 문서에서 뺍니다. 원인: {}", service.name, error.message)
                        Mono.just(LoadedDocs(service, null))
                    }
            }
            .collectList()
            .map { merge(it) }

    private fun fetch(service: ApiDocsService): Mono<Map<String, Any?>> {
        val baseUrl = environment.resolvePlaceholders(service.urlPlaceholder).trimEnd('/')
        return webClient.get()
            .uri(baseUrl + ApiDocs.DOCS_PATH)
            .retrieve()
            .bodyToMono(ByteArray::class.java)
            .timeout(timeout)
            .map { bytes ->
                @Suppress("UNCHECKED_CAST")
                jsonMapper.readValue(bytes, Map::class.java) as Map<String, Any?>
            }
    }

    private fun toGatewayView(service: ApiDocsService, docs: Map<String, Any?>): Map<String, Any?> {
        if (!service.rewritesPaths) return docs
        val result = LinkedHashMap(docs)
        result["servers"] = listOf(mapOf("url" to "/"))
        result["paths"] = asMap(docs["paths"]).entries.associate { (path, item) ->
            service.gatewayPath(path) to withBearerSecurity(item)
        }
        val components = LinkedHashMap(asMap(docs["components"]))
        components["securitySchemes"] = mapOf(ApiDocs.SECURITY_SCHEME to bearerScheme())
        result["components"] = components
        result["security"] = listOf(mapOf(ApiDocs.SECURITY_SCHEME to emptyList<String>()))
        return result
    }

    private fun withBearerSecurity(pathItem: Any?): Any? {
        val item = asMap(pathItem)
        return item.mapValues { (_, operation) ->
            if (operation is Map<*, *> && operation.containsKey("security")) {
                LinkedHashMap(asMap(operation)).apply {
                    put("security", listOf(mapOf(ApiDocs.SECURITY_SCHEME to emptyList<String>())))
                }
            } else {
                operation
            }
        }
    }

    private fun merge(loaded: List<LoadedDocs>): Map<String, Any?> {
        val paths = LinkedHashMap<String, Any?>()
        val tags = mutableListOf<Map<String, Any?>>()
        val components = LinkedHashMap<String, MutableMap<String, Any?>>()
        loaded.forEach { (service, docs) ->
            if (docs == null) return@forEach
            val renamed = renameComponents(service, docs)
            val tagNames = mutableSetOf<String>()
            asList(renamed["tags"]).forEach { tag ->
                val tagMap = asMap(tag)
                val name = tagMap["name"] as? String ?: return@forEach
                tagNames += name
                tags += LinkedHashMap(tagMap).apply { put("name", tagName(service, name)) }
            }
            asMap(renamed["paths"]).forEach { (path, item) ->
                if (paths.containsKey(path)) {
                    log.warn("{} 문서의 주소 {} 가 다른 서비스와 겹쳐 전체 문서에서 뺍니다.", service.name, path)
                    return@forEach
                }
                paths[path] = retagPathItem(service, item, tagNames, tags)
            }
            asMap(renamed["components"]).forEach { (type, entries) ->
                if (type == "securitySchemes") return@forEach
                components.getOrPut(type) { LinkedHashMap() }.putAll(asMap(entries))
            }
        }
        val allComponents = LinkedHashMap<String, Any?>(components)
        allComponents["securitySchemes"] = mapOf(ApiDocs.SECURITY_SCHEME to bearerScheme())
        return linkedMapOf(
            "openapi" to "3.1.0",
            "info" to linkedMapOf(
                "title" to ApiDocsServices.ALL_DISPLAY_NAME,
                "description" to description(loaded),
                "version" to "v1",
            ),
            "servers" to listOf(mapOf("url" to "/")),
            "security" to listOf(mapOf(ApiDocs.SECURITY_SCHEME to emptyList<String>())),
            "tags" to tags,
            "paths" to paths,
            "components" to allComponents,
        )
    }

    private fun retagPathItem(
        service: ApiDocsService,
        item: Any?,
        knownTags: MutableSet<String>,
        tags: MutableList<Map<String, Any?>>,
    ): Any? = asMap(item).mapValues { (method, operation) ->
        if (method !in HTTP_METHODS || operation !is Map<*, *>) return@mapValues operation
        val copy = LinkedHashMap(asMap(operation))
        val original = asList(copy["tags"]).mapNotNull { it as? String }.ifEmpty { listOf(service.displayName) }
        original.forEach { name ->
            if (knownTags.add(name)) {
                tags += linkedMapOf("name" to tagName(service, name), "description" to "${service.displayName}의 주소입니다.")
            }
        }
        copy["tags"] = original.map { tagName(service, it) }
        (copy["operationId"] as? String)?.let { copy["operationId"] = "${service.schemaPrefix}_$it" }
        copy
    }

    private fun renameComponents(service: ApiDocsService, docs: Map<String, Any?>): Map<String, Any?> {
        val renames = mutableMapOf<String, String>()
        val components = asMap(docs["components"])
        val renamedComponents = LinkedHashMap<String, Any?>()
        components.forEach { (type, entries) ->
            if (type == "securitySchemes") {
                renamedComponents[type] = entries
                return@forEach
            }
            renamedComponents[type] = asMap(entries).entries.associate { (name, value) ->
                val newName = service.schemaPrefix + name
                renames["#/components/$type/$name"] = "#/components/$type/$newName"
                newName to value
            }
        }
        val withComponents = LinkedHashMap(docs).apply { put("components", renamedComponents) }
        @Suppress("UNCHECKED_CAST")
        return rewriteRefs(withComponents, renames) as Map<String, Any?>
    }

    private fun rewriteRefs(node: Any?, renames: Map<String, String>): Any? = when (node) {
        is Map<*, *> -> node.entries.associateTo(LinkedHashMap<String, Any?>()) { (key, value) ->
            val name = key.toString()
            if (name == "\$ref" && value is String) name to (renames[value] ?: value) else name to rewriteRefs(value, renames)
        }
        is List<*> -> node.map { rewriteRefs(it, renames) }
        else -> node
    }

    private fun description(loaded: List<LoadedDocs>): String {
        val ready = loaded.filter { it.docs != null }.joinToString(", ") { it.service.displayName }
        val missing = loaded.filter { it.docs == null }.map { it.service.displayName }
        val base = "aibo 백오피스의 모든 서비스 API를 한 문서로 모은 것입니다. 태그 이름 앞에 서비스 이름이 붙어 있고 데이터 이름 앞에도 서비스 이름이 붙어 있습니다. " +
            "로그인으로 받은 액세스 토큰을 Authorize 버튼에 넣으면 이 화면에서 gateway를 거쳐 바로 호출할 수 있습니다. " +
            "content-meta 주소는 gateway를 거치도록 앞에 /api/content가 붙어 있고 운영 토큰은 gateway가 대신 붙입니다. " +
            "들어 있는 서비스는 $ready 입니다."
        return if (missing.isEmpty()) base else "$base 지금 응답하지 않아 빠진 서비스는 ${missing.joinToString(", ")} 입니다."
    }

    private fun tagName(service: ApiDocsService, tag: String): String = "${service.name} · $tag"

    private fun bearerScheme(): Map<String, Any?> = linkedMapOf(
        "type" to "http",
        "scheme" to "bearer",
        "bearerFormat" to "JWT",
        "description" to "로그인 주소 /api/auth/login 으로 받은 액세스 토큰을 넣습니다.",
    )

    private data class LoadedDocs(val service: ApiDocsService, val docs: Map<String, Any?>?)

    companion object {
        private val log = LoggerFactory.getLogger(ApiDocsAggregator::class.java)
        private val HTTP_METHODS = setOf("get", "put", "post", "delete", "options", "head", "patch", "trace")

        @Suppress("UNCHECKED_CAST")
        private fun asMap(value: Any?): Map<String, Any?> = (value as? Map<String, Any?>) ?: emptyMap()

        private fun asList(value: Any?): List<Any?> = (value as? List<*>) ?: emptyList()
    }
}
