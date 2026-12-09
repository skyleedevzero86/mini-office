package com.sleekydz86.contentmeta.tmdb.infrastructure;

import com.sleekydz86.contentmeta.global.config.AppProperties;
import com.sleekydz86.contentmeta.global.error.BusinessException;
import com.sleekydz86.contentmeta.global.error.ErrorCode;
import java.net.URI;
import java.time.Duration;
import java.util.function.Function;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriBuilder;

@Component
public class TmdbClient {

    private static final String VIDEO_LANGUAGES = "ko,en,null";

    private final AppProperties.Tmdb properties;
    private final RestClient restClient;

    public TmdbClient(AppProperties appProperties) {
        this.properties = appProperties.tmdb();
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofMillis(properties.timeoutMs()));
        requestFactory.setReadTimeout(Duration.ofMillis(properties.timeoutMs()));
        RestClient.Builder builder = RestClient.builder().baseUrl(properties.baseUrl()).requestFactory(requestFactory);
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
        try {
            T body = restClient.get().uri(uri).retrieve().body(type);
            if (body == null) {
                throw new BusinessException(ErrorCode.TMDB_UNAVAILABLE, what + ": 빈 응답");
            }
            return body;
        } catch (HttpClientErrorException.NotFound exception) {
            throw new BusinessException(ErrorCode.TMDB_UNAVAILABLE, what + ": TMDB에 없는 ID입니다.");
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
