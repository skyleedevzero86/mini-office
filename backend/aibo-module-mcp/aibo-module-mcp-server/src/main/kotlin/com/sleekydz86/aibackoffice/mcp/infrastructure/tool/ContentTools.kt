package com.sleekydz86.aibackoffice.mcp.infrastructure.tool

import com.sleekydz86.aibackoffice.common.BusinessException
import com.sleekydz86.aibackoffice.common.ErrorCode
import com.sleekydz86.aibackoffice.mcp.application.ChangeRecord
import com.sleekydz86.aibackoffice.mcp.application.tool.ChangeSnapshot
import com.sleekydz86.aibackoffice.mcp.application.tool.ChangeValues
import com.sleekydz86.aibackoffice.mcp.application.tool.MatchDecision
import com.sleekydz86.aibackoffice.mcp.application.tool.TmdbCandidateMatcher
import com.sleekydz86.aibackoffice.mcp.application.tool.RevertibleTool
import com.sleekydz86.aibackoffice.mcp.application.tool.ToolCall
import com.sleekydz86.aibackoffice.mcp.application.tool.ToolList
import com.sleekydz86.aibackoffice.mcp.application.tool.ToolOutput
import com.sleekydz86.aibackoffice.mcp.application.tool.ToolSchemas
import com.sleekydz86.aibackoffice.mcp.infrastructure.client.DownstreamClients
import com.sleekydz86.aibackoffice.mcp.infrastructure.client.ExternalIdRequest
import com.sleekydz86.aibackoffice.mcp.infrastructure.client.LocalizationRequest
import com.sleekydz86.aibackoffice.mcp.infrastructure.client.TmdbApplyRevertRequest
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component

object ContentValues {
    val PROVIDERS = setOf("TMDB_MOVIE", "TMDB_TV", "TMDB_PERSON", "IMDB", "KOBIS")
    val ENTITY_TYPES = setOf("TITLE", "SEASON", "EPISODE", "PERSON")
    val TMDB_TYPES = setOf("MOVIE", "TV")
    val OPERATIONS = setOf("C", "U", "D")
    const val DEFAULT_LANG = "ko"
    const val MAX_TEXT = 4000
}

@Component
class ContentSearchTitlesTool(private val clients: DownstreamClients) : BaseTool(
    "content_search_titles",
    "작품 검색",
    "content-meta 신규 메타에서 작품을 제목으로 찾는다. 읽기 원천이 NEW 일 때만 열린다.",
    ToolSchemas.obj(
        "query" to ToolSchemas.string("찾을 제목", 200),
        "lang" to ToolSchemas.string("제목 언어. 기본 ko", 10),
        "type" to ToolSchemas.string("작품 유형. 예 MOVIE, TV", 20),
        "genre" to ToolSchemas.string("장르 코드", 50),
        "status" to ToolSchemas.string("작품 상태", 30),
        ToolSchemas.limit(),
    ),
) {
    override fun execute(call: ToolCall): ToolOutput {
        val args = call.arguments
        val size = ToolList.limit(args.int("limit"))
        val page = clients.contentMeta().titles(
            args.string("query"),
            args.string("lang") ?: ContentValues.DEFAULT_LANG,
            args.string("type")?.uppercase(),
            args.string("genre"),
            args.string("status")?.uppercase(),
            0,
            size,
        )
        @Suppress("UNCHECKED_CAST")
        val items = page["items"] as? List<Map<String, Any?>> ?: emptyList()
        val total = (page["total"] as? Number)?.toLong() ?: items.size.toLong()
        return ToolResponses.listedUntrusted(ToolList.of(items, total), "작품 ${total}건 중 ${minOf(items.size, ToolList.MAX_ITEMS)}건을 찾았습니다.")
    }
}

