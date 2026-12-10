package com.sleekydz86.contentmeta.tmdb.application;

import com.sleekydz86.contentmeta.catalog.infrastructure.CatalogMapper;
import com.sleekydz86.contentmeta.catalog.infrastructure.TitleLinkRow;
import com.sleekydz86.contentmeta.global.config.AppProperties;
import com.sleekydz86.contentmeta.global.error.BusinessException;
import com.sleekydz86.contentmeta.global.error.ErrorCode;
import com.sleekydz86.contentmeta.tmdb.application.TmdbExploreViews.Card;
import com.sleekydz86.contentmeta.tmdb.application.TmdbExploreViews.CardPage;
import com.sleekydz86.contentmeta.tmdb.application.TmdbExploreViews.CoStar;
import com.sleekydz86.contentmeta.tmdb.application.TmdbExploreViews.CoWorkers;
import com.sleekydz86.contentmeta.tmdb.application.TmdbExploreViews.Episode;
import com.sleekydz86.contentmeta.tmdb.application.TmdbExploreViews.EpisodeDetail;
import com.sleekydz86.contentmeta.tmdb.application.TmdbExploreViews.PersonCard;
import com.sleekydz86.contentmeta.tmdb.application.TmdbExploreViews.PersonDetail;
import com.sleekydz86.contentmeta.tmdb.application.TmdbExploreViews.Provider;
import com.sleekydz86.contentmeta.tmdb.application.TmdbExploreViews.Review;
import com.sleekydz86.contentmeta.tmdb.application.TmdbExploreViews.SeasonDetail;
import com.sleekydz86.contentmeta.tmdb.application.TmdbExploreViews.SeasonSummary;
import com.sleekydz86.contentmeta.tmdb.application.TmdbExploreViews.TitleDetail;
import com.sleekydz86.contentmeta.tmdb.application.TmdbExploreViews.Video;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbClient;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

@Service
public class TmdbExploreService {

    private static final int CACHE_LIMIT = 500;
    private static final String REGION = "KR";
    private static final String ENGLISH = "en-US";
    private static final Set<Integer> SHOW_GENRES = Set.of(10763, 10764, 10767);
    private static final int CO_STAR_WORKS = 8;
    private static final Map<String, ListSource> LISTS = Map.ofEntries(
            Map.entry("trending", new ListSource("/trending/all/week", Map.of())),
            Map.entry("popular-movie", new ListSource("/movie/popular", Map.of())),
            Map.entry("popular-tv", new ListSource("/tv/popular", Map.of())),
            Map.entry("now-playing", new ListSource("/movie/now_playing", Map.of())),
            Map.entry("upcoming", new ListSource("/movie/upcoming", Map.of())),
            Map.entry("top-movie", new ListSource("/movie/top_rated", Map.of())),
            Map.entry("top-tv", new ListSource("/tv/top_rated", Map.of())),
            Map.entry("on-air", new ListSource("/tv/on_the_air", Map.of())),
            Map.entry("sports", new ListSource("/discover/tv", Map.of("with_keywords", "6075", "without_genres", "16", "sort_by", "popularity.desc"))),
            Map.entry("news", new ListSource("/discover/tv", Map.of("with_genres", "10763", "with_origin_country", "KR", "sort_by", "popularity.desc"))));

    private final TmdbClient client;
    private final CatalogMapper catalogMapper;
    private final AppProperties.Tmdb properties;
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();

    public TmdbExploreService(TmdbClient client, CatalogMapper catalogMapper, AppProperties appProperties) {
        this.client = client;
        this.catalogMapper = catalogMapper;
        this.properties = appProperties.tmdb();
    }

