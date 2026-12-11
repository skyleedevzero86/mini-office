package com.sleekydz86.contentmeta.tmdb.application;

import com.sleekydz86.contentmeta.global.error.BusinessException;
import com.sleekydz86.contentmeta.global.error.ErrorCode;
import com.sleekydz86.contentmeta.global.procedure.Worker;
import com.sleekydz86.contentmeta.global.procedure.WorkerContext;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbClient;
import com.sleekydz86.contentmeta.tmdb.infrastructure.TmdbMapper;
import jakarta.annotation.PreDestroy;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class TmdbPersonCollector {

    private static final Logger log = LoggerFactory.getLogger(TmdbPersonCollector.class);
    private static final int MAX_PEOPLE = 2000;

    private final TmdbPersonProfileService profileService;
    private final TmdbMapper tmdbMapper;
    private final TmdbClient tmdbClient;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().name("tmdb-person-collect").daemon().factory());
    private volatile TmdbViews.PersonCollectProgress progress = TmdbViews.PersonCollectProgress.idle();

    public TmdbPersonCollector(TmdbPersonProfileService profileService, TmdbMapper tmdbMapper, TmdbClient tmdbClient) {
        this.profileService = profileService;
        this.tmdbMapper = tmdbMapper;
        this.tmdbClient = tmdbClient;
    }

    public TmdbViews.PersonCollectProgress progress() {
        return progress;
    }

    public synchronized TmdbViews.PersonCollectProgress start(boolean onlyMissing, int limit) {
        if ("RUNNING".equals(progress.status())) {
            throw new BusinessException(ErrorCode.BATCH_SKIPPED, "이미 TMDB 인물 정보를 받는 중입니다.");
        }
        if (!tmdbClient.configured()) {
            throw new BusinessException(ErrorCode.TMDB_NOT_CONFIGURED);
        }
        List<Long> people = tmdbMapper.findTmdbPeopleForProfile(onlyMissing, Math.clamp(limit, 1, MAX_PEOPLE));
        Worker worker = WorkerContext.current();
        progress = new TmdbViews.PersonCollectProgress("RUNNING", onlyMissing, people.size(), 0, 0, 0, List.of(), Instant.now(), null, null);
        executor.execute(() -> collect(people, worker));
        return progress;
    }

    void collect(List<Long> people, Worker worker) {
        int done = 0;
        int succeeded = 0;
        int savedWorks = 0;
        List<TmdbViews.PersonCollectFailure> failed = new ArrayList<>();
        TmdbViews.PersonCollectProgress begin = progress;
        try {
            for (long personId : people) {
                try {
                    savedWorks += profileService.apply(personId, worker).savedWorks();
                    succeeded++;
                } catch (RuntimeException exception) {
                    String reason = exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
                    log.warn("TMDB 인물 정보 한꺼번에 받기 중 인물 {} 실패 {}", personId, reason);
                    failed.add(new TmdbViews.PersonCollectFailure(personId, reason));
                }
                done++;
                progress = new TmdbViews.PersonCollectProgress("RUNNING", begin.onlyMissing(), people.size(), done, succeeded, savedWorks,
                        List.copyOf(failed), begin.startedAt(), null, null);
            }
            progress = new TmdbViews.PersonCollectProgress("DONE", begin.onlyMissing(), people.size(), done, succeeded, savedWorks,
                    List.copyOf(failed), begin.startedAt(), Instant.now(), null);
            log.info("TMDB 인물 정보 한꺼번에 받기 끝 고른 인물 {} 성공 {} 실패 {} 출연작 {}줄", people.size(), succeeded, failed.size(), savedWorks);
        } catch (RuntimeException exception) {
            log.error("TMDB 인물 정보 한꺼번에 받기가 인물 {}명을 처리한 뒤 멈췄습니다.", done, exception);
            String reason = exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
            progress = new TmdbViews.PersonCollectProgress("FAILED", begin.onlyMissing(), people.size(), done, succeeded, savedWorks,
                    List.copyOf(failed), begin.startedAt(), Instant.now(), reason);
        }
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
    }
}
