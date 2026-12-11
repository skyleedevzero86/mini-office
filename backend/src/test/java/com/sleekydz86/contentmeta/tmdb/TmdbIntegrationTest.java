package com.sleekydz86.contentmeta.tmdb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sleekydz86.contentmeta.global.error.BusinessException;
import com.sleekydz86.contentmeta.global.error.ErrorCode;
import com.sleekydz86.contentmeta.support.IntegrationTestSupport;
import com.sleekydz86.contentmeta.tmdb.application.ApplyRevertCommand;
import com.sleekydz86.contentmeta.tmdb.application.TmdbService;
import com.sleekydz86.contentmeta.tmdb.application.TmdbViews;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbClient;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbModels;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

class TmdbIntegrationTest extends IntegrationTestSupport {

    private static final long GOT = 1399L;

    @MockitoBean
    TmdbClient tmdbClient;

    @Autowired
    TmdbService tmdbService;

    @BeforeEach
    void clearCache() {
        tmdbService.clearCache();
    }

    private long gotTitleId() {
        return count("SELECT entity_id FROM content_external_id WHERE provider = 'TMDB_TV' AND external_id = '1399'");
    }

    private static TmdbModels.Tv got(String name, String overview, String posterPath) {
        TmdbModels.Credits credits = new TmdbModels.Credits(
                List.of(new TmdbModels.Cast(239019L, "Kit Harington", "Jon Snow", "/kit.jpg", 0)),
                List.of(new TmdbModels.Crew(9813L, "David Nutter", "Director", "Directing")));
        return new TmdbModels.Tv(GOT, name, "Game of Thrones", overview, null, posterPath, "/backdrop.jpg", "2011-04-17",
                List.of(60), 8, 73, 8.5, 25000, List.of(new TmdbModels.Genre(18, "드라마")), null, "Ended",
                List.of(new TmdbModels.Named(9813L, "David Benioff")), List.of(new TmdbModels.Named(49L, "HBO")),
                new TmdbModels.ExternalIds("tt0944947"), credits,
                new TmdbModels.Videos(List.of(
                        new TmdbModels.Video("Official Trailer", "en-key", "YouTube", "Trailer", "en", true),
                        new TmdbModels.Video("메인 예고편", "ko-key", "YouTube", "Trailer", "ko", true),
                        new TmdbModels.Video("Behind", "bts-key", "YouTube", "Featurette", "en", true))));
    }

    @Test
    @DisplayName("키가 없으면 상세 패널은 안내 상태로 오고, 반영은 거절한다")
    void notConfigured() {
        // given
        openNewReadSource();
        when(tmdbClient.configured()).thenReturn(false);
        when(tmdbClient.tv(eq(GOT), anyString())).thenThrow(new BusinessException(ErrorCode.TMDB_NOT_CONFIGURED));

        // when
        TmdbViews.Title view = tmdbService.titleView(gotTitleId());
        BusinessException error = assertThrows(BusinessException.class, () -> tmdbService.apply(gotTitleId()));

        // then
        assertFalse(view.configured());
        assertEquals(ErrorCode.TMDB_NOT_CONFIGURED, error.getErrorCode());
    }

    @Test
    @DisplayName("TMDB ID가 없는 작품은 linked=false로 온다")
    void notLinked() {
        // given
        openNewReadSource();
        when(tmdbClient.configured()).thenReturn(true);
        long movieId = count("SELECT MIN(title_id) FROM content_title WHERE title_type = 'MOVIE'");

        // when
        TmdbViews.Title view = tmdbService.titleView(movieId);

        // then
        assertTrue(view.configured());
        assertFalse(view.linked());
    }

    @Test
    @DisplayName("연결된 TV는 한국어 상세를 보여 주고, 같은 작품은 캐시에서 다시 쓴다")
    void viewLinkedTvWithCache() {
        // given
        openNewReadSource();
        when(tmdbClient.configured()).thenReturn(true);
        when(tmdbClient.tv(GOT, "ko-KR")).thenReturn(got("왕좌의 게임", "칠왕국의 철왕좌를 두고 벌어지는 이야기", "/ko-poster.jpg"));
        when(tmdbClient.imageUrl("/ko-poster.jpg", "w500")).thenReturn("https://image.tmdb.org/t/p/w500/ko-poster.jpg");

        // when
        TmdbViews.Title view = tmdbService.titleView(gotTitleId());
        tmdbService.titleView(gotTitleId());

        // then
        assertTrue(view.linked());
        assertEquals("왕좌의 게임", view.title());
        assertEquals("https://image.tmdb.org/t/p/w500/ko-poster.jpg", view.posterUrl());
        assertEquals(List.of("David Benioff"), view.directors());
        assertEquals("Jon Snow", view.cast().getFirst().character());
        assertEquals("tt0944947", view.imdbId());
        assertEquals(73, (int) view.episodes());
        assertEquals(List.of("ko-key", "en-key"), view.trailers().stream().map(TmdbViews.Trailer::youtubeKey).toList());
        verify(tmdbClient, times(1)).tv(GOT, "ko-KR");
    }

