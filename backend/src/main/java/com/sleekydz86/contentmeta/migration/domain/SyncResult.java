package com.sleekydz86.contentmeta.migration.domain;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "변경분 동기화 한 묶음의 결과입니다.")
public record SyncResult(
        @Schema(description = "SYNC 이관 작업 번호입니다.", example = "2")
        long runId,
        @Schema(description = "이번에 반영 처리한 레거시 변경 기록 수입니다. batchSize 와 같으면 남은 변경이 더 있을 수 있습니다.", example = "37")
        int changes,
        @Schema(description = "업서트한 작품 수입니다.", example = "30")
        int titles,
        @Schema(description = "원본 행이 없어져 상태를 DELETED 로 바꾼 작품 수입니다.", example = "2")
        int deleted,
        @Schema(description = "검증 오류 ERROR 로 건너뛴 원본 행 수입니다.", example = "1")
        int errors
) {
}
