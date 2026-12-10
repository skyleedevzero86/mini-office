package com.sleekydz86.contentmeta.dashboard.application;

import com.sleekydz86.contentmeta.operation.infrastructure.QualityResultRow;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "가장 최근 품질 점검 실행의 규칙별 결과입니다.")
public record QualityDetail(
        @Schema(description = "품질 점검 배치 실행 ID입니다. 품질 점검 결과 가운데 가장 큰 실행 ID입니다.", example = "42")
        long jobRunId,
        @Schema(description = "그 실행의 규칙별 결과 목록입니다.")
        List<QualityResultRow> rules
) {
}
