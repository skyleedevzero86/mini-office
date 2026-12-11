package com.sleekydz86.contentmeta.tmdb.infrastructure;

import com.sleekydz86.contentmeta.global.config.AppProperties;
import com.sleekydz86.contentmeta.global.error.BusinessException;
import com.sleekydz86.contentmeta.global.error.ErrorCode;
import java.net.URI;
import java.time.Duration;
import java.util.Map;
import java.util.function.Function;
import java.util.function.LongConsumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriBuilder;
import tools.jackson.databind.JsonNode;

@Component
public class TmdbClient {

    private static final String VIDEO_LANGUAGES = "ko,en,null";

    private static final Logger log = LoggerFactory.getLogger(TmdbClient.class);
    private static final int MAX_ATTEMPTS = 3;
    private static final long MAX_WAIT_MS = 10_000;

    private final AppProperties.Tmdb properties;
    private final RestClient restClient;
    private final LongConsumer pause;

    @Autowired
    public TmdbClient(AppProperties appProperties) {
        this(appProperties, RestClient.builder().requestFactory(requestFactory(appProperties.tmdb())), TmdbClient::sleep);
    }

    public TmdbClient(AppProperties appProperties, RestClient.Builder builder, LongConsumer pause) {
        this.properties = appProperties.tmdb();
        this.pause = pause;
        builder.baseUrl(properties.baseUrl());
        if (isBearerToken()) {
            builder.defaultHeader("Authorization", "Bearer " + properties.apiKey().trim());
        }
        this.restClient = builder.build();
    }

    public boolean configured() {
        return properties.configured();
    }

    public TmdbModels.Movie movie(long movieId, String language) {
        return get(uri -> withAuth(uri.path("/movie/{id}")
                .queryParam("language", language)
                .queryParam("append_to_response", "credits,videos")
                .queryParam("include_video_language", VIDEO_LANGUAGES)).build(movieId), TmdbModels.Movie.class, "movie " + movieId);
    }

    public TmdbModels.Movie movieFacts(long movieId, String language) {
        return get(uri -> withAuth(uri.path("/movie/{id}")
                .queryParam("language", language)
                .queryParam("append_to_response", "release_dates")).build(movieId), TmdbModels.Movie.class, "movie " + movieId);
    }

    public TmdbModels.Tv tv(long tvId, String language) {
        return get(uri -> withAuth(uri.path("/tv/{id}")
                .queryParam("language", language)
                .queryParam("append_to_response", "credits,external_ids,videos")
                .queryParam("include_video_language", VIDEO_LANGUAGES)).build(tvId), TmdbModels.Tv.class, "tv " + tvId);
    }

    public TmdbModels.AggregateCredits tvCredits(long tvId, String language) {
        return get(uri -> withAuth(uri.path("/tv/{id}/aggregate_credits")
                .queryParam("language", language)).build(tvId), TmdbModels.AggregateCredits.class, "tv " + tvId + " credits");
    }

    public TmdbModels.Season tvSeason(long tvId, int seasonNo, String language) {
        return get(uri -> withAuth(uri.path("/tv/{id}/season/{season}")
                .queryParam("language", language)).build(tvId, seasonNo), TmdbModels.Season.class, "tv " + tvId + " season " + seasonNo);
    }

    public TmdbModels.SearchPage search(String type, String query, Integer year, String language) {
        String yearParam = "tv".equals(type) ? "first_air_date_year" : "year";
        return get(uri -> {
            UriBuilder builder = uri.path("/search/" + type)
                    .queryParam("query", query)
                    .queryParam("language", language)
                    .queryParam("include_adult", false);
            if (year != null) {
                builder.queryParam(yearParam, year);
            }
            return withAuth(builder).build();
        }, TmdbModels.SearchPage.class, "search " + type);
    }

    public JsonNode json(String what, String path, Map<String, String> params, Object... variables) {
        return get(uri -> {
            UriBuilder builder = uri.path(path);
            params.forEach(builder::queryParam);
            return withAuth(builder).build(variables);
        }, JsonNode.class, what);
    }

