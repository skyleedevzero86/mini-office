package com.sleekydz86.contentmeta.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sleekydz86.contentmeta.catalog.application.CatalogEditService;
import com.sleekydz86.contentmeta.catalog.application.PersonMatchCommand;
import com.sleekydz86.contentmeta.catalog.infrastructure.PersonReviewRow;
import com.sleekydz86.contentmeta.global.error.BusinessException;
import com.sleekydz86.contentmeta.global.error.ErrorCode;
import com.sleekydz86.contentmeta.support.IntegrationTestSupport;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbCreditCall;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbMapper;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class PersonReviewIntegrationTest extends IntegrationTestSupport {

    @Autowired
    CatalogEditService catalogEditService;

    @Autowired
    TmdbMapper tmdbMapper;

    private record Legacy(long personId, String name, long titleId) {
    }

    private Legacy legacyCast() {
        Map<String, Object> row = jdbc.queryForMap("""
                SELECT p.person_id, p.person_name, MIN(c.title_id) AS title_id
                  FROM content_person p JOIN content_credit c ON c.person_id = p.person_id
                 WHERE p.origin_system = 'LEGACY_NAME'
                 GROUP BY p.person_id, p.person_name ORDER BY p.person_id LIMIT 1""");
        return new Legacy(((Number) row.get("person_id")).longValue(), (String) row.get("person_name"), ((Number) row.get("title_id")).longValue());
    }

    private void saveTmdbCredit(long titleId, long tmdbId, String name) {
        TmdbCreditCall call = new TmdbCreditCall("tester", "127.0.0.1", titleId,
                "[{\"id\": %d, \"name\": \"%s\", \"role\": \"CAST\", \"character\": \"역\", \"order\": 0}]".formatted(tmdbId, name));
        tmdbMapper.callTitleTmdbCreditApply(call);
        call.verify();
    }

    private long tmdbPersonId(long tmdbId) {
        return count("SELECT person_id FROM content_person WHERE origin_system = 'TMDB' AND origin_key = ?", String.valueOf(tmdbId));
    }

    private Legacy setUpHomonyms() {
        backfillAll();
        Legacy legacy = legacyCast();
        long otherTitle = count("SELECT MIN(title_id) FROM content_title WHERE title_id <> ?", legacy.titleId());
        saveTmdbCredit(legacy.titleId(), 70001L, legacy.name());
        saveTmdbCredit(otherTitle, 70002L, legacy.name());
        return legacy;
    }

    private List<PersonReviewRow> rowsFor(String status, long legacyPersonId) {
        return catalogEditService.personReviews(status, 500).stream().filter(r -> r.getLegacyPersonId() == legacyPersonId).toList();
    }

    @Test
    @DisplayName("이름이 같은 TMDB 인물을 쌍으로 보여 주고 함께 나온 작품이 있는 쌍을 먼저 두며 동명이인 수를 알려 준다")
    void listPendingPairs() {
        // given
        Legacy legacy = setUpHomonyms();

        // when
        List<PersonReviewRow> rows = rowsFor("PENDING", legacy.personId());

        // then
        assertEquals(2, rows.size());
        assertEquals("70001", rows.getFirst().getTmdbKey());
        assertEquals(1, rows.getFirst().getSharedTitles());
        assertEquals(0, rows.get(1).getSharedTitles());
        assertEquals(2, rows.getFirst().getSameNameCount());
        assertNull(rows.getFirst().getDecision());
    }

    @Test
    @DisplayName("같은 사람이면 TMDB 인물 번호를 붙여 검토 목록에서 빠지고 다른 동명이인을 또 같은 사람으로 고르면 거절하며 다른 사람으로 바꾸면 번호를 뗀다")
    void sameThenUndo() {
        // given
        Legacy legacy = setUpHomonyms();
        long first = tmdbPersonId(70001L);
        long second = tmdbPersonId(70002L);

        // when
        catalogEditService.personMatch(new PersonMatchCommand(legacy.personId(), first, "same"));
        BusinessException conflict = assertThrows(BusinessException.class,
                () -> catalogEditService.personMatch(new PersonMatchCommand(legacy.personId(), second, "SAME")));
        List<PersonReviewRow> pendingAfterSame = rowsFor("PENDING", legacy.personId());
        int nameOnlyAfterSame = count("SELECT name_only FROM content_person WHERE person_id = ?", legacy.personId());
        catalogEditService.personMatch(new PersonMatchCommand(legacy.personId(), first, "DIFFERENT"));

        // then
        assertEquals(ErrorCode.PROCEDURE_FAILED, conflict.getErrorCode());
        assertTrue(conflict.getDetail().contains("이미 TMDB 인물 번호 70001"));
        assertTrue(pendingAfterSame.isEmpty());
        assertEquals(0, nameOnlyAfterSame);
        assertEquals(0, count("SELECT COUNT(*) FROM content_external_id WHERE entity_type = 'PERSON' AND entity_id = ?", legacy.personId()));
        assertEquals(1, count("SELECT name_only FROM content_person WHERE person_id = ?", legacy.personId()));
        assertEquals(List.of("DIFFERENT"), rowsFor("DECIDED", legacy.personId()).stream().map(PersonReviewRow::getDecision).toList());
        assertEquals(1, rowsFor("PENDING", legacy.personId()).size());
        assertEquals(2, count("SELECT COUNT(*) FROM work_log WHERE procedure_nm = 'sp_person_match_review'"));
    }

    @Test
    @DisplayName("TMDB 인물 번호가 이미 다른 인물에 붙어 있으면 같은 사람으로 고를 수 없다")
    void rejectNumberAlreadyUsed() {
        // given
        Legacy legacy = setUpHomonyms();
        long other = count("SELECT MIN(person_id) FROM content_person WHERE origin_system = 'LEGACY_NAME' AND person_id <> ?", legacy.personId());
        jdbc.update("""
                INSERT INTO content_external_id (entity_type, entity_id, provider, external_id, match_method, verified)
                VALUES ('PERSON', ?, 'TMDB_PERSON', '70001', 'MANUAL', 1)""", other);

        // when
        BusinessException error = assertThrows(BusinessException.class,
                () -> catalogEditService.personMatch(new PersonMatchCommand(legacy.personId(), tmdbPersonId(70001L), "SAME")));

        // then
        assertTrue(error.getDetail().contains("이미 인물 " + other));
        assertEquals(0, count("SELECT COUNT(*) FROM content_person_match"));
    }

    @Test
    @DisplayName("결과 값이 틀리거나 인물 종류가 맞지 않으면 거절한다")
    void rejectBadInput() {
        // given
        Legacy legacy = setUpHomonyms();
        long tmdb = tmdbPersonId(70001L);

        // when
        BusinessException badDecision = assertThrows(BusinessException.class,
                () -> catalogEditService.personMatch(new PersonMatchCommand(legacy.personId(), tmdb, "MAYBE")));
        BusinessException swapped = assertThrows(BusinessException.class,
                () -> catalogEditService.personMatch(new PersonMatchCommand(tmdb, legacy.personId(), "SAME")));
        BusinessException badStatus = assertThrows(BusinessException.class, () -> catalogEditService.personReviews("WAIT", 10));

        // then
        assertEquals(ErrorCode.INVALID_INPUT, badDecision.getErrorCode());
        assertEquals(ErrorCode.PROCEDURE_FAILED, swapped.getErrorCode());
        assertTrue(swapped.getDetail().contains("예전 자료 인물이 아닙니다"));
        assertEquals(ErrorCode.INVALID_INPUT, badStatus.getErrorCode());
    }
}
