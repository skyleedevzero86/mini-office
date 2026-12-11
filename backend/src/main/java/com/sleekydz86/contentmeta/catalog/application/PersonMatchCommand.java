package com.sleekydz86.contentmeta.catalog.application;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "예전 자료 인물과 TMDB 인물이 같은 사람인지 정하는 요청입니다.")
public record PersonMatchCommand(
        @Schema(description = "예전 자료 인물 번호입니다.", example = "12", requiredMode = Schema.RequiredMode.REQUIRED)
        long legacyPersonId,
        @Schema(description = "TMDB에서 받은 우리 인물 번호입니다. TMDB 인물 번호가 아닙니다.", example = "300", requiredMode = Schema.RequiredMode.REQUIRED)
        long tmdbPersonId,
        @Schema(description = "SAME 같은 사람, DIFFERENT 다른 사람입니다. 대소문자는 가리지 않습니다.", example = "SAME",
                allowableValues = {"SAME", "DIFFERENT"}, requiredMode = Schema.RequiredMode.REQUIRED)
        String decision
) {
}