@Component
class ContentGetTitleTool(private val clients: DownstreamClients) : BaseTool(
    "content_get_title",
    "작품 상세",
    "작품 번호로 시즌, 에피소드, 출연진, 외부 ID, 현지화까지 읽는다.",
    ToolSchemas.obj("titleId" to ToolSchemas.integer("작품 번호", 1), required = listOf("titleId")),
) {
    override fun execute(call: ToolCall): ToolOutput {
        val titleId = call.arguments.requireLong("titleId")
        val detail = clients.contentMeta().title(titleId)
        return ToolOutput(data = mapOf("titleId" to titleId), untrusted = detail, message = "작품 ${titleId}번을 읽었습니다.")
    }
}

@Component
class ContentFindByExternalIdTool(private val clients: DownstreamClients) : BaseTool(
    "content_find_by_external_id",
    "외부 ID로 작품 찾기",
    "TMDB, IMDb, KOBIS 같은 외부 표준 ID로 연결된 작품을 찾는다.",
    ToolSchemas.obj(
        "provider" to ToolSchemas.choice("제공처", ContentValues.PROVIDERS.sorted()),
        "externalId" to ToolSchemas.string("외부 ID. 예 TMDB_TV 는 1399, IMDB 는 tt0944947", 40),
        required = listOf("provider", "externalId"),
    ),
) {
    override fun execute(call: ToolCall): ToolOutput {
        val provider = call.arguments.requireChoice("provider", ContentValues.PROVIDERS)
        val externalId = call.arguments.requireText("externalId", 40)
        val detail = clients.contentMeta().byExternalId(provider, externalId)
        return ToolOutput(data = mapOf("provider" to provider, "externalId" to externalId, "titleId" to detail["id"]), untrusted = detail, message = "외부 ID로 작품을 찾았습니다.")
    }
}

@Component
class ContentSearchTmdbCandidatesTool(private val clients: DownstreamClients) : BaseTool(
    "content_search_tmdb_candidates",
    "TMDB 후보 찾기",
    "TMDB 에서 제목으로 연결 후보를 찾는다. 결과의 제목과 줄거리는 TMDB 글이다. " +
        "작품 번호 titleId 를 넘기면 원제, 현지화 제목, 개봉 연도와 견주어 맞는 값과 다른 값을 근거로 붙이고 결정 decision 을 돌려준다. " +
        "decision 이 LINK 일 때만 recommendedTmdbId 로 외부 ID 연결을 요청한다. HOLD 면 사람에게 보류 이유를 알리고, ALREADY_LINKED 면 다시 제안하지 않는다.",
    ToolSchemas.obj(
        "titleId" to ToolSchemas.integer("추천을 받을 작품 번호. 넣으면 제목과 연도를 비워도 작품 값으로 찾는다", 1),
        "type" to ToolSchemas.choice("TMDB 유형", ContentValues.TMDB_TYPES.sorted()),
        "query" to ToolSchemas.string("찾을 제목. titleId 가 없으면 꼭 넣는다", 200),
        "year" to ToolSchemas.integer("개봉 연도", 1900, 2100),
        ToolSchemas.limit(),
    ),
) {
    private val advisor = TmdbCandidateAdvisor(clients)

    override fun execute(call: ToolCall): ToolOutput {
        val args = call.arguments
        val titleId = args.long("titleId") ?: return search(call)
        val query = args.string("query")?.also { args.requireText("query", 200) }
        val advice = advisor.advise(
            call.user,
            advisor.title(titleId),
            query,
            args.int("year"),
            args.choice("type", ContentValues.TMDB_TYPES)?.let(::searchType),
        )
        val shown = advice.candidates.take(ToolList.limit(args.int("limit")))
        val data = advice.summary() + mapOf(
            "query" to advice.query,
            "year" to advice.year,
            "type" to advice.searchType,
            "total" to advice.candidates.size,
            "shown" to shown.size,
        )
        return ToolOutput(
            data = data,
            untrusted = shown,
            message = "작품 ${titleId}번의 TMDB 후보 ${advice.candidates.size}건을 견주었습니다. 결정은 ${advice.result.decision.name} 입니다. ${advice.result.reason}",
        )
    }

    private fun search(call: ToolCall): ToolOutput {
        val args = call.arguments
        val candidates = clients.contentMeta().tmdbSearch(
            clients.worker(call.user),
            searchType(args.choice("type", ContentValues.TMDB_TYPES) ?: "MOVIE"),
            args.requireText("query", 200),
            args.int("year"),
        )
        val list = ToolList.of(candidates.take(ToolList.limit(args.int("limit"))), candidates.size.toLong())
        return ToolResponses.listedUntrusted(list, "TMDB 후보 ${candidates.size}건을 찾았습니다.")
    }

    private fun searchType(type: String): String = if (type == "TV") "SERIES" else "MOVIE"
}

