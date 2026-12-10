package com.sleekydz86.contentmeta.catalog.application;

import com.sleekydz86.contentmeta.catalog.infrastructure.CatalogMapper;
import com.sleekydz86.contentmeta.catalog.infrastructure.EpisodeCudCall;
import com.sleekydz86.contentmeta.catalog.infrastructure.ExternalIdCudCall;
import com.sleekydz86.contentmeta.catalog.infrastructure.LocalizationCudCall;
import com.sleekydz86.contentmeta.catalog.infrastructure.PersonMatchCall;
import com.sleekydz86.contentmeta.catalog.infrastructure.DuplicateTitleRow;
import com.sleekydz86.contentmeta.catalog.infrastructure.PersonReviewRow;
import com.sleekydz86.contentmeta.global.error.BusinessException;
import com.sleekydz86.contentmeta.global.error.ErrorCode;
import com.sleekydz86.contentmeta.global.procedure.Worker;
import com.sleekydz86.contentmeta.global.procedure.WorkerContext;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogEditService {

    private static final Set<String> OPERATIONS = Set.of("C", "U", "D");
    private static final Set<String> EPISODE_OPERATIONS = Set.of("C", "D");
    private static final Set<String> DECISIONS = Set.of("SAME", "DIFFERENT");
    private static final Set<String> REVIEW_STATUSES = Set.of("PENDING", "DECIDED", "ALL");

    private final CatalogMapper mapper;

    public CatalogEditService(CatalogMapper mapper) {
        this.mapper = mapper;
    }

    @Transactional
    public void externalId(ExternalIdCommand command) {
        Worker worker = WorkerContext.current();
        ExternalIdCudCall call = new ExternalIdCudCall(
                operation(command.operation()),
                worker.name(),
                worker.ip(),
                required(command.entityType(), "entityType").toUpperCase(Locale.ROOT),
                command.entityId(),
                required(command.provider(), "provider").toUpperCase(Locale.ROOT),
                command.externalId() == null ? null : command.externalId().trim());
        mapper.externalIdCud(call);
        call.verify();
    }

    @Transactional
    public void personMatch(PersonMatchCommand command) {
        String decision = required(command.decision(), "decision").trim().toUpperCase(Locale.ROOT);
        if (!DECISIONS.contains(decision)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "결과는 SAME 또는 DIFFERENT 여야 합니다: " + command.decision());
        }
        Worker worker = WorkerContext.current();
        PersonMatchCall call = new PersonMatchCall(worker.name(), worker.ip(), command.legacyPersonId(), command.tmdbPersonId(), decision);
        mapper.personMatchReview(call);
        call.verify();
    }

    public List<DuplicateTitleRow> duplicateTitles(int limit) {
        return mapper.findDuplicateTitles(Math.clamp(limit, 1, 500));
    }

    public List<PersonReviewRow> personReviews(String status, int limit) {
        String normalized = status == null || status.isBlank() ? "PENDING" : status.trim().toUpperCase(Locale.ROOT);
        if (!REVIEW_STATUSES.contains(normalized)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "상태는 PENDING, DECIDED, ALL 가운데 하나여야 합니다: " + status);
        }
        return mapper.findPersonReviews(normalized, Math.clamp(limit, 1, 500));
    }

    @Transactional
    public void localization(LocalizationCommand command) {
        Worker worker = WorkerContext.current();
        LocalizationCudCall call = new LocalizationCudCall(
                operation(command.operation()),
                worker.name(),
                worker.ip(),
                command.titleId(),
                required(command.langCode(), "langCode").trim(),
                command.localTitle(),
                command.overview());
        mapper.localizationCud(call);
        call.verify();
    }

    @Transactional
    public void episode(EpisodeCommand command) {
        String operation = operation(command.operation());
        if (!EPISODE_OPERATIONS.contains(operation)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "회차 작업 구분은 C 또는 D여야 합니다: " + command.operation());
        }
        Worker worker = WorkerContext.current();
        EpisodeCudCall call = new EpisodeCudCall(
                operation,
                worker.name(),
                worker.ip(),
                command.titleId(),
                command.seasonNo(),
                command.episodeNo(),
                command.episodeName(),
                command.airDate(),
                command.runtimeMin(),
                command.seasonName(),
                command.seasonAirDate(),
                command.seasonEpisodeCount(),
                command.dropEmptySeason() ? 1 : 0);
        mapper.episodeCud(call);
        call.verify();
    }

    public SeasonEpisodes episodes(long titleId, int seasonNo) {
        boolean exists = mapper.findSeasons(titleId).stream().anyMatch(row -> row.getSeasonNo() == seasonNo);
        return new SeasonEpisodes(exists, mapper.findEpisodes(titleId, seasonNo));
    }

    private static String operation(String value) {
        String operation = value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
        if (!OPERATIONS.contains(operation)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "작업 구분은 C, U, D 중 하나여야 합니다: " + value);
        }
        return operation;
    }

    private static String required(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, name + " 값이 필요합니다.");
        }
        return value;
    }
}
