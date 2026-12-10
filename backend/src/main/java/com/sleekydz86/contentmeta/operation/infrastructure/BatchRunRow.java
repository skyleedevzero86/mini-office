package com.sleekydz86.contentmeta.operation.infrastructure;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "배치 실행 기록 한 건입니다. batch_job_run 테이블 행입니다.")
public class BatchRunRow {

    @Schema(description = "배치 실행 번호입니다.", example = "128")
    private long jobRunId;
    @Schema(description = "배치 작업입니다. LEGACY_SYNC 는 레거시 변경분 동기화, LEGACY_VERIFY 는 원본과 신규 대조, QUALITY_CHECK 는 데이터 품질 점검입니다.", example = "LEGACY_SYNC", allowableValues = {"LEGACY_SYNC", "LEGACY_VERIFY", "QUALITY_CHECK"})
    private String jobName = "";
    @Schema(description = "실행 상태입니다. RUNNING 은 실행 중, SUCCESS 는 성공, FAILED 는 실패입니다. 허용 시간의 3배를 넘긴 RUNNING 은 다음 시작 때 FAILED 로 정리됩니다.", example = "SUCCESS", allowableValues = {"RUNNING", "SUCCESS", "FAILED"})
    private String status = "";
    @Schema(description = "시작 시각입니다. 시간대 없는 데이터베이스 시각입니다.", example = "2026-12-02T15:00:00.123")
    private LocalDateTime startedAt;
    @Schema(description = "끝난 시각입니다. 실행 중이면 비어 있습니다. 시간대 없는 데이터베이스 시각입니다.", example = "2026-12-02T15:00:00.123", nullable = true)
    private LocalDateTime finishedAt;
    @Schema(description = "처리 건수입니다. LEGACY_SYNC 는 반영한 변경 수, LEGACY_VERIFY 는 누락, 불일치, 고아 합계, QUALITY_CHECK 는 FAIL 규칙 수입니다.", example = "37")
    private int processedCount;
    @Schema(description = "실패 사유입니다. 성공이나 실행 중이면 비어 있습니다.", example = "허용 시간의 3배를 넘겨 멈춘 실행으로 정리했습니다.", nullable = true)
    private String errorMessage;
    @Schema(description = "한 번 실행 허용 시간을 넘겼으면 true 입니다.", example = "false")
    private boolean slaBreached;
    @Schema(description = "실행한 곳입니다. 실행한 서버 이름이 들어가고 알 수 없으면 unknown 입니다.", example = "content-meta-01")
    private String worker = "";

    public long getJobRunId() {
        return jobRunId;
    }

    public void setJobRunId(long jobRunId) {
        this.jobRunId = jobRunId;
    }

    public String getJobName() {
        return jobName;
    }

    public void setJobName(String jobName) {
        this.jobName = jobName;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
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

    public int getProcessedCount() {
        return processedCount;
    }

    public void setProcessedCount(int processedCount) {
        this.processedCount = processedCount;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public boolean isSlaBreached() {
        return slaBreached;
    }

    public void setSlaBreached(boolean slaBreached) {
        this.slaBreached = slaBreached;
    }

    public String getWorker() {
        return worker;
    }

    public void setWorker(String worker) {
        this.worker = worker;
    }

}
