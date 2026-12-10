package com.sleekydz86.contentmeta.operation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sleekydz86.contentmeta.global.error.BusinessException;
import com.sleekydz86.contentmeta.global.error.ErrorCode;
import com.sleekydz86.contentmeta.global.security.AdminTokenInterceptor;
import com.sleekydz86.contentmeta.operation.application.OperatorTokenService;
import com.sleekydz86.contentmeta.operation.application.OperatorTokenService.IssueCommand;
import com.sleekydz86.contentmeta.operation.application.OperatorTokenService.IssuedToken;
import com.sleekydz86.contentmeta.operation.infrastructure.OperatorTokenRow;
import com.sleekydz86.contentmeta.support.IntegrationTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class OperatorTokenIntegrationTest extends IntegrationTestSupport {

    @Autowired
    OperatorTokenService operatorTokenService;

    @Autowired
    AdminTokenInterceptor interceptor;

    @Test
    @DisplayName("발급한 토큰은 원문 대신 해시값만 저장되고 처음 쓰면 안 쓴 것에서 쓰는 중으로 바뀐다")
    void issuedTokenMovesFromUnusedToInUse() {
        // given
        IssuedToken issued = operatorTokenService.issue(new IssueCommand("콘텐츠운영팀 김하나", "이관 점검", 7));

        // when
        String before = onlyRow().status();
        boolean accepted = operatorTokenService.authenticate(issued.token());
        OperatorTokenRow after = onlyRow();

        // then
        assertEquals("UNUSED", before);
        assertTrue(accepted);
        assertEquals("IN_USE", after.status());
        assertEquals(1, after.useCount());
        assertEquals(issued.token().substring(issued.token().length() - 4), after.tokenHint());
        assertEquals(0, count("SELECT COUNT(*) FROM operator_token WHERE token_hash = ?", issued.token()));
        assertEquals(1, count("SELECT COUNT(*) FROM work_log WHERE procedure_nm = 'sp_operator_token_cud' AND operation = 'C'"));
    }

    @Test
    @DisplayName("폐기한 토큰과 모르는 토큰은 통과하지 못하고 폐기한 토큰은 끝난 것 목록에 나온다")
    void revokedAndUnknownTokensAreRejected() {
        // given
        IssuedToken issued = operatorTokenService.issue(new IssueCommand("김둘", null, null));

        // when
        operatorTokenService.revoke(issued.tokenId());

        // then
        assertFalse(operatorTokenService.authenticate(issued.token()));
        assertFalse(operatorTokenService.authenticate(OperatorTokenService.TOKEN_PREFIX + "unknown"));
        assertEquals(1, operatorTokenService.list("ENDED", null, 0, 10).total());
        assertEquals(0, operatorTokenService.list("UNUSED", null, 0, 10).total());
        BusinessException again = assertThrows(BusinessException.class, () -> operatorTokenService.revoke(issued.tokenId()));
        assertEquals(ErrorCode.PROCEDURE_FAILED, again.getErrorCode());
    }

    @Test
    @DisplayName("쓸 수 있는 날수가 1일부터 90일 밖이면 발급하지 않고 받는 사람이 비면 거절한다")
    void rejectsBadIssueInput() {
        // given
        IssueCommand tooLong = new IssueCommand("김셋", null, 91);
        IssueCommand noHolder = new IssueCommand("  ", null, 7);

        // when
        BusinessException days = assertThrows(BusinessException.class, () -> operatorTokenService.issue(tooLong));
        BusinessException holder = assertThrows(BusinessException.class, () -> operatorTokenService.issue(noHolder));

        // then
        assertEquals(ErrorCode.PROCEDURE_FAILED, days.getErrorCode());
        assertEquals(ErrorCode.INVALID_INPUT, holder.getErrorCode());
        assertEquals(0, count("SELECT COUNT(*) FROM operator_token"));
    }

    @Test
    @DisplayName("목록 검색은 받는 사람에서 찾고 퍼센트 기호는 글자 그대로 찾는다")
    void listSearchesByHolder() {
        // given
        operatorTokenService.issue(new IssueCommand("편성팀 이하나", null, 7));
        operatorTokenService.issue(new IssueCommand("운영팀 박둘", null, 7));

        // when
        long found = operatorTokenService.list(null, "편성", 0, 10).total();
        long literal = operatorTokenService.list(null, "%", 0, 10).total();

        // then
        assertEquals(1, found);
        assertEquals(0, literal);
    }

    @Test
    @DisplayName("발급한 토큰은 운영 주소를 열지만 토큰 관리 주소는 열지 못한다")
    void issuedTokenCannotManageTokens() throws Exception {
        // given
        IssuedToken issued = operatorTokenService.issue(new IssueCommand("김넷", null, 7));

        // when
        boolean operation = interceptor.preHandle(request("/api/admin/operation/sla", issued.token()), new MockHttpServletResponse(), null);
        MockHttpServletResponse denied = new MockHttpServletResponse();
        boolean manage = interceptor.preHandle(request("/api/admin/operator-tokens", issued.token()), denied, null);
        boolean master = interceptor.preHandle(request("/api/admin/operator-tokens", "test-admin-token"), new MockHttpServletResponse(), null);

        // then
        assertTrue(operation);
        assertFalse(manage);
        assertEquals(401, denied.getStatus());
        assertTrue(master);
    }

    private OperatorTokenRow onlyRow() {
        return operatorTokenService.list(null, null, 0, 10).items().get(0);
    }

    private MockHttpServletRequest request(String uri, String token) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", uri);
        request.addHeader(AdminTokenInterceptor.HEADER, token);
        return request;
    }
}
