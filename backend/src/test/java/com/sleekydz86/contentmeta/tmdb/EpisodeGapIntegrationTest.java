package com.sleekydz86.contentmeta.tmdb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import com.sleekydz86.contentmeta.catalog.application.CatalogEditService;
import com.sleekydz86.contentmeta.catalog.application.EpisodeCommand;
import com.sleekydz86.contentmeta.global.error.BusinessException;
import com.sleekydz86.contentmeta.global.error.ErrorCode;
import com.sleekydz86.contentmeta.support.IntegrationTestSupport;
import com.sleekydz86.contentmeta.tmdb.application.TmdbService;
import com.sleekydz86.contentmeta.tmdb.application.TmdbViews;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbClient;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbModels;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

class EpisodeGapIntegrationTest extends IntegrationTestSupport {

    private static final long GOT = 1399L;

    @MockitoBean
    TmdbClient tmdbClient;

    @Autowired
    TmdbService tmdbService;

    @Autowired
    CatalogEditService catalogEditService;

    @BeforeEach
    void clearCache() {
        tmdbService.clearCache();
    }

    private long gotTitleId() {
        return count("SELECT entity_id FROM content_external_id WHERE provider = 'TMDB_TV' AND external_id = '1399'");
    }

    private static TmdbModels.Season seasonOne() {
        return new TmdbModels.Season(1, "Season 1", "2011-04-17", List.of(
                new TmdbModels.SeasonEpisode(1, "Winter Is Coming", "2011-04-17", 62),
                new TmdbModels.SeasonEpisode(2, "The Kingsroad", "2011-04-24", 56),
                new TmdbModels.SeasonEpisode(3, "Lord Snow", "2011-05-01", 0)));
    }

    private static EpisodeCommand add(long titleId, int episodeNo) {
        return new EpisodeCommand("C", titleId, 1, episodeNo, "회차 " + episodeNo, LocalDate.of(2011, 4, 17), 60,
                "Season 1", LocalDate.of(2011, 4, 17), 3, false);
    }

    private static EpisodeCommand remove(long titleId, int episodeNo, boolean dropSeason) {
        return new EpisodeCommand("D", titleId, 1, episodeNo, null, null, null, null, null, null, dropSeason);
    }

    @Test
    @DisplayName("시즌이 없는 시리즈는 TMDB 회차가 모두 빠진 회차로 나오고, 하나를 넣으면 시즌이 생기고 그 회차만 빠진 목록에서 사라진다")
    void findAndFillGap() {
        // given
        backfillAll();
        long titleId = gotTitleId();
        when(tmdbClient.configured()).thenReturn(true);
        when(tmdbClient.tvSeason(GOT, 1, "ko-KR")).thenReturn(seasonOne());

        // when
        TmdbViews.EpisodeGap before = tmdbService.episodeGap(titleId, 1);
        catalogEditService.episode(add(titleId, 2));
        TmdbViews.EpisodeGap after = tmdbService.episodeGap(titleId, 1);

        // then
        assertFalse(before.seasonExists());
        assertEquals(List.of(1, 2, 3), before.missing().stream().map(TmdbViews.EpisodeDraft::episodeNo).toList());
        assertEquals(null, before.missing().get(2).runtimeMin());
        assertTrue(after.seasonExists());
        assertEquals(3, after.recordedEpisodes());
        assertEquals(List.of(1, 3), after.missing().stream().map(TmdbViews.EpisodeDraft::episodeNo).toList());
        assertEquals(1, count("SELECT COUNT(*) FROM work_log WHERE procedure_nm = 'sp_episode_cud'"));
        assertTrue(verifyNow().clean());
        assertEquals(1, count("SELECT COUNT(*) FROM content_season WHERE title_id = ? AND episode_count > (SELECT COUNT(*) FROM content_episode e WHERE e.season_id = content_season.season_id)", titleId));
    }

    @Test
    @DisplayName("같은 회차는 두 번 넣지 못하고, 지울 때 빈 시즌 지우기를 켜면 시즌까지 사라진다")
    void duplicateAndRevert() {
        // given
        backfillAll();
        long titleId = gotTitleId();
        catalogEditService.episode(add(titleId, 1));

        // when
        BusinessException duplicate = assertThrows(BusinessException.class, () -> catalogEditService.episode(add(titleId, 1)));
        catalogEditService.episode(remove(titleId, 1, true));

        // then
        assertEquals(ErrorCode.PROCEDURE_FAILED, duplicate.getErrorCode());
        assertEquals(0, count("SELECT COUNT(*) FROM content_season WHERE title_id = ?", titleId));
    }

    @Test
    @DisplayName("영화에는 회차를 넣을 수 없고 TMDB_TV 연결이 없으면 빠진 회차를 찾지 않는다")
    void rejectsMovie() {
        // given
        backfillAll();
        long movieId = count("SELECT MIN(title_id) FROM content_title WHERE title_type = 'MOVIE'");

        // when
        BusinessException insert = assertThrows(BusinessException.class, () -> catalogEditService.episode(add(movieId, 1)));
        BusinessException gap = assertThrows(BusinessException.class, () -> tmdbService.episodeGap(movieId, 1));

        // then
        assertEquals(ErrorCode.PROCEDURE_FAILED, insert.getErrorCode());
        assertEquals(ErrorCode.TMDB_NOT_LINKED, gap.getErrorCode());
    }
}
