package com.sleekydz86.contentmeta.dashboard.application;

import com.sleekydz86.contentmeta.dashboard.infrastructure.OverviewRow;
import com.sleekydz86.contentmeta.migration.domain.ReadSource;
import com.sleekydz86.contentmeta.migration.infrastructure.LatestVerifyRow;
import com.sleekydz86.contentmeta.operation.infrastructure.SlaFreshnessRow;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "운영 대시보드 요약입니다.")
public record DashboardOverview(
        @Schema(description = "지금 작품 읽기 주소가 쓰는 읽기 원천입니다. LEGACY이면 작품 읽기 주소가 M005로 닫혀 있고, NEW이면 새 메타로 열려 있습니다.",
                example = "LEGACY", allowableValues = {"LEGACY", "NEW"})
        ReadSource readSource,
        @Schema(description = "새 메타와 원본 테이블의 건수 요약입니다.")
        OverviewRow counts,
        @Schema(description = "가장 최근 대조 작업의 요약입니다. 대조 기록이 없으면 비어 있습니다.")
        LatestVerifyRow latestVerify,
        @Schema(description = "지금 읽기 원천을 NEW로 바꿀 수 있으면 true입니다. 최근 대조가 있고, 120분 안에 돌았고, 누락과 불일치와 고아가 모두 0건일 때만 true입니다.",
                example = "false")
        boolean readSwitchAllowed,
        @Schema(description = "가장 최근 품질 점검의 요약입니다. 품질 점검 기록이 없으면 비어 있습니다.")
        QualitySummary latestQuality,
        @Schema(description = "배치별 처리 기한 상태 목록입니다.")
        List<SlaFreshnessRow> sla
) {

    @Schema(description = "최근 품질 점검 요약입니다.")
    public record QualitySummary(
            @Schema(description = "품질 점검 배치 실행 ID입니다.", example = "42")
            long jobRunId,
            @Schema(description = "결과가 FAIL인 규칙 수입니다.", example = "1")
            int failedRules,
            @Schema(description = "그 실행에서 점검한 전체 규칙 수입니다.", example = "8")
            int totalRules
    ) {
    }
}
