package com.sleekydz86.contentmeta.catalog.infrastructure;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "대상에 연결된 외부 ID 하나입니다.")
public class ExternalIdRow {

    @Schema(description = "외부 ID 제공처입니다. TMDB_MOVIE는 TMDB 영화, TMDB_TV는 TMDB 시리즈, TMDB_PERSON은 TMDB 인물, IMDB는 IMDb, KOBIS는 영화진흥위원회 영화 코드입니다.", example = "TMDB_MOVIE", allowableValues = {"TMDB_MOVIE", "TMDB_TV", "TMDB_PERSON", "IMDB", "KOBIS"})
    private String provider = "";
    @Schema(description = "외부 ID 값입니다.", example = "585511")
    private String externalId = "";
    @Schema(description = "연결 방법입니다. LEGACY는 구시스템 값으로 연결, API는 TMDB 같은 외부 응답으로 연결, MANUAL은 운영자가 확인해 연결한 것입니다.", example = "MANUAL", allowableValues = {"LEGACY", "API", "MANUAL"})
    private String matchMethod = "";
    @Schema(description = "사람이 확인한 연결이면 true입니다. 운영자가 연결하거나 바꾼 값은 true, TMDB 반영으로 자동 연결한 IMDb ID는 false입니다.", example = "true")
    private boolean verified;

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public String getExternalId() {
        return externalId;
    }

    public void setExternalId(String externalId) {
        this.externalId = externalId;
    }

    public String getMatchMethod() {
        return matchMethod;
    }

    public void setMatchMethod(String matchMethod) {
        this.matchMethod = matchMethod;
    }

    public boolean isVerified() {
        return verified;
    }

    public void setVerified(boolean verified) {
        this.verified = verified;
    }

}
