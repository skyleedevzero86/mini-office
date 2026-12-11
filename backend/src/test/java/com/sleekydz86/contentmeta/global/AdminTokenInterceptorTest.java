package com.sleekydz86.contentmeta.global;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sleekydz86.contentmeta.global.security.AdminTokenInterceptor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class AdminTokenInterceptorTest {

    @Test
    @DisplayName("설정한 토큰과 같을 때만 통과한다")
    void matchesOnlySameToken() {
        // given
        String configured = "secret";

        // when
        boolean same = AdminTokenInterceptor.matches(configured, "secret");
        boolean otherCase = AdminTokenInterceptor.matches(configured, "Secret");
        boolean missing = AdminTokenInterceptor.matches(configured, null);

        // then
        assertTrue(same);
        assertFalse(otherCase);
        assertFalse(missing);
    }

    @Test
    @DisplayName("토큰을 설정하지 않았으면 무엇이 와도 거절한다")
    void rejectsWhenNotConfigured() {
        // given
        String empty = "";
        String blank = "  ";

        // when
        boolean emptyMatched = AdminTokenInterceptor.matches(empty, empty);
        boolean blankMatched = AdminTokenInterceptor.matches(blank, blank);

        // then
        assertFalse(emptyMatched);
        assertFalse(blankMatched);
    }

    @Test
    @DisplayName("대시보드와 모니터링과 이관 화면의 읽기만 토큰 없이 열고 바꾸기와 토큰 관리는 막는다")
    void opensOnlyScreenReads() {
        // given
        MockHttpServletRequest dashboard = new MockHttpServletRequest("GET", "/api/admin/dashboard/overview");
        MockHttpServletRequest runIssues = new MockHttpServletRequest("GET", "/api/admin/migration/runs/3/issues");
        MockHttpServletRequest sla = new MockHttpServletRequest("GET", "/api/admin/operation/sla");
        MockHttpServletRequest createRun = new MockHttpServletRequest("POST", "/api/admin/migration/runs");
        MockHttpServletRequest switchSource = new MockHttpServletRequest("POST", "/api/admin/migration/read-source");
        MockHttpServletRequest tokens = new MockHttpServletRequest("GET", "/api/admin/operator-tokens");
        MockHttpServletRequest tmdbSearch = new MockHttpServletRequest("GET", "/api/admin/tmdb/search");

        // when
        boolean[] opened = {
                AdminTokenInterceptor.isPublicRead(dashboard),
                AdminTokenInterceptor.isPublicRead(runIssues),
                AdminTokenInterceptor.isPublicRead(sla)};
        boolean[] closed = {
                AdminTokenInterceptor.isPublicRead(createRun),
                AdminTokenInterceptor.isPublicRead(switchSource),
                AdminTokenInterceptor.isPublicRead(tokens),
                AdminTokenInterceptor.isPublicRead(tmdbSearch)};

        // then
        for (boolean value : opened) {
            assertTrue(value);
        }
        for (boolean value : closed) {
            assertFalse(value);
        }
    }
}
