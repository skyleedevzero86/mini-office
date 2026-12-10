package com.sleekydz86.contentmeta.catalog.application;

import com.sleekydz86.contentmeta.catalog.infrastructure.TitleListRow;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

@Schema(description = "작품 목록 쪽 나눠 보기의 작품 한 줄입니다.")
public record TitleListItem(
        @Schema(description = "작품 ID입니다.", example = "1")
        long titleId,
        @Schema(description = "작품 유형입니다. MOVIE는 영화, SERIES는 시리즈입니다.", example = "MOVIE", allowableValues = {"MOVIE", "SERIES"})
        String titleType,
        @Schema(description = "화면에 보여 줄 제목입니다. 요청한 lang 언어의 현지화 제목이고, 없으면 원제입니다.", example = "유체이탈자")
        String displayTitle,
        @Schema(description = "원제입니다.", example = "유체이탈자")
        String originalTitle,
        @Schema(description = "최초 공개일입니다. 영화는 개봉일, 시리즈는 첫 방영일이고 모르면 비어 있습니다.", example = "2021-11-24")
        LocalDate releaseDate,
        @Schema(description = "작품 상태입니다. PLANNED 공개 예정, RETURNING 방영 중, ENDED 완결, CANCELED 중단, RELEASED 공개됨입니다.",
                example = "RELEASED", allowableValues = {"PLANNED", "RETURNING", "ENDED", "CANCELED", "RELEASED"})
        String status,
        @Schema(description = "애니메이션이면 true입니다.", example = "false")
        boolean animation,
        @Schema(description = "평점입니다. 10점 만점이고 소수 한 자리까지이며 없으면 비어 있습니다.", example = "6.5")
        BigDecimal voteAverage,
        @Schema(description = "TMDB 포스터 경로입니다. 빗금으로 시작하는 파일 경로이고 없으면 비어 있습니다.", example = "/abc123.jpg")
        String posterPath,
        @Schema(description = "새 메타에 들어 있는 시즌 수입니다. 영화는 0입니다.", example = "0")
        int seasonCount,
        @ArraySchema(arraySchema = @Schema(description = "이 작품에 연결된 외부 ID 제공처 목록입니다. 이름 순서이고 없으면 빈 목록입니다."),
                schema = @Schema(example = "TMDB_MOVIE", allowableValues = {"TMDB_MOVIE", "TMDB_TV", "IMDB", "KOBIS"}))
        List<String> providers,
        @ArraySchema(arraySchema = @Schema(description = "장르 한국어 이름 목록입니다. 장르 코드 순서이고 없으면 빈 목록입니다."),
                schema = @Schema(example = "액션"))
        List<String> genres
) {

    public static TitleListItem from(TitleListRow row) {
        return new TitleListItem(row.getTitleId(), row.getTitleType(), row.getDisplayTitle(), row.getOriginalTitle(),
                row.getReleaseDate(), row.getStatus(), row.isAnimation(), row.getVoteAverage(), row.getPosterPath(),
                row.getSeasonCount(), splitComma(row.getProviders()), splitComma(row.getGenres()));
    }

    private static List<String> splitComma(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split(",")).map(String::trim).filter(part -> !part.isEmpty()).toList();
    }
}
