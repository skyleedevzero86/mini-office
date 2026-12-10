package com.sleekydz86.contentmeta.tmdb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.sleekydz86.contentmeta.catalog.application.CatalogQueryService;
import com.sleekydz86.contentmeta.catalog.infrastructure.TmdbRelationView;
import com.sleekydz86.contentmeta.global.procedure.Worker;
import com.sleekydz86.contentmeta.support.IntegrationTestSupport;
import com.sleekydz86.contentmeta.tmdb.application.TmdbService;
import com.sleekydz86.contentmeta.tmdb.infrastructure.RelationCandidateRow;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbClient;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbMapper;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbRelationCall;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.json.JsonMapper;

class TmdbRelationIntegrationTest extends IntegrationTestSupport {

    @Autowired
    TmdbMapper tmdbMapper;

    @Autowired
    TmdbService tmdbService;

    @Autowired
    CatalogQueryService catalogQueryService;

    @MockitoBean
    TmdbClient tmdbClient;

    private long gotTitleId() {
        return count("SELECT entity_id FROM content_external_id WHERE provider = 'TMDB_TV' AND external_id = '1399'");
    }

    private String otherLinkedTv(long exceptTitleId) {
        return jdbc.queryForObject("""
                SELECT external_id FROM content_external_id
                 WHERE entity_type = 'TITLE' AND provider = 'TMDB_TV' AND entity_id <> ? ORDER BY entity_id LIMIT 1""",
                String.class, exceptTitleId);
    }

    private TmdbRelationCall save(long titleId, String relations) {
        TmdbRelationCall call = new TmdbRelationCall("tester", "127.0.0.1", titleId, relations);
        tmdbMapper.callTitleTmdbRelationApply(call);
        return call;
    }

    @Test
    @DisplayName("관계는 통째로 바꾸고 자기 자신은 빼며 상세에서 우리 작품이면 작품 번호를 붙인다")
    void saveRelationsAndShowInDetail() {
        // given
        openNewReadSource();
        long titleId = gotTitleId();
        String inside = otherLinkedTv(titleId);
        String relations = """
                [
                  {"type": "SIMILAR", "kind": "TV", "id": 1399, "title": "자기 자신", "rank": 1},
                  {"type": "SIMILAR", "kind": "TV", "id": %s, "title": "우리 작품", "rank": 2},
                  {"type": "SIMILAR", "kind": "TV", "id": 900001, "title": "없는 시리즈", "posterPath": "/a.jpg", "date": "2020-01-01", "vote": 7.5, "rank": 3},
                  {"type": "RECOMMENDATION", "kind": "MOVIE", "id": 900001, "title": "같은 번호 영화", "rank": 1}
                ]
                """.formatted(inside);

        // when
        TmdbRelationCall first = save(titleId, relations);
        TmdbRelationCall again = save(titleId, relations);
        List<TmdbRelationView> views = catalogQueryService.detail(titleId).tmdbRelations();

        // then
        assertEquals("1", again.getRtnCod(), again.getErrMsg());
        assertEquals(3, (int) first.getCount());
        assertEquals(3, (int) again.getCount());
        assertEquals(List.of("RECOMMENDATION", "SIMILAR", "SIMILAR"), views.stream().map(TmdbRelationView::getRelationType).toList());
        TmdbRelationView linked = views.stream().filter(v -> String.valueOf(v.getTargetTmdbId()).equals(inside)).findFirst().orElseThrow();
        assertEquals(count("SELECT entity_id FROM content_external_id WHERE provider = 'TMDB_TV' AND external_id = ?", inside),
                linked.getInternalTitleId());
        TmdbRelationView movie = views.getFirst();
        assertEquals("MOVIE", movie.getTargetKind());
        assertNull(movie.getInternalTitleId());
        assertEquals(2, count("SELECT COUNT(*) FROM work_log WHERE procedure_nm = 'sp_title_tmdb_relation_apply'"));
    }

