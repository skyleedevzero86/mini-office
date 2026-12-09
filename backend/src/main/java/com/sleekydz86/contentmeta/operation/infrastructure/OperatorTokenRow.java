package com.sleekydz86.contentmeta.operation.infrastructure;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "발급한 운영 토큰 한 건입니다. 토큰 원문은 들어 있지 않습니다.")
public record OperatorTokenRow(
        @Schema(description = "토큰 번호입니다.", example = "3") long tokenId,
        @Schema(description = "토큰 끝 네 글자입니다. 사람이 토큰을 알아보는 데 씁니다.", example = "a9F2") String tokenHint,
        @Schema(description = "토큰을 받은 사람입니다.", example = "콘텐츠운영팀 김하나") String holderName,
        @Schema(description = "발급 사유입니다.", example = "12월 이관 점검") String memo,
        @Schema(description = "발급한 관리자입니다.", example = "관리자") String issuedBy,
        @Schema(description = "발급일시입니다.") LocalDateTime issuedAt,
        @Schema(description = "끝나는 일시입니다.") LocalDateTime expiresAt,
        @Schema(description = "처음 쓴 일시입니다. 아직 안 썼으면 비어 있습니다.") LocalDateTime firstUsedAt,
        @Schema(description = "마지막으로 쓴 일시입니다.") LocalDateTime lastUsedAt,
        @Schema(description = "쓴 횟수입니다. 1분 안에 여러 번 쓰면 한 번으로 셉니다.", example = "12") int useCount,
        @Schema(description = "폐기일시입니다.") LocalDateTime revokedAt,
        @Schema(description = "폐기한 관리자입니다.") String revokedBy,
        @Schema(description = "상태입니다. UNUSED 는 안 쓴 것, IN_USE 는 쓰는 중, EXPIRED 는 기간이 끝난 것, REVOKED 는 폐기한 것입니다.", example = "IN_USE") String status
) {
}
