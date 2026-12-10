package com.sleekydz86.contentmeta.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sleekydz86.contentmeta.catalog.application.CatalogEditService;
import com.sleekydz86.contentmeta.catalog.infrastructure.DuplicateTitleRow;
import com.sleekydz86.contentmeta.support.IntegrationTestSupport;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class DuplicateTitleIntegrationTest extends IntegrationTestSupport {

    @Autowired
    CatalogEditService catalogEditService;

    private long copyTitle(long sourceId, String originalTitle, String releaseDate, String key) {
        jdbc.update("""
                INSERT INTO content_title (title_type, original_title, original_language, release_date, status, origin_system, origin_key)
                SELECT title_type, ?, original_language, ?, status, 'MANUAL', ? FROM content_title WHERE title_id = ?""",
                originalTitle, releaseDate, key, sourceId);
        return count("SELECT title_id FROM content_title WHERE origin_system = 'MANUAL' AND origin_key = ?", key);
    }

    private List<DuplicateTitleRow> pairsWith(long titleId) {
        return catalogEditService.duplicateTitles(500).stream()
                .filter(row -> row.getLeftTitleId() == titleId || row.getRightTitleId() == titleId).toList();
    }

    @Test
    @DisplayName("띄어쓰기와 대소문자만 다른 원래 제목에 공개 연도가 가까우면 중복일 수 있는 작품으로 보여 준다")
    void findsSameTitleNearYear() {
        // given
        backfillAll();
        Map<String, Object> source = jdbc.queryForMap("""
                SELECT title_id, original_title, DATE_FORMAT(release_date, '%Y-%m-%d') AS d FROM content_title
                 WHERE release_date IS NOT NULL AND original_title REGEXP '[A-Za-z]' ORDER BY title_id LIMIT 1""");
        long sourceId = ((Number) source.get("title_id")).longValue();
        String title = (String) source.get("original_title");
        String date = (String) source.get("d");
        long near = copyTitle(sourceId, title.toUpperCase().replace(" ", ""), date, "dup-near");
        long far = copyTitle(sourceId, title, (Integer.parseInt(date.substring(0, 4)) + 5) + date.substring(4), "dup-far");
        long earlier = copyTitle(sourceId, title, (Integer.parseInt(date.substring(0, 4)) - 1) + date.substring(4), "dup-earlier");

        // when
        List<DuplicateTitleRow> nearPairs = pairsWith(near);
        List<DuplicateTitleRow> farPairs = pairsWith(far);
        List<DuplicateTitleRow> earlierPairs = pairsWith(earlier);

        // then
        assertTrue(nearPairs.stream().anyMatch(row -> row.getLeftTitleId() == sourceId && "ORIGINAL_TITLE".equals(row.getReason())));
        assertTrue(farPairs.stream().noneMatch(row -> row.getLeftTitleId() == sourceId));
        assertTrue(earlierPairs.stream().anyMatch(row -> row.getLeftTitleId() == sourceId));
        assertTrue(earlierPairs.stream().noneMatch(row -> row.getLeftTitleId() == far || row.getRightTitleId() == far));
    }

    @Test
    @DisplayName("지운 작품과 종류가 다른 작품은 중복 후보로 보지 않는다")
    void skipsDeletedAndOtherType() {
        // given
        backfillAll();
        long sourceId = count("SELECT MIN(title_id) FROM content_title WHERE release_date IS NOT NULL");
        String title = jdbc.queryForObject("SELECT original_title FROM content_title WHERE title_id = ?", String.class, sourceId);
        String date = jdbc.queryForObject("SELECT DATE_FORMAT(release_date, '%Y-%m-%d') FROM content_title WHERE title_id = ?", String.class, sourceId);
        long deleted = copyTitle(sourceId, title, date, "dup-deleted");
        jdbc.update("UPDATE content_title SET status = 'DELETED' WHERE title_id = ?", deleted);
        long otherType = copyTitle(sourceId, title, date, "dup-type");
        jdbc.update("UPDATE content_title SET title_type = IF(title_type = 'MOVIE', 'SERIES', 'MOVIE') WHERE title_id = ?", otherType);

        // when
        List<DuplicateTitleRow> deletedPairs = pairsWith(deleted);
        List<DuplicateTitleRow> otherTypePairs = pairsWith(otherType);

        // then
        assertEquals(0, deletedPairs.size());
        assertTrue(otherTypePairs.stream().noneMatch(row -> row.getLeftTitleId() == sourceId));
    }
}