@Component
class ContentLinkExternalIdTool(private val clients: DownstreamClients) : BaseTool(
    "content_link_external_id",
    "외부 ID 연결",
    "작품, 시즌, 에피소드, 인물에 외부 표준 ID를 새로 연결한다. 승인을 거친 뒤에만 실행된다. 이미 연결된 ID는 바꾸지 않는다. " +
        "작품에 TMDB_MOVIE 나 TMDB_TV 를 연결할 때는 content_search_tmdb_candidates 에 titleId 를 넘겨 decision 이 LINK 로 나온 recommendedTmdbId 만 받는다. " +
        "TMDB 가 이미 연결된 작품, 후보가 둘 이상이거나 확신이 낮아 보류된 작품, 추천과 다른 ID는 승인 요청을 만들지 않고 거절한다.",
    ToolSchemas.obj(
        "entityType" to ToolSchemas.choice("대상 유형", ContentValues.ENTITY_TYPES.sorted()),
        "entityId" to ToolSchemas.integer("대상 번호", 1),
        "provider" to ToolSchemas.choice("제공처", ContentValues.PROVIDERS.sorted()),
        "externalId" to ToolSchemas.string("연결할 외부 ID", 40),
        ToolSchemas.reason(),
        required = listOf("entityType", "entityId", "provider", "externalId"),
    ),
), RevertibleTool {
    private val advisor = TmdbCandidateAdvisor(clients)
    private val log = LoggerFactory.getLogger(javaClass)

    override fun precheck(call: ToolCall) {
        val request = request(call)
        if (!tmdbTitle(request)) return
        val title = advisor.title(request.entityId)
        title.tmdbLink()?.let { (provider, externalId) ->
            throw BusinessException(
                ErrorCode.CONFLICT,
                "이미 TMDB가 연결된 작품입니다. 작품 ${request.entityId}번에는 $provider $externalId 가 있어 새로 연결하지 않습니다.",
            )
        }
        val result = advisor.advise(call.user, title).result
        if (result.decision != MatchDecision.LINK) {
            throw BusinessException(ErrorCode.INVALID_STATE, "작품 ${request.entityId}번은 연결을 보류합니다. ${result.reason}")
        }
        if (result.recommendedProvider != request.provider || result.recommendedTmdbId != request.externalId) {
            throw BusinessException(
                ErrorCode.VALIDATION_FAILED,
                "요청한 ${request.provider} ${request.externalId} 는 추천 후보가 아닙니다. 작품 ${request.entityId}번의 추천 후보는 ${result.recommendedProvider} ${result.recommendedTmdbId} 입니다.",
            )
        }
    }

    override fun execute(call: ToolCall): ToolOutput {
        val request = request(call)
        val evidence = if (tmdbTitle(request)) evidence(call, request) else emptyMap()
        clients.contentMeta().externalId(clients.worker(call.user), request)
        return ToolOutput(
            data = ToolResponses.pick(mapOf("entityType" to request.entityType, "entityId" to request.entityId, "provider" to request.provider, "externalId" to request.externalId), "entityType", "entityId", "provider", "externalId") + evidence,
            message = "${request.entityType} ${request.entityId}번에 ${request.provider} ${request.externalId} 를 연결했습니다.",
        )
    }

    private fun tmdbTitle(request: ExternalIdRequest): Boolean =
        request.entityType == TITLE && request.provider in TmdbCandidateMatcher.TMDB_PROVIDERS

    private fun evidence(call: ToolCall, request: ExternalIdRequest): Map<String, Any?> {
        val advice = try {
            advisor.advise(call.user, advisor.title(request.entityId))
        } catch (error: Exception) {
            log.warn("연결 근거를 다시 읽지 못했지만 승인된 연결은 그대로 진행합니다. 작품={} 외부 ID={}", request.entityId, request.externalId, error)
            return mapOf("titleId" to request.entityId, "tmdbId" to request.externalId)
        }
        val chosen = advice.result.candidates.firstOrNull { it.provider == request.provider && it.tmdbId == request.externalId }
        return mapOf(
            "titleId" to request.entityId,
            "tmdbId" to request.externalId,
            "decision" to advice.result.decision.name,
            "reason" to advice.result.reason,
            "evidence" to chosen?.toData(),
        )
    }

    override fun snapshot(call: ToolCall): ChangeSnapshot? {
        val request = request(call)
        if (request.entityType != TITLE) return null
        return ChangeSnapshot(TARGET_TYPE, "${request.entityId}:${request.provider}", link(request.entityId, request.provider))
    }

    override fun verifyUnchanged(call: ToolCall, record: ChangeRecord) {
        ChangeValues.requireSame(link(ChangeValues.long(record.afterValue, "entityId"), ChangeValues.string(record.afterValue, "provider")), record)
    }

    override fun revert(call: ToolCall, record: ChangeRecord): ToolOutput {
        val after = record.afterValue
        if (ChangeValues.present(record.beforeValue) || !ChangeValues.present(after)) {
            throw BusinessException(ErrorCode.INVALID_STATE, "연결하기 전에도 같은 제공처 ID가 있었거나 연결된 ID가 없어서 끊을 연결이 없습니다.")
        }
        val request = ExternalIdRequest(
            operation = "D",
            entityType = TITLE,
            entityId = ChangeValues.long(after, "entityId"),
            provider = ChangeValues.string(after, "provider"),
            externalId = ChangeValues.string(after, "externalId"),
        )
        clients.contentMeta().externalId(clients.worker(call.user), request)
        return ToolOutput(
            data = mapOf("entityType" to request.entityType, "entityId" to request.entityId, "provider" to request.provider, "externalId" to request.externalId),
            message = "작품 ${request.entityId}번에 연결한 ${request.provider} ${request.externalId} 를 끊었습니다.",
        )
    }

    private fun link(titleId: Long, provider: String): Map<String, Any?> {
        val found = ChangeValues.rows(clients.contentMeta().title(titleId), "externalIds")
            .firstOrNull { it["provider"]?.toString()?.uppercase() == provider }
        return mapOf(
            "entityType" to TITLE,
            "entityId" to titleId,
            "provider" to provider,
            ChangeValues.PRESENT to (found != null),
            "externalId" to found?.get("externalId"),
        )
    }

    private fun request(call: ToolCall): ExternalIdRequest {
        val args = call.arguments
        return ExternalIdRequest(
            operation = "C",
            entityType = args.requireChoice("entityType", ContentValues.ENTITY_TYPES),
            entityId = args.requireLong("entityId"),
            provider = args.requireChoice("provider", ContentValues.PROVIDERS),
            externalId = args.requireText("externalId", 40),
        )
    }

    companion object {
        const val TARGET_TYPE = "EXTERNAL_ID"
        private const val TITLE = "TITLE"
    }
}

