package com.sleekydz86.contentmeta.operation.infrastructure;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "배치 작업 하나의 신선도 점검 결과입니다.")
public class SlaFreshnessRow {

    @Schema(description = "배치 작업입니다. LEGACY_SYNC 는 레거시 변경분 동기화, LEGACY_VERIFY 는 원본과 신규 대조, QUALITY_CHECK 는 데이터 품질 점검입니다.", example = "LEGACY_SYNC", allowableValues = {"LEGACY_SYNC", "LEGACY_VERIFY", "QUALITY_CHECK"})
    private String jobName = "";
    @Schema(description = "마지막 성공 뒤 허용하는 간격이며 단위는 분입니다. 기본 시드는 LEGACY_SYNC 10, LEGACY_VERIFY 90, QUALITY_CHECK 1500 입니다.", example = "10")
    private int maxGapMinutes;
    @Schema(description = "마지막으로 성공하고 끝난 시각입니다. 성공한 적이 없으면 비어 있습니다. 시간대 없는 데이터베이스 시각입니다.", example = "2026-12-02T15:00:00.123", nullable = true)
    private LocalDateTime lastSuccessAt;
    @Schema(description = "마지막 성공 뒤 지난 분입니다. 성공한 적이 없으면 비어 있습니다.", example = "3", nullable = true)
    private Long minutesSinceSuccess;
    @Schema(description = "최근 24시간 안에 시작해 실패한 실행 수입니다.", example = "0")
    private int failures24h;
    @Schema(description = "최근 24시간 안에 시작해 한 번 실행 허용 시간을 넘긴 실행 수입니다.", example = "0")
    private int slaBreaches24h;
    @Schema(description = "신선도 판정입니다. OK 는 허용 간격 안에 성공이 있음, STALE 은 성공한 적이 없거나 마지막 성공이 허용 간격보다 오래됨입니다.", example = "OK", allowableValues = {"OK", "STALE"})
    private String freshness = "";

    public String getJobName() {
        return jobName;
    }

    public void setJobName(String jobName) {
        this.jobName = jobName;
    }

    public int getMaxGapMinutes() {
        return maxGapMinutes;
    }

    public void setMaxGapMinutes(int maxGapMinutes) {
        this.maxGapMinutes = maxGapMinutes;
    }

    public LocalDateTime getLastSuccessAt() {
        return lastSuccessAt;
    }

    public void setLastSuccessAt(LocalDateTime lastSuccessAt) {
        this.lastSuccessAt = lastSuccessAt;
    }

    public Long getMinutesSinceSuccess() {
        return minutesSinceSuccess;
    }

    public void setMinutesSinceSuccess(Long minutesSinceSuccess) {
        this.minutesSinceSuccess = minutesSinceSuccess;
    }

    public int getFailures24h() {
        return failures24h;
    }

    public void setFailures24h(int failures24h) {
        this.failures24h = failures24h;
    }

    public int getSlaBreaches24h() {
        return slaBreaches24h;
    }

    public void setSlaBreaches24h(int slaBreaches24h) {
        this.slaBreaches24h = slaBreaches24h;
    }

    public String getFreshness() {
        return freshness;
    }

    public void setFreshness(String freshness) {
        this.freshness = freshness;
    }

}
