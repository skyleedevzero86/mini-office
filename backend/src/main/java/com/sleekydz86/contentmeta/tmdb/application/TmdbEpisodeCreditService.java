package com.sleekydz86.contentmeta.tmdb.application;

import com.sleekydz86.contentmeta.catalog.infrastructure.CatalogMapper;
import com.sleekydz86.contentmeta.catalog.infrastructure.ExternalIdRow;
import com.sleekydz86.contentmeta.global.config.AppProperties;
import com.sleekydz86.contentmeta.global.error.BusinessException;
import com.sleekydz86.contentmeta.global.error.ErrorCode;
import com.sleekydz86.contentmeta.global.procedure.Worker;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbClient;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbEpisodeCreditCall;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbMapper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
public class TmdbEpisodeCreditService {

    private static final Logger log = LoggerFactory.getLogger(TmdbEpisodeCreditService.class);
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final TmdbClient client;
    private final TmdbMapper tmdbMapper;
    private final CatalogMapper catalogMapper;
    private final AppProperties.Tmdb properties;
    private final TransactionTemplate transactionTemplate;

    public TmdbEpisodeCreditService(TmdbClient client, TmdbMapper tmdbMapper, CatalogMapper catalogMapper, AppProperties appProperties,
                                    TransactionTemplate transactionTemplate) {
        this.client = client;
        this.tmdbMapper = tmdbMapper;
        this.catalogMapper = catalogMapper;
        this.properties = appProperties.tmdb();
        this.transactionTemplate = transactionTemplate;
    }

    public TmdbViews.EpisodeCreditResult apply(long titleId, Worker worker) {
        if (catalogMapper.findTitle(titleId) == null) {
            throw new BusinessException(ErrorCode.TITLE_NOT_FOUND, "title_id=" + titleId);
        }
        long tvId = catalogMapper.findExternalIds("TITLE", titleId).stream()
                .filter(row -> "TMDB_TV".equals(row.getProvider()))
                .map(ExternalIdRow::getExternalId)
                .mapToLong(Long::parseLong)
                .findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.TMDB_NOT_LINKED, "TMDB 시리즈에 연결된 작품이 아닙니다. title_id=" + titleId));
        String language = properties.language();
        JsonNode tv = client.json("tv " + tvId + " seasons", "/tv/{id}", Map.of("language", language), tvId);
        int seasons = 0;
        int episodes = 0;
        int saved = 0;
        for (JsonNode season : tv.path("seasons")) {
            int seasonNo = season.path("season_number").asInt(-1);
            if (seasonNo < 0 || season.path("episode_count").asInt(0) <= 0) {
                continue;
            }
            JsonNode detail = client.json("tv " + tvId + " season " + seasonNo, "/tv/{id}/season/{season}", Map.of("language", language), tvId, seasonNo);
            List<Map<String, Object>> rows = new ArrayList<>();
            for (JsonNode episode : detail.path("episodes")) {
                int episodeNo = episode.path("episode_number").asInt(-1);
                if (episodeNo < 0) {
                    continue;
                }
                JsonNode credits = client.json("tv " + tvId + " season " + seasonNo + " episode " + episodeNo + " credits",
                        "/tv/{id}/season/{season}/episode/{episode}/credits", Map.of("language", language), tvId, seasonNo, episodeNo);
                addRows(rows, episodeNo, "CAST", credits.path("cast"));
                addRows(rows, episodeNo, "GUEST", credits.path("guest_stars"));
                episodes++;
            }
            TmdbEpisodeCreditCall call = new TmdbEpisodeCreditCall(worker.name(), worker.ip(), titleId, seasonNo, JSON.writeValueAsString(rows));
            transactionTemplate.executeWithoutResult(status -> {
                tmdbMapper.callTitleTmdbEpisodeCreditApply(call);
                call.verify();
            });
            saved += call.getCount() == null ? 0 : call.getCount();
            seasons++;
        }
        log.info("TMDB 회차별 출연진 저장 작품 {} 시즌 {} 회차 {} 저장한 줄 {}", titleId, seasons, episodes, saved);
        return new TmdbViews.EpisodeCreditResult(titleId, tvId, seasons, episodes, saved);
    }

    private static void addRows(List<Map<String, Object>> rows, int episodeNo, String kind, JsonNode people) {
        for (JsonNode person : people) {
            long id = person.path("id").asLong(0);
            String name = person.path("name").asString("").trim();
            if (id <= 0 || name.isEmpty()) {
                continue;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("episode", episodeNo);
            row.put("id", id);
            row.put("name", name);
            row.put("originalName", person.path("original_name").asString("").trim());
            row.put("kind", kind);
            row.put("character", person.path("character").asString("").trim());
            row.put("order", person.path("order").isNumber() ? person.path("order").asInt() : null);
            rows.add(row);
        }
    }
}
