package com.sleekydz86.contentmeta.global.error;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "모든 오류 응답의 공통 본문입니다.")
public record ApiError(
        @Schema(description = "오류 코드입니다. "
                + "C001 입력값이 올바르지 않음, 400. 필수 파라미터 없음, 형식 오류, 범위 밖 값, 본문을 읽을 수 없을 때 납니다. "
                + "C401 운영 토큰이 없거나 맞지 않음, 401. /api/admin 주소에서 X-Admin-Token 머리글이 없거나 틀리거나 서버 운영 토큰이 비었을 때 납니다. "
                + "C404 요청한 주소를 찾을 수 없음, 404. "
                + "C500 서버 내부 오류, 500. 예상하지 못한 오류나 데이터베이스 오류입니다. "
                + "M001 이관 작업을 찾을 수 없음, 404. "
                + "M002 이 작업에서 할 수 없는 이관 단계, 409. 작업 종류가 단계와 맞지 않을 때 납니다. "
                + "M003 이관 묶음 처리 실패, 500. 다시 실행하면 체크포인트에서 이어 갑니다. "
                + "M004 읽기 원천을 바꿀 수 없음, 409. 최근 대조가 없거나 오래되었거나 0/0/0 이 아닐 때 납니다. "
                + "M005 아직 신규 메타로 읽기를 전환하지 않음, 404. 읽기 원천이 LEGACY 인 동안 새 작품 목록을 부를 때 납니다. "
                + "T001 작품을 찾을 수 없음, 404. "
                + "D001 TMDB API 키가 설정되지 않음, 503. "
                + "D002 작품에 연결된 TMDB 번호가 없음, 404. "
                + "D003 TMDB 응답을 받지 못함, 502. "
                + "B001 배치를 시작하지 않음, 409. 지금은 이 코드를 던지는 곳이 없고, 배치를 건너뛰면 오류 대신 skipped 가 true 인 결과로 알려 줍니다. "
                + "P001 프로시저 처리 실패, 409. 프로시저가 실패 코드를 돌려줄 때 납니다.",
                example = "M004", requiredMode = Schema.RequiredMode.REQUIRED,
                allowableValues = {"C001", "C401", "C404", "C500", "M001", "M002", "M003", "M004", "M005", "T001", "D001", "D002", "D003", "B001", "P001"})
        String code,
        @Schema(description = "오류 코드에 정해진 한국어 안내 문장입니다.", example = "읽기 원천을 바꿀 수 없습니다.", requiredMode = Schema.RequiredMode.REQUIRED)
        String message,
        @Schema(description = "이번 요청에서 오류가 난 구체적인 이유입니다. 없으면 null 입니다.", example = "대조 기록이 없습니다. 먼저 대조를 돌리세요.", nullable = true)
        String detail
) {
}
