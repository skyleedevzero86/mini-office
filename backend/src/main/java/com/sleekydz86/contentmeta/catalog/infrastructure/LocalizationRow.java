package com.sleekydz86.contentmeta.catalog.infrastructure;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "작품의 언어별 현지화 하나입니다.")
public class LocalizationRow {

    @Schema(description = "언어 코드입니다. ko, en, zh-TW 같은 형식입니다.", example = "ko")
    private String langCode = "";
    @Schema(description = "현지화 제목입니다.", example = "유체이탈자")
    private String localTitle = "";
    @Schema(description = "현지화 줄거리입니다. 없으면 비어 있습니다.", example = "정체불명의 사고 뒤 12시간마다 다른 사람의 몸에서 깨어나는 남자가 자신을 쫓는 이들을 추적합니다.")
    private String overview;
    @Schema(description = "이 현지화를 만든 곳입니다. LEGACY는 구시스템, TMDB는 TMDB 반영, MANUAL은 운영자 편집, MT는 기계 번역입니다. MANUAL은 레거시 동기화와 TMDB 반영이 덮어쓰지 않습니다.", example = "LEGACY", allowableValues = {"LEGACY", "TMDB", "MANUAL", "MT"})
    private String source = "";

    public String getLangCode() {
        return langCode;
    }

    public void setLangCode(String langCode) {
        this.langCode = langCode;
    }

    public String getLocalTitle() {
        return localTitle;
    }

    public void setLocalTitle(String localTitle) {
        this.localTitle = localTitle;
    }

    public String getOverview() {
        return overview;
    }

    public void setOverview(String overview) {
        this.overview = overview;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

}