    public CardPage list(String name, int page) {
        ListSource source = LISTS.get(name);
        if (source == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "알 수 없는 목록 이름입니다. " + name);
        }
        int safePage = Math.clamp(page, 1, 500);
        String defaultKind = source.path().startsWith("/tv") || source.path().startsWith("/discover/tv") ? "tv" : "movie";
        Map<String, String> params = new LinkedHashMap<>(source.params());
        params.put("language", properties.language());
        params.put("region", REGION);
        params.put("page", String.valueOf(safePage));
        JsonNode body = cached("list:" + name + ":" + safePage, () -> client.json("목록 " + name, source.path(), params));
        return toPage(body, defaultKind);
    }

    public CardPage search(String query, int page) {
        String trimmed = query == null ? "" : query.trim();
        if (trimmed.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "찾을 말을 넣어 주세요.");
        }
        int safePage = Math.clamp(page, 1, 500);
        JsonNode body = cached("search:" + trimmed + ":" + safePage, () -> client.json("검색", "/search/multi",
                Map.of("query", trimmed, "language", properties.language(), "include_adult", "false", "page", String.valueOf(safePage))));
        return toPage(body, "movie");
    }

    public TitleDetail title(String kind, long tmdbId) {
        String safeKind = kind(kind);
        boolean tv = "tv".equals(safeKind);
        String append = tv
                ? "aggregate_credits,videos,similar,recommendations,keywords,watch/providers,content_ratings,reviews"
                : "credits,videos,similar,recommendations,keywords,watch/providers,release_dates,reviews";
        JsonNode body = cached(safeKind + ":" + tmdbId, () -> client.json(safeKind + " " + tmdbId, "/" + safeKind + "/{id}",
                Map.of("language", properties.language(), "append_to_response", append, "include_video_language", "ko,en,null"), tmdbId));
        String overview = text(body, "overview");
        if (overview == null) {
            JsonNode english = cached(safeKind + ":" + tmdbId + ":en", () -> client.json(safeKind + " " + tmdbId, "/" + safeKind + "/{id}",
                    Map.of("language", ENGLISH), tmdbId));
            overview = text(english, "overview");
        }
        List<Card> collection = new ArrayList<>();
        String collectionName = null;
        JsonNode belongs = body.path("belongs_to_collection");
        if (!tv && belongs.isObject() && belongs.path("id").asLong() > 0) {
            long collectionId = belongs.path("id").asLong();
            JsonNode parts = cached("collection:" + collectionId, () -> client.json("묶음 " + collectionId, "/collection/{id}",
                    Map.of("language", properties.language()), collectionId));
            collectionName = text(parts, "name");
            for (JsonNode part : parts.path("parts")) {
                collection.add(card(part, "movie", null));
            }
            collection.sort(Comparator.comparing(Card::date, Comparator.nullsLast(Comparator.naturalOrder())));
        }
        JsonNode providers = body.path("watch/providers").path("results").path(REGION);
        JsonNode reviewResults = body.path("reviews").path("results");
        if (reviewResults.isEmpty()) {
            reviewResults = cached(safeKind + ":" + tmdbId + ":reviews", () -> client.json("리뷰 " + tmdbId, "/" + safeKind + "/{id}/reviews",
                    Map.of("language", ENGLISH), tmdbId)).path("results");
        }
        return new TitleDetail(
                safeKind,
                tmdbId,
                catalogMapper.findTitleIdByExternalId(tv ? "TMDB_TV" : "TMDB_MOVIE", String.valueOf(tmdbId)),
                firstText(body, "title", "name"),
                firstText(body, "original_title", "original_name"),
                text(body, "tagline"),
                overview,
                client.imageUrl(text(body, "poster_path"), "w500"),
                client.imageUrl(text(body, "backdrop_path"), "w1280"),
                firstText(body, "release_date", "first_air_date"),
                tv ? firstInt(body.path("episode_run_time")) : intOrNull(body.path("runtime")),
                text(body, "status"),
                tv ? tvCertification(body) : movieCertification(body),
                doubleOrNull(body.path("vote_average")),
                intOrNull(body.path("vote_count")),
                names(body.path("genres")),
                names(body.path("production_countries")),
                names(tv ? body.path("networks") : body.path("production_companies")),
                tv ? creators(body) : directors(body.path("credits").path("crew")),
                tv ? aggregateCast(body.path("aggregate_credits").path("cast")) : movieCast(body.path("credits").path("cast")),
                videos(body.path("videos").path("results")),
                tv ? seasons(body.path("seasons")) : List.of(),
                linkInternal(cards(body.path("similar").path("results"), safeKind, 20)),
                linkInternal(cards(body.path("recommendations").path("results"), safeKind, 20)),
                linkInternal(collection),
                collectionName,
                names(tv ? body.path("keywords").path("results") : body.path("keywords").path("keywords")),
                providers(providers),
                text(providers, "link"),
                reviews(reviewResults),
                text(body, "homepage"),
                "https://www.themoviedb.org/" + safeKind + "/" + tmdbId);
    }

    public SeasonDetail season(long tmdbId, int seasonNo) {
        JsonNode body = cached("season:" + tmdbId + ":" + seasonNo, () -> client.json("tv " + tmdbId + " 시즌 " + seasonNo,
                "/tv/{id}/season/{season}", Map.of("language", properties.language()), tmdbId, seasonNo));
        List<Episode> episodes = new ArrayList<>();
        for (JsonNode episode : body.path("episodes")) {
            episodes.add(new Episode(
                    episode.path("episode_number").asInt(),
                    text(episode, "name"),
                    text(episode, "overview"),
                    text(episode, "air_date"),
                    intOrNull(episode.path("runtime")),
                    client.imageUrl(text(episode, "still_path"), "w300"),
                    doubleOrNull(episode.path("vote_average"))));
        }
        return new SeasonDetail(seasonNo, text(body, "name"), text(body, "overview"), episodes);
    }

    public EpisodeDetail episode(long tmdbId, int seasonNo, int episodeNo) {
        String path = "/tv/{id}/season/{season}/episode/{episode}";
        String what = "tv " + tmdbId + " 시즌 " + seasonNo + " 회차 " + episodeNo;
        JsonNode body = cached("episode:" + tmdbId + ":" + seasonNo + ":" + episodeNo, () -> client.json(what, path,
                Map.of("language", properties.language(), "append_to_response", "videos,credits,images",
                        "include_video_language", "ko,en,null", "include_image_language", "ko,en,null"),
                tmdbId, seasonNo, episodeNo));
        String overview = text(body, "overview");
        if (overview == null) {
            JsonNode english = cached("episode:" + tmdbId + ":" + seasonNo + ":" + episodeNo + ":en", () -> client.json(what, path,
                    Map.of("language", ENGLISH), tmdbId, seasonNo, episodeNo));
            overview = text(english, "overview");
        }
        List<PersonCard> cast = new ArrayList<>();
        Set<Long> seen = new LinkedHashSet<>();
        for (String field : List.of("cast", "guest_stars")) {
            JsonNode members = "cast".equals(field) ? body.path("credits").path("cast") : body.path("guest_stars");
            for (JsonNode member : members) {
                long memberId = member.path("id").asLong();
                if (cast.size() < 40 && seen.add(memberId)) {
                    String character = text(member, "character");
                    String role = "guest_stars".equals(field) ? (character == null ? "특별 출연" : character + " 특별 출연") : character;
                    cast.add(new PersonCard(memberId, text(member, "name"), client.imageUrl(text(member, "profile_path"), "w185"), role, null));
                }
            }
        }
        List<PersonCard> crew = new ArrayList<>();
        for (JsonNode member : body.path("crew")) {
            String job = text(member, "job");
            String role = "Director".equals(job) ? "연출" : "Writer".equals(job) || "Screenplay".equals(job) ? "극본" : null;
            if (role != null) {
                crew.add(new PersonCard(member.path("id").asLong(), text(member, "name"), client.imageUrl(text(member, "profile_path"), "w185"), role, null));
            }
        }
        List<String> stills = new ArrayList<>();
        for (JsonNode still : body.path("images").path("stills")) {
            if (stills.size() < 10) {
                stills.add(client.imageUrl(text(still, "file_path"), "w780"));
            }
        }
        return new EpisodeDetail(
                seasonNo,
                episodeNo,
                text(body, "name"),
                overview,
                text(body, "air_date"),
                intOrNull(body.path("runtime")),
                client.imageUrl(text(body, "still_path"), "w780"),
                doubleOrNull(body.path("vote_average")),
                videos(body.path("videos").path("results")),
                cast,
                crew,
                stills);
    }

    public PersonDetail person(long tmdbId) {
        JsonNode body = personJson(tmdbId);
        String biography = text(body, "biography");
        if (biography == null) {
            JsonNode english = cached("person:" + tmdbId + ":en", () -> client.json("인물 " + tmdbId, "/person/{id}",
                    Map.of("language", ENGLISH), tmdbId));
            biography = text(english, "biography");
        }
        List<String> otherNames = new ArrayList<>();
        for (JsonNode name : body.path("also_known_as")) {
            if (otherNames.size() < 5 && !name.asString("").isBlank()) {
                otherNames.add(name.asString());
            }
        }
        List<String> photos = new ArrayList<>();
        for (JsonNode photo : body.path("images").path("profiles")) {
            if (photos.size() < 12) {
                photos.add(client.imageUrl(text(photo, "file_path"), "w342"));
            }
        }
        return new PersonDetail(
                tmdbId,
                text(body, "name"),
                department(text(body, "known_for_department")),
                biography,
                text(body, "birthday"),
                text(body, "deathday"),
                text(body, "place_of_birth"),
                client.imageUrl(text(body, "profile_path"), "w500"),
                otherNames,
                linkInternal(works(body.path("combined_credits").path("cast"), "character")),
                linkInternal(works(body.path("combined_credits").path("crew"), "job")),
                photos,
                text(body.path("external_ids"), "imdb_id"),
                text(body.path("external_ids"), "instagram_id"),
                "https://www.themoviedb.org/person/" + tmdbId);
    }

    public CoWorkers coWorkers(long tmdbId) {
        JsonNode body = personJson(tmdbId);
        List<JsonNode> candidates = new ArrayList<>();
        Set<String> seenWorks = new LinkedHashSet<>();
        for (JsonNode work : body.path("combined_credits").path("cast")) {
            String kind = text(work, "media_type");
            if (("movie".equals(kind) || "tv".equals(kind)) && !isShow(work) && seenWorks.add(kind + ":" + work.path("id").asLong())) {
                candidates.add(work);
            }
        }
        candidates.sort(Comparator.comparingInt((JsonNode work) -> work.path("vote_count").asInt()).reversed());
        List<Card> picked = candidates.stream()
                .limit(CO_STAR_WORKS)
                .map(work -> card(work, text(work, "media_type"), null))
                .toList();
        Map<Long, CoStarBuilder> found = new LinkedHashMap<>();
        Map<Long, CoStarBuilder> directors = new LinkedHashMap<>();
        for (Card work : picked) {
            boolean tv = "tv".equals(work.kind());
            String path = tv ? "/tv/{id}/aggregate_credits" : "/movie/{id}/credits";
            JsonNode credits = cached("credits:" + work.kind() + ":" + work.tmdbId(), () -> client.json("출연진 " + work.tmdbId(), path,
                    Map.of("language", properties.language()), work.tmdbId()));
            int index = 0;
            for (JsonNode member : credits.path("cast")) {
                if (index++ >= 30) {
                    break;
                }
                long memberId = member.path("id").asLong();
                if (memberId == tmdbId) {
                    continue;
                }
                CoStarBuilder builder = found.computeIfAbsent(memberId, id -> new CoStarBuilder(id, text(member, "name"),
                        client.imageUrl(text(member, "profile_path"), "w185")));
                builder.titles.add(work.title());
            }
            for (JsonNode member : credits.path("crew")) {
                long memberId = member.path("id").asLong();
                if (memberId != tmdbId && directed(member)) {
                    directors.computeIfAbsent(memberId, id -> new CoStarBuilder(id, text(member, "name"),
                            client.imageUrl(text(member, "profile_path"), "w185"))).titles.add(work.title());
                }
            }
        }
        return new CoWorkers(top(found, 24), top(directors, 12));
    }

    private static List<CoStar> top(Map<Long, CoStarBuilder> found, int limit) {
        return found.values().stream()
                .sorted(Comparator.comparingInt((CoStarBuilder builder) -> builder.titles.size()).reversed())
                .limit(limit)
                .map(builder -> new CoStar(builder.id, builder.name, builder.profileUrl, builder.titles.size(), List.copyOf(builder.titles)))
                .toList();
    }

    private static boolean directed(JsonNode member) {
        if ("Director".equals(text(member, "job"))) {
            return true;
        }
        for (JsonNode job : member.path("jobs")) {
            if ("Director".equals(text(job, "job"))) {
                return true;
            }
        }
        return false;
    }

    private JsonNode personJson(long tmdbId) {
        return cached("person:" + tmdbId, () -> client.json("인물 " + tmdbId, "/person/{id}",
                Map.of("language", properties.language(), "append_to_response", "combined_credits,external_ids,images",
                        "include_image_language", "ko,en,null"), tmdbId));
    }

    private List<Card> linkInternal(List<Card> cards) {
        List<String> movieIds = new ArrayList<>();
        List<String> tvIds = new ArrayList<>();
        for (Card card : cards) {
            if ("movie".equals(card.kind())) {
                movieIds.add(String.valueOf(card.tmdbId()));
            } else if ("tv".equals(card.kind())) {
                tvIds.add(String.valueOf(card.tmdbId()));
            }
        }
        if (movieIds.isEmpty() && tvIds.isEmpty()) {
            return cards;
        }
        Map<String, Long> links = new LinkedHashMap<>();
        for (TitleLinkRow row : catalogMapper.findTitleLinks(movieIds, tvIds)) {
            links.put(("TMDB_TV".equals(row.getProvider()) ? "tv:" : "movie:") + row.getExternalId(), row.getTitleId());
        }
        if (links.isEmpty()) {
            return cards;
        }
        return cards.stream()
                .map(card -> card.withInternalTitleId(links.get(card.kind() + ":" + card.tmdbId())))
                .toList();
    }

    private List<Card> works(JsonNode credits, String noteField) {
        Map<String, Card> unique = new LinkedHashMap<>();
        for (JsonNode work : credits) {
            String kind = text(work, "media_type");
            if (!"movie".equals(kind) && !"tv".equals(kind) || isShow(work)) {
                continue;
            }
            String key = kind + ":" + work.path("id").asLong();
            Card current = unique.get(key);
            String note = text(work, noteField);
            if (current == null) {
                unique.put(key, card(work, kind, note));
            } else if (note != null && (current.note() == null || !current.note().contains(note))) {
                unique.put(key, withNote(current, current.note() == null ? note : current.note() + ", " + note));
            }
        }
        List<Card> sorted = new ArrayList<>(unique.values());
        sorted.sort(Comparator.comparing(Card::date, Comparator.nullsFirst(Comparator.naturalOrder())).reversed());
        return sorted;
    }

    private static boolean isShow(JsonNode work) {
        for (JsonNode genre : work.path("genre_ids")) {
            if (SHOW_GENRES.contains(genre.asInt())) {
                return true;
            }
        }
        String character = text(work, "character");
        return character != null && (character.contains("Self") || character.contains("본인") || character.contains("Host"));
    }

    private CardPage toPage(JsonNode body, String defaultKind) {
        List<Card> items = new ArrayList<>();
        for (JsonNode item : body.path("results")) {
            String kind = text(item, "media_type");
            items.add(card(item, kind == null ? defaultKind : kind, null));
        }
        return new CardPage(body.path("page").asInt(1), Math.min(body.path("total_pages").asInt(1), 500), linkInternal(items));
    }

    private List<Card> cards(JsonNode results, String kind, int limit) {
        List<Card> items = new ArrayList<>();
        for (JsonNode item : results) {
            if (items.size() >= limit) {
                break;
            }
            items.add(card(item, kind, null));
        }
        return items;
    }

    private Card card(JsonNode item, String kind, String note) {
        boolean person = "person".equals(kind);
        String image = person ? text(item, "profile_path") : text(item, "poster_path");
        String personNote = null;
        if (person) {
            List<String> known = new ArrayList<>();
            for (JsonNode work : item.path("known_for")) {
                String title = firstText(work, "title", "name");
                if (title != null && known.size() < 2) {
                    known.add(title);
                }
            }
            personNote = known.isEmpty() ? department(text(item, "known_for_department")) : String.join(", ", known);
        }
        return new Card(
                kind,
                item.path("id").asLong(),
                firstText(item, "title", "name"),
                firstText(item, "original_title", "original_name"),
                firstText(item, "release_date", "first_air_date"),
                client.imageUrl(image, "w342"),
                client.imageUrl(text(item, "backdrop_path"), "w780"),
                person ? null : doubleOrNull(item.path("vote_average")),
                text(item, "overview"),
                person ? personNote : note,
                null);
    }

    private static Card withNote(Card card, String note) {
        return new Card(card.kind(), card.tmdbId(), card.title(), card.originalTitle(), card.date(), card.imageUrl(),
                card.backdropUrl(), card.voteAverage(), card.overview(), note, card.internalTitleId());
    }

    private List<PersonCard> creators(JsonNode body) {
        List<PersonCard> makers = new ArrayList<>();
        for (JsonNode creator : body.path("created_by")) {
            makers.add(new PersonCard(creator.path("id").asLong(), text(creator, "name"),
                    client.imageUrl(text(creator, "profile_path"), "w185"), "기획", null));
        }
        return makers;
    }

    private List<PersonCard> directors(JsonNode crew) {
        List<PersonCard> makers = new ArrayList<>();
        Set<Long> seen = new LinkedHashSet<>();
        for (JsonNode member : crew) {
            String job = text(member, "job");
            if (("Director".equals(job) || "Screenplay".equals(job) || "Writer".equals(job)) && seen.add(member.path("id").asLong())) {
                makers.add(new PersonCard(member.path("id").asLong(), text(member, "name"),
                        client.imageUrl(text(member, "profile_path"), "w185"), "Director".equals(job) ? "감독" : "각본", null));
            }
        }
        return makers;
    }

    private List<PersonCard> movieCast(JsonNode cast) {
        List<PersonCard> people = new ArrayList<>();
        for (JsonNode member : cast) {
            if (people.size() >= 30) {
                break;
            }
            people.add(new PersonCard(member.path("id").asLong(), text(member, "name"),
                    client.imageUrl(text(member, "profile_path"), "w185"), text(member, "character"), null));
        }
        return people;
    }

    private List<PersonCard> aggregateCast(JsonNode cast) {
        List<PersonCard> people = new ArrayList<>();
        for (JsonNode member : cast) {
            if (people.size() >= 30) {
                break;
            }
            JsonNode role = member.path("roles").path(0);
            people.add(new PersonCard(member.path("id").asLong(), text(member, "name"),
                    client.imageUrl(text(member, "profile_path"), "w185"), text(role, "character"),
                    intOrNull(member.path("total_episode_count"))));
        }
        return people;
    }

    private static List<Video> videos(JsonNode results) {
        List<Video> videos = new ArrayList<>();
        for (JsonNode video : results) {
            if ("YouTube".equals(text(video, "site")) && text(video, "key") != null) {
                videos.add(new Video(text(video, "name"), text(video, "key"), text(video, "type"), text(video, "iso_639_1")));
            }
        }
        videos.sort(Comparator.comparingInt(TmdbExploreService::videoRank));
        return videos;
    }

    private static int videoRank(Video video) {
        int type = switch (video.type() == null ? "" : video.type()) {
            case "Trailer" -> 0;
            case "Teaser" -> 1;
            case "Clip" -> 2;
            default -> 3;
        };
        int language = "ko".equals(video.language()) ? 0 : "en".equals(video.language()) ? 1 : 2;
        return type * 3 + language;
    }

    private List<SeasonSummary> seasons(JsonNode seasons) {
        List<SeasonSummary> items = new ArrayList<>();
        for (JsonNode season : seasons) {
            items.add(new SeasonSummary(season.path("season_number").asInt(), text(season, "name"), text(season, "air_date"),
                    season.path("episode_count").asInt(), client.imageUrl(text(season, "poster_path"), "w342")));
        }
        items.sort(Comparator.comparingInt((SeasonSummary season) -> season.seasonNo() == 0 ? Integer.MAX_VALUE : season.seasonNo()));
        return items;
    }

    private List<Provider> providers(JsonNode region) {
        List<Provider> items = new ArrayList<>();
        Map<String, String> methods = new LinkedHashMap<>();
        methods.put("flatrate", "정액제");
        methods.put("free", "무료");
        methods.put("ads", "광고");
        methods.put("rent", "대여");
        methods.put("buy", "구매");
        Set<String> seen = new LinkedHashSet<>();
        methods.forEach((field, method) -> {
            for (JsonNode provider : region.path(field)) {
                String name = text(provider, "provider_name");
                if (name != null && seen.add(name + method)) {
                    items.add(new Provider(name, client.imageUrl(text(provider, "logo_path"), "w92"), method));
                }
            }
        });
        return items;
    }

    private static List<Review> reviews(JsonNode results) {
        List<Review> items = new ArrayList<>();
        for (JsonNode review : results) {
            if (items.size() >= 5) {
                break;
            }
            String created = text(review, "created_at");
            items.add(new Review(text(review, "author"), text(review, "content"),
                    doubleOrNull(review.path("author_details").path("rating")),
                    created == null ? null : created.substring(0, Math.min(10, created.length())), text(review, "url")));
        }
        return items;
    }

    private static String tvCertification(JsonNode body) {
        for (JsonNode rating : body.path("content_ratings").path("results")) {
            if (REGION.equals(text(rating, "iso_3166_1"))) {
                return text(rating, "rating");
            }
        }
        return null;
    }

    private static String movieCertification(JsonNode body) {
        for (JsonNode country : body.path("release_dates").path("results")) {
            if (REGION.equals(text(country, "iso_3166_1"))) {
                for (JsonNode release : country.path("release_dates")) {
                    String certification = text(release, "certification");
                    if (certification != null) {
                        return certification;
                    }
                }
            }
        }
        return null;
    }

    private static String department(String value) {
        if (value == null) {
            return null;
        }
        return switch (value) {
            case "Acting" -> "배우";
            case "Directing" -> "감독";
            case "Writing" -> "각본";
            case "Production" -> "제작";
            case "Sound" -> "음악";
            case "Camera" -> "촬영";
            case "Editing" -> "편집";
            default -> value;
        };
    }

    private static List<String> names(JsonNode array) {
        List<String> items = new ArrayList<>();
        for (JsonNode item : array) {
            String name = text(item, "name");
            if (name != null) {
                items.add(name);
            }
        }
        return items;
    }

    private static String kind(String kind) {
        if (!"movie".equals(kind) && !"tv".equals(kind)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "작품 종류는 movie 또는 tv만 됩니다.");
        }
        return kind;
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (value.isMissingNode() || value.isNull()) {
            return null;
        }
        String text = value.asString("").trim();
        return text.isEmpty() ? null : text;
    }

    private static String firstText(JsonNode node, String first, String second) {
        String value = text(node, first);
        return value != null ? value : text(node, second);
    }

    private static Integer intOrNull(JsonNode node) {
        return node.isNumber() && node.asInt() > 0 ? node.asInt() : null;
    }

    private static Integer firstInt(JsonNode array) {
        return array.isArray() && !array.isEmpty() ? intOrNull(array.path(0)) : null;
    }

    private static Double doubleOrNull(JsonNode node) {
        return node.isNumber() && node.asDouble() > 0 ? Math.round(node.asDouble() * 10) / 10.0 : null;
    }

    @SuppressWarnings("unchecked")
    private <T> T cached(String key, Supplier<T> loader) {
        Instant now = Instant.now();
        Cached hit = cache.get(key);
        if (hit != null && hit.expiresAt().isAfter(now)) {
            return (T) hit.value();
        }
        T value = loader.get();
        if (cache.size() >= CACHE_LIMIT) {
            cache.clear();
        }
        cache.put(key, new Cached(value, now.plus(Duration.ofMinutes(properties.cacheMinutes()))));
        return value;
    }

    private record Cached(Object value, Instant expiresAt) {
    }

    private record ListSource(String path, Map<String, String> params) {
    }

    private static final class CoStarBuilder {
        private final long id;
        private final String name;
        private final String profileUrl;
        private final Set<String> titles = new LinkedHashSet<>();

        private CoStarBuilder(long id, String name, String profileUrl) {
            this.id = id;
            this.name = name;
            this.profileUrl = profileUrl;
        }
    }
}
