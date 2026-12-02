package com.sleekydz86.contentmeta.operation.application;

import com.sleekydz86.contentmeta.operation.infrastructure.QualityResultRow;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "데이터 품질 점검 결과입니다.")
public record QualityReport(
        @Schema(description = "QUALITY_CHECK 배치 실행 결과입니다.")
        BatchOutcome outcome,
        @Schema(description = "판정이 FAIL 인 규칙 수입니다. 건너뛰었거나 점검이 실패했으면 0입니다.", example = "2")
        int failedRules,
        @ArraySchema(arraySchema = @Schema(description = "규칙별 점검 결과입니다. 규칙 코드 순서이고 건너뛰었으면 빈 배열입니다."))
        List<QualityResultRow> rules
) {
}
