package com.sleekydz86.contentmeta.tmdb.application;

import com.sleekydz86.contentmeta.global.procedure.Worker;
import com.sleekydz86.contentmeta.global.procedure.WorkerContext;
import com.sleekydz86.contentmeta.tmdb.infrastructure.PersonProfileCall;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbMapper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

@Service
public class TmdbPersonProfileService {

    private static final Logger log = LoggerFactory.getLogger(TmdbPersonProfileService.class);
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final int WORK_LIMIT = 500;

    private final TmdbExploreService exploreService;
    private final TmdbMapper tmdbMapper;
    private final TransactionTemplate transactionTemplate;

    public TmdbPersonProfileService(TmdbExploreService exploreService, TmdbMapper tmdbMapper, TransactionTemplate transactionTemplate) {
        this.exploreService = exploreService;
        this.tmdbMapper = tmdbMapper;
        this.transactionTemplate = transactionTemplate;
    }

    public TmdbViews.PersonProfileResult apply(long tmdbPersonId) {
        return apply(tmdbPersonId, WorkerContext.current());
    }

    public TmdbViews.PersonProfileResult apply(long tmdbPersonId, Worker worker) {
        TmdbExploreViews.PersonDetail person = exploreService.person(tmdbPersonId);
        List<Map<String, Object>> works = new ArrayList<>();
        addWorks(works, "CAST", person.castWorks());
        addWorks(works, "CREW", person.crewWorks());
        PersonProfileCall call = new PersonProfileCall(worker.name(), worker.ip(), tmdbPersonId, person.biography(), dateOnly(person.birthday()),
                dateOnly(person.deathday()), person.birthPlace(), person.knownFor(), person.imdbId(), JSON.writeValueAsString(works));
        transactionTemplate.executeWithoutResult(status -> {
            tmdbMapper.callPersonTmdbProfileApply(call);
            call.verify();
        });
        log.info("TMDB 인물 {} 정보를 저장했습니다. 출연작 {}줄", tmdbPersonId, call.getCount());
        return new TmdbViews.PersonProfileResult(tmdbPersonId, person.name(), call.getCount() == null ? 0 : call.getCount(), call.getNote());
    }

    private static void addWorks(List<Map<String, Object>> works, String role, List<TmdbExploreViews.Card> cards) {
        for (TmdbExploreViews.Card card : cards) {
            if (works.size() >= WORK_LIMIT * 2 || card.title() == null || card.title().isBlank()) {
                continue;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("role", role);
            row.put("kind", card.kind().toUpperCase(Locale.ROOT));
            row.put("id", card.tmdbId());
            row.put("title", card.title());
            row.put("originalTitle", card.originalTitle());
            row.put("date", dateOnly(card.date()));
            row.put("note", card.note());
            works.add(row);
        }
    }

    private static String dateOnly(String value) {
        return value != null && value.matches("\\d{4}-\\d{2}-\\d{2}") ? value : null;
    }
}
