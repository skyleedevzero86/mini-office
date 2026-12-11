package com.sleekydz86.contentmeta.tmdb.infrastructure;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public final class TmdbModels {

    private TmdbModels() {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Genre(int id, String name) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Cast(long id, String name, String character, @JsonProperty("profile_path") String profilePath, int order) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Crew(long id, String name, String job, String department, @JsonProperty("profile_path") String profilePath) {
        public Crew(long id, String name, String job, String department) {
            this(id, name, job, department, null);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Credits(List<Cast> cast, List<Crew> crew) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ExternalIds(@JsonProperty("imdb_id") String imdbId) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Named(long id, String name, @JsonProperty("profile_path") String profilePath) {
        public Named(long id, String name) {
            this(id, name, null);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Movie(
            long id,
            String title,
            @JsonProperty("original_title") String originalTitle,
            String overview,
            String tagline,
            @JsonProperty("poster_path") String posterPath,
            @JsonProperty("backdrop_path") String backdropPath,
            @JsonProperty("release_date") String releaseDate,
            Integer runtime,
            @JsonProperty("vote_average") Double voteAverage,
            @JsonProperty("vote_count") Integer voteCount,
            List<Genre> genres,
            @JsonProperty("imdb_id") String imdbId,
            String homepage,
            String status,
            Credits credits,
            @JsonProperty("release_dates") ReleaseDates releaseDates,
            Videos videos
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record AggregateCredits(List<AggregateCast> cast, List<AggregateCrew> crew) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record AggregateCast(long id, String name, @JsonProperty("original_name") String originalName, List<CastRole> roles, Integer order,
                                @JsonProperty("profile_path") String profilePath) {
        public AggregateCast(long id, String name, String originalName, List<CastRole> roles, Integer order) {
            this(id, name, originalName, roles, order, null);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CastRole(String character, @JsonProperty("episode_count") Integer episodeCount) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record AggregateCrew(long id, String name, @JsonProperty("original_name") String originalName, String department, List<CrewJob> jobs,
                                @JsonProperty("profile_path") String profilePath) {
        public AggregateCrew(long id, String name, String originalName, String department, List<CrewJob> jobs) {
            this(id, name, originalName, department, jobs, null);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CrewJob(String job, @JsonProperty("episode_count") Integer episodeCount) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Videos(List<Video> results) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Video(String name, String key, String site, String type, @JsonProperty("iso_639_1") String language, Boolean official) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ReleaseDates(List<CountryReleases> results) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CountryReleases(@JsonProperty("iso_3166_1") String country, @JsonProperty("release_dates") List<ReleaseDate> releaseDates) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ReleaseDate(@JsonProperty("release_date") String releaseDate, Integer type) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Tv(
            long id,
            String name,
            @JsonProperty("original_name") String originalName,
            String overview,
            String tagline,
            @JsonProperty("poster_path") String posterPath,
            @JsonProperty("backdrop_path") String backdropPath,
            @JsonProperty("first_air_date") String firstAirDate,
            @JsonProperty("episode_run_time") List<Integer> episodeRunTime,
            @JsonProperty("number_of_seasons") Integer numberOfSeasons,
            @JsonProperty("number_of_episodes") Integer numberOfEpisodes,
            @JsonProperty("vote_average") Double voteAverage,
            @JsonProperty("vote_count") Integer voteCount,
            List<Genre> genres,
            String homepage,
            String status,
            @JsonProperty("created_by") List<Named> createdBy,
            List<Named> networks,
            @JsonProperty("external_ids") ExternalIds externalIds,
            Credits credits,
            Videos videos
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record SearchItem(
            long id,
            String title,
            String name,
            @JsonProperty("original_title") String originalTitle,
            @JsonProperty("original_name") String originalName,
            @JsonProperty("release_date") String releaseDate,
            @JsonProperty("first_air_date") String firstAirDate,
            @JsonProperty("poster_path") String posterPath,
            String overview,
            @JsonProperty("vote_average") Double voteAverage
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record SearchPage(int page, List<SearchItem> results, @JsonProperty("total_results") int totalResults) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Season(
            @JsonProperty("season_number") int seasonNumber,
            String name,
            @JsonProperty("air_date") String airDate,
            List<SeasonEpisode> episodes
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record SeasonEpisode(
            @JsonProperty("episode_number") int episodeNumber,
            String name,
            @JsonProperty("air_date") String airDate,
            Integer runtime
    ) {
    }
}