    @Test
    @DisplayName("반영하면 포스터·IMDB·영어 줄거리가 들어가고, 레거시 동기화와 대조가 그 값을 지우거나 불일치로 보지 않는다")
    void applyKeepsVerifyClean() {
        // given
        backfillAll();
        verifyNow();
        when(tmdbClient.configured()).thenReturn(true);
        when(tmdbClient.tv(GOT, "ko-KR")).thenReturn(got("왕좌의 게임", "한국어 줄거리", "/ko-poster.jpg"));
        when(tmdbClient.tv(GOT, "en-US")).thenReturn(got("Game of Thrones", "Seven noble families fight for control.", "/en-poster.jpg"));
        long titleId = gotTitleId();

        // when
        TmdbViews.ApplyResult result = tmdbService.apply(titleId);

        // then
        assertTrue(result.note().contains("포스터 반영"));
        assertTrue(result.note().contains("IMDB tt0944947 연결"));
        assertEquals("/ko-poster.jpg", jdbc.queryForObject("SELECT poster_path FROM content_title WHERE title_id = ?", String.class, titleId));
        assertEquals("API", jdbc.queryForObject(
                "SELECT match_method FROM content_external_id WHERE entity_id = ? AND provider = 'IMDB'", String.class, titleId));
        assertEquals("Seven noble families fight for control.", jdbc.queryForObject(
                "SELECT overview FROM content_localization WHERE title_id = ? AND lang_code = 'en'", String.class, titleId));
        assertEquals(1, count("SELECT COUNT(*) FROM work_log WHERE procedure_nm = 'sp_title_tmdb_apply'"));

        // when
        jdbc.update("UPDATE MergedTVShow SET overview = '레거시 줄거리 수정' WHERE tvNumber = '1399' AND mgSeq = 2");
        migrationService.syncAll(100);

        // then
        assertEquals("/ko-poster.jpg", jdbc.queryForObject("SELECT poster_path FROM content_title WHERE title_id = ?", String.class, titleId));
        assertTrue(verifyNow().clean());
    }

    @Test
    @DisplayName("반영은 운영자가 고친 영어 현지화와 이미 연결된 IMDB 번호를 덮지 않고 포스터만 바꾼다")
    void applyKeepsOperatorValues() {
        // given
        backfillAll();
        when(tmdbClient.configured()).thenReturn(true);
        when(tmdbClient.tv(GOT, "ko-KR")).thenReturn(got("왕좌의 게임", "한국어 줄거리", "/ko-poster.jpg"));
        when(tmdbClient.tv(GOT, "en-US")).thenReturn(got("Game of Thrones", "TMDB English overview.", "/en-poster.jpg"));
        long titleId = gotTitleId();
        jdbc.update("""
                INSERT INTO content_localization (title_id, lang_code, local_title, overview, source)
                VALUES (?, 'en', 'Operator Title', 'Operator overview.', 'MANUAL')
                ON DUPLICATE KEY UPDATE local_title = VALUES(local_title), overview = VALUES(overview), source = 'MANUAL'""", titleId);
        jdbc.update("DELETE FROM content_external_id WHERE entity_type = 'TITLE' AND entity_id = ? AND provider = 'IMDB'", titleId);
        jdbc.update("""
                INSERT INTO content_external_id (entity_type, entity_id, provider, external_id, match_method, verified)
                VALUES ('TITLE', ?, 'IMDB', 'tt1111111', 'MANUAL', 1)""", titleId);

        // when
        tmdbService.apply(titleId);

        // then
        assertEquals("/ko-poster.jpg", jdbc.queryForObject("SELECT poster_path FROM content_title WHERE title_id = ?", String.class, titleId));
        assertEquals("Operator overview.", jdbc.queryForObject(
                "SELECT overview FROM content_localization WHERE title_id = ? AND lang_code = 'en'", String.class, titleId));
        assertEquals("MANUAL", jdbc.queryForObject(
                "SELECT source FROM content_localization WHERE title_id = ? AND lang_code = 'en'", String.class, titleId));
        assertEquals("tt1111111", jdbc.queryForObject(
                "SELECT external_id FROM content_external_id WHERE entity_type = 'TITLE' AND entity_id = ? AND provider = 'IMDB'", String.class, titleId));
    }