@Component
class ContentUpdateLocalizationTool(private val clients: DownstreamClients) : BaseTool(
    "content_update_localization",
    "현지화 고치기",
    "작품의 언어별 제목과 줄거리를 등록 C, 수정 U, 삭제 D 한다. 사람이 직접 넣은 MANUAL 값은 content-meta 가 지킨다. 부르면 바로 바꾸지 않고 승인 요청을 만든다.",
    ToolSchemas.obj(
        "operation" to ToolSchemas.choice("작업", ContentValues.OPERATIONS.sorted()),
        "titleId" to ToolSchemas.integer("작품 번호", 1),
        "langCode" to ToolSchemas.string("언어 코드. 예 ko, en", 10),
        "localTitle" to ToolSchemas.string("그 언어의 제목", 500),
        "overview" to ToolSchemas.string("그 언어의 줄거리", ContentValues.MAX_TEXT),
        "reason" to ToolSchemas.string("바꾸는 이유. 승인자에게도 보인다", 2000),
        required = listOf("operation", "titleId", "langCode", "reason"),
    ),
), RevertibleTool {
    override fun execute(call: ToolCall): ToolOutput {
        val args = call.arguments
        val request = LocalizationRequest(
            operation = args.requireChoice("operation", ContentValues.OPERATIONS),
            titleId = args.requireLong("titleId"),
            langCode = args.requireText("langCode", 10).lowercase(),
            localTitle = args.string("localTitle"),
            overview = args.string("overview"),
        )
        clients.contentMeta().localization(clients.worker(call.user), request)
        return ToolOutput(
            data = mapOf("operation" to request.operation, "titleId" to request.titleId, "langCode" to request.langCode),
            message = "작품 ${request.titleId}번 ${request.langCode} 현지화를 반영했습니다.",
        )
    }

    override fun snapshot(call: ToolCall): ChangeSnapshot {
        val titleId = call.arguments.requireLong("titleId")
        val langCode = call.arguments.requireText("langCode", 10).lowercase()
        return ChangeSnapshot(TARGET_TYPE, "$titleId:$langCode", localization(titleId, langCode))
    }

    override fun verifyUnchanged(call: ToolCall, record: ChangeRecord) {
        ChangeValues.requireSame(localization(ChangeValues.long(record.afterValue, "titleId"), ChangeValues.string(record.afterValue, "langCode")), record)
    }

    override fun revert(call: ToolCall, record: ChangeRecord): ToolOutput {
        val before = record.beforeValue
            ?: throw BusinessException(ErrorCode.INVALID_STATE, "바꾸기 전 값이 남아 있지 않아 되돌릴 수 없습니다.")
        val operation = when {
            !ChangeValues.present(before) -> "D"
            ChangeValues.present(record.afterValue) -> "U"
            else -> "C"
        }
        val restored = operation != "D"
        val request = LocalizationRequest(
            operation = operation,
            titleId = ChangeValues.long(record.afterValue, "titleId"),
            langCode = ChangeValues.string(record.afterValue, "langCode"),
            localTitle = if (restored) before["localTitle"]?.toString() else null,
            overview = if (restored) before["overview"]?.toString() else null,
        )
        clients.contentMeta().localization(clients.worker(call.user), request)
        return ToolOutput(
            data = mapOf("operation" to request.operation, "titleId" to request.titleId, "langCode" to request.langCode),
            message = "작품 ${request.titleId}번 ${request.langCode} 현지화를 바꾸기 전 값으로 되돌렸습니다.",
        )
    }

    private fun localization(titleId: Long, langCode: String): Map<String, Any?> {
        val found = ChangeValues.rows(clients.contentMeta().title(titleId), "localizations")
            .firstOrNull { it["langCode"]?.toString()?.lowercase() == langCode }
        return mapOf(
            "titleId" to titleId,
            "langCode" to langCode,
            ChangeValues.PRESENT to (found != null),
            "localTitle" to found?.get("localTitle"),
            "overview" to found?.get("overview"),
        )
    }

    companion object {
        const val TARGET_TYPE = "LOCALIZATION"
    }
}

