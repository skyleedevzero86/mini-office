package com.sleekydz86.contentmeta.dashboard.application;

import com.sleekydz86.contentmeta.dashboard.infrastructure.LabelCount;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "작품 통계입니다. 항목마다 이름과 건수 목록을 담습니다.")
public record CatalogStatistics(
        @Schema(description = "작품 유형별 작품 수입니다. label은 MOVIE, SERIES, MOVIE_ANIMATION, SERIES_ANIMATION 가운데 하나이고 애니메이션은 따로 셉니다. 삭제된 상태 DELETED 작품은 빼고 많은 순서입니다.")
        List<LabelCount> byType,
        @Schema(description = "장르별 작품 수입니다. label은 장르 한국어 이름입니다. 삭제된 상태 작품은 빼고 많은 순서로 상위 20개만 담습니다.")
        List<LabelCount> byGenre,
        @Schema(description = "공개 연도별 작품 수입니다. label은 네 자리 연도이고 공개일을 모르면 미상입니다. 삭제된 상태 작품은 빼고 연도 순서입니다.")
        List<LabelCount> byReleaseYear,
        @Schema(description = "상태별 작품 수입니다. label은 PLANNED, RETURNING, ENDED, CANCELED, RELEASED, DELETED 가운데 하나이고 삭제된 상태 작품도 셉니다. 많은 순서입니다.")
        List<LabelCount> byStatus,
        @Schema(description = "외부 ID 제공처별 연결 수입니다. label은 TMDB_MOVIE, TMDB_TV, TMDB_PERSON, IMDB, KOBIS 다섯 가지이고 0건이어도 모두 담습니다. 작품, 시즌, 회차, 인물에 붙은 외부 ID를 모두 셉니다. 많은 순서입니다.")
        List<LabelCount> byProvider,
        @Schema(description = "현지화 언어별 현지화 수입니다. label은 ko, en 같은 언어 코드이고 삭제된 상태 작품의 현지화도 셉니다. 많은 순서입니다.")
        List<LabelCount> byLanguage,
        @Schema(description = "가장 최근 이관 작업에서 나온 문제 건수입니다. label은 심각도와 문제 유형을 빈칸으로 이은 값입니다. 심각도는 ERROR 적재 제외, INFO 적재하고 안내이고, 문제 유형은 REQUIRED_MISSING, INVALID_FORMAT, DUPLICATE_SOURCE_KEY, DUPLICATE_EXTERNAL_ID, CODE_MAPPING_FAILED, EXTERNAL_ID_MISSING, PERSON_NAME_ONLY, EPISODE_RANGE_INVALID입니다. 이관 작업 기록이 없으면 빈 목록입니다.")
        List<LabelCount> issuesByType
) {
}
