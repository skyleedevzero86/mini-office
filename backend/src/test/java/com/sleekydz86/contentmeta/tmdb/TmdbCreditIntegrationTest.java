package com.sleekydz86.contentmeta.tmdb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;

import com.sleekydz86.contentmeta.catalog.application.CatalogQueryService;
import com.sleekydz86.contentmeta.catalog.infrastructure.CoStarRow;
import com.sleekydz86.contentmeta.catalog.infrastructure.TmdbCreditView;
import com.sleekydz86.contentmeta.global.error.BusinessException;
import com.sleekydz86.contentmeta.global.error.ErrorCode;
import com.sleekydz86.contentmeta.support.IntegrationTestSupport;
import com.sleekydz86.contentmeta.tmdb.application.TmdbCreditCollector;
import com.sleekydz86.contentmeta.tmdb.application.TmdbService;
import com.sleekydz86.contentmeta.tmdb.application.TmdbViews;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbClient;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbCreditCall;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbMapper;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbModels;
import java.util.List;
import java.util.concurrent.locks.LockSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.json.JsonMapper;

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

    @Autowired
    CatalogQueryService catalogQueryService;

    @Autowired
    TmdbCreditCollector tmdbCreditCollector;

    @MockitoBean
    TmdbClient tmdbClient;

    private long gotTitleId() {
        return count("SELECT entity_id FROM content_external_id WHERE provider = 'TMDB_TV' AND external_id = '1399'");
    }

    private TmdbViews.CreditCollectProgress waitUntilFinished() {
        long deadline = System.currentTimeMillis() + 120_000;
        while ("RUNNING".equals(tmdbCreditCollector.progress().status()) && System.currentTimeMillis() < deadline) {
            LockSupport.parkNanos(50_000_000L);
        }
        TmdbViews.CreditCollectProgress progress = tmdbCreditCollector.progress();
        assertNotEquals("RUNNING", progress.status(), "한꺼번에 받기가 2분 안에 끝나지 않았습니다. 처리한 작품 " + progress.done() + " / " + progress.total());
        return progress;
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

    @Test
    @DisplayName("인물 사진 경로를 저장하고 새로 받은 사진이 비면 있던 사진을 남기며 작품 상세에 저장한 출연진이 나온다")
    void keepProfilePathAndShowInDetail() {
        // given
        openNewReadSource();
        long titleId = gotTitleId();
        String withPhoto = """
                [
                  {"id": 9813, "name": "David Benioff", "role": "CREATOR", "job": "Creator", "order": 0, "profilePath": "/benioff.jpg"},
                  {"id": 239019, "name": "Kit Harington", "role": "CAST", "character": "Jon Snow", "episodes": 62, "order": 0, "profilePath": "/kit.jpg"}
                ]
                """;
        String withoutPhoto = """
                [
                  {"id": 9813, "name": "David Benioff", "role": "CREATOR", "job": "Creator", "order": 0},
                  {"id": 239019, "name": "Kit Harington", "role": "CAST", "character": "Jon Snow", "episodes": 62, "order": 0, "profilePath": ""}
                ]
                """;

        // when
        save(titleId, withPhoto);
        TmdbCreditCall again = save(titleId, withoutPhoto);
        List<TmdbCreditView> credits = catalogQueryService.detail(titleId).tmdbCredits();

        // then
        assertEquals("1", again.getRtnCod(), again.getErrMsg());
        assertEquals("/kit.jpg", jdbc.queryForObject(
                "SELECT profile_path FROM content_person WHERE origin_system = 'TMDB' AND origin_key = '239019'", String.class));
        assertEquals(List.of("CREATOR", "CAST"), credits.stream().map(TmdbCreditView::getRoleType).toList());
        assertEquals("239019", credits.get(1).getTmdbPersonId());
        assertEquals("/kit.jpg", credits.get(1).getProfilePath());
        assertEquals(62, credits.get(1).getEpisodeCount());
    }

    @Test
    @DisplayName("한꺼번에 받기는 뒤에서 돌며 한 작품이 실패해도 나머지를 계속하고 다시 돌리면 받은 작품은 고르지 않는다")
    void bulkCreditsContinueAfterFailure() {
        // given
        backfillAll();
        tmdbService.clearCache();
        long titleId = gotTitleId();
        TmdbModels.Tv tv = new TmdbModels.Tv(1399L, "왕좌의 게임", "Game of Thrones", null, null, null, null, "2011-04-17",
                List.of(60), 8, 73, 8.5, 25000, List.of(), null, "Ended", List.of(), List.of(), null, null, null);
        TmdbModels.AggregateCredits credits = new TmdbModels.AggregateCredits(
                List.of(new TmdbModels.AggregateCast(239019L, "키트 해링턴", "Kit Harington",
                        List.of(new TmdbModels.CastRole("Jon Snow", 62)), 0, "/kit.jpg")),
                List.of());
        BusinessException down = new BusinessException(ErrorCode.TMDB_UNAVAILABLE, "시험용 장애");
        when(tmdbClient.configured()).thenReturn(true);
        when(tmdbClient.movie(anyLong(), anyString())).thenThrow(down);
        when(tmdbClient.tv(anyLong(), anyString())).thenThrow(down);
        doReturn(tv).when(tmdbClient).tv(1399L, "ko-KR");
        doReturn(credits).when(tmdbClient).tvCredits(1399L, "ko-KR");
        doReturn(JsonMapper.builder().build().readTree("{\"similar\": {\"results\": [{\"id\": 1402, \"name\": \"워킹 데드\"}]}}")).when(tmdbClient).json(anyString(), anyString(), anyMap(), any());
        int linked = count("SELECT COUNT(*) FROM content_external_id WHERE entity_type = 'TITLE' AND provider IN ('TMDB_MOVIE', 'TMDB_TV')");

        // when
        TmdbViews.CreditCollectProgress started = tmdbCreditCollector.start(true, 200);
        TmdbViews.CreditCollectProgress first = waitUntilFinished();
        tmdbCreditCollector.start(true, 200);
        TmdbViews.CreditCollectProgress second = waitUntilFinished();

        // then
        assertEquals("RUNNING", started.status());
        assertEquals("DONE", first.status());
        assertEquals(linked, first.total());
        assertEquals(linked, first.done());
        assertEquals(1, first.succeeded());
        assertEquals(linked - 1, first.failed().size());
        assertEquals(1, first.savedRows());
        assertEquals(1, first.savedRelations());
        assertEquals("/kit.jpg", jdbc.queryForObject(
                "SELECT profile_path FROM content_person WHERE origin_system = 'TMDB' AND origin_key = '239019'", String.class));
        assertEquals(1, count("SELECT COUNT(*) FROM content_tmdb_credit WHERE title_id = ?", titleId));
        assertEquals(linked - 1, second.total());
        assertEquals(0, second.succeeded());
    }

    @Test
    @DisplayName("함께 출연한 배우는 저장한 출연진에서 배우끼리만 세고 자기 자신과 제작진은 빼며 한 작품의 여러 배역은 한 편으로 센다")
    void coStarsFromStoredCredits() {
        // given
        openNewReadSource();
        long got = gotTitleId();
        long other = count("SELECT MIN(title_id) FROM content_title WHERE title_id <> ?", got);
        String second = """
                [
                  {"id": 239019, "name": "Kit Harington", "role": "CAST", "character": "Jon", "order": 0},
                  {"id": 22970, "name": "Peter Dinklage", "role": "CAST", "character": "Guest", "order": 1},
                  {"id": 8888, "name": "Solo Actor", "role": "CAST", "character": "Someone", "order": 2}
                ]
                """;
        save(got, CREDITS);
        save(other, second);

        // when
        List<CoStarRow> coStars = catalogQueryService.coStars(239019L, 30);

        // then
        assertEquals(List.of("22970", "8888"), coStars.stream().map(CoStarRow::getTmdbPersonId).toList());
        assertEquals(2, coStars.get(0).getSharedCount());
        assertEquals(1, coStars.get(1).getSharedCount());
        assertTrue(catalogQueryService.coStars(5555L, 30).isEmpty());
    }

    @Test
    @DisplayName("TMDB가 응답하지 않으면 저장해 둔 출연진과 인물 사진을 그대로 둔다")
    void keepStoredCreditsWhenTmdbIsDown() {
        // given
        backfillAll();
        tmdbService.clearCache();
        long titleId = gotTitleId();
        save(titleId, """
                [{"id": 239019, "name": "Kit Harington", "role": "CAST", "character": "Jon Snow", "order": 0, "profilePath": "/kit.jpg"}]
                """);
        when(tmdbClient.configured()).thenReturn(true);
        when(tmdbClient.tv(anyLong(), anyString())).thenThrow(new BusinessException(ErrorCode.TMDB_UNAVAILABLE, "시험용 장애"));

        // when
        BusinessException error = assertThrows(BusinessException.class, () -> tmdbService.applyCredits(titleId));

        // then
        assertEquals(ErrorCode.TMDB_UNAVAILABLE, error.getErrorCode());
        assertEquals(1, count("SELECT COUNT(*) FROM content_tmdb_credit WHERE title_id = ?", titleId));
        assertEquals("/kit.jpg", jdbc.queryForObject(
                "SELECT profile_path FROM content_person WHERE origin_system = 'TMDB' AND origin_key = '239019'", String.class));
    }

    @Test
    @DisplayName("이름이 같아도 TMDB 번호가 다르면 다른 사람으로 두고 예전 자료의 같은 이름 인물과도 합치지 않는다")
    void sameNameDifferentPeople() {
        // given
        backfillAll();
        long titleId = gotTitleId();
        String legacyName = jdbc.queryForObject(
                "SELECT person_name FROM content_person WHERE origin_system = 'LEGACY_NAME' ORDER BY person_id LIMIT 1", String.class);
        int legacyPersons = count("SELECT COUNT(*) FROM content_person WHERE origin_system = 'LEGACY_NAME'");
        String credits = """
                [
                  {"id": 70001, "name": "%s", "role": "CAST", "character": "첫째", "order": 0},
                  {"id": 70002, "name": "%s", "role": "CAST", "character": "둘째", "order": 1}
                ]
                """.formatted(legacyName, legacyName);

        // when
        TmdbCreditCall call = save(titleId, credits);

        // then
        assertEquals("1", call.getRtnCod(), call.getErrMsg());
        assertEquals(2, count("SELECT COUNT(*) FROM content_person WHERE origin_system = 'TMDB' AND person_name = ?", legacyName));
        assertEquals(2, count("SELECT COUNT(DISTINCT person_id) FROM content_tmdb_credit WHERE title_id = ?", titleId));
        assertEquals(legacyPersons, count("SELECT COUNT(*) FROM content_person WHERE origin_system = 'LEGACY_NAME'"));
    }
}