@Component
class ContentDraftLocalizationTool(private val clients: DownstreamClients) : BaseTool(
    "content_draft_localization",
    "현지화 변경 초안 만들기",
    "작품의 언어별 제목과 줄거리를 바꾸자는 초안을 승인 요청으로 남긴다. 등록과 수정은 바뀐 뒤의 제목과 줄거리를 모두 넣고, 넣지 않은 줄거리는 비워진다. 수정과 삭제는 content_get_title 로 읽은 지금 값을 expectedLocalTitle 과 expectedOverview 에 그대로 넣는다. 승인한 뒤 실행 직전에 지금 값이 그대로인지 다시 보고, 그 사이 바뀌었으면 반영하지 않는다. 반영한 뒤에는 revert_change 로 되돌릴 수 있다.",
    ToolSchemas.obj(
        "operation" to ToolSchemas.choice("작업", ContentValues.OPERATIONS.sorted()),
        "titleId" to ToolSchemas.integer("작품 번호", 1),
        "langCode" to ToolSchemas.string("언어 코드. 예 ko, en", 10),
        "localTitle" to ToolSchemas.string("그 언어의 제목", 500),
        "overview" to ToolSchemas.string("그 언어의 줄거리", ContentValues.MAX_TEXT),
        "expectedLocalTitle" to ToolSchemas.string("수정이나 삭제 전 지금 제목", 500),
        "expectedOverview" to ToolSchemas.string("수정이나 삭제 전 지금 줄거리", ContentValues.MAX_TEXT),
        ToolSchemas.reason(),
        required = listOf("operation", "titleId", "langCode", "reason"),
    ),
), RevertibleTool {
    private val apply = ContentUpdateLocalizationTool(clients)

    override fun precheck(call: ToolCall) {
        val args = call.arguments
        val operation = args.requireChoice("operation", ContentValues.OPERATIONS)
        val langCode = args.requireText("langCode", 10).lowercase()
        if (operation != "D" && args.string("localTitle").isNullOrBlank()) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED, "등록이나 수정 초안에는 바뀐 뒤의 제목이 있어야 합니다.")
        }
        val current = ChangeValues.rows(clients.contentMeta().title(args.requireLong("titleId")), "localizations")
            .firstOrNull { it["langCode"]?.toString()?.lowercase() == langCode }
        if (operation == "C" && current != null) {
            throw BusinessException(ErrorCode.CONFLICT, "이 작품에는 $langCode 현지화가 이미 있습니다. 수정 초안으로 올리세요.")
        }
        if (operation != "C" && current == null) {
            throw BusinessException(ErrorCode.CONFLICT, "이 작품에는 $langCode 현지화가 없습니다. 등록 초안으로 올리세요.")
        }
        if (current != null && (text(current["localTitle"]) != text(args.string("expectedLocalTitle")) || text(current["overview"]) != text(args.string("expectedOverview")))) {
            throw BusinessException(ErrorCode.CONFLICT, "초안을 올린 뒤나 읽은 뒤에 현지화가 바뀌었습니다. 지금 값을 다시 읽고 초안을 새로 올리세요.")
        }
    }

    private fun text(value: Any?): String = value?.toString()?.trim().orEmpty()

    override fun execute(call: ToolCall): ToolOutput {
        val done = apply.execute(call)
        return done.copy(message = "승인을 거쳐 ${done.message}")
    }

    override fun snapshot(call: ToolCall): ChangeSnapshot = apply.snapshot(call)

    override fun verifyUnchanged(call: ToolCall, record: ChangeRecord) = apply.verifyUnchanged(call, record)

    override fun revert(call: ToolCall, record: ChangeRecord): ToolOutput = apply.revert(call, record)
}

