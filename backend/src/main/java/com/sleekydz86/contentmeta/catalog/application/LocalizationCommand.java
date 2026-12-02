package com.sleekydz86.contentmeta.catalog.application;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "현지화 등록, 수정, 삭제 요청입니다. 작품 하나의 언어 하나를 다룹니다.")
public record LocalizationCommand(
        @Schema(description = "작업 구분입니다. C는 새로 등록, U는 이미 있는 현지화 바꾸기, D는 지우기입니다. 앞뒤 빈칸과 대소문자는 가리지 않습니다.",
                example = "U", allowableValues = {"C", "U", "D"}, requiredMode = Schema.RequiredMode.REQUIRED)
        String operation,
        @Schema(description = "작품 ID입니다. 없거나 삭제된 작품이면 프로시저가 거절합니다.",
                example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
        long titleId,
        @Schema(description = "언어 코드입니다. ko, en처럼 소문자 두 글자이거나 zh-TW처럼 뒤에 빼기 표시와 대문자 두 글자가 붙은 형식입니다. 앞뒤 빈칸은 지웁니다. 한국어 ko는 D로 지울 수 없습니다.",
                example = "ko", requiredMode = Schema.RequiredMode.REQUIRED)
        String langCode,
        @Schema(description = "현지화 제목입니다. C와 U에서는 꼭 넣어야 하고 D에서는 쓰지 않습니다. 앞뒤 빈칸은 지우고 저장하며 최대 300자입니다.",
                example = "유체이탈자")
        String localTitle,
        @Schema(description = "현지화 줄거리입니다. 비우면 줄거리 없이 저장합니다. U에서 비우면 이미 있던 줄거리도 지워집니다. D에서는 쓰지 않습니다.",
                example = "정체불명의 사고 뒤 12시간마다 다른 사람의 몸에서 깨어나는 남자가 자신을 쫓는 이들을 추적합니다.")
        String overview
) {
}
