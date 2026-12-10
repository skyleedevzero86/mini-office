package com.sleekydz86.contentmeta.tmdb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static org.mockito.Mockito.when;

import com.sleekydz86.contentmeta.support.IntegrationTestSupport;
import com.sleekydz86.contentmeta.tmdb.application.TmdbService;
import com.sleekydz86.contentmeta.tmdb.application.TmdbViews;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbClient;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbCreditCall;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbMapper;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbModels;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

class TmdbCreditIntegrationTest extends IntegrationTestSupport {

    private static final String CREDITS = """
            [
              {"id": 239019, "name": "Kit Harington", "role": "CAST", "department": "Acting", "character": "Jon Snow", "episodes": 62, "order": 0},
              {"id": 239019, "name": "Kit Harington", "role": "CAST", "department": "Acting", "character": "Aegon Targaryen", "episodes": 3, "order": 0},
              {"id": 22970, "name": "Peter Dinklage", "role": "CAST", "department": "Acting", "character": "Tyrion Lannister", "episodes": 67, "order": 1},
              {"id": 9813, "name": "David Benioff", "role": "CREATOR", "department": "Writing", "job": "Creator", "order": 0},
              {"id": 9813, "name": "David Benioff", "role": "WRITER", "department": "Writing", "job": "Writer", "episodes": 24, "order": 1},
              {"id": 9813, "name": "David Benioff", "role": "DIRECTOR", "department": "Directing", "job": "Director", "episodes": 2, "order": 2},
              {"id": 5555, "name": "Ramin Djawadi", "role": "CREW", "department": "Sound", "job": "Original Music Composer", "order": 3}
            ]
            """;

    @Autowired
    TmdbMapper tmdbMapper;

    @Autowired
    TmdbService tmdbService;

    @MockitoBean
    TmdbClient tmdbClient;

    private long gotTitleId() {
        return count("SELECT entity_id FROM content_external_id WHERE provider = 'TMDB_TV' AND external_id = '1399'");
    }

    private TmdbCreditCall save(long titleId, String credits) {
        TmdbCreditCall call = new TmdbCreditCall("tester", "127.0.0.1", titleId, credits);
        tmdbMapper.callTitleTmdbCreditApply(call);
        return call;
    }

    @Test
    @DisplayName("TMDB 출연진은 사람 번호로 가르고 여러 배역과 맡은 일을 모두 남기며 다시 저장해도 결과가 같다")
    void saveCastAndCrew() {
        // given
        backfillAll();
        long titleId = gotTitleId();
        int legacyPersons = count("SELECT COUNT(*) FROM content_person WHERE origin_system = 'LEGACY_NAME'");
        int legacyCredits = count("SELECT COUNT(*) FROM content_credit WHERE title_id = ?", titleId);

        // when
        TmdbCreditCall first = save(titleId, CREDITS);
        TmdbCreditCall again = save(titleId, CREDITS);

        // then
        assertEquals("1", first.getRtnCod(), first.getErrMsg());
        assertEquals("1", again.getRtnCod(), again.getErrMsg());
        assertEquals(7, (int) again.getCount());
        assertEquals(7, count("SELECT COUNT(*) FROM content_tmdb_credit WHERE title_id = ?", titleId));
        assertEquals(4, count("SELECT COUNT(*) FROM content_person WHERE origin_system = 'TMDB' AND name_only = 0"));
        assertEquals(2, count("""
                SELECT COUNT(*) FROM content_tmdb_credit c JOIN content_person p ON p.person_id = c.person_id
                 WHERE p.origin_key = '239019' AND c.role_type = 'CAST'"""));
        assertEquals(3, count("""
                SELECT COUNT(DISTINCT c.role_type) FROM content_tmdb_credit c JOIN content_person p ON p.person_id = c.person_id
                 WHERE p.origin_key = '9813'"""));
        assertEquals(legacyPersons, count("SELECT COUNT(*) FROM content_person WHERE origin_system = 'LEGACY_NAME'"));
        assertEquals(legacyCredits, count("SELECT COUNT(*) FROM content_credit WHERE title_id = ?", titleId));
        assertEquals(2, count("SELECT COUNT(*) FROM work_log WHERE procedure_nm = 'sp_title_tmdb_credit_apply'"));
    }

