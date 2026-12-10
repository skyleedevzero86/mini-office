package com.sleekydz86.aibackoffice.mcp.application.tool

import kotlin.math.abs

data class TitleFacts(
    val titleId: Long,
    val titleType: String?,
    val originalTitle: String?,
    val localTitles: List<String>,
    val releaseYear: Int?,
    val runtimeMin: Int?,
    val externalIds: Map<String, String>,
    val originSystem: String? = null,
    val originKey: String? = null,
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
    val koreaReleaseYear: Int? = null,
    val runtimeMin: Int? = null,
    val imdbId: String? = null,
)

enum class MatchDecision { LINK, HOLD, ALREADY_LINKED }

data class CandidateEvidence(
    val provider: String,
    val tmdbId: String,
    val releaseYear: Int?,
    val koreaReleaseYear: Int?,
    val runtimeMin: Int?,
    val imdbId: String?,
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
        "koreaReleaseYear" to koreaReleaseYear,
        "runtimeMin" to runtimeMin,
        "imdbId" to imdbId,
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

    const val IMDB = "IMDB"
    const val RUNTIME_TOLERANCE_MIN = 10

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
                "제목과 개봉 연도가 맞거나 IMDb ID가 같고, 상영 시간과 IMDb ID가 어긋나지 않으며, 다른 작품에 연결되지 않은 후보가 하나뿐입니다.",
                evidence,
            )
            strong.size > 1 -> hold(title, "강한 후보가 ${strong.size}건이라 하나를 고르지 못해 보류합니다.", evidence)
            evidence.isEmpty() -> hold(title, "TMDB 후보가 없어 보류합니다.", evidence)
            title.releaseYear == null -> hold(title, "우리 작품의 개봉일이 없어 후보를 확신할 수 없어 보류합니다.", evidence)
            else -> hold(title, "제목과 개봉 연도가 모두 맞거나 IMDb ID가 같은 후보가 없어 확신이 낮으므로 보류합니다.", evidence)
        }
    }

    private fun yearDiffers(ourYear: Int, candidate: TmdbCandidateFacts): String {
        val years = listOfNotNull(candidate.releaseYear, candidate.koreaReleaseYear).distinct().joinToString(" 과 ")
        return if (candidate.koreaReleaseYear != null && candidate.koreaReleaseYear != candidate.releaseYear) {
            "개봉 연도가 다릅니다 $ourYear 과 $years 한국 개봉 연도까지 봤습니다"
        } else {
            "개봉 연도가 다릅니다 $ourYear 과 $years"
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
            candidate.releaseYear == null && candidate.koreaReleaseYear == null -> {
                unchecked += "후보에 개봉일이 없어 개봉 연도를 확인 못 함"
                false
            }
            title.releaseYear == candidate.releaseYear -> {
                matched += "개봉 연도가 같습니다 ${title.releaseYear}"
                true
            }
            title.releaseYear == candidate.koreaReleaseYear -> {
                matched += "한국 개봉 연도가 같습니다 ${title.releaseYear}"
                true
            }
            else -> {
                differs += yearDiffers(title.releaseYear, candidate)
                false
            }
        }

        val runtimeDiffers = when {
            title.runtimeMin == null && candidate.runtimeMin == null -> {
                unchecked += "상영 시간은 우리 작품에도 없고 TMDB 후보에도 없어 확인 못 함"
                false
            }
            title.runtimeMin == null -> {
                unchecked += "우리 작품에 상영 시간이 없어 확인 못 함"
                false
            }
            candidate.runtimeMin == null -> {
                unchecked += "상영 시간 ${title.runtimeMin}분은 TMDB 후보에 없어 확인 못 함"
                false
            }
            abs(title.runtimeMin - candidate.runtimeMin) <= RUNTIME_TOLERANCE_MIN -> {
                matched += "상영 시간이 비슷합니다 ${title.runtimeMin}분 과 ${candidate.runtimeMin}분"
                false
            }
            else -> {
                differs += "상영 시간이 ${RUNTIME_TOLERANCE_MIN}분 넘게 다릅니다 ${title.runtimeMin}분 과 ${candidate.runtimeMin}분"
                true
            }
        }

        val ourImdb = title.externalIds[IMDB]?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        val theirImdb = candidate.imdbId?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        val imdbSame = ourImdb != null && ourImdb == theirImdb
        val imdbDiffers = ourImdb != null && theirImdb != null && ourImdb != theirImdb
        when {
            imdbSame -> matched += "IMDb ID가 같습니다 ${candidate.imdbId}"
            imdbDiffers -> differs += "IMDb ID가 다릅니다 ${title.externalIds[IMDB]} 과 ${candidate.imdbId}"
            ourImdb == null && theirImdb != null -> unchecked += "우리 작품에 IMDb ID가 없어 확인 못 함"
            ourImdb != null -> unchecked += "TMDB 후보에 IMDb ID가 없어 확인 못 함"
        }

        val linkedElsewhere = candidate.linkedTitleId != null && candidate.linkedTitleId != title.titleId
        if (linkedElsewhere) differs += "다른 작품 ${candidate.linkedTitleId}번에 이미 연결된 후보입니다"

        return CandidateEvidence(
            provider = candidate.provider,
            tmdbId = candidate.tmdbId,
            releaseYear = candidate.releaseYear,
            koreaReleaseYear = candidate.koreaReleaseYear,
            runtimeMin = candidate.runtimeMin,
            imdbId = candidate.imdbId,
            linkedTitleId = candidate.linkedTitleId,
            strong = ((titleSame && yearSame) || imdbSame) && !runtimeDiffers && !imdbDiffers && !linkedElsewhere,
            matched = matched,
            differs = differs,
            unchecked = unchecked,
        )
    }
}
