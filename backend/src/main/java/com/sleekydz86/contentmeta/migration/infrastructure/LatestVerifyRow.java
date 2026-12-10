package com.sleekydz86.contentmeta.migration.infrastructure;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "가장 최근에 끝난 대조 작업의 결과입니다. 읽기 원천을 NEW로 바꿀 수 있는지 판단할 때 씁니다")
public class LatestVerifyRow {

    @Schema(description = "가장 최근에 끝난 대조 작업의 이관 작업 번호입니다", example = "12")
    private long runId;
    @Schema(description = "대조 작업이 끝난 일시입니다. 서울 시간 기준이고 시간대 표시는 붙지 않습니다", example = "2026-12-02T15:00:00.123")
    private LocalDateTime finishedAt;
    @Schema(description = "대조 작업이 끝난 뒤 지금까지 지난 분입니다. 120분을 넘으면 읽기 원천을 NEW로 바꿀 수 없습니다", example = "15")
    private long ageMinutes;
    @Schema(description = "구시스템에는 있는데 새 구조에 없는 건수입니다", example = "0")
    private int missing;
    @Schema(description = "양쪽에 다 있지만 값이 다른 건수입니다", example = "0")
    private int mismatch;
    @Schema(description = "새 구조에만 있고 구시스템에는 없는 건수입니다", example = "0")
    private int orphan;

    public long getRunId() {
        return runId;
    }

    public void setRunId(long runId) {
        this.runId = runId;
    }

    public LocalDateTime getFinishedAt() {
        return finishedAt;
    }

    public void setFinishedAt(LocalDateTime finishedAt) {
        this.finishedAt = finishedAt;
    }

    public long getAgeMinutes() {
        return ageMinutes;
    }

    public void setAgeMinutes(long ageMinutes) {
        this.ageMinutes = ageMinutes;
    }

    public int getMissing() {
        return missing;
    }

    public void setMissing(int missing) {
        this.missing = missing;
    }

    public int getMismatch() {
        return mismatch;
    }

    public void setMismatch(int mismatch) {
        this.mismatch = mismatch;
    }

    public int getOrphan() {
        return orphan;
    }

    public void setOrphan(int orphan) {
        this.orphan = orphan;
    }

    @Schema(description = "누락, 불일치, 고아가 모두 0이면 true 입니다. true 이고 120분 이내여야 NEW로 바꿀 수 있습니다", example = "true")
    public boolean isClean() {
        return missing + mismatch + orphan == 0;
    }

}
