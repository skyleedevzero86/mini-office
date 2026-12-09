package com.sleekydz86.contentmeta.catalog.application;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

@Schema(description = "회차 넣기와 지우기 요청입니다. 작품 하나의 시즌 하나에 있는 회차 하나를 다룹니다.")
public record EpisodeCommand(
        @Schema(description = "작업 구분입니다. C는 회차 넣기, D는 회차 지우기입니다.", example = "C", allowableValues = {"C", "D"},
                requiredMode = Schema.RequiredMode.REQUIRED)
        String operation,
        @Schema(description = "작품 ID입니다. 시리즈 작품이어야 합니다.", example = "9", requiredMode = Schema.RequiredMode.REQUIRED)
        long titleId,
        @Schema(description = "시즌 번호입니다. 0은 스페셜입니다.", example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
        int seasonNo,
        @Schema(description = "회차 번호입니다. 1부터 시작합니다.", example = "3", requiredMode = Schema.RequiredMode.REQUIRED)
        int episodeNo,
        @Schema(description = "회차 제목입니다. C에서만 씁니다.", example = "Lord Snow")
        String episodeName,
        @Schema(description = "회차 방영일입니다. C에서만 씁니다.", example = "2011-05-01")
        LocalDate airDate,
        @Schema(description = "회차 길이입니다. 분 단위이고 C에서만 씁니다.", example = "58")
        Integer runtimeMin,
        @Schema(description = "시즌이 아직 없어 새로 만들 때 쓸 시즌 이름입니다. 비우면 시즌 번호로 이름을 붙입니다.", example = "Season 1")
        String seasonName,
        @Schema(description = "시즌을 새로 만들 때 쓸 첫 방영일입니다.", example = "2011-04-17")
        LocalDate seasonAirDate,
        @Schema(description = "시즌을 새로 만들 때 쓸 회차 수입니다.", example = "10")
        Integer seasonEpisodeCount,
        @Schema(description = "D에서 참이면 회차가 하나도 남지 않은 시즌도 함께 지웁니다.", example = "false")
        boolean dropEmptySeason
) {
}
