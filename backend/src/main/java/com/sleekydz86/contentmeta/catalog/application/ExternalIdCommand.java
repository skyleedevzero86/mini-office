package com.sleekydz86.contentmeta.catalog.application;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "외부 ID 연결, 수정, 끊기 요청입니다. 대상 하나와 제공처 하나의 외부 ID를 다룹니다.")
public record ExternalIdCommand(
        @Schema(description = "작업 구분입니다. C는 새로 연결, U는 이미 있는 외부 ID를 바꾸기, D는 연결 끊기입니다. 앞뒤 빈칸과 대소문자는 가리지 않습니다.",
                example = "C", allowableValues = {"C", "U", "D"}, requiredMode = Schema.RequiredMode.REQUIRED)
        String operation,
        @Schema(description = "대상 유형입니다. TITLE은 작품, SEASON은 시즌, EPISODE는 회차, PERSON은 인물입니다. 대소문자는 가리지 않습니다.",
                example = "TITLE", allowableValues = {"TITLE", "SEASON", "EPISODE", "PERSON"}, requiredMode = Schema.RequiredMode.REQUIRED)
        String entityType,
        @Schema(description = "대상 ID입니다. entityType에 따라 작품 ID, 시즌 ID, 회차 ID, 인물 ID입니다. 없는 대상이면 프로시저가 거절합니다.",
                example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
        long entityId,
        @Schema(description = "외부 ID 제공처입니다. TMDB_MOVIE와 TMDB_TV는 작품, 시즌, 회차에, TMDB_PERSON은 인물에, IMDB는 작품, 시즌, 회차, 인물에, KOBIS는 작품에만 씁니다. 대소문자는 가리지 않습니다.",
                example = "TMDB_MOVIE", allowableValues = {"TMDB_MOVIE", "TMDB_TV", "TMDB_PERSON", "IMDB", "KOBIS"}, requiredMode = Schema.RequiredMode.REQUIRED)
        String provider,
        @Schema(description = "외부 ID 값입니다. 앞뒤 빈칸은 지웁니다. C와 U에서는 꼭 넣어야 하고 D에서는 비워도 됩니다. TMDB는 숫자, IMDb 작품은 tt 뒤에 숫자 일곱 자리 이상, IMDb 인물은 nm 뒤에 숫자 일곱 자리 이상, KOBIS는 숫자 8자리입니다.",
                example = "585511")
        String externalId
) {
}
