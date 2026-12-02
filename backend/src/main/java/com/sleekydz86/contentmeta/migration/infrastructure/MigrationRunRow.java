package com.sleekydz86.contentmeta.migration.infrastructure;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "이관 작업 한 건입니다. migration_run 테이블 행입니다.")
public class MigrationRunRow {

    @Schema(description = "이관 작업 번호입니다.", example = "1")
    private Long runId;
    @Schema(description = "작업 종류입니다. BACKFILL 은 기존 데이터 묶음 적재, SYNC 는 레거시 변경분 반영, VERIFY 는 원본과 신규 대조입니다.", example = "BACKFILL", allowableValues = {"BACKFILL", "SYNC", "VERIFY"})
    private String mode = "";
    @Schema(description = "작업 상태입니다. CREATED 는 대기, RUNNING 은 실행 중, COMPLETED 는 완료, COMPLETED_WITH_ISSUES 는 검증 오류가 남았거나 대조 차이가 있는 완료, FAILED 는 실패입니다. 백필은 CREATED 나 FAILED 에서 RUNNING 을 거쳐 COMPLETED 나 COMPLETED_WITH_ISSUES 로 끝나고, 동기화는 성공해도 RUNNING 으로 남으며, 대조는 RUNNING 을 거쳐 COMPLETED 나 COMPLETED_WITH_ISSUES 로 끝납니다. 백필과 동기화가 실패하면 FAILED 가 됩니다.", example = "COMPLETED", allowableValues = {"CREATED", "RUNNING", "COMPLETED", "COMPLETED_WITH_ISSUES", "FAILED"})
    private String status = "";
    @Schema(description = "작업 설명입니다. 만들 때 비우면 작업 종류의 기본 이름이 들어갑니다.", example = "1차 전체 백필", nullable = true)
    private String description;
    @Schema(description = "묶음 하나에서 원본 테이블마다 꺼낼 최대 행 수입니다.", example = "500")
    private int batchSize = 500;
    @Schema(description = "체크포인트입니다. 백필이 마지막으로 처리한 movies.movie_seq 이고 처음은 0입니다.", example = "1500")
    private int lastMovieSeq;
    @Schema(description = "체크포인트입니다. 백필이 마지막으로 처리한 MergedTVShow.mgSeq 이고 처음은 0입니다.", example = "800")
    private int lastTvSeq;
    @Schema(description = "체크포인트입니다. 백필이 마지막으로 처리한 cartoon_video.ctSeq 이고 처음은 0입니다.", example = "300")
    private int lastCartoonSeq;
    @Schema(description = "처리한 묶음 수입니다. 백필과 동기화에서 묶음마다 하나씩 늘어납니다.", example = "4")
    private int batchCount;
    @Schema(description = "실행 횟수입니다. 실패 뒤 다시 실행한 것도 셉니다.", example = "1")
    private int attemptCount;
    @Schema(description = "검증 오류 ERROR 건수입니다. 사전 점검과 대조는 이번 검사 건수로 덮어쓰고, 백필과 동기화는 묶음마다 더합니다.", example = "3")
    private int errorCount;
    @Schema(description = "검증 안내 INFO 건수입니다. 사전 점검과 대조는 이번 검사 건수로 덮어쓰고, 백필과 동기화는 묶음마다 더합니다.", example = "41")
    private int infoCount;
    @Schema(description = "누적 적재한 작품 수입니다.", example = "9800")
    private int upsertedTitles;
    @Schema(description = "누적 적재한 출연 수입니다.", example = "21000")
    private int upsertedCredits;
    @Schema(description = "누적 적재한 에피소드 수입니다.", example = "3600")
    private int upsertedEpisodes;
    @Schema(description = "마지막 실패 사유입니다. 실패가 없거나 다시 실행을 시작하면 비어 있습니다.", example = "Data too long for column 'original_title' at row 1", nullable = true)
    private String errorMessage;
    @Schema(description = "작업을 만든 시각입니다. 시간대 없는 데이터베이스 시각입니다.", example = "2026-12-02T15:00:00.123")
    private LocalDateTime createdAt;
    @Schema(description = "마지막 실행을 시작한 시각입니다. 아직 실행하지 않았으면 비어 있습니다. 시간대 없는 데이터베이스 시각입니다.", example = "2026-12-02T15:00:00.123", nullable = true)
    private LocalDateTime startedAt;
    @Schema(description = "마지막 실행을 마친 시각입니다. 끝나지 않았으면 비어 있습니다. 시간대 없는 데이터베이스 시각입니다.", example = "2026-12-02T15:00:00.123", nullable = true)
    private LocalDateTime finishedAt;

    public MigrationRunRow() {
    }

    public MigrationRunRow(String mode, String description, int batchSize) {
        this.mode = mode;
        this.description = description;
        this.batchSize = batchSize;
    }

    public Long getRunId() {
        return runId;
    }

    public void setRunId(Long runId) {
        this.runId = runId;
    }

    public String getMode() {
        return mode;
    }

    public void setMode(String mode) {
        this.mode = mode;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public int getBatchSize() {
        return batchSize;
    }

    public void setBatchSize(int batchSize) {
        this.batchSize = batchSize;
    }

    public int getLastMovieSeq() {
        return lastMovieSeq;
    }

    public void setLastMovieSeq(int lastMovieSeq) {
        this.lastMovieSeq = lastMovieSeq;
    }

    public int getLastTvSeq() {
        return lastTvSeq;
    }

    public void setLastTvSeq(int lastTvSeq) {
        this.lastTvSeq = lastTvSeq;
    }

    public int getLastCartoonSeq() {
        return lastCartoonSeq;
    }

    public void setLastCartoonSeq(int lastCartoonSeq) {
        this.lastCartoonSeq = lastCartoonSeq;
    }

    public int getBatchCount() {
        return batchCount;
    }

    public void setBatchCount(int batchCount) {
        this.batchCount = batchCount;
    }

    public int getAttemptCount() {
        return attemptCount;
    }

    public void setAttemptCount(int attemptCount) {
        this.attemptCount = attemptCount;
    }

    public int getErrorCount() {
        return errorCount;
    }

    public void setErrorCount(int errorCount) {
        this.errorCount = errorCount;
    }

    public int getInfoCount() {
        return infoCount;
    }

    public void setInfoCount(int infoCount) {
        this.infoCount = infoCount;
    }

    public int getUpsertedTitles() {
        return upsertedTitles;
    }

    public void setUpsertedTitles(int upsertedTitles) {
        this.upsertedTitles = upsertedTitles;
    }

    public int getUpsertedCredits() {
        return upsertedCredits;
    }

    public void setUpsertedCredits(int upsertedCredits) {
        this.upsertedCredits = upsertedCredits;
    }

    public int getUpsertedEpisodes() {
        return upsertedEpisodes;
    }

    public void setUpsertedEpisodes(int upsertedEpisodes) {
        this.upsertedEpisodes = upsertedEpisodes;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(LocalDateTime startedAt) {
        this.startedAt = startedAt;
    }

    public LocalDateTime getFinishedAt() {
        return finishedAt;
    }

    public void setFinishedAt(LocalDateTime finishedAt) {
        this.finishedAt = finishedAt;
    }

}
