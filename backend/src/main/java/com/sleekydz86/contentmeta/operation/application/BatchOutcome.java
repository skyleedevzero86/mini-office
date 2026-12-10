package com.sleekydz86.contentmeta.operation.application;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "배치 한 번 실행 결과입니다.")
public record BatchOutcome(
        @Schema(description = "배치 작업입니다. LEGACY_SYNC 는 레거시 변경분 동기화, LEGACY_VERIFY 는 원본과 신규 대조, QUALITY_CHECK 는 데이터 품질 점검입니다.",
                example = "LEGACY_SYNC", allowableValues = {"LEGACY_SYNC", "LEGACY_VERIFY", "QUALITY_CHECK"})
        BatchJob job,
        @Schema(description = "batch_job_run 실행 번호입니다. 건너뛰었으면 비어 있습니다.", example = "128", nullable = true)
        Long jobRunId,
        @Schema(description = "시작하지 않고 건너뛰었으면 true 입니다. 같은 작업이 이미 실행 중이거나, 등록되지 않았거나, 중지된 작업이면 건너뜁니다.", example = "false")
        boolean skipped,
        @Schema(description = "작업이 오류 없이 끝났으면 true 입니다. 건너뛰었으면 false 입니다. 대조 차이나 품질 FAIL 이 있어도 오류가 아니면 true 입니다.", example = "true")
        boolean success,
        @Schema(description = "처리 건수입니다. LEGACY_SYNC 는 반영한 변경 수, LEGACY_VERIFY 는 누락, 불일치, 고아 합계, QUALITY_CHECK 는 FAIL 규칙 수입니다. 실패하거나 건너뛰면 0입니다.", example = "37")
        int processed,
        @Schema(description = "한 번 실행 허용 시간을 넘겼으면 true 입니다. 허용 시간은 batch_job 의 max_minutes 이고 기본 시드는 LEGACY_SYNC 1분, LEGACY_VERIFY 10분, QUALITY_CHECK 30분입니다.", example = "false")
        boolean slaBreached,
        @Schema(description = "건너뛴 사유나 실패 사유입니다. 성공이면 비어 있습니다.", example = "같은 작업이 이미 실행 중입니다.", nullable = true)
        String message
) {
}
