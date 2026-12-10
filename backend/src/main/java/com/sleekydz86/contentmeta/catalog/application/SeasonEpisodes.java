package com.sleekydz86.contentmeta.catalog.application;

import com.sleekydz86.contentmeta.catalog.infrastructure.EpisodeRow;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "시즌 하나의 회차 목록입니다.")
public record SeasonEpisodes(
        @Schema(description = "내부에 이 시즌이 있으면 true입니다.", example = "true")
        boolean seasonExists,
        @Schema(description = "회차 목록입니다. 회차 번호 순서이고 시즌이 없으면 빈 목록입니다.")
        List<EpisodeRow> episodes
) {
}
