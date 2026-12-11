package com.sleekydz86.contentmeta.tmdb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.sleekydz86.contentmeta.global.config.AppProperties;
import com.sleekydz86.contentmeta.global.error.BusinessException;
import com.sleekydz86.contentmeta.global.error.ErrorCode;
import com.sleekydz86.contentmeta.migration.domain.ReadSource;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbClient;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbModels;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.List;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class TmdbClientRetryTest {

    private static final String SEASON_JSON = """
            {"season_number": 1, "episodes": []}
            """;

    private final List<Long> waits = new ArrayList<>();
    private MockRestServiceServer server;
    private TmdbClient client;

    @BeforeEach
    void setUp() {
        AppProperties properties = new AppProperties("", ReadSource.LEGACY,
                new AppProperties.Batch(false, 60000, 500, "0 10 * * * *", "0 10 4 * * *"),
                new AppProperties.Tmdb("test-key", "https://tmdb.test/3", "https://image.test/t/p", "ko-KR", 5000, 30));
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new TmdbClient(properties, builder, waits::add);
    }

    @Test
    @DisplayName("요청이 너무 많다는 응답을 받으면 알려 준 시간만큼 쉬고 다시 불러 결과를 받는다")
    void retryAfterTooManyRequests() {
        // given
        HttpHeaders headers = new HttpHeaders();
        headers.add("Retry-After", "2");
        server.expect(once(), requestTo(Matchers.startsWith("https://tmdb.test/3/tv/1399/season/1")))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).headers(headers));
        server.expect(once(), requestTo(Matchers.startsWith("https://tmdb.test/3/tv/1399/season/1")))
                .andRespond(withSuccess(SEASON_JSON, MediaType.APPLICATION_JSON));

        // when
        TmdbModels.Season season = client.tvSeason(1399L, 1, "ko-KR");

        // then
        assertEquals(1, season.seasonNumber());
        assertEquals(List.of(2000L), waits);
        server.verify();
    }

    @Test
    @DisplayName("서버 오류와 시간 초과는 조금씩 더 쉬며 다시 부르고 세 번 모두 실패하면 TMDB 응답 없음으로 끝낸다")
    void giveUpAfterThreeAttempts() {
        // given
        server.expect(once(), requestTo(Matchers.startsWith("https://tmdb.test/3/tv/1399/season/1")))
                .andRespond(withServerError());
        server.expect(times(2), requestTo(Matchers.startsWith("https://tmdb.test/3/tv/1399/season/1")))
                .andRespond(withException(new SocketTimeoutException("read timed out")));

        // when
        BusinessException error = assertThrows(BusinessException.class, () -> client.tvSeason(1399L, 1, "ko-KR"));

        // then
        assertEquals(ErrorCode.TMDB_UNAVAILABLE, error.getErrorCode());
        assertEquals(List.of(1000L, 2000L), waits);
        server.verify();
    }

    @Test
    @DisplayName("없는 번호는 다시 부르지 않고 바로 끝낸다")
    void noRetryForNotFound() {
        // given
        server.expect(once(), requestTo(Matchers.startsWith("https://tmdb.test/3/tv/1/season/1")))
                .andRespond(withResourceNotFound());

        // when
        BusinessException error = assertThrows(BusinessException.class, () -> client.tvSeason(1L, 1, "ko-KR"));

        // then
        assertEquals(ErrorCode.TMDB_UNAVAILABLE, error.getErrorCode());
        assertEquals(List.of(), waits);
        server.verify();
    }
}