    @Test
    @DisplayName("미리 보기는 항목마다 바꾸기 전과 후를 보여 주고 고른 항목만 반영한다")
    void previewThenApplyChosenField() {
        // given
        backfillAll();
        when(tmdbClient.configured()).thenReturn(true);
        when(tmdbClient.tv(GOT, "ko-KR")).thenReturn(got("왕좌의 게임", "한국어 줄거리", "/ko-poster.jpg"));
        when(tmdbClient.tv(GOT, "en-US")).thenReturn(got("Game of Thrones", "English overview.", "/en-poster.jpg"));
        long titleId = gotTitleId();
        jdbc.update("""
                INSERT INTO content_localization (title_id, lang_code, local_title, overview, source)
                VALUES (?, 'en', 'Operator Title', NULL, 'MANUAL')
                ON DUPLICATE KEY UPDATE local_title = VALUES(local_title), overview = NULL, source = 'MANUAL'""", titleId);
        String posterBefore = jdbc.queryForObject("SELECT poster_path FROM content_title WHERE title_id = ?", String.class, titleId);

        // when
        TmdbViews.ApplyPreview preview = tmdbService.applyPreview(titleId);
        TmdbViews.ApplyResult result = tmdbService.apply(titleId, Set.of("imdb"));

        // then
        Map<String, TmdbViews.PreviewItem> items = preview.items().stream()
                .collect(Collectors.toMap(TmdbViews.PreviewItem::field, item -> item));
        assertEquals("CHANGE", items.get("POSTER").action());
        assertEquals("/ko-poster.jpg", items.get("POSTER").tmdb());
        assertEquals("KEEP", items.get("EN_LOCALIZATION").action());
        assertTrue(result.note().contains("IMDB tt0944947 연결"));
        assertEquals(posterBefore, jdbc.queryForObject("SELECT poster_path FROM content_title WHERE title_id = ?", String.class, titleId));
        assertEquals("SAME", tmdbService.applyPreview(titleId).items().stream()
                .filter(item -> "IMDB".equals(item.field())).findFirst().orElseThrow().action());
        BusinessException bad = assertThrows(BusinessException.class, () -> tmdbService.apply(titleId, Set.of("RUNTIME")));
        assertEquals(ErrorCode.INVALID_INPUT, bad.getErrorCode());
    }

    @Test
    @DisplayName("반영을 되돌리면 포스터와 TMDB가 붙인 IMDb 연결과 영어 현지화가 반영하기 전으로 돌아간다")
    void revertApplyRestoresBefore() {
        // given
        backfillAll();
        when(tmdbClient.configured()).thenReturn(true);
        when(tmdbClient.tv(GOT, "ko-KR")).thenReturn(got("왕좌의 게임", "한국어 줄거리", "/ko-poster.jpg"));
        when(tmdbClient.tv(GOT, "en-US")).thenReturn(got("Game of Thrones", "English overview.", "/en-poster.jpg"));
        long titleId = gotTitleId();
        jdbc.update("DELETE FROM content_localization WHERE title_id = ? AND lang_code = 'en'", titleId);
        jdbc.update("DELETE FROM content_external_id WHERE entity_type = 'TITLE' AND entity_id = ? AND provider = 'IMDB'", titleId);
        String posterBefore = jdbc.queryForObject("SELECT poster_path FROM content_title WHERE title_id = ?", String.class, titleId);
        tmdbService.apply(titleId);

        // when
        TmdbViews.ApplyResult result = tmdbService.revertApply(titleId,
                new ApplyRevertCommand(posterBefore != null, posterBefore, false, false, null, null, null));

        // then
        assertTrue(result.note().contains("TMDB가 붙인 IMDb 연결 뗌"));
        assertEquals(posterBefore, jdbc.queryForObject("SELECT poster_path FROM content_title WHERE title_id = ?", String.class, titleId));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM content_external_id WHERE entity_type = 'TITLE' AND entity_id = ? AND provider = 'IMDB'", Integer.class, titleId));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM content_localization WHERE title_id = ? AND lang_code = 'en'", Integer.class, titleId));
    }

    @Test
    @DisplayName("되돌리는 사이 운영자가 고친 영어 현지화와 운영자가 붙인 IMDb 연결은 그대로 둔다")
    void revertApplyKeepsOperatorValues() {
        // given
        backfillAll();
        long titleId = gotTitleId();
        jdbc.update("DELETE FROM content_external_id WHERE entity_type = 'TITLE' AND entity_id = ? AND provider = 'IMDB'", titleId);
        jdbc.update("""
                INSERT INTO content_external_id (entity_type, entity_id, provider, external_id, match_method, verified)
                VALUES ('TITLE', ?, 'IMDB', 'tt0944947', 'MANUAL', 1)""", titleId);
        jdbc.update("""
                INSERT INTO content_localization (title_id, lang_code, local_title, overview, source)
                VALUES (?, 'en', 'Operator Title', NULL, 'MANUAL')
                ON DUPLICATE KEY UPDATE local_title = VALUES(local_title), overview = NULL, source = 'MANUAL'""", titleId);

        // when
        TmdbViews.ApplyResult result = tmdbService.revertApply(titleId,
                new ApplyRevertCommand(false, null, false, true, "Old Title", null, "TMDB"));

        // then
        assertTrue(result.note().contains("운영자 값이라 그대로 둠"));
        BusinessException missing = assertThrows(BusinessException.class,
                () -> tmdbService.revertApply(titleId, new ApplyRevertCommand(null, null, false, false, null, null, null)));
        assertEquals(ErrorCode.INVALID_INPUT, missing.getErrorCode());
        assertEquals("Operator Title", jdbc.queryForObject("SELECT local_title FROM content_localization WHERE title_id = ? AND lang_code = 'en'", String.class, titleId));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM content_external_id WHERE entity_type = 'TITLE' AND entity_id = ? AND provider = 'IMDB'", Integer.class, titleId));
    }
}
