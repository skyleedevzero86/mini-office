package com.sleekydz86.contentmeta.catalog.infrastructure;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

@Schema(description = "작품 간단 검색 결과 한 줄입니다.")
public class TitleSummaryRow {

    @Schema(description = "작품 ID입니다.", example = "1")
    private long titleId;
    @Schema(description = "작품 유형입니다. MOVIE는 영화, SERIES는 시리즈입니다.", example = "MOVIE", allowableValues = {"MOVIE", "SERIES"})
    private String titleType = "";
    @Schema(description = "화면에 보여 줄 제목입니다. 요청한 lang 언어의 현지화 제목이고, 없으면 원제입니다.", example = "유체이탈자")
    private String displayTitle = "";
    @Schema(description = "원제입니다.", example = "유체이탈자")
    private String originalTitle = "";
    @Schema(description = "최초 공개일입니다. 영화는 개봉일, 시리즈는 첫 방영일이고 모르면 비어 있습니다.", example = "2021-11-24")
    private LocalDate releaseDate;
    @Schema(description = "작품 상태입니다. PLANNED 공개 예정, RETURNING 방영 중, ENDED 완결, CANCELED 중단, RELEASED 공개됨입니다.", example = "RELEASED", allowableValues = {"PLANNED", "RETURNING", "ENDED", "CANCELED", "RELEASED"})
    private String status = "";

    public long getTitleId() {
        return titleId;
    }

    public void setTitleId(long titleId) {
        this.titleId = titleId;
    }

    public String getTitleType() {
        return titleType;
    }

    public void setTitleType(String titleType) {
        this.titleType = titleType;
    }

    public String getDisplayTitle() {
        return displayTitle;
    }

    public void setDisplayTitle(String displayTitle) {
        this.displayTitle = displayTitle;
    }

    public String getOriginalTitle() {
        return originalTitle;
    }

    public void setOriginalTitle(String originalTitle) {
        this.originalTitle = originalTitle;
    }

    public LocalDate getReleaseDate() {
        return releaseDate;
    }

    public void setReleaseDate(LocalDate releaseDate) {
        this.releaseDate = releaseDate;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

}
