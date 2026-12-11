package com.sleekydz86.contentmeta.catalog.application;

import com.sleekydz86.contentmeta.catalog.infrastructure.CreditRow;
import com.sleekydz86.contentmeta.catalog.infrastructure.ExternalIdRow;
import com.sleekydz86.contentmeta.catalog.infrastructure.LocalizationRow;
import com.sleekydz86.contentmeta.catalog.infrastructure.RegionRow;
import com.sleekydz86.contentmeta.catalog.infrastructure.SeasonRow;
import com.sleekydz86.contentmeta.catalog.infrastructure.TitleRow;
import com.sleekydz86.contentmeta.catalog.infrastructure.TmdbCreditView;
import com.sleekydz86.contentmeta.catalog.infrastructure.TmdbRelationView;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "작품 상세입니다. 작품 기본 정보와 그 작품에 딸린 정보를 모두 담습니다.")
public record TitleDetail(
        @Schema(description = "작품 기본 정보입니다.")
        TitleRow title,
        @Schema(description = "작품에 연결된 외부 ID 목록입니다. 제공처 이름 순서입니다. 없으면 빈 목록입니다.")
        List<ExternalIdRow> externalIds,
        @Schema(description = "언어별 현지화 목록입니다. 언어 코드 순서입니다. 없으면 빈 목록입니다.")
        List<LocalizationRow> localizations,
        @Schema(description = "지역별 공개 정보 목록입니다. 지역 코드 순서입니다. 없으면 빈 목록입니다.")
        List<RegionRow> regions,
        @ArraySchema(arraySchema = @Schema(description = "작품의 내부 장르 코드 목록입니다. 코드 순서입니다. 없으면 빈 목록입니다."),
                schema = @Schema(example = "ACTION"))
        List<String> genres,
        @ArraySchema(arraySchema = @Schema(description = "제작 국가 코드 목록입니다. 두 글자 국가 코드이고 코드 순서입니다. 없으면 빈 목록입니다."),
                schema = @Schema(example = "KR"))
        List<String> countries,
        @Schema(description = "시즌 목록입니다. 시즌 번호 순서입니다. 영화이거나 시즌이 없으면 빈 목록입니다.")
        List<SeasonRow> seasons,
        @Schema(description = "출연과 제작진 목록입니다. 감독, 원작과 기획, 각본, 출연 순서로 나오고 같은 역할 안에서는 표시 순서대로입니다. 없으면 빈 목록입니다.")
        List<CreditRow> credits,
        @Schema(description = "TMDB에서 받아 저장한 출연진과 제작진입니다. 기획, 감독, 작가, 배우, 그 밖의 제작진 순서이고 같은 묶음 안에서는 TMDB 순서입니다. 아직 받지 않았으면 빈 목록입니다.")
        List<TmdbCreditView> tmdbCredits,
        @Schema(description = "TMDB에서 받아 저장한 비슷한 작품과 추천 작품입니다. 관계 종류별로 TMDB 순서입니다. 아직 받지 않았으면 빈 목록입니다.")
        List<TmdbRelationView> tmdbRelations
) {
}