@Component
class ContentApplyTmdbTool(private val clients: DownstreamClients) : BaseTool(
    "content_apply_tmdb",
    "TMDB 반영",
    "연결된 TMDB 정보로 포스터, IMDb ID, 영어 현지화만 채운다. 원제, 개봉일, 상영 시간, 상태는 바꾸지 않는다.",
    ToolSchemas.obj("titleId" to ToolSchemas.integer("작품 번호", 1), required = listOf("titleId")),
), RevertibleTool {
    override fun execute(call: ToolCall): ToolOutput {
        val titleId = call.arguments.requireLong("titleId")
        val result = clients.contentMeta().applyTmdb(clients.worker(call.user), titleId)
        return ToolOutput(data = result, message = "작품 ${titleId}번에 TMDB 정보를 반영했습니다.")
    }

    override fun snapshot(call: ToolCall): ChangeSnapshot {
        val titleId = call.arguments.requireLong("titleId")
        return ChangeSnapshot(TARGET_TYPE, titleId.toString(), state(titleId))
    }

    override fun verifyUnchanged(call: ToolCall, record: ChangeRecord) {
        ChangeValues.requireSame(state(ChangeValues.long(record.afterValue, "titleId")), record)
    }

    override fun revert(call: ToolCall, record: ChangeRecord): ToolOutput {
        val before = record.beforeValue
            ?: throw BusinessException(ErrorCode.INVALID_STATE, "바꾸기 전 값이 남아 있지 않아 되돌릴 수 없습니다.")
        val titleId = ChangeValues.long(record.afterValue, "titleId")
        val request = TmdbApplyRevertRequest(
            hadPoster = before["posterPath"] != null,
            posterPath = before["posterPath"]?.toString(),
            hadImdb = before["imdbId"] != null,
            hadEnglish = before["enTitle"] != null,
            englishTitle = before["enTitle"]?.toString(),
            englishOverview = before["enOverview"]?.toString(),
            englishSource = before["enSource"]?.toString(),
        )
        val result = clients.contentMeta().revertTmdbApply(clients.worker(call.user), titleId, request)
        return ToolOutput(data = result, message = "작품 ${titleId}번의 TMDB 반영을 바꾸기 전 값으로 되돌렸습니다.")
    }

    private fun state(titleId: Long): Map<String, Any?> {
        val detail = clients.contentMeta().title(titleId)
        val title = (detail["title"] as? Map<*, *>).orEmpty()
        val imdb = ChangeValues.rows(detail, "externalIds").firstOrNull { it["provider"]?.toString()?.uppercase() == "IMDB" }
        val english = ChangeValues.rows(detail, "localizations").firstOrNull { it["langCode"]?.toString()?.lowercase() == "en" }
        return mapOf(
            "titleId" to titleId,
            ChangeValues.PRESENT to true,
            "posterPath" to title["posterPath"],
            "imdbId" to imdb?.get("externalId"),
            "enTitle" to english?.get("localTitle"),
            "enOverview" to english?.get("overview"),
            "enSource" to english?.get("source"),
        )
    }

    companion object {
        const val TARGET_TYPE = "TMDB_APPLY"
    }
}

