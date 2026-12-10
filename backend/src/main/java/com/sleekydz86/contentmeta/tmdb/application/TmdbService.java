package com.sleekydz86.contentmeta.tmdb.application;

import com.sleekydz86.contentmeta.catalog.infrastructure.CatalogMapper;
import com.sleekydz86.contentmeta.catalog.infrastructure.EpisodeRow;
import com.sleekydz86.contentmeta.catalog.infrastructure.ExternalIdRow;
import com.sleekydz86.contentmeta.catalog.infrastructure.LocalizationRow;
import com.sleekydz86.contentmeta.catalog.infrastructure.SeasonRow;
import com.sleekydz86.contentmeta.catalog.infrastructure.TitleRow;
import com.sleekydz86.contentmeta.global.config.AppProperties;
import com.sleekydz86.contentmeta.global.error.BusinessException;
import com.sleekydz86.contentmeta.global.error.ErrorCode;
import com.sleekydz86.contentmeta.global.procedure.Worker;
import com.sleekydz86.contentmeta.global.procedure.WorkerContext;
import com.sleekydz86.contentmeta.migration.application.ReadSourceSwitch;
import com.sleekydz86.contentmeta.tmdb.infrastructure.RelationCandidateRow;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbApplyCall;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbApplyRevertCall;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbClient;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbCreditCall;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbCreditRow;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbMapper;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbModels;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbRelationCall;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbRelationRow;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
public class TmdbService {

    private static final String DETAIL_LANGUAGE_EN = "en-US";
    private static final int CAST_LIMIT = 12;
    private static final int TRAILER_LIMIT = 5;
    private static final int CREDIT_CAST_LIMIT = 200;
    private static final int CREDIT_LIMIT = 500;
    private static final Set<String> WRITING_JOBS = Set.of("Screenplay", "Writer", "Story", "Novel", "Teleplay", "Author", "Original Story", "Original Concept");
    private static final Set<String> KEY_CREW_JOBS = Set.of("Producer", "Executive Producer", "Original Music Composer", "Director of Photography", "Editor", "Casting");
    private static final int BULK_CREDIT_LIMIT = 200;
    private static final int RELATION_LIMIT = 20;
    private static final String FIELD_POSTER = "POSTER";
    private static final String FIELD_IMDB = "IMDB";
    private static final String FIELD_EN = "EN_LOCALIZATION";
    private static final Set<String> APPLY_FIELDS = Set.of(FIELD_POSTER, FIELD_IMDB, FIELD_EN);
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final int CACHE_LIMIT = 500;
    private static final int SEARCH_LIMIT = 20;
    private static final int MAX_SEASON = 999;
    private static final int DETAIL_LIMIT = 5;
    private static final String KOREA = "KR";
    private static final int THEATRICAL = 3;
    private static final Logger log = LoggerFactory.getLogger(TmdbService.class);

    private final TmdbClient client;
    private final TmdbMapper tmdbMapper;
    private final CatalogMapper catalogMapper;
    private final ReadSourceSwitch readSourceSwitch;
    private final AppProperties.Tmdb properties;
    private final TransactionTemplate transactionTemplate;
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();