    public String imageUrl(String path, String size) {
        if (path == null || path.isBlank()) {
            return null;
        }
        return properties.imageBaseUrl() + "/" + size + path;
    }

    private <T> T get(Function<UriBuilder, URI> uri, Class<T> type, String what) {
        if (!configured()) {
            throw new BusinessException(ErrorCode.TMDB_NOT_CONFIGURED);
        }
        for (int attempt = 1; ; attempt++) {
            try {
                return getOnce(uri, type, what);
            } catch (HttpClientErrorException.TooManyRequests exception) {
                if (attempt >= MAX_ATTEMPTS) {
                    throw new BusinessException(ErrorCode.TMDB_UNAVAILABLE, what + ": TMDB가 요청이 너무 많다고 해서 세 번 모두 받지 못했습니다.", exception);
                }
                waitBeforeRetry(what, attempt, retryAfterMs(exception, attempt), "요청이 너무 많음");
            } catch (HttpServerErrorException | ResourceAccessException exception) {
                if (attempt >= MAX_ATTEMPTS) {
                    throw new BusinessException(ErrorCode.TMDB_UNAVAILABLE, what + ": TMDB 응답을 세 번 모두 받지 못했습니다.", exception);
                }
                waitBeforeRetry(what, attempt, backoffMs(attempt), "응답 없음이나 서버 오류");
            }
        }
    }

    private void waitBeforeRetry(String what, int attempt, long waitMs, String reason) {
        log.warn("TMDB 다시 부르기 {} {}번째 실패 이유 {} 기다리는 시간 {}밀리초", what, attempt, reason, waitMs);
        pause.accept(waitMs);
    }

    private static long backoffMs(int attempt) {
        return 1000L * attempt;
    }

    private static long retryAfterMs(HttpClientErrorException exception, int attempt) {
        String header = exception.getResponseHeaders() == null ? null : exception.getResponseHeaders().getFirst("Retry-After");
        if (header != null) {
            try {
                return Math.clamp(Long.parseLong(header.trim()) * 1000L, 0L, MAX_WAIT_MS);
            } catch (NumberFormatException ignored) {
                return backoffMs(attempt);
            }
        }
        return backoffMs(attempt);
    }

    private static void sleep(long waitMs) {
        try {
            Thread.sleep(waitMs);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new BusinessException(ErrorCode.TMDB_UNAVAILABLE, "TMDB 다시 부르기를 기다리다 멈췄습니다.", exception);
        }
    }

    private static SimpleClientHttpRequestFactory requestFactory(AppProperties.Tmdb properties) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofMillis(properties.timeoutMs()));
        requestFactory.setReadTimeout(Duration.ofMillis(properties.timeoutMs()));
        return requestFactory;
    }

    private <T> T getOnce(Function<UriBuilder, URI> uri, Class<T> type, String what) {
        try {
            T body = restClient.get().uri(uri).retrieve().body(type);
            if (body == null) {
                throw new BusinessException(ErrorCode.TMDB_UNAVAILABLE, what + ": 빈 응답");
            }
            return body;
        } catch (HttpClientErrorException.NotFound exception) {
            throw new BusinessException(ErrorCode.TMDB_UNAVAILABLE, what + ": TMDB에 없는 ID입니다.");
        } catch (HttpClientErrorException.TooManyRequests | HttpServerErrorException | ResourceAccessException exception) {
            throw exception;
        } catch (HttpClientErrorException.Unauthorized exception) {
            throw new BusinessException(ErrorCode.TMDB_UNAVAILABLE, "TMDB가 키를 거절했습니다(401). TMDB_API_KEY를 확인하세요.");
        } catch (RestClientException exception) {
            throw new BusinessException(ErrorCode.TMDB_UNAVAILABLE, what + ": " + exception.getMessage(), exception);
        }
    }

    private UriBuilder withAuth(UriBuilder builder) {
        return isBearerToken() ? builder : builder.queryParam("api_key", properties.apiKey().trim());
    }

    private boolean isBearerToken() {
        return properties.configured() && properties.apiKey().trim().startsWith("eyJ");
    }
}
