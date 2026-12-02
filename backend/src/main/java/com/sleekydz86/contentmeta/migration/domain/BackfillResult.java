package com.sleekydz86.contentmeta.migration.domain;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "백필 실행 한 번의 결과입니다. 이번 호출에서 처리한 묶음만 셉니다.")
public record BackfillResult(
        @Schema(description = "BACKFILL 이관 작업 번호입니다.", example = "1")
        long runId,
        @Schema(description = "이번 호출에서 처리한 묶음 수입니다. 남은 행이 없음을 확인한 마지막 호출은 세지 않습니다.", example = "20")
        int chunks,
        @Schema(description = "이번 호출에서 새 구조에 적재한 작품 수입니다.", example = "9800")
        int titles,
        @Schema(description = "이번 호출에서 검증 오류 ERROR 로 적재하지 않은 건수입니다.", example = "12")
        int errors,
        @Schema(description = "남은 원본 행이 없어 백필이 끝났으면 true 입니다. false 면 다시 불러 체크포인트에서 이어 갑니다. maxChunks 에 딱 맞게 끝나면 false 가 오고 다음 호출에서 true 가 옵니다.", example = "false")
        boolean done,
        @Schema(description = "이번 호출에 걸린 시간이며 단위는 밀리초입니다.", example = "4310")
        long elapsedMs
) {
}
