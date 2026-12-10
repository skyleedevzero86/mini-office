package com.sleekydz86.contentmeta.dashboard.application;

import com.sleekydz86.contentmeta.migration.domain.VerifyTableRow;
import com.sleekydz86.contentmeta.migration.infrastructure.LatestVerifyRow;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "가장 최근 원본과 새 메타 대조 결과입니다.")
public record VerifyDetail(
        @Schema(description = "가장 최근 대조 작업의 요약입니다.")
        LatestVerifyRow latest,
        @Schema(description = "그 대조 작업의 테이블별 대조 결과 목록입니다.")
        List<VerifyTableRow> tables
) {
}
