package com.sleekydz86.contentmeta.tmdb.application;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "TMDB 반영을 되돌릴 때 넘기는 반영하기 전 값입니다. 반영 직전에 작품 상세에서 읽어 둔 값을 그대로 넣습니다.")
public record ApplyRevertCommand(
        @Schema(description = "반영하기 전에 포스터가 있었으면 true입니다. 꼭 넣습니다. false이면 포스터를 비웁니다.", example = "true", requiredMode = Schema.RequiredMode.REQUIRED)
        Boolean hadPoster,
        @Schema(description = "반영하기 전 포스터 경로입니다. hadPoster가 true이면 꼭 넣습니다.", example = "/old.jpg", nullable = true)
        String posterPath,
        @Schema(description = "반영하기 전에 IMDb 연결이 있었으면 true입니다. 꼭 넣습니다. false이면 TMDB 반영이 붙인 IMDb 연결을 뗍니다.", example = "false", requiredMode = Schema.RequiredMode.REQUIRED)
        Boolean hadImdb,
        @Schema(description = "반영하기 전에 영어 현지화가 있었으면 true입니다. 꼭 넣습니다.", example = "true", requiredMode = Schema.RequiredMode.REQUIRED)
        Boolean hadEnglish,
        @Schema(description = "반영하기 전 영어 제목입니다. hadEnglish가 true이면 꼭 넣습니다.", nullable = true)
        String englishTitle,
        @Schema(description = "반영하기 전 영어 줄거리입니다.", nullable = true)
        String englishOverview,
        @Schema(description = "반영하기 전 영어 현지화 출처입니다. LEGACY, TMDB, MT 가운데 하나입니다. 운영자 값은 반영이 바꾸지 않으므로 되돌리지 않습니다.", example = "LEGACY", nullable = true)
        String englishSource
) {
}
