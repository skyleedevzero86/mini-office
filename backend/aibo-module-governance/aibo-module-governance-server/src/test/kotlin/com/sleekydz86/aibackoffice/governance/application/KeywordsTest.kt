package com.sleekydz86.aibackoffice.governance.application

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

class KeywordsTest {

    @Test
    @DisplayName("빈 검색어는 조건을 만들지 않는다")
    fun blankKeywordHasNoPattern() {
        // given
        val inputs = listOf(null, "", "   ")

        // when
        val patterns = inputs.map(Keywords::likePattern)

        // then
        patterns.forEach(::assertNull)
    }

    @Test
    @DisplayName("검색어는 앞뒤 공백을 빼고 퍼센트와 밑줄과 역슬래시를 글자 그대로 찾도록 바꾼다")
    fun escapesWildcards() {
        // given
        val keyword = "  50%_a\\b  "

        // when
        val pattern = Keywords.likePattern(keyword)

        // then
        assertEquals("%50\\%\\_a\\\\b%", pattern)
    }

    @Test
    @DisplayName("검색어는 100자까지만 쓴다")
    fun limitsLength() {
        // given
        val keyword = "가".repeat(150)

        // when
        val pattern = Keywords.likePattern(keyword)

        // then
        assertEquals(102, pattern!!.length)
    }
}
