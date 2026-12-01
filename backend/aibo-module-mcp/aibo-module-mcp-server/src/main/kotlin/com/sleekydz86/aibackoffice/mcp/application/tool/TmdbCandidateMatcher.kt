package com.sleekydz86.aibackoffice.mcp.application.tool

data class TitleFacts(
    val titleId: Long,
    val titleType: String?,
    val originalTitle: String?,
    val localTitles: List<String>,
    val releaseYear: Int?,
    val runtimeMin: Int?,
    val externalIds: Map<String, String>,
) {
    val tmdbProvider: String get() = if (titleType == SERIES) TmdbCandidateMatcher.TMDB_TV else TmdbCandidateMatcher.TMDB_MOVIE

    val searchType: String get() = if (titleType == SERIES) SERIES else MOVIE

    fun tmdbLink(): Pair<String, String>? =
        TmdbCandidateMatcher.TMDB_PROVIDERS.firstNotNullOfOrNull { provider -> externalIds[provider]?.let { provider to it } }

    companion object {
        const val SERIES = "SERIES"
        const val MOVIE = "MOVIE"
    }
}

data class TmdbCandidateFacts(
    val provider: String,
    val tmdbId: String,
    val title: String?,
    val originalTitle: String?,
    val releaseYear: Int?,
    val linkedTitleId: Long?,
)

enum class MatchDecision { LINK, HOLD, ALREADY_LINKED }

data class CandidateEvidence(
    val provider: String,
    val tmdbId: String,
    val releaseYear: Int?,
    val linkedTitleId: Long?,
    val strong: Boolean,
    val matched: List<String>,
    val differs: List<String>,
    val unchecked: List<String>,
) {
    fun toData(): Map<String, Any?> = mapOf(
        "provider" to provider,
        "tmdbId" to tmdbId,
        "releaseYear" to releaseYear,
        "linkedTitleId" to linkedTitleId,
        "strong" to strong,
        "matched" to matched,
        "differs" to differs,
        "unchecked" to unchecked,
    )
}

data class MatchResult(
    val titleId: Long,
    val decision: MatchDecision,
    val recommendedProvider: String?,
    val recommendedTmdbId: String?,
    val reason: String,
    val candidates: List<CandidateEvidence>,
) {
    val recommended: CandidateEvidence?
        get() = candidates.firstOrNull { it.provider == recommendedProvider && it.tmdbId == recommendedTmdbId }
}

object TmdbCandidateMatcher {

    const val TMDB_MOVIE = "TMDB_MOVIE"
    const val TMDB_TV = "TMDB_TV"
    val TMDB_PROVIDERS = listOf(TMDB_MOVIE, TMDB_TV)

    private val NOT_LETTER = Regex("[^\\p{L}\\p{N}]")

    fun match(title: TitleFacts, candidates: List<TmdbCandidateFacts>): MatchResult {
        val evidence = candidates.map { evidence(title, it) }
        val link = title.tmdbLink()
        if (link != null) {
            return MatchResult(
                title.titleId,
                MatchDecision.ALREADY_LINKED,
                null,
                null,
                "이미 ${link.first} ${link.second} 가 연결된 작품이라 새 후보를 제안하지 않습니다.",
                evidence,
            )
        }
        val strong = evidence.filter { it.strong }
        return when {
            strong.size == 1 -> MatchResult(
                title.titleId,
                MatchDecision.LINK,
                strong.single().provider,
                strong.single().tmdbId,
                "제목과 개봉 연도가 맞고 다른 작품에 연결되지 않은 후보가 하나뿐입니다.",
                evidence,
            )
            strong.size > 1 -> hold(title, "제목과 개봉 연도가 맞는 후보가 ${strong.size}건이라 하나를 고르지 못해 보류합니다.", evidence)
            evidence.isEmpty() -> hold(title, "TMDB 후보가 없어 보류합니다.", evidence)
            title.releaseYear == null -> hold(title, "우리 작품의 개봉일이 없어 후보를 확신할 수 없어 보류합니다.", evidence)
            else -> hold(title, "제목과 개봉 연도가 모두 맞는 후보가 없어 확신이 낮으므로 보류합니다.", evidence)
        }
    }

    fun normalize(value: String?): String = value?.trim()?.lowercase()?.replace(NOT_LETTER, "").orEmpty()

    private fun hold(title: TitleFacts, reason: String, evidence: List<CandidateEvidence>) =
        MatchResult(title.titleId, MatchDecision.HOLD, null, null, reason, evidence)

    private fun evidence(title: TitleFacts, candidate: TmdbCandidateFacts): CandidateEvidence {
        val matched = mutableListOf<String>()
        val differs = mutableListOf<String>()
        val unchecked = mutableListOf<String>()

        val names = listOfNotNull(candidate.title, candidate.originalTitle).map(::normalize).filter { it.isNotEmpty() }.toSet()
        val original = normalize(title.originalTitle)
        val locals = title.localTitles.map(::normalize).filter { it.isNotEmpty() }.toSet()
        val originalSame = original.isNotEmpty() && original in names
        val localSame = locals.any { it in names }
        if (originalSame) matched += "원제가 같습니다"
        if (localSame) matched += "현지화 제목이 같습니다"
        val titleSame = originalSame || localSame
        if (!titleSame) differs += "제목이 다릅니다"

        val yearSame = when {
            title.releaseYear == null -> {
                unchecked += "우리 작품에 개봉일이 없어 개봉 연도를 확인 못 함"
                false
            }
            candidate.releaseYear == null -> {
                unchecked += "후보에 개봉일이 없어 개봉 연도를 확인 못 함"
                false
            }
            title.releaseYear == candidate.releaseYear -> {
                matched += "개봉 연도가 같습니다 ${title.releaseYear}"
                true
            }
            else -> {
                differs += "개봉 연도가 다릅니다 ${title.releaseYear} 과 ${candidate.releaseYear}"
                false
            }
        }

        unchecked += if (title.runtimeMin == null) {
            "상영 시간은 우리 작품에도 없고 TMDB 검색 결과에도 없어 확인 못 함"
        } else {
            "상영 시간 ${title.runtimeMin}분은 TMDB 검색 결과에 없어 확인 못 함"
        }

        val linkedElsewhere = candidate.linkedTitleId != null && candidate.linkedTitleId != title.titleId
        if (linkedElsewhere) differs += "다른 작품 ${candidate.linkedTitleId}번에 이미 연결된 후보입니다"

        return CandidateEvidence(
            provider = candidate.provider,
            tmdbId = candidate.tmdbId,
            releaseYear = candidate.releaseYear,
            linkedTitleId = candidate.linkedTitleId,
            strong = titleSame && yearSame && !linkedElsewhere,
            matched = matched,
            differs = differs,
            unchecked = unchecked,
        )
    }
}
