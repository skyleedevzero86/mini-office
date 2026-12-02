package com.sleekydz86.contentmeta.catalog.infrastructure;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "장르 하나와 그 장르의 작품 수입니다.")
public class GenreRow {

    @Schema(description = "내부 장르 코드입니다. 작품 목록 쪽 나눠 보기의 genre 조건에 그대로 씁니다.", example = "ACTION")
    private String genreCode = "";
    @Schema(description = "장르 한국어 이름입니다.", example = "액션")
    private String nameKo = "";
    @Schema(description = "이 장르가 붙은 작품 수입니다. 삭제된 상태 DELETED 작품은 세지 않습니다.", example = "12")
    private int titleCount;

    public String getGenreCode() {
        return genreCode;
    }

    public void setGenreCode(String genreCode) {
        this.genreCode = genreCode;
    }

    public String getNameKo() {
        return nameKo;
    }

    public void setNameKo(String nameKo) {
        this.nameKo = nameKo;
    }

    public int getTitleCount() {
        return titleCount;
    }

    public void setTitleCount(int titleCount) {
        this.titleCount = titleCount;
    }

}