@Component
class ContentGetQualityReportTool(private val clients: DownstreamClients) : BaseTool(
    "content_get_quality_report",
    "품질 점검 결과",
    "content-meta 의 가장 최근 품질 점검 결과를 읽는다.",
    ToolSchemas.obj(),
) {
    override fun execute(call: ToolCall): ToolOutput =
        ToolOutput(data = clients.contentMeta().qualityLatest(clients.worker(call.user)), message = "최근 품질 점검 결과를 읽었습니다.")
}

@Component
class ContentGetMigrationStatusTool(private val clients: DownstreamClients) : BaseTool(
    "content_get_migration_status",
    "이관 상태",
    "읽기 원천, 가장 최근 대조 결과, 최근 이관 실행 다섯 건을 읽는다.",
    ToolSchemas.obj(),
) {
    override fun execute(call: ToolCall): ToolOutput {
        val api = clients.contentMeta()
        val worker = clients.worker(call.user)
        return ToolOutput(
            data = mapOf(
                "readSource" to api.readSource(worker),
                "latestVerify" to api.verifyLatest(worker),
                "recentRuns" to api.migrationRuns(worker, RECENT_RUNS),
            ),
            message = "이관 상태를 읽었습니다.",
        )
    }

    companion object {
        private const val RECENT_RUNS = 5
    }
}
