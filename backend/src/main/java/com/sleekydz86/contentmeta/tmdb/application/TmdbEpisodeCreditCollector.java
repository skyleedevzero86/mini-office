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
public class TmdbEpisodeCreditCollector {

    private static final Logger log = LoggerFactory.getLogger(TmdbEpisodeCreditCollector.class);
    private static final int MAX_TITLES = 200;

    private final TmdbEpisodeCreditService episodeCreditService;
    private final TmdbMapper tmdbMapper;
    private final TmdbClient tmdbClient;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().name("tmdb-episode-credit-collect").daemon().factory());
    private volatile TmdbViews.EpisodeCreditProgress progress = TmdbViews.EpisodeCreditProgress.idle();

    public TmdbEpisodeCreditCollector(TmdbEpisodeCreditService episodeCreditService, TmdbMapper tmdbMapper, TmdbClient tmdbClient) {
        this.episodeCreditService = episodeCreditService;
        this.tmdbMapper = tmdbMapper;
        this.tmdbClient = tmdbClient;
    }

    public TmdbViews.EpisodeCreditProgress progress() {
        return progress;
    }

    public synchronized TmdbViews.EpisodeCreditProgress start(boolean onlyMissing, int limit) {
        if ("RUNNING".equals(progress.status())) {
            throw new BusinessException(ErrorCode.BATCH_SKIPPED, "이미 TMDB 회차별 출연진을 받는 중입니다.");
        }
        if (!tmdbClient.configured()) {
            throw new BusinessException(ErrorCode.TMDB_NOT_CONFIGURED);
        }
        List<Long> titles = tmdbMapper.findTvTitlesForEpisodeCredits(onlyMissing, Math.clamp(limit, 1, MAX_TITLES));
        Worker worker = WorkerContext.current();
        progress = new TmdbViews.EpisodeCreditProgress("RUNNING", onlyMissing, titles.size(), 0, 0, 0, 0, List.of(), Instant.now(), null, null);
        executor.execute(() -> collect(titles, worker));
        return progress;
    }

    void collect(List<Long> titles, Worker worker) {
        int done = 0;
        int succeeded = 0;
        int episodes = 0;
        int saved = 0;
        List<TmdbViews.EpisodeCreditFailure> failed = new ArrayList<>();
        TmdbViews.EpisodeCreditProgress begin = progress;
        try {
            for (long titleId : titles) {
                try {
                    TmdbViews.EpisodeCreditResult result = episodeCreditService.apply(titleId, worker);
                    episodes += result.episodes();
                    saved += result.saved();
                    succeeded++;
                } catch (RuntimeException exception) {
                    String reason = exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
                    log.warn("TMDB 회차별 출연진 한꺼번에 받기 중 작품 {} 실패 {}", titleId, reason);
                    failed.add(new TmdbViews.EpisodeCreditFailure(titleId, reason));
                }
                done++;
                progress = new TmdbViews.EpisodeCreditProgress("RUNNING", begin.onlyMissing(), titles.size(), done, succeeded, episodes, saved,
                        List.copyOf(failed), begin.startedAt(), null, null);
            }
            progress = new TmdbViews.EpisodeCreditProgress("DONE", begin.onlyMissing(), titles.size(), done, succeeded, episodes, saved,
                    List.copyOf(failed), begin.startedAt(), Instant.now(), null);
            log.info("TMDB 회차별 출연진 한꺼번에 받기 끝 고른 작품 {} 성공 {} 실패 {} 회차 {} 저장한 줄 {}", titles.size(), succeeded, failed.size(), episodes, saved);
        } catch (RuntimeException exception) {
            log.error("TMDB 회차별 출연진 한꺼번에 받기가 작품 {}편을 처리한 뒤 멈췄습니다.", done, exception);
            String reason = exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
            progress = new TmdbViews.EpisodeCreditProgress("FAILED", begin.onlyMissing(), titles.size(), done, succeeded, episodes, saved,
                    List.copyOf(failed), begin.startedAt(), Instant.now(), reason);
        }
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
    }
}
