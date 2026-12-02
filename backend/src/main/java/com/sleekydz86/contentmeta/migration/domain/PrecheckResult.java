package com.sleekydz86.contentmeta.migration.domain;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "사전 점검 결과입니다. 레거시 세 테이블 전체를 검사한 건수입니다.")
public record PrecheckResult(
        @Schema(description = "BACKFILL 이관 작업 번호입니다.", example = "1")
        long runId,
        @Schema(description = "심각도 ERROR 문제 건수입니다. 이 행들은 적재하지 않습니다.", example = "3")
        int errorCount,
        @Schema(description = "심각도 INFO 문제 건수입니다. 이 행들은 적재하면서 안내만 남깁니다.", example = "41")
        int infoCount
) {
}
