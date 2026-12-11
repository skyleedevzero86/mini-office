package com.sleekydz86.contentmeta.tmdb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import com.sleekydz86.contentmeta.global.error.BusinessException;
import com.sleekydz86.contentmeta.global.error.ErrorCode;
import com.sleekydz86.contentmeta.support.IntegrationTestSupport;
import com.sleekydz86.contentmeta.tmdb.application.TmdbExploreService;
import com.sleekydz86.contentmeta.tmdb.application.TmdbExploreViews;
import com.sleekydz86.contentmeta.tmdb.application.TmdbPersonCollector;
import com.sleekydz86.contentmeta.tmdb.application.TmdbPersonProfileService;
import com.sleekydz86.contentmeta.tmdb.application.TmdbViews;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbClient;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbCreditCall;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbMapper;
import java.util.List;
import java.util.concurrent.locks.LockSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

class PersonProfileIntegrationTest extends IntegrationTestSupport {

    private static final long PERSON = 80001L;

    @Autowired
    TmdbPersonProfileService profileService;
    @Autowired
    TmdbMapper tmdbMapper;
    @Autowired
    TmdbPersonCollector collector;
    @MockitoBean
    TmdbExploreService exploreService;
    @MockitoBean
    TmdbClient tmdbClient;

    private void saveCredit() {
        long titleId = count("SELECT MIN(title_id) FROM content_title");
        TmdbCreditCall call = new TmdbCreditCall("tester", "127.0.0.1", titleId,
                "[{\"id\": %d, \"name\": \"홍길동\", \"role\": \"CAST\", \"character\": \"역\", \"order\": 0}]".formatted(PERSON));
        tmdbMapper.callTitleTmdbCreditApply(call);
        call.verify();
    }

    private static TmdbExploreViews.Card work(String kind, long id, String title, String note) {
        return new TmdbExploreViews.Card(kind, id, title, null, "2020-01-02", null, null, null, null, note, null);
    }

    private static TmdbExploreViews.PersonDetail person(String imdbId, List<TmdbExploreViews.Card> cast) {
        return new TmdbExploreViews.PersonDetail(PERSON, "홍길동", "배우", "소개 글", "1980-03-04", null, "서울", null, List.of(),
                cast, List.of(work("movie", 11, "만든 영화", "감독")), List.of(), imdbId, null, "https://www.themoviedb.org/person/" + PERSON);
    }

    @Test
    @DisplayName("TMDB 인물 소개와 출연작 전체와 IMDb 번호를 저장하고 다시 불러도 출연작이 겹치지 않는다")
    void savesProfileAndWorks() {
        // given
        backfillAll();
        saveCredit();
        when(exploreService.person(PERSON)).thenReturn(person("nm1234567",
                List.of(work("tv", 1399, "시리즈 하나", "주인공"), work("movie", 11, "만든 영화", "카메오"), work("movie", 12, "영화 둘", null))));

        // when
        TmdbViews.PersonProfileResult first = profileService.apply(PERSON);
        TmdbViews.PersonProfileResult second = profileService.apply(PERSON);

        // then
        assertEquals(4, first.savedWorks());
        assertEquals(4, second.savedWorks());
        assertEquals(4, count("SELECT COUNT(*) FROM content_person_work WHERE tmdb_person_id = ?", PERSON));
        assertEquals("소개 글", jdbc.queryForObject("SELECT biography FROM content_person WHERE origin_system = 'TMDB' AND origin_key = ?", String.class, String.valueOf(PERSON)));
        assertEquals("1980-03-04", jdbc.queryForObject("SELECT DATE_FORMAT(birthday, '%Y-%m-%d') FROM content_person WHERE origin_system = 'TMDB' AND origin_key = ?", String.class, String.valueOf(PERSON)));
        assertEquals(1, count("SELECT COUNT(*) FROM content_external_id WHERE entity_type = 'PERSON' AND provider = 'IMDB' AND external_id = 'nm1234567'"));
        assertTrue(second.note().contains("IMDb 번호 이미 연결됨"));
    }

    @Test
    @DisplayName("우리 자료에 없는 TMDB 인물은 저장하지 않고 틀린 IMDb 번호는 건너뛴다")
    void rejectsUnknownAndSkipsBadImdb() {
        // given
        backfillAll();
        when(exploreService.person(PERSON)).thenReturn(person("bad-id", List.of()));

        // when
        BusinessException unknown = assertThrows(BusinessException.class, () -> profileService.apply(PERSON));
        saveCredit();
        TmdbViews.PersonProfileResult saved = profileService.apply(PERSON);

        // then
        assertTrue(unknown.getMessage().contains("우리 자료에 없는 TMDB 인물"));
        assertTrue(saved.note().contains("형식이 맞지 않아 건너뜀"));
        assertEquals(1, saved.savedWorks());
    }

    @Test
    @DisplayName("한꺼번에 받기는 아직 받지 않은 TMDB 인물만 골라 저장하고 실패한 인물은 사유와 함께 남긴다")
    void collectorPicksMissingPeople() {
        // given
        backfillAll();
        saveCredit();
        long titleId = count("SELECT MIN(title_id) FROM content_title");
        TmdbCreditCall other = new TmdbCreditCall("tester", "127.0.0.1", titleId,
                "[{\"id\": 80001, \"name\": \"홍길동\", \"role\": \"CAST\", \"character\": \"역\", \"order\": 0},"
                        + " {\"id\": 80002, \"name\": \"김철수\", \"role\": \"CAST\", \"character\": \"친구\", \"order\": 1}]");
        tmdbMapper.callTitleTmdbCreditApply(other);
        other.verify();
        when(exploreService.person(PERSON)).thenReturn(person(null, List.of(work("tv", 1399, "시리즈 하나", "주인공"))));
        when(exploreService.person(80002L)).thenThrow(new BusinessException(ErrorCode.TMDB_UNAVAILABLE, "인물 80002"));

        when(tmdbClient.configured()).thenReturn(true);

        // when
        collector.start(true, 2000);
        TmdbViews.PersonCollectProgress progress = waitUntilFinished();

        // then
        assertEquals("DONE", progress.status());
        assertEquals(2, progress.total());
        assertEquals(1, progress.succeeded());
        assertEquals(2, progress.savedWorks());
        assertEquals(80002L, progress.failed().getFirst().tmdbPersonId());
        assertEquals(List.of(80002L), tmdbMapper.findTmdbPeopleForProfile(true, 2000));
    }

    private TmdbViews.PersonCollectProgress waitUntilFinished() {
        long deadline = System.nanoTime() + 120_000_000_000L;
        while ("RUNNING".equals(collector.progress().status()) && System.nanoTime() < deadline) {
            LockSupport.parkNanos(50_000_000L);
        }
        return collector.progress();
    }
}
