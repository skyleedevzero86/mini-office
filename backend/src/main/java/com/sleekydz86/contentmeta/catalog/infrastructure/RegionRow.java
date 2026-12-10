package com.sleekydz86.contentmeta.catalog.infrastructure;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

@Schema(description = "작품의 지역별 공개 정보 하나입니다.")
public class RegionRow {

    @Schema(description = "지역 코드입니다. 두 글자 국가 코드입니다.", example = "KR")
    private String regionCode = "";
    @Schema(description = "그 지역 공개일입니다. 모르면 비어 있습니다.", example = "2021-11-24")
    private LocalDate releaseDate;
    @Schema(description = "그 지역 관람 등급입니다. 12, 15, 19, ALL 같은 값이고 모르면 비어 있습니다.", example = "15")
    private String ageRating;
    @Schema(description = "이 정보를 만든 곳입니다. LEGACY는 구시스템, TMDB는 TMDB, KOBIS는 영화진흥위원회, MANUAL은 운영자 입력입니다.", example = "LEGACY", allowableValues = {"LEGACY", "TMDB", "KOBIS", "MANUAL"})
    private String source = "";

    public String getRegionCode() {
        return regionCode;
    }

    public void setRegionCode(String regionCode) {
        this.regionCode = regionCode;
    }

    public LocalDate getReleaseDate() {
        return releaseDate;
    }

    public void setReleaseDate(LocalDate releaseDate) {
        this.releaseDate = releaseDate;
    }

    public String getAgeRating() {
        return ageRating;
    }

    public void setAgeRating(String ageRating) {
        this.ageRating = ageRating;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

}