    public TmdbService(TmdbClient client, TmdbMapper tmdbMapper, CatalogMapper catalogMapper, ReadSourceSwitch readSourceSwitch,
                       AppProperties appProperties, PlatformTransactionManager transactionManager) {
        this.client = client;
        this.tmdbMapper = tmdbMapper;
        this.catalogMapper = catalogMapper;
        this.readSourceSwitch = readSourceSwitch;
        this.properties = appProperties.tmdb();
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public void clearCache() {
        cache.clear();
    }

    public TmdbViews.Status status() {
        return new TmdbViews.Status(client.configured(), properties.language());
    }

    public TmdbViews.Title titleView(long titleId) {
        readSourceSwitch.requireNew();
        requireTitle(titleId);
        if (!client.configured()) {
            return TmdbViews.Title.notConfigured();
        }
        Optional<ExternalIdRow> link = tmdbLink(titleId);
        if (link.isEmpty()) {
            return TmdbViews.Title.notLinked();
        }
        long tmdbId = Long.parseLong(link.get().getExternalId());
        return "TMDB_TV".equals(link.get().getProvider())
                ? toView(cached("tv:" + tmdbId + ":" + properties.language(), () -> client.tv(tmdbId, properties.language())))
                : toView(cached("movie:" + tmdbId + ":" + properties.language(), () -> client.movie(tmdbId, properties.language())));
    }

    public List<TmdbViews.Candidate> search(String type, String query, Integer year) {
        if (query == null || query.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "검색어가 필요합니다.");
        }
        boolean tv = "SERIES".equalsIgnoreCase(type);
        String provider = tv ? "TMDB_TV" : "TMDB_MOVIE";
        TmdbModels.SearchPage page = client.search(tv ? "tv" : "movie", query.trim(), year, properties.language());
        List<TmdbModels.SearchItem> results = page.results() == null ? List.of() : page.results();
        List<TmdbModels.SearchItem> limited = results.stream().limit(SEARCH_LIMIT).toList();
        List<TmdbViews.Candidate> candidates = new ArrayList<>();
        for (int index = 0; index < limited.size(); index++) {
            TmdbModels.SearchItem item = limited.get(index);
            Facts facts = index < DETAIL_LIMIT ? facts(tv, item.id()) : Facts.EMPTY;
            candidates.add(new TmdbViews.Candidate(
                    provider,
                    item.id(),
                    tv ? item.name() : item.title(),
                    tv ? item.originalName() : item.originalTitle(),
                    tv ? item.firstAirDate() : item.releaseDate(),
                    client.imageUrl(item.posterPath(), "w185"),
                    item.overview(),
                    item.voteAverage(),
                    catalogMapper.findTitleIdByExternalId(provider, String.valueOf(item.id())),
                    facts.koreaReleaseDate(),
                    facts.runtimeMin(),
                    facts.imdbId()));
        }
        return candidates;
    }

    private Facts facts(boolean tv, long tmdbId) {
        try {
            if (tv) {
                TmdbModels.Tv detail = cached("tv:" + tmdbId + ":" + properties.language(), () -> client.tv(tmdbId, properties.language()));
                Integer runtime = detail.episodeRunTime() == null || detail.episodeRunTime().isEmpty() ? null : detail.episodeRunTime().getFirst();
                return new Facts(null, runtime, detail.externalIds() == null ? null : blankToNull(detail.externalIds().imdbId()));
            }
            TmdbModels.Movie detail = cached("movie-facts:" + tmdbId + ":" + properties.language(),
                    () -> client.movieFacts(tmdbId, properties.language()));
            Integer runtime = detail.runtime() == null || detail.runtime() <= 0 ? null : detail.runtime();
            return new Facts(koreaReleaseDate(detail.releaseDates()), runtime, blankToNull(detail.imdbId()));
        } catch (BusinessException exception) {
            log.warn("TMDB 상세를 불러오지 못해 후보 {}번의 한국 개봉일과 상영 시간과 IMDb ID를 비워 둡니다. 사유: {}", tmdbId, exception.getMessage());
            return Facts.EMPTY;
        }
    }

    private static String koreaReleaseDate(TmdbModels.ReleaseDates releaseDates) {
        if (releaseDates == null || releaseDates.results() == null) {
            return null;
        }
        List<TmdbModels.ReleaseDate> korea = releaseDates.results().stream()
                .filter(country -> KOREA.equalsIgnoreCase(country.country()) && country.releaseDates() != null)
                .flatMap(country -> country.releaseDates().stream())
                .filter(date -> date.releaseDate() != null && date.releaseDate().length() >= 10)
                .toList();
        Comparator<TmdbModels.ReleaseDate> earliest = Comparator.comparing(TmdbModels.ReleaseDate::releaseDate);
        return korea.stream().filter(date -> Objects.equals(date.type(), THEATRICAL)).min(earliest)
                .or(() -> korea.stream().min(earliest))
                .map(date -> date.releaseDate().substring(0, 10))
                .orElse(null);
    }

    public TmdbViews.ApplyResult apply(long titleId) {
        return apply(titleId, null);
    }