    @Test
    @DisplayName("등록 후보는 우리 작품에 없는 작품만 가리킨 작품 수가 많은 순서로 나오고 영화와 시리즈는 따로 센다")
    void candidatesOnlyOutsideCatalog() {
        // given
        backfillAll();
        long got = gotTitleId();
        long other = count("SELECT MIN(title_id) FROM content_title WHERE title_id <> ?", got);
        String inside = otherLinkedTv(got);
        save(got, """
                [
                  {"type": "SIMILAR", "kind": "TV", "id": 900001, "title": "둘이 가리킨 시리즈", "rank": 1},
                  {"type": "SIMILAR", "kind": "TV", "id": %s, "title": "우리 작품", "rank": 2},
                  {"type": "RECOMMENDATION", "kind": "MOVIE", "id": 900001, "title": "같은 번호 영화", "rank": 1}
                ]
                """.formatted(inside));
        save(other, """
                [
                  {"type": "RECOMMENDATION", "kind": "TV", "id": 900001, "title": "둘이 가리킨 시리즈", "rank": 1}
                ]
                """);

        // when
        List<RelationCandidateRow> candidates = tmdbService.relationCandidates(50);

        // then
        assertEquals(2, candidates.size());
        assertEquals("TV", candidates.getFirst().getTargetKind());
        assertEquals(900001L, candidates.getFirst().getTargetTmdbId());
        assertEquals(2, candidates.getFirst().getReferenceCount());
        assertEquals("MOVIE", candidates.get(1).getTargetKind());
        assertEquals(1, candidates.get(1).getReferenceCount());
    }

    @Test
    @DisplayName("관계 종류나 번호가 맞지 않는 줄이 있으면 아무것도 저장하지 않는다")
    void rejectBadRelation() {
        // given
        backfillAll();
        long titleId = gotTitleId();

        // when
        TmdbRelationCall call = save(titleId, "[{\"type\": \"SEQUEL\", \"kind\": \"TV\", \"id\": 1, \"title\": \"속편\"}]");

        // then
        assertEquals("0", call.getRtnCod());
        assertTrue(call.getErrMsg().contains("맞지 않는 줄"));
        assertEquals(0, count("SELECT COUNT(*) FROM content_tmdb_relation"));
    }

    @Test
    @DisplayName("TMDB 응답에서 비슷한 작품은 작품 종류를 따르고 추천 작품은 응답이 알려 준 종류를 따른다")
    void applyRelationsFromTmdb() {
        // given
        backfillAll();
        long titleId = gotTitleId();
        String body = """
                {
                  "similar": {"results": [
                    {"id": 1402, "name": "워킹 데드", "original_name": "The Walking Dead", "poster_path": "/wd.jpg", "first_air_date": "2010-10-31", "vote_average": 8.123},
                    {"id": 0, "name": "번호 없음"}
                  ]},
                  "recommendations": {"results": [
                    {"id": 120, "media_type": "movie", "title": "반지의 제왕", "release_date": "2001-12-19", "vote_average": 8.4}
                  ]}
                }
                """;
        when(tmdbClient.configured()).thenReturn(true);
        when(tmdbClient.json(any(), eq("/tv/{id}"), anyMap(), any())).thenReturn(JsonMapper.builder().build().readTree(body));

        // when
        int saved = tmdbService.applyRelations(titleId, new Worker("tester", "127.0.0.1"));

        // then
        assertEquals(2, saved);
        assertEquals("TV", jdbc.queryForObject(
                "SELECT target_kind FROM content_tmdb_relation WHERE title_id = ? AND relation_type = 'SIMILAR'", String.class, titleId));
        assertEquals("The Walking Dead", jdbc.queryForObject(
                "SELECT original_title FROM content_tmdb_relation WHERE title_id = ? AND target_tmdb_id = 1402", String.class, titleId));
        assertEquals("MOVIE", jdbc.queryForObject(
                "SELECT target_kind FROM content_tmdb_relation WHERE title_id = ? AND relation_type = 'RECOMMENDATION'", String.class, titleId));
        assertEquals(8.12, jdbc.queryForObject(
                "SELECT vote_average FROM content_tmdb_relation WHERE title_id = ? AND target_tmdb_id = 1402", Double.class, titleId));
    }
}
