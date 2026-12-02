package com.sleekydz86.aibackoffice.mcp.infrastructure.tool

import com.sleekydz86.aibackoffice.common.BusinessException
import com.sleekydz86.aibackoffice.common.ErrorCode
import com.sleekydz86.aibackoffice.framework.security.core.LoginUser
import com.sleekydz86.aibackoffice.mcp.application.tool.ChangeValues
import com.sleekydz86.aibackoffice.mcp.application.tool.MatchResult
import com.sleekydz86.aibackoffice.mcp.application.tool.TitleFacts
import com.sleekydz86.aibackoffice.mcp.application.tool.TmdbCandidateFacts
import com.sleekydz86.aibackoffice.mcp.application.tool.TmdbCandidateMatcher
import com.sleekydz86.aibackoffice.mcp.infrastructure.client.DownstreamClients

data class TmdbAdvice(
    val title: TitleFacts,
    val query: String,
    val year: Int?,
    val searchType: String,
    val candidates: List<Map<String, Any?>>,
    val result: MatchResult,
) {
    fun summary(): Map<String, Any?> = mapOf(
        "titleId" to title.titleId,
        "ours" to mapOf(
            "titleType" to title.titleType,
            "originalTitle" to title.originalTitle,
            "releaseYear" to title.releaseYear,
            "runtimeMin" to title.runtimeMin,
            "externalIds" to title.externalIds,
            "originSystem" to title.originSystem,
            "originKey" to title.originKey,
        ),
        "decision" to result.decision.name,
        "recommendedProvider" to result.recommendedProvider,
        "recommendedTmdbId" to result.recommendedTmdbId,
        "reason" to result.reason,
        "candidates" to result.candidates.map { it.toData() },
    )
}

class TmdbCandidateAdvisor(private val clients: DownstreamClients) {

    fun title(titleId: Long): TitleFacts = facts(titleId, clients.contentMeta().title(titleId))

    fun advise(user: LoginUser, title: TitleFacts, query: String? = null, year: Int? = null, searchType: String? = null): TmdbAdvice {
        val text = query ?: title.originalTitle?.trim()?.takeIf { it.isNotEmpty() }
            ?: throw BusinessException(ErrorCode.INVALID_STATE, "작품 ${title.titleId}번에 원제가 없어 TMDB 후보를 찾을 수 없습니다.")
        val searchYear = year ?: title.releaseYear
        val type = searchType ?: title.searchType
        val candidates = clients.contentMeta().tmdbSearch(clients.worker(user), type, text, searchYear)
        val result = TmdbCandidateMatcher.match(title, candidates.map(::candidate))
        return TmdbAdvice(title, text, searchYear, type, candidates, result)
    }

    private fun facts(titleId: Long, detail: Map<String, Any?>): TitleFacts {
        val title = (detail["title"] as? Map<*, *>)?.entries?.associate { it.key.toString() to it.value }
            ?: throw BusinessException(ErrorCode.NOT_FOUND, "작품 ${titleId}번의 기본 정보를 읽지 못했습니다.")
        val externalIds = ChangeValues.rows(detail, "externalIds")
            .mapNotNull { row ->
                val provider = row["provider"]?.toString()?.uppercase() ?: return@mapNotNull null
                val externalId = row["externalId"]?.toString() ?: return@mapNotNull null
                provider to externalId
            }
            .toMap()
        return TitleFacts(
            titleId = titleId,
            titleType = title["titleType"]?.toString()?.uppercase(),
            originalTitle = title["originalTitle"]?.toString(),
            localTitles = ChangeValues.rows(detail, "localizations").mapNotNull { it["localTitle"]?.toString() },
            releaseYear = year(title["releaseDate"]),
            runtimeMin = (title["runtimeMin"] as? Number)?.toInt() ?: title["runtimeMin"]?.toString()?.toIntOrNull(),
            externalIds = externalIds,
            originSystem = title["originSystem"]?.toString(),
            originKey = title["originKey"]?.toString(),
        )
    }

    private fun candidate(row: Map<String, Any?>): TmdbCandidateFacts = TmdbCandidateFacts(
        provider = row["provider"]?.toString()?.uppercase() ?: TmdbCandidateMatcher.TMDB_MOVIE,
        tmdbId = when (val id = row["tmdbId"]) {
            is Number -> id.toLong().toString()
            else -> id?.toString().orEmpty()
        },
        title = row["title"]?.toString(),
        originalTitle = row["originalTitle"]?.toString(),
        releaseYear = year(row["date"]),
        linkedTitleId = (row["linkedTitleId"] as? Number)?.toLong() ?: row["linkedTitleId"]?.toString()?.toLongOrNull(),
        koreaReleaseYear = year(row["koreaReleaseDate"]),
        runtimeMin = (row["runtimeMin"] as? Number)?.toInt() ?: row["runtimeMin"]?.toString()?.toIntOrNull(),
        imdbId = row["imdbId"]?.toString()?.trim()?.takeIf { it.isNotEmpty() },
    )

    private fun year(value: Any?): Int? = value?.toString()?.trim()?.takeIf { it.length >= 4 }?.take(4)?.toIntOrNull()
}