    public TmdbViews.ApplyResult apply(long titleId, Set<String> fields) {
        Set<String> chosen = applyFields(fields);
        ApplyValues values = applyValues(titleId);
        String posterPath = chosen.contains(FIELD_POSTER) ? values.posterPath() : null;
        String imdbId = chosen.contains(FIELD_IMDB) ? values.imdbId() : null;
        String enTitle = chosen.contains(FIELD_EN) ? values.enTitle() : null;
        String enOverview = chosen.contains(FIELD_EN) ? values.enOverview() : null;

        Worker worker = WorkerContext.current();
        TmdbApplyCall call = new TmdbApplyCall(worker.name(), worker.ip(), titleId, posterPath, imdbId, enTitle, enOverview);
        transactionTemplate.executeWithoutResult(status -> {
            tmdbMapper.callTitleTmdbApply(call);
            call.verify();
        });
        return new TmdbViews.ApplyResult(titleId, call.getNote(), posterPath, imdbId);
    }

    public TmdbViews.ApplyResult revertApply(long titleId, ApplyRevertCommand command) {
        requireTitle(titleId);
        if (command == null || command.hadPoster() == null || command.hadImdb() == null || command.hadEnglish() == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "반영하기 전에 포스터, IMDb 연결, 영어 현지화가 있었는지 hadPoster, hadImdb, hadEnglish 로 모두 알려 주어야 합니다.");
        }
        Worker worker = WorkerContext.current();
        TmdbApplyRevertCall call = new TmdbApplyRevertCall(worker.name(), worker.ip(), titleId, command.hadPoster(), blankToNull(command.posterPath()),
                command.hadImdb(), command.hadEnglish(), command.englishTitle(), command.englishOverview(), command.englishSource());
        transactionTemplate.executeWithoutResult(status -> {
            tmdbMapper.callTitleTmdbApplyRevert(call);
            call.verify();
        });
        log.info("TMDB 반영 되돌리기 작품 {} 내역 {}", titleId, call.getNote());
        return new TmdbViews.ApplyResult(titleId, call.getNote(), blankToNull(command.posterPath()), null);
    }

    public TmdbViews.ApplyPreview applyPreview(long titleId) {
        ApplyValues values = applyValues(titleId);
        TitleRow title = catalogMapper.findTitle(titleId);
        List<ExternalIdRow> externalIds = catalogMapper.findExternalIds("TITLE", titleId);
        LocalizationRow english = catalogMapper.findLocalizations(titleId).stream()
                .filter(row -> "en".equals(row.getLangCode())).findFirst().orElse(null);
        List<TmdbViews.PreviewItem> items = List.of(
                posterItem(blankToNull(title.getPosterPath()), values.posterPath()),
                imdbItem(titleId, externalIds, values.imdbId()),
                englishItem(english, values.enTitle(), values.enOverview()));
        return new TmdbViews.ApplyPreview(titleId, values.provider(), values.tmdbId(), items);
    }

    private ApplyValues applyValues(long titleId) {
        requireTitle(titleId);
        ExternalIdRow link = tmdbLink(titleId)
                .orElseThrow(() -> new BusinessException(ErrorCode.TMDB_NOT_LINKED, "title_id=" + titleId));
        long tmdbId = Long.parseLong(link.getExternalId());
        if ("TMDB_TV".equals(link.getProvider())) {
            TmdbModels.Tv local = cached("tv:" + tmdbId + ":" + properties.language(), () -> client.tv(tmdbId, properties.language()));
            TmdbModels.Tv english = cached("tv:" + tmdbId + ":" + DETAIL_LANGUAGE_EN, () -> client.tv(tmdbId, DETAIL_LANGUAGE_EN));
            return new ApplyValues(link.getProvider(), tmdbId, blankToNull(firstNonBlank(local.posterPath(), english.posterPath())),
                    blankToNull(english.externalIds() == null ? null : english.externalIds().imdbId()),
                    blankToNull(english.name()), blankToNull(english.overview()));
        }
        TmdbModels.Movie local = cached("movie:" + tmdbId + ":" + properties.language(), () -> client.movie(tmdbId, properties.language()));
        TmdbModels.Movie english = cached("movie:" + tmdbId + ":" + DETAIL_LANGUAGE_EN, () -> client.movie(tmdbId, DETAIL_LANGUAGE_EN));
        return new ApplyValues(link.getProvider(), tmdbId, blankToNull(firstNonBlank(local.posterPath(), english.posterPath())),
                blankToNull(english.imdbId()), blankToNull(english.title()), blankToNull(english.overview()));
    }

    private static Set<String> applyFields(Set<String> fields) {
        if (fields == null || fields.isEmpty()) {
            return APPLY_FIELDS;
        }
        Set<String> chosen = new HashSet<>();
        for (String field : fields) {
            String name = field == null ? "" : field.trim().toUpperCase(Locale.ROOT);
            if (!APPLY_FIELDS.contains(name)) {
                throw new BusinessException(ErrorCode.INVALID_INPUT, "반영 항목은 POSTER, IMDB, EN_LOCALIZATION 가운데에서 고릅니다: " + field);
            }
            chosen.add(name);
        }
        return chosen;
    }

    private static TmdbViews.PreviewItem posterItem(String current, String tmdb) {
        if (tmdb == null) {
            return new TmdbViews.PreviewItem(FIELD_POSTER, "포스터", current, null, "NONE", "TMDB에 포스터가 없습니다.");
        }
        if (tmdb.equals(current)) {
            return new TmdbViews.PreviewItem(FIELD_POSTER, "포스터", current, tmdb, "SAME", "지금 포스터와 같습니다.");
        }
        return new TmdbViews.PreviewItem(FIELD_POSTER, "포스터", current, tmdb, "CHANGE", current == null ? "포스터를 새로 넣습니다." : "포스터를 바꿉니다.");
    }

    private TmdbViews.PreviewItem imdbItem(long titleId, List<ExternalIdRow> externalIds, String tmdb) {
        String current = externalIds.stream().filter(row -> "IMDB".equals(row.getProvider())).map(ExternalIdRow::getExternalId).findFirst().orElse(null);
        if (tmdb == null) {
            return new TmdbViews.PreviewItem(FIELD_IMDB, "IMDb 번호", current, null, "NONE", "TMDB가 IMDb 번호를 알려 주지 않았습니다.");
        }
        if (current != null) {
            return new TmdbViews.PreviewItem(FIELD_IMDB, "IMDb 번호", current, tmdb, current.equals(tmdb) ? "SAME" : "KEEP",
                    current.equals(tmdb) ? "지금 번호와 같습니다." : "이미 연결된 번호는 바꾸지 않습니다.");
        }
        Long owner = catalogMapper.findTitleIdByExternalId("IMDB", tmdb);
        if (owner != null && owner != titleId) {
            return new TmdbViews.PreviewItem(FIELD_IMDB, "IMDb 번호", null, tmdb, "BLOCKED", "이 번호는 작품 " + owner + "번에 이미 연결되어 있습니다.");
        }
        return new TmdbViews.PreviewItem(FIELD_IMDB, "IMDb 번호", null, tmdb, "CHANGE", "IMDb 번호를 새로 연결합니다.");
    }

    private static TmdbViews.PreviewItem englishItem(LocalizationRow english, String tmdbTitle, String tmdbOverview) {
        String tmdb = tmdbTitle == null ? null : tmdbOverview == null ? tmdbTitle : tmdbTitle + "\n" + tmdbOverview;
        String current = english == null ? null
                : english.getOverview() == null ? english.getLocalTitle() : english.getLocalTitle() + "\n" + english.getOverview();
        if (tmdbTitle == null) {
            return new TmdbViews.PreviewItem(FIELD_EN, "영어 제목과 줄거리", current, null, "NONE", "TMDB에 영어 제목이 없습니다.");
        }
        if (english == null) {
            return new TmdbViews.PreviewItem(FIELD_EN, "영어 제목과 줄거리", null, tmdb, "CHANGE", "영어 제목과 줄거리를 새로 넣습니다.");
        }
        if ("MANUAL".equals(english.getSource())) {
            return new TmdbViews.PreviewItem(FIELD_EN, "영어 제목과 줄거리", current, tmdb, "KEEP", "운영자가 고친 값은 바꾸지 않습니다.");
        }
        if ("LEGACY".equals(english.getSource())) {
            boolean fill = english.getOverview() == null && tmdbOverview != null;
            return new TmdbViews.PreviewItem(FIELD_EN, "영어 제목과 줄거리", current, tmdb, fill ? "CHANGE" : "KEEP",
                    fill ? "예전 자료 제목은 두고 비어 있는 줄거리만 채웁니다." : "예전 자료 값은 바꾸지 않습니다.");
        }
        if (Objects.equals(current, tmdb)) {
            return new TmdbViews.PreviewItem(FIELD_EN, "영어 제목과 줄거리", current, tmdb, "SAME", "지금 값과 같습니다.");
        }
        return new TmdbViews.PreviewItem(FIELD_EN, "영어 제목과 줄거리", current, tmdb, "CHANGE", "TMDB에서 받은 값을 새 값으로 바꿉니다.");
    }

    private record ApplyValues(String provider, long tmdbId, String posterPath, String imdbId, String enTitle, String enOverview) {
    }

    public TmdbViews.CreditResult applyCredits(long titleId) {
        return applyCredits(titleId, WorkerContext.current());
    }

    public TmdbViews.CreditResult applyCredits(long titleId, Worker worker) {
        requireTitle(titleId);
        ExternalIdRow link = tmdbLink(titleId)
                .orElseThrow(() -> new BusinessException(ErrorCode.TMDB_NOT_LINKED, "title_id=" + titleId));
        long tmdbId = Long.parseLong(link.getExternalId());
        List<TmdbCreditRow> rows = "TMDB_TV".equals(link.getProvider()) ? tvCreditRows(tmdbId) : movieCreditRows(tmdbId);

        TmdbCreditCall call = new TmdbCreditCall(worker.name(), worker.ip(), titleId, JSON.writeValueAsString(rows));
        transactionTemplate.executeWithoutResult(status -> {
            tmdbMapper.callTitleTmdbCreditApply(call);
            call.verify();
        });
        int saved = call.getCount() == null ? 0 : call.getCount();
        log.info("TMDB 출연진 저장 작품 {} 받은 줄 {} 저장한 줄 {}", titleId, rows.size(), saved);
        return new TmdbViews.CreditResult(titleId, rows.size(), saved);
    }

    public int applyRelations(long titleId, Worker worker) {
        requireTitle(titleId);
        ExternalIdRow link = tmdbLink(titleId)
                .orElseThrow(() -> new BusinessException(ErrorCode.TMDB_NOT_LINKED, "title_id=" + titleId));
        long tmdbId = Long.parseLong(link.getExternalId());
        String kind = "TMDB_TV".equals(link.getProvider()) ? "TV" : "MOVIE";
        String path = "TV".equals(kind) ? "/tv/{id}" : "/movie/{id}";
        JsonNode body = client.json(kind.toLowerCase() + " " + tmdbId + " relations", path,
                Map.of("language", properties.language(), "append_to_response", "similar,recommendations"), tmdbId);
        List<TmdbRelationRow> rows = new ArrayList<>();
        addRelations(rows, "SIMILAR", kind, body.path("similar").path("results"));
        addRelations(rows, "RECOMMENDATION", kind, body.path("recommendations").path("results"));

        TmdbRelationCall call = new TmdbRelationCall(worker.name(), worker.ip(), titleId, JSON.writeValueAsString(rows));
        transactionTemplate.executeWithoutResult(status -> {
            tmdbMapper.callTitleTmdbRelationApply(call);
            call.verify();
        });
        int saved = call.getCount() == null ? 0 : call.getCount();
        log.info("TMDB 관계 저장 작품 {} 받은 줄 {} 저장한 줄 {}", titleId, rows.size(), saved);
        return saved;
    }

    public List<RelationCandidateRow> relationCandidates(int limit) {
        return tmdbMapper.findRelationCandidates(Math.clamp(limit, 1, 200));
    }

    private static void addRelations(List<TmdbRelationRow> rows, String type, String kind, JsonNode results) {
        int rank = 0;
        for (JsonNode item : results) {
            if (rank >= RELATION_LIMIT) {
                break;
            }
            String mediaType = textOrNull(item, "media_type");
            String itemKind = "tv".equals(mediaType) ? "TV" : "movie".equals(mediaType) ? "MOVIE" : kind;
            String title = textOrNull(item, "TV".equals(itemKind) ? "name" : "title");
            long id = item.path("id").asLong(0);
            if (id <= 0 || title == null) {
                continue;
            }
            JsonNode vote = item.path("vote_average");
            rows.add(new TmdbRelationRow(type, itemKind, id, title,
                    textOrNull(item, "TV".equals(itemKind) ? "original_name" : "original_title"),
                    textOrNull(item, "poster_path"),
                    textOrNull(item, "TV".equals(itemKind) ? "first_air_date" : "release_date"),
                    vote.isNumber() ? Math.round(vote.asDouble() * 100) / 100.0 : null,
                    ++rank));
        }
    }

    private static String textOrNull(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (value.isMissingNode() || value.isNull()) {
            return null;
        }
        String text = value.asString("").trim();
        return text.isEmpty() ? null : text;
    }

    public List<Long> titlesForCredits(boolean onlyMissing, int limit) {
        if (!client.configured()) {
            throw new BusinessException(ErrorCode.TMDB_NOT_CONFIGURED);
        }
        return tmdbMapper.findTitlesForCredits(onlyMissing, Math.clamp(limit, 1, BULK_CREDIT_LIMIT));
    }

    private List<TmdbCreditRow> movieCreditRows(long tmdbId) {
        TmdbModels.Movie movie = cached("movie:" + tmdbId + ":" + properties.language(), () -> client.movie(tmdbId, properties.language()));
        List<TmdbCreditRow> rows = new ArrayList<>();
        TmdbModels.Credits credits = movie.credits();
        if (credits == null) {
            return rows;
        }
        if (credits.cast() != null) {
            credits.cast().stream().limit(CREDIT_CAST_LIMIT).forEach(cast -> rows.add(new TmdbCreditRow(
                    cast.id(), cast.name(), null, "CAST", "Acting", "", blankToEmpty(cast.character()), null, cast.order(),
                    blankToNull(cast.profilePath()))));
        }
        if (credits.crew() != null) {
            int order = 0;
            for (TmdbModels.Crew crew : credits.crew()) {
                rows.add(new TmdbCreditRow(crew.id(), crew.name(), null, crewRole(crew.job()), blankToEmpty(crew.department()),
                        blankToEmpty(crew.job()), "", null, order++, blankToNull(crew.profilePath())));
            }
        }
        return limitCredits(rows);
    }

    private List<TmdbCreditRow> tvCreditRows(long tmdbId) {
        TmdbModels.Tv tv = cached("tv:" + tmdbId + ":" + properties.language(), () -> client.tv(tmdbId, properties.language()));
        TmdbModels.AggregateCredits credits = cached("tv-credits:" + tmdbId + ":" + properties.language(),
                () -> client.tvCredits(tmdbId, properties.language()));
        List<TmdbCreditRow> rows = new ArrayList<>();
        if (tv.createdBy() != null) {
            int order = 0;
            for (TmdbModels.Named creator : tv.createdBy()) {
                rows.add(new TmdbCreditRow(creator.id(), creator.name(), null, "CREATOR", "Creator", "Creator", "", null, order++,
                        blankToNull(creator.profilePath())));
            }
        }
        if (credits == null) {
            return limitCredits(rows);
        }
        if (credits.cast() != null) {
            credits.cast().stream().limit(CREDIT_CAST_LIMIT).forEach(cast -> {
                List<TmdbModels.CastRole> roles = cast.roles() == null || cast.roles().isEmpty()
                        ? List.of(new TmdbModels.CastRole("", null)) : cast.roles();
                for (TmdbModels.CastRole role : roles) {
                    rows.add(new TmdbCreditRow(cast.id(), cast.name(), cast.originalName(), "CAST", "Acting", "",
                            blankToEmpty(role.character()), role.episodeCount(), cast.order() == null ? 9999 : cast.order(),
                            blankToNull(cast.profilePath())));
                }
            });
        }
        if (credits.crew() != null) {
            int order = 0;
            for (TmdbModels.AggregateCrew crew : credits.crew()) {
                List<TmdbModels.CrewJob> jobs = crew.jobs() == null || crew.jobs().isEmpty() ? List.of(new TmdbModels.CrewJob("", null)) : crew.jobs();
                for (TmdbModels.CrewJob job : jobs) {
                    rows.add(new TmdbCreditRow(crew.id(), crew.name(), crew.originalName(), crewRole(job.job()),
                            blankToEmpty(crew.department()), blankToEmpty(job.job()), "", job.episodeCount(), order,
                            blankToNull(crew.profilePath())));
                }
                order++;
            }
        }
        return limitCredits(rows);
    }

    private static List<TmdbCreditRow> limitCredits(List<TmdbCreditRow> all) {
        List<TmdbCreditRow> rows = all.stream()
                .filter(row -> !"CREW".equals(row.role()) || KEY_CREW_JOBS.contains(row.job()))
                .toList();
        List<TmdbCreditRow> kept = rows.stream().filter(row -> !"CREW".equals(row.role())).limit(CREDIT_LIMIT).toList();
        int room = CREDIT_LIMIT - kept.size();
        List<TmdbCreditRow> result = new ArrayList<>(kept);
        rows.stream().filter(row -> "CREW".equals(row.role())).limit(Math.max(room, 0)).forEach(result::add);
        return result;
    }

    private static String crewRole(String job) {
        if ("Director".equals(job)) {
            return "DIRECTOR";
        }
        if ("Creator".equals(job)) {
            return "CREATOR";
        }
        return job != null && WRITING_JOBS.contains(job) ? "WRITER" : "CREW";
    }

    private static String blankToEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    public TmdbViews.EpisodeGap episodeGap(long titleId, int seasonNo) {
        if (seasonNo < 0 || seasonNo > MAX_SEASON) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "시즌 번호는 0부터 " + MAX_SEASON + "까지입니다.");
        }
        requireTitle(titleId);
        ExternalIdRow link = tmdbLink(titleId)
                .filter(row -> "TMDB_TV".equals(row.getProvider()))
                .orElseThrow(() -> new BusinessException(ErrorCode.TMDB_NOT_LINKED, "회차를 견주려면 작품에 TMDB_TV 연결이 있어야 합니다. title_id=" + titleId));
        long tmdbId = Long.parseLong(link.getExternalId());
        TmdbModels.Season season = cached("tv-season:" + tmdbId + ":" + seasonNo + ":" + properties.language(),
                () -> client.tvSeason(tmdbId, seasonNo, properties.language()));
        List<EpisodeRow> internal = catalogMapper.findEpisodes(titleId, seasonNo);
        Optional<SeasonRow> internalSeason = catalogMapper.findSeasons(titleId).stream().filter(row -> row.getSeasonNo() == seasonNo).findFirst();
        boolean seasonExists = internalSeason.isPresent();
        Set<Integer> have = new HashSet<>();
        internal.forEach(row -> have.add(row.getEpisodeNo()));
        List<TmdbModels.SeasonEpisode> episodes = season.episodes() == null ? List.of() : season.episodes();
        Set<Integer> remote = new HashSet<>();
        List<TmdbViews.EpisodeDraft> missing = new ArrayList<>();
        episodes.stream()
                .filter(episode -> episode.episodeNumber() > 0)
                .sorted(Comparator.comparingInt(TmdbModels.SeasonEpisode::episodeNumber))
                .forEach(episode -> {
                    remote.add(episode.episodeNumber());
                    if (!have.contains(episode.episodeNumber())) {
                        missing.add(new TmdbViews.EpisodeDraft(episode.episodeNumber(), blankToNull(episode.name()),
                                blankToNull(episode.airDate()), positive(episode.runtime())));
                    }
                });
        List<Integer> extra = internal.stream().map(EpisodeRow::getEpisodeNo).filter(no -> !remote.contains(no)).sorted().toList();
        return new TmdbViews.EpisodeGap(titleId, tmdbId, seasonNo, blankToNull(season.name()), blankToNull(season.airDate()), seasonExists,
                internalSeason.map(SeasonRow::getEpisodeCount).orElse(null), remote.size(), internal.size(), missing, extra);
    }

    private static Integer positive(Integer value) {
        return value == null || value <= 0 ? null : value;
    }

    private void requireTitle(long titleId) {
        TitleRow title = catalogMapper.findTitle(titleId);
        if (title == null) {
            throw new BusinessException(ErrorCode.TITLE_NOT_FOUND, "title_id=" + titleId);
        }
    }

    private Optional<ExternalIdRow> tmdbLink(long titleId) {
        return catalogMapper.findExternalIds("TITLE", titleId).stream()
                .filter(row -> "TMDB_MOVIE".equals(row.getProvider()) || "TMDB_TV".equals(row.getProvider()))
                .findFirst();
    }

    private TmdbViews.Title toView(TmdbModels.Movie movie) {
        TmdbModels.Credits credits = movie.credits();
        return new TmdbViews.Title(true, true, "TMDB_MOVIE", movie.id(), movie.title(), movie.originalTitle(), movie.overview(),
                blankToNull(movie.tagline()), movie.posterPath(), client.imageUrl(movie.posterPath(), "w500"),
                client.imageUrl(movie.backdropPath(), "w1280"), blankToNull(movie.releaseDate()), movie.runtime(),
                movie.voteAverage(), movie.voteCount(), genreNames(movie.genres()), directors(credits), cast(credits),
                blankToNull(movie.imdbId()), blankToNull(movie.homepage()), "https://www.themoviedb.org/movie/" + movie.id(),
                movie.status(), null, null, List.of(), trailers(movie.videos()));
    }

    private TmdbViews.Title toView(TmdbModels.Tv tv) {
        TmdbModels.Credits credits = tv.credits();
        Integer runtime = tv.episodeRunTime() == null || tv.episodeRunTime().isEmpty() ? null : tv.episodeRunTime().getFirst();
        List<String> creators = tv.createdBy() == null ? List.of() : tv.createdBy().stream().map(TmdbModels.Named::name).toList();
        List<String> networks = tv.networks() == null ? List.of() : tv.networks().stream().map(TmdbModels.Named::name).toList();
        return new TmdbViews.Title(true, true, "TMDB_TV", tv.id(), tv.name(), tv.originalName(), tv.overview(),
                blankToNull(tv.tagline()), tv.posterPath(), client.imageUrl(tv.posterPath(), "w500"),
                client.imageUrl(tv.backdropPath(), "w1280"), blankToNull(tv.firstAirDate()), runtime,
                tv.voteAverage(), tv.voteCount(), genreNames(tv.genres()), creators.isEmpty() ? directors(credits) : creators,
                cast(credits), tv.externalIds() == null ? null : blankToNull(tv.externalIds().imdbId()), blankToNull(tv.homepage()),
                "https://www.themoviedb.org/tv/" + tv.id(), tv.status(), tv.numberOfSeasons(), tv.numberOfEpisodes(), networks,
                trailers(tv.videos()));
    }

    private static List<TmdbViews.Trailer> trailers(TmdbModels.Videos videos) {
        if (videos == null || videos.results() == null) {
            return List.of();
        }
        return videos.results().stream()
                .filter(video -> "YouTube".equals(video.site()) && video.key() != null && !video.key().isBlank())
                .filter(video -> "Trailer".equals(video.type()) || "Teaser".equals(video.type()))
                .sorted(Comparator.comparingInt(TmdbService::languageRank)
                        .thenComparing(video -> !Boolean.TRUE.equals(video.official()))
                        .thenComparing(video -> !"Trailer".equals(video.type())))
                .limit(TRAILER_LIMIT)
                .map(video -> new TmdbViews.Trailer(video.name(), video.key(), blankToNull(video.language())))
                .toList();
    }

    private static int languageRank(TmdbModels.Video video) {
        if ("ko".equals(video.language())) {
            return 0;
        }
        return "en".equals(video.language()) ? 1 : 2;
    }

    private static List<String> genreNames(List<TmdbModels.Genre> genres) {
        return genres == null ? List.of() : genres.stream().map(TmdbModels.Genre::name).filter(Objects::nonNull).toList();
    }

    private static List<String> directors(TmdbModels.Credits credits) {
        if (credits == null || credits.crew() == null) {
            return List.of();
        }
        return credits.crew().stream().filter(crew -> "Director".equals(crew.job())).map(TmdbModels.Crew::name).distinct().toList();
    }

    private List<TmdbViews.Person> cast(TmdbModels.Credits credits) {
        if (credits == null || credits.cast() == null) {
            return List.of();
        }
        return credits.cast().stream().limit(CAST_LIMIT)
                .map(cast -> new TmdbViews.Person(cast.id(), cast.name(), cast.character(), client.imageUrl(cast.profilePath(), "w185")))
                .toList();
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

    private static String firstNonBlank(String first, String second) {
        return first != null && !first.isBlank() ? first : blankToNull(second);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private record Cached(Object value, Instant expiresAt) {
    }

    private record Facts(String koreaReleaseDate, Integer runtimeMin, String imdbId) {
        static final Facts EMPTY = new Facts(null, null, null);
    }
}
