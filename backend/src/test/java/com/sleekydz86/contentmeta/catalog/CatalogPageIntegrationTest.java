package com.sleekydz86.contentmeta.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sleekydz86.contentmeta.catalog.application.CatalogQueryService;
import com.sleekydz86.contentmeta.catalog.application.TitleListItem;
import com.sleekydz86.contentmeta.catalog.application.TitleSort;
import com.sleekydz86.contentmeta.global.error.BusinessException;
import com.sleekydz86.contentmeta.global.error.ErrorCode;
import com.sleekydz86.contentmeta.global.web.PageResponse;
import com.sleekydz86.contentmeta.support.IntegrationTestSupport;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class CatalogPageIntegrationTest extends IntegrationTestSupport {

    @Autowired
    CatalogQueryService catalogQueryService;

    private PageResponse<TitleListItem> page(int page, int size, String query, String type, String genre, Boolean animation, TitleSort sort) {
        return catalogQueryService.page(query, "ko", type, genre, null, animation, sort, page, size);
    }

    private PageResponse<TitleListItem> all(String query, String type, String genre, Boolean animation) {
        return page(0, 20, query, type, genre, animation, TitleSort.RELEASE_DESC);
    }

    @Test
    @DisplayName("읽기 원천이 LEGACY면 목록도 열리지 않는다")
    void closedWhileLegacy() {
        // given
        backfillAll();

        // when
        BusinessException blocked = assertThrows(BusinessException.class, () -> all(null, null, null, null));

        // then
        assertEquals(ErrorCode.READ_SOURCE_LEGACY, blocked.getErrorCode());
    }

    @Test
    @DisplayName("전체 건수와 페이지 수를 주고, 마지막 페이지는 남은 만큼만 준다")
    void pagingTotals() {
        // given
        openNewReadSource();

        // when
        PageResponse<TitleListItem> first = page(0, 4, null, null, null, null, TitleSort.RELEASE_DESC);
        PageResponse<TitleListItem> last = page(2, 4, null, null, null, null, TitleSort.RELEASE_DESC);
        PageResponse<TitleListItem> beyond = page(5, 4, null, null, null, null, TitleSort.RELEASE_DESC);

        // then
        assertEquals(11, first.total());
        assertEquals(3, first.totalPages());
        assertEquals(4, first.items().size());
        assertEquals("Broken Range", first.items().getFirst().originalTitle());
        assertEquals(3, last.items().size());
        assertEquals("Game of Thrones", last.items().getLast().originalTitle());
        assertEquals(11, beyond.total());
        assertTrue(beyond.items().isEmpty());
    }

    @Test
    @DisplayName("유형·애니메이션·장르·검색어 필터와 정렬을 건다")
    void filtersAndSort() {
        // given
        openNewReadSource();

        // when
        long movies = all(null, "movie", null, null).total();
        long animations = all(null, "SERIES", null, true).total();
        long dramas = all(null, null, "drama", null).total();
        long searched = all("게임", null, null, null).total();
        List<TitleListItem> byRating = page(0, 20, null, null, null, null, TitleSort.RATING_DESC).items();
        TitleListItem got = all("Game of Thrones", null, null, null).items().getFirst();

        // then
        assertEquals(5, movies);
        assertEquals(3, animations);
        assertEquals(7, dramas);
        assertEquals(2, searched);
        assertEquals("타오르는 여인의 초상", byRating.getFirst().originalTitle());
        byRating.subList(byRating.size() - 3, byRating.size()).forEach(item -> assertNull(item.voteAverage()));
        assertEquals(List.of("TMDB_TV"), got.providers());
        assertTrue(got.genres().contains("드라마"));
    }

    @Test
    @DisplayName("음수 페이지는 거절한다")
    void rejectsNegativePage() {
        // given
        openNewReadSource();

        // when
        BusinessException bad = assertThrows(BusinessException.class, () -> page(-1, 4, null, null, null, null, TitleSort.RELEASE_DESC));

        // then
        assertEquals(ErrorCode.INVALID_INPUT, bad.getErrorCode());
    }
}
