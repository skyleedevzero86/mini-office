package com.sleekydz86.aibackoffice.mcp.application.tool

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

class TmdbCandidateMatcherTest {

    private val dongju = TitleFacts(
        titleId = 4,
        titleType = "MOVIE",
        originalTitle = "동주",
        localTitles = listOf("DongJu; The Portrait of A Poet"),
        releaseYear = 2016,
        runtimeMin = 110,
        externalIds = emptyMap(),
    )

    private fun candidate(id: String, title: String, year: Int?, linkedTitleId: Long? = null) =
        TmdbCandidateFacts("TMDB_MOVIE", id, title, title, year, linkedTitleId)

    @Test
    @DisplayName("제목과 개봉 연도가 맞는 후보가 하나뿐이면 그 후보를 연결 추천한다")
    fun oneStrongLinks() {
        // when
        val result = TmdbCandidateMatcher.match(dongju, listOf(candidate("382336", " 동 주 ", 2016), candidate("999", "동주", 2015)))

        // then
        assertEquals(MatchDecision.LINK, result.decision)
        assertEquals("382336", result.recommendedTmdbId)
        assertEquals("TMDB_MOVIE", result.recommendedProvider)
        val best = result.recommended!!
        assertTrue(best.strong)
        assertTrue("원제가 같습니다" in best.matched)
        assertTrue("개봉 연도가 같습니다 2016" in best.matched)
        assertTrue(best.unchecked.any { it.contains("상영 시간") && it.contains("확인 못 함") })
        assertTrue("개봉 연도가 다릅니다 2016 과 2015" in result.candidates[1].differs)
    }

    @Test
    @DisplayName("맞는 후보가 둘 이상이면 고르지 않고 보류한다")
    fun twoStrongHolds() {
        // when
        val result = TmdbCandidateMatcher.match(dongju, listOf(candidate("382336", "동주", 2016), candidate("500", "동주", 2016)))

        // then
        assertEquals(MatchDecision.HOLD, result.decision)
        assertNull(result.recommendedTmdbId)
        assertTrue(result.reason.contains("2건"))
    }

    @Test
    @DisplayName("맞는 후보가 없거나 후보가 없으면 확신이 낮아 보류한다")
    fun noStrongHolds() {
        // when
        val weak = TmdbCandidateMatcher.match(dongju, listOf(candidate("1", "윤동주 평전", 2016), candidate("2", "동주", null)))
        val empty = TmdbCandidateMatcher.match(dongju, emptyList())

        // then
        assertEquals(MatchDecision.HOLD, weak.decision)
        assertTrue("제목이 다릅니다" in weak.candidates[0].differs)
        assertTrue(weak.candidates[1].unchecked.any { it.contains("후보에 개봉일이 없어") })
        assertEquals(MatchDecision.HOLD, empty.decision)
        assertTrue(empty.reason.contains("후보가 없어"))
    }

    @Test
    @DisplayName("이미 TMDB가 연결된 작품은 다시 제안하지 않는다")
    fun alreadyLinked() {
        // given
        val linked = dongju.copy(externalIds = mapOf("TMDB_MOVIE" to "382336", "KOBIS" to "20157432"))

        // when
        val result = TmdbCandidateMatcher.match(linked, listOf(candidate("382336", "동주", 2016)))

        // then
        assertEquals(MatchDecision.ALREADY_LINKED, result.decision)
        assertNull(result.recommendedTmdbId)
        assertTrue(result.reason.contains("TMDB_MOVIE 382336"))
    }

    @Test
    @DisplayName("다른 작품에 이미 연결된 후보는 제목과 연도가 맞아도 추천하지 않는다")
    fun linkedElsewhereIsNeverStrong() {
        // when
        val result = TmdbCandidateMatcher.match(dongju, listOf(candidate("382336", "동주", 2016, linkedTitleId = 7)))

        // then
        assertEquals(MatchDecision.HOLD, result.decision)
        assertFalse(result.candidates.single().strong)
        assertTrue("다른 작품 7번에 이미 연결된 후보입니다" in result.candidates.single().differs)
    }

    @Test
    @DisplayName("현지화 제목이 같아도 제목이 맞은 것으로 본다")
    fun localizedTitleMatches() {
        // when
        val result = TmdbCandidateMatcher.match(dongju, listOf(TmdbCandidateFacts("TMDB_MOVIE", "382336", "Dongju: the portrait of a poet", "DONGJU", 2016, null)))

        // then
        assertEquals(MatchDecision.LINK, result.decision)
        assertTrue("현지화 제목이 같습니다" in result.candidates.single().matched)
    }

    private val jojo = TitleFacts(
        titleId = 7,
        titleType = "MOVIE",
        originalTitle = "Jojo Rabbit",
        localTitles = listOf("조조 래빗"),
        releaseYear = 2020,
        runtimeMin = 108,
        externalIds = emptyMap(),
    )

    @Test
    @DisplayName("세계 개봉 연도가 달라도 한국 개봉 연도가 같으면 연결을 추천한다")
    fun koreaReleaseYearLinks() {
        // given
        val candidate = TmdbCandidateFacts("TMDB_MOVIE", "515001", "조조 래빗", "Jojo Rabbit", 2019, null, koreaReleaseYear = 2020, runtimeMin = 108)

        // when
        val result = TmdbCandidateMatcher.match(jojo, listOf(candidate))

        // then
        assertEquals(MatchDecision.LINK, result.decision)
        assertEquals("515001", result.recommendedTmdbId)
        assertTrue("한국 개봉 연도가 같습니다 2020" in result.candidates[0].matched)
        assertTrue(result.candidates[0].matched.any { it.startsWith("상영 시간이 비슷합니다") })
        assertEquals(2020, result.candidates[0].koreaReleaseYear)
    }

    @Test
    @DisplayName("상영 시간이 10분 넘게 다르면 제목과 연도가 맞아도 보류한다")
    fun runtimeDiffersHolds() {
        // given
        val candidate = TmdbCandidateFacts("TMDB_MOVIE", "382336", "동주", "동주", 2016, null, runtimeMin = 95)

        // when
        val result = TmdbCandidateMatcher.match(dongju, listOf(candidate))

        // then
        assertEquals(MatchDecision.HOLD, result.decision)
        assertFalse(result.candidates[0].strong)
        assertTrue("상영 시간이 10분 넘게 다릅니다 110분 과 95분" in result.candidates[0].differs)
    }

    @Test
    @DisplayName("IMDb ID가 같으면 연도를 몰라도 연결을 추천하고 다르면 보류한다")
    fun imdbDecides() {
        // given
        val withImdb = dongju.copy(releaseYear = null, externalIds = mapOf("IMDB" to "tt4844148"))
        val same = TmdbCandidateFacts("TMDB_MOVIE", "382336", "DongJu", "DongJu", 2016, null, imdbId = "TT4844148")
        val other = TmdbCandidateFacts("TMDB_MOVIE", "382336", "동주", "동주", 2016, null, imdbId = "tt0000001")

        // when
        val linked = TmdbCandidateMatcher.match(withImdb, listOf(same))
        val held = TmdbCandidateMatcher.match(dongju.copy(externalIds = mapOf("IMDB" to "tt4844148")), listOf(other))

        // then
        assertEquals(MatchDecision.LINK, linked.decision)
        assertTrue(linked.candidates[0].matched.any { it.startsWith("IMDb ID가 같습니다") })
        assertEquals(MatchDecision.HOLD, held.decision)
        assertTrue(held.candidates[0].differs.any { it.startsWith("IMDb ID가 다릅니다") })
    }
}
