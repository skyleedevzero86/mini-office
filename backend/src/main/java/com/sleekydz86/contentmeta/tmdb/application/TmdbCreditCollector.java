package com.sleekydz86.contentmeta.tmdb.application;

import com.sleekydz86.contentmeta.global.error.BusinessException;
import com.sleekydz86.contentmeta.global.error.ErrorCode;
import com.sleekydz86.contentmeta.global.procedure.Worker;
import com.sleekydz86.contentmeta.global.procedure.WorkerContext;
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
public class TmdbCreditCollector {

    private static final Logger log = LoggerFactory.getLogger(TmdbCreditCollector.class);

    private final TmdbService tmdbService;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().name("tmdb-credit-collect").daemon().factory());
    private volatile TmdbViews.CreditCollectProgress progress = TmdbViews.CreditCollectProgress.idle();

    public TmdbCreditCollector(TmdbService tmdbService) {
        this.tmdbService = tmdbService;
    }

    public TmdbViews.CreditCollectProgress progress() {
        return progress;
    }

    public synchronized TmdbViews.CreditCollectProgress start(boolean onlyMissing, int limit) {
        if ("RUNNING".equals(progress.status())) {
            throw new BusinessException(ErrorCode.BATCH_SKIPPED, "이미 TMDB 출연진과 관계를 받는 중입니다.");
        }
        List<Long> titleIds = tmdbService.titlesForCredits(onlyMissing, limit);
        Worker worker = WorkerContext.current();
        progress = new TmdbViews.CreditCollectProgress("RUNNING", onlyMissing, titleIds.size(), 0, 0, 0, 0, List.of(), Instant.now(), null, null);
        executor.execute(() -> collect(titleIds, worker));
        return progress;
    }

    void collect(List<Long> titleIds, Worker worker) {
        int done = 0;
        int succeeded = 0;
        int savedRows = 0;
        int savedRelations = 0;
        List<TmdbViews.BulkCreditFailure> failed = new ArrayList<>();
        TmdbViews.CreditCollectProgress begin = progress;
        try {
            for (long titleId : titleIds) {
                try {
                    savedRows += tmdbService.applyCredits(titleId, worker).saved();
                    savedRelations += tmdbService.applyRelations(titleId, worker);
                    succeeded++;
                } catch (BusinessException exception) {
                    log.warn("TMDB 출연진과 관계 한꺼번에 받기 중 작품 {} 실패 {}", titleId, exception.getMessage());
                    failed.add(new TmdbViews.BulkCreditFailure(titleId, exception.getMessage()));
                }
                done++;
                progress = new TmdbViews.CreditCollectProgress("RUNNING", begin.onlyMissing(), titleIds.size(), done, succeeded, savedRows, savedRelations,
                        List.copyOf(failed), begin.startedAt(), null, null);
            }
            progress = new TmdbViews.CreditCollectProgress("DONE", begin.onlyMissing(), titleIds.size(), done, succeeded, savedRows, savedRelations,
                    List.copyOf(failed), begin.startedAt(), Instant.now(), null);
            log.info("TMDB 출연진과 관계 한꺼번에 받기 끝 고른 작품 {} 성공 {} 실패 {} 출연진 {}줄 관계 {}줄", titleIds.size(), succeeded, failed.size(), savedRows, savedRelations);
        } catch (RuntimeException exception) {
            log.error("TMDB 출연진과 관계 한꺼번에 받기가 작품 {}개를 처리한 뒤 멈췄습니다.", done, exception);
            String reason = exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
            progress = new TmdbViews.CreditCollectProgress("FAILED", begin.onlyMissing(), titleIds.size(), done, succeeded, savedRows, savedRelations,
                    List.copyOf(failed), begin.startedAt(), Instant.now(), reason);
        }
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
    }
}
