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
}