    @Test
    @DisplayName("예전 자료를 다시 옮겨도 TMDB 출연진은 남고 맞춰 보기는 깨끗하다")
    void legacySyncKeepsTmdbCredits() {
        // given
        backfillAll();
        long titleId = gotTitleId();
        save(titleId, CREDITS);

        // when
        jdbc.update("UPDATE MergedTVShow SET overview = '레거시 줄거리 수정' WHERE tvNumber = '1399' AND mgSeq = 2");
        migrationService.syncAll(100);

        // then
        assertEquals(7, count("SELECT COUNT(*) FROM content_tmdb_credit WHERE title_id = ?", titleId));
        assertTrue(verifyNow().clean());
    }

    @Test
    @DisplayName("맡은 일이 맞지 않는 줄이 있으면 아무것도 저장하지 않는다")
    void rejectUnknownRole() {
        // given
        backfillAll();
        long titleId = gotTitleId();
        String bad = "[{\"id\": 1, \"name\": \"누군가\", \"role\": \"PRODUCER\"}]";

        // when
        TmdbCreditCall call = save(titleId, bad);

        // then
        assertEquals("0", call.getRtnCod());
        assertTrue(call.getErrMsg().contains("맞지 않는 줄"));
        assertEquals(0, count("SELECT COUNT(*) FROM content_tmdb_credit"));
        assertEquals(0, count("SELECT COUNT(*) FROM content_person WHERE origin_system = 'TMDB'"));
    }

    @Test
    @DisplayName("시리즈는 모든 시즌을 합친 출연진을 받아 기획, 배우 배역, 감독과 작가를 나누고 제작진은 주요 일만 저장한다")
    void applySeriesCredits() {
        // given
        backfillAll();
        tmdbService.clearCache();
        long titleId = gotTitleId();
        TmdbModels.Tv tv = new TmdbModels.Tv(1399L, "왕좌의 게임", "Game of Thrones", null, null, null, null, "2011-04-17",
                List.of(60), 8, 73, 8.5, 25000, List.of(), null, "Ended",
                List.of(new TmdbModels.Named(9813L, "David Benioff")), List.of(), null, null, null);
        TmdbModels.AggregateCredits credits = new TmdbModels.AggregateCredits(
                List.of(new TmdbModels.AggregateCast(239019L, "키트 해링턴", "Kit Harington",
                        List.of(new TmdbModels.CastRole("Jon Snow", 62), new TmdbModels.CastRole("Aegon Targaryen", 3)), 0)),
                List.of(new TmdbModels.AggregateCrew(9813L, "David Benioff", null, "Writing",
                                List.of(new TmdbModels.CrewJob("Writer", 24), new TmdbModels.CrewJob("Director", 2))),
                        new TmdbModels.AggregateCrew(5555L, "Ramin Djawadi", null, "Sound",
                                List.of(new TmdbModels.CrewJob("Original Music Composer", 73))),
                        new TmdbModels.AggregateCrew(7777L, "Boom Person", null, "Sound",
                                List.of(new TmdbModels.CrewJob("Boom Operator", 10)))));
        when(tmdbClient.configured()).thenReturn(true);
        when(tmdbClient.tv(1399L, "ko-KR")).thenReturn(tv);
        when(tmdbClient.tvCredits(1399L, "ko-KR")).thenReturn(credits);

        // when
        TmdbViews.CreditResult result = tmdbService.applyCredits(titleId);

        // then
        assertEquals(6, result.received());
        assertEquals(6, result.saved());
        assertEquals(2, count("SELECT COUNT(*) FROM content_tmdb_credit WHERE title_id = ? AND role_type = 'CAST'", titleId));
        assertEquals(1, count("SELECT COUNT(*) FROM content_tmdb_credit WHERE title_id = ? AND role_type = 'CREATOR'", titleId));
        assertEquals(1, count("SELECT COUNT(*) FROM content_tmdb_credit WHERE title_id = ? AND role_type = 'WRITER'", titleId));
        assertEquals(1, count("SELECT COUNT(*) FROM content_tmdb_credit WHERE title_id = ? AND role_type = 'DIRECTOR'", titleId));
        assertEquals(1, count("SELECT COUNT(*) FROM content_tmdb_credit WHERE title_id = ? AND role_type = 'CREW'", titleId));
        assertEquals(62, count("""
                SELECT c.episode_count FROM content_tmdb_credit c JOIN content_person p ON p.person_id = c.person_id
                 WHERE p.origin_key = '239019' AND c.character_name = 'Jon Snow'"""));
        assertEquals(0, count("SELECT COUNT(*) FROM content_person WHERE origin_system = 'TMDB' AND origin_key = '7777'"));
        assertEquals("Kit Harington", jdbc.queryForObject(
                "SELECT original_name FROM content_person WHERE origin_system = 'TMDB' AND origin_key = '239019'", String.class));
    }
}
