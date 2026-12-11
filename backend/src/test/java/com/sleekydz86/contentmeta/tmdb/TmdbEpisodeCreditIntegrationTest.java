package com.sleekydz86.contentmeta.tmdb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;

import com.sleekydz86.contentmeta.catalog.application.CatalogQueryService;
import com.sleekydz86.contentmeta.catalog.infrastructure.EpisodeCoStarRow;
import com.sleekydz86.contentmeta.global.error.BusinessException;
import com.sleekydz86.contentmeta.global.error.ErrorCode;
import com.sleekydz86.contentmeta.global.procedure.Worker;
import com.sleekydz86.contentmeta.support.IntegrationTestSupport;
import com.sleekydz86.contentmeta.tmdb.application.TmdbEpisodeCreditService;
import com.sleekydz86.contentmeta.tmdb.application.TmdbViews;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbClient;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbEpisodeCreditCall;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbMapper;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.json.JsonMapper;

class TmdbEpisodeCreditIntegrationTest extends IntegrationTestSupport {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Worker WORKER = new Worker("tester", "127.0.0.1");

    @Autowired
    TmdbMapper tmdbMapper;

    @Autowired
    TmdbEpisodeCreditService episodeCreditService;

    @Autowired
    CatalogQueryService catalogQueryService;

    @MockitoBean
    TmdbClient tmdbClient;

    private long gotTitleId() {
        return count("SELECT entity_id FROM content_external_id WHERE provider = 'TMDB_TV' AND external_id = '1399'");
    }

    private void stub(String what, String body) {
        doReturn(JSON.readTree(body)).when(tmdbClient).json(eq(what), anyString(), anyMap(), any(Object[].class));
    }

    @Test
    @DisplayName("시리즈의 시즌과 회차를 돌며 고정 출연과 특별 출연을 회차마다 저장하고 다시 받아도 결과가 같다")
    void saveEpisodeCredits() {
        // given
        backfillAll();
        long titleId = gotTitleId();
        stub("tv 1399 seasons", "{\"seasons\": [{\"season_number\": 0, \"episode_count\": 0}, {\"season_number\": 1, \"episode_count\": 2}]}");
        stub("tv 1399 season 1", "{\"episodes\": [{\"episode_number\": 1}, {\"episode_number\": 2}]}");
        stub("tv 1399 season 1 episode 1 credits", """
                {"cast": [{"id": 239019, "name": "Kit Harington", "character": "Jon Snow", "order": 0},
                          {"id": 22970, "name": "Peter Dinklage", "character": "Tyrion Lannister", "order": 1}],
                 "guest_stars": [{"id": 7777, "name": "Guest One", "character": "Ser", "order": 5}]}
                """);
        stub("tv 1399 season 1 episode 2 credits", """
                {"cast": [{"id": 239019, "name": "Kit Harington", "character": "Jon Snow", "order": 0}],
                 "guest_stars": [{"id": 22970, "name": "Peter Dinklage", "character": "Tyrion", "order": 3}]}
                """);

        // when
        TmdbViews.EpisodeCreditResult first = episodeCreditService.apply(titleId, WORKER);
        TmdbViews.EpisodeCreditResult again = episodeCreditService.apply(titleId, WORKER);

        // then
        assertEquals(1, again.seasons());
        assertEquals(2, again.episodes());
        assertEquals(5, first.saved());
        assertEquals(5, again.saved());
        assertEquals(5, count("SELECT COUNT(*) FROM content_tmdb_episode_credit WHERE title_id = ?", titleId));
        assertEquals(1, count("""
                SELECT COUNT(*) FROM content_tmdb_episode_credit c JOIN content_person p ON p.person_id = c.person_id
                 WHERE p.origin_key = '22970' AND c.episode_no = 2 AND c.credit_kind = 'GUEST'"""));
        assertEquals(2, count("SELECT COUNT(*) FROM work_log WHERE procedure_nm = 'sp_title_tmdb_episode_credit_apply'"));
    }

    @Test
    @DisplayName("같은 회차에 함께 나온 배우는 회차 수로 세고 자기 자신은 빼며 영화 출연진은 세지 않는다")
    void episodeCoStars() {
        // given
        openNewReadSource();
        long titleId = gotTitleId();
        TmdbEpisodeCreditCall call = new TmdbEpisodeCreditCall("tester", "127.0.0.1", titleId, 1, """
                [{"episode": 1, "id": 239019, "name": "Kit Harington", "kind": "CAST"},
                 {"episode": 1, "id": 22970, "name": "Peter Dinklage", "kind": "CAST"},
                 {"episode": 1, "id": 7777, "name": "Guest One", "kind": "GUEST"},
                 {"episode": 2, "id": 239019, "name": "Kit Harington", "kind": "CAST"},
                 {"episode": 2, "id": 22970, "name": "Peter Dinklage", "kind": "GUEST"},
                 {"episode": 3, "id": 7777, "name": "Guest One", "kind": "GUEST"}]
                """);
        tmdbMapper.callTitleTmdbEpisodeCreditApply(call);

        // when
        List<EpisodeCoStarRow> coStars = catalogQueryService.episodeCoStars(239019L, 30);

        // then
        assertEquals("1", call.getRtnCod(), call.getErrMsg());
        assertEquals(List.of("22970", "7777"), coStars.stream().map(EpisodeCoStarRow::getTmdbPersonId).toList());
        assertEquals(2, coStars.get(0).getSharedEpisodes());
        assertEquals(1, coStars.get(1).getSharedEpisodes());
        assertEquals(1, coStars.get(0).getSharedTitles());
        assertTrue(catalogQueryService.episodeCoStars(5555L, 30).isEmpty());
    }

    @Test
    @DisplayName("출연 종류가 맞지 않는 줄이 있으면 아무것도 저장하지 않는다")
    void rejectUnknownKind() {
        // given
        backfillAll();
        long titleId = gotTitleId();
        TmdbEpisodeCreditCall call = new TmdbEpisodeCreditCall("tester", "127.0.0.1", titleId, 1,
                "[{\"episode\": 1, \"id\": 1, \"name\": \"누군가\", \"kind\": \"CREW\"}]");

        // when
        tmdbMapper.callTitleTmdbEpisodeCreditApply(call);

        // then
        assertEquals("0", call.getRtnCod());
        assertTrue(call.getErrMsg().contains("1줄"), call.getErrMsg());
        assertEquals(0, count("SELECT COUNT(*) FROM content_tmdb_episode_credit"));
    }

    @Test
    @DisplayName("TMDB 시리즈에 연결되지 않은 작품은 회차별 출연진을 받지 않는다")
    void notLinkedAsSeries() {
        // given
        backfillAll();
        long movieId = count("""
                SELECT MIN(t.title_id) FROM content_title t
                 WHERE NOT EXISTS (SELECT 1 FROM content_external_id e
                                    WHERE e.entity_type = 'TITLE' AND e.entity_id = t.title_id AND e.provider = 'TMDB_TV')""");

        // when
        BusinessException error = assertThrows(BusinessException.class, () -> episodeCreditService.apply(movieId, WORKER));

        // then
        assertEquals(ErrorCode.TMDB_NOT_LINKED, error.getErrorCode());
    }
}
