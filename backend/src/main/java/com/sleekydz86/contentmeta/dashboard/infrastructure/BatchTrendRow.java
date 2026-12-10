package com.sleekydz86.contentmeta.dashboard.infrastructure;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

@Schema(description = "하루, 배치 하나의 실행 추이입니다.")
public class BatchTrendRow {

    @Schema(description = "실행을 시작한 날짜입니다.", example = "2026-12-02")
    private LocalDate runDate;
    @Schema(description = "배치 이름입니다. LEGACY_SYNC는 원본 변경분 동기화, LEGACY_VERIFY는 원본과 새 메타 대조, QUALITY_CHECK는 데이터 품질 점검입니다.", example = "LEGACY_SYNC", allowableValues = {"LEGACY_SYNC", "LEGACY_VERIFY", "QUALITY_CHECK"})
    private String jobName = "";
    @Schema(description = "그날 성공한 실행 수입니다.", example = "1380")
    private int successCount;
    @Schema(description = "그날 실패한 실행 수입니다.", example = "2")
    private int failedCount;
    @Schema(description = "그날 정해진 처리 기한을 넘긴 실행 수입니다.", example = "0")
    private int slaBreachedCount;
    @Schema(description = "그날 실행의 평균 걸린 시간입니다. 밀리초 단위이고 끝난 실행이 없으면 비어 있습니다.", example = "850")
    private Long avgDurationMs;

    public LocalDate getRunDate() {
        return runDate;
    }

    public void setRunDate(LocalDate runDate) {
        this.runDate = runDate;
    }

    public String getJobName() {
        return jobName;
    }

    public void setJobName(String jobName) {
        this.jobName = jobName;
    }

    public int getSuccessCount() {
        return successCount;
    }

    public void setSuccessCount(int successCount) {
        this.successCount = successCount;
    }

    public int getFailedCount() {
        return failedCount;
    }

    public void setFailedCount(int failedCount) {
        this.failedCount = failedCount;
    }

    public int getSlaBreachedCount() {
        return slaBreachedCount;
    }

    public void setSlaBreachedCount(int slaBreachedCount) {
        this.slaBreachedCount = slaBreachedCount;
    }

    public Long getAvgDurationMs() {
        return avgDurationMs;
    }

    public void setAvgDurationMs(Long avgDurationMs) {
        this.avgDurationMs = avgDurationMs;
    }

}
