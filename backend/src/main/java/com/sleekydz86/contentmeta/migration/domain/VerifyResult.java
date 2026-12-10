package com.sleekydz86.contentmeta.migration.domain;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "원본과 신규 대조 결과입니다. 누락, 불일치, 고아가 모두 0이어야 읽기 원천을 NEW 로 바꿀 수 있습니다.")
public record VerifyResult(
        @Schema(description = "VERIFY 이관 작업 번호입니다.", example = "3")
        long runId,
        @Schema(description = "세 원본 테이블 합계 누락 건수입니다. 원본 적재 대상에는 있는데 새 작품에는 없는 건입니다.", example = "0")
        int missing,
        @Schema(description = "세 원본 테이블 합계 불일치 건수입니다. 양쪽에 다 있지만 원제, 개봉일, 상영 시간, 상태로 만든 내용 지문이 다른 건입니다.", example = "0")
        int mismatch,
        @Schema(description = "세 원본 테이블 합계 고아 건수입니다. 원본 적재 대상에는 없는데 새 작품에 DELETED 가 아닌 채 남은 건입니다.", example = "0")
        int orphan,
        @ArraySchema(arraySchema = @Schema(description = "원본 테이블별 대조 결과입니다. 원본 테이블 이름 순서입니다."))
        List<VerifyTableRow> tables,
        @Schema(description = "누락, 불일치, 고아 합계가 0이면 true 입니다.", example = "true")
        boolean clean
) {

    public static VerifyResult of(long runId, int missing, int mismatch, int orphan, List<VerifyTableRow> tables) {
        return new VerifyResult(runId, missing, mismatch, orphan, tables, missing + mismatch + orphan == 0);
    }
}
