package com.sleekydz86.contentmeta.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sleekydz86.contentmeta.catalog.infrastructure.CatalogMapper;
import com.sleekydz86.contentmeta.catalog.infrastructure.TitleLinkRow;
import com.sleekydz86.contentmeta.support.IntegrationTestSupport;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class TitleLinkIntegrationTest extends IntegrationTestSupport {

    @Autowired
    CatalogMapper catalogMapper;

    @Test
    @DisplayName("TMDB 번호 여러 개로 연결된 내부 작품을 한 번에 찾는다")
    void findsLinkedTitlesByTmdbIds() {
        // given
        openNewReadSource();
        Map<String, Object> linked = jdbc.queryForMap(
                "SELECT entity_id, external_id FROM content_external_id WHERE entity_type = 'TITLE' AND provider = 'TMDB_TV' ORDER BY entity_id LIMIT 1");
        String tmdbId = (String) linked.get("external_id");
        long titleId = ((Number) linked.get("entity_id")).longValue();

        // when
        List<TitleLinkRow> rows = catalogMapper.findTitleLinks(List.of(tmdbId), List.of(tmdbId, "99999999"));
        List<TitleLinkRow> none = catalogMapper.findTitleLinks(List.of(), List.of());

        // then
        assertEquals(1, rows.size());
        assertEquals("TMDB_TV", rows.getFirst().getProvider());
        assertEquals(titleId, rows.getFirst().getTitleId());
        assertTrue(none.isEmpty());
    }

    @Test
    @DisplayName("영화와 시리즈가 같은 TMDB 번호를 써도 각자의 내부 작품으로 따로 찾는다")
    void movieAndTvWithSameNumberStaySeparate() {
        // given
        openNewReadSource();
        Map<String, Object> tv = jdbc.queryForMap(
                "SELECT entity_id, external_id FROM content_external_id WHERE entity_type = 'TITLE' AND provider = 'TMDB_TV' ORDER BY entity_id LIMIT 1");
        String number = (String) tv.get("external_id");
        long tvTitleId = ((Number) tv.get("entity_id")).longValue();
        jdbc.update("DELETE FROM content_external_id WHERE provider = 'TMDB_MOVIE' AND external_id = ?", number);
        long movieTitleId = count("""
                SELECT MIN(t.title_id) FROM content_title t
                 WHERE t.title_id <> ? AND t.status <> 'DELETED'
                   AND NOT EXISTS (SELECT 1 FROM content_external_id e
                                    WHERE e.entity_type = 'TITLE' AND e.entity_id = t.title_id AND e.provider = 'TMDB_MOVIE')""", tvTitleId);
        jdbc.update("""
                INSERT INTO content_external_id (entity_type, entity_id, provider, external_id, match_method, verified)
                VALUES ('TITLE', ?, 'TMDB_MOVIE', ?, 'MANUAL', 1)""", movieTitleId, number);

        // when
        List<TitleLinkRow> rows = catalogMapper.findTitleLinks(List.of(number), List.of(number));
        List<TitleLinkRow> movieOnly = catalogMapper.findTitleLinks(List.of(number), List.of());

        // then
        assertEquals(2, rows.size());
        assertEquals(movieTitleId, rows.stream().filter(r -> "TMDB_MOVIE".equals(r.getProvider())).findFirst().orElseThrow().getTitleId());
        assertEquals(tvTitleId, rows.stream().filter(r -> "TMDB_TV".equals(r.getProvider())).findFirst().orElseThrow().getTitleId());
        assertEquals(1, movieOnly.size());
        assertEquals(movieTitleId, movieOnly.getFirst().getTitleId());
    }
}
