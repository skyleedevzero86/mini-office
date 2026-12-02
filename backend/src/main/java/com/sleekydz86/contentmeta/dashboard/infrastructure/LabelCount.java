package com.sleekydz86.contentmeta.dashboard.infrastructure;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "통계 항목 하나의 이름과 건수입니다.")
public class LabelCount {

    @Schema(description = "항목 이름입니다. 통계 종류에 따라 작품 유형, 장르 한국어 이름, 연도, 상태, 제공처, 언어 코드, 심각도와 문제 유형이 들어갑니다.", example = "MOVIE")
    private String label = "";
    @Schema(description = "그 항목의 건수입니다.", example = "120")
    private int cnt;

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public int getCnt() {
        return cnt;
    }

    public void setCnt(int cnt) {
        this.cnt = cnt;
    }

}
