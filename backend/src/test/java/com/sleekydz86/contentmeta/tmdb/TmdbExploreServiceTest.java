package com.sleekydz86.contentmeta.tmdb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.when;

import com.sleekydz86.contentmeta.catalog.infrastructure.CatalogMapper;
import com.sleekydz86.contentmeta.catalog.infrastructure.TitleLinkRow;
import com.sleekydz86.contentmeta.global.config.AppProperties;
import com.sleekydz86.contentmeta.global.error.BusinessException;
import com.sleekydz86.contentmeta.global.error.ErrorCode;
import com.sleekydz86.contentmeta.migration.domain.ReadSource;
import com.sleekydz86.contentmeta.tmdb.application.TmdbExploreService;
import com.sleekydz86.contentmeta.tmdb.application.TmdbExploreViews;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbClient;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class TmdbExploreServiceTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private TmdbClient client;
    private CatalogMapper catalogMapper;
    private TmdbExploreService service;

    @BeforeEach
    void setUp() {
        client = mock(TmdbClient.class);
        catalogMapper = mock(CatalogMapper.class);
        when(client.imageUrl(any(), anyString())).thenAnswer(call -> call.getArgument(0) == null ? null : "img" + call.getArgument(0));
        AppProperties properties = new AppProperties("", ReadSource.LEGACY, null,
                new AppProperties.Tmdb("key", "https://api.themoviedb.org/3", "https://image.tmdb.org/t/p", "ko-KR", 5000, 30));
        service = new TmdbExploreService(client, catalogMapper, properties);
    }

    @Test
    void rejectsUnknownListWithoutCallingTmdb() {
        // when
        BusinessException exception = assertThrows(BusinessException.class, () -> service.list("unknown", 1));

        // then
        assertEquals(ErrorCode.INVALID_INPUT, exception.getErrorCode());
        assertEquals(0, mockingDetails(client).getInvocations().stream().filter(call -> call.getMethod().getName().equals("json")).count());
    }

    @Test
    void personWorksSkipTalkShowsAndCoWorkersCountSharedTitles() {
        // given
        when(client.json(anyString(), eq("/person/{id}"), anyMap(), eq(10L))).thenReturn(node("""
                {"id":10,"name":"배우","biography":"소개","known_for_department":"Acting",
                 "combined_credits":{"cast":[
                   {"id":1,"media_type":"movie","title":"영화 하나","release_date":"2020-01-01","character":"형사","vote_count":900},
                   {"id":2,"media_type":"tv","name":"시리즈 둘","first_air_date":"2022-05-01","character":"검사","vote_count":500},
                   {"id":3,"media_type":"tv","name":"토크쇼","first_air_date":"2023-01-01","character":"Self","genre_ids":[10767],"vote_count":9999}
                 ],"crew":[]}}
                """));
        when(client.json(anyString(), eq("/movie/{id}/credits"), anyMap(), eq(1L))).thenReturn(node("""
                {"cast":[{"id":10,"name":"배우"},{"id":20,"name":"동료"},{"id":30,"name":"한 번"}],
                 "crew":[{"id":40,"name":"감독","job":"Director"}]}
                """));
        when(client.json(anyString(), eq("/tv/{id}/aggregate_credits"), anyMap(), eq(2L))).thenReturn(node("""
                {"cast":[{"id":20,"name":"동료"}],"crew":[{"id":41,"name":"연출","jobs":[{"job":"Director"}]}]}
                """));

        TitleLinkRow link = new TitleLinkRow();
        link.setProvider("TMDB_MOVIE");
        link.setExternalId("1");
        link.setTitleId(77L);
        when(catalogMapper.findTitleLinks(List.of("1"), List.of("2"))).thenReturn(List.of(link));

        // when
        TmdbExploreViews.PersonDetail person = service.person(10L);
        TmdbExploreViews.CoWorkers coWorkers = service.coWorkers(10L);

        // then
        assertEquals(List.of("시리즈 둘", "영화 하나"), person.castWorks().stream().map(TmdbExploreViews.Card::title).toList());
        assertEquals("배우", person.knownFor());
        assertEquals(Arrays.asList(null, 77L), person.castWorks().stream().map(TmdbExploreViews.Card::internalTitleId).toList());
        assertEquals(20L, coWorkers.actors().getFirst().tmdbId());
        assertEquals(2, coWorkers.actors().getFirst().sharedCount());
        assertEquals(2, coWorkers.actors().size());
        assertEquals(List.of(40L, 41L), coWorkers.directors().stream().map(TmdbExploreViews.CoStar::tmdbId).toList());
    }

    @Test
    void titleDetailPutsKoreanTrailerFirstAndFindsInternalTitle() {
        // given
        when(client.json(anyString(), eq("/tv/{id}"), anyMap(), eq(1399L))).thenReturn(node("""
                {"id":1399,"name":"왕좌의 게임","overview":"줄거리","first_air_date":"2011-04-17",
                 "videos":{"results":[
                   {"name":"영어 클립","key":"c","site":"YouTube","type":"Clip","iso_639_1":"en"},
                   {"name":"영어 예고편","key":"b","site":"YouTube","type":"Trailer","iso_639_1":"en"},
                   {"name":"한국어 예고편","key":"a","site":"YouTube","type":"Trailer","iso_639_1":"ko"}]},
                 "reviews":{"results":[{"author":"리뷰어","content":"좋음","created_at":"2024-01-02T00:00:00Z"}]},
                 "content_ratings":{"results":[{"iso_3166_1":"KR","rating":"19"}]},
                 "seasons":[{"season_number":0,"name":"특별편","episode_count":3},{"season_number":1,"name":"시즌 1","episode_count":10}]}
                """));
        when(catalogMapper.findTitleIdByExternalId("TMDB_TV", "1399")).thenReturn(9L);

        // when
        TmdbExploreViews.TitleDetail detail = service.title("tv", 1399L);

        // then
        assertEquals(List.of("a", "b", "c"), detail.videos().stream().map(TmdbExploreViews.Video::youtubeKey).toList());
        assertEquals(9L, detail.internalTitleId());
        assertEquals("19", detail.certification());
        assertEquals(List.of(1, 0), detail.seasons().stream().map(TmdbExploreViews.SeasonSummary::seasonNo).toList());
        assertEquals("2024-01-02", detail.reviews().getFirst().createdAt());
    }

    @Test
    void episodeListsRegularCastBeforeGuestsAndNamesCrewRoles() {
        // given
        when(client.json(anyString(), eq("/tv/{id}/season/{season}/episode/{episode}"), anyMap(), eq(300523L), eq(1), eq(1))).thenReturn(node("""
                {"name":"에피소드 1","overview":"줄거리","air_date":"2026-11-20","runtime":55,
                 "credits":{"cast":[{"id":1,"name":"손석구","character":"김석"}]},
                 "guest_stars":[{"id":1,"name":"손석구"},{"id":2,"name":"손님","character":"범인"}],
                 "crew":[{"id":3,"name":"감독","job":"Director"},{"id":4,"name":"작가","job":"Writer"},{"id":5,"name":"촬영","job":"Camera"}],
                 "videos":{"results":[]}}
                """));

        // when
        TmdbExploreViews.EpisodeDetail episode = service.episode(300523L, 1, 1);

        // then
        assertEquals(List.of(1L, 2L), episode.cast().stream().map(TmdbExploreViews.PersonCard::tmdbId).toList());
        assertEquals("범인 특별 출연", episode.cast().get(1).role());
        assertEquals(List.of("연출", "극본"), episode.crew().stream().map(TmdbExploreViews.PersonCard::role).toList());
        assertEquals("줄거리", episode.overview());
        assertEquals(0, episode.videos().size());
    }

    private static JsonNode node(String json) {
        return JSON.readTree(json);
    }
}
