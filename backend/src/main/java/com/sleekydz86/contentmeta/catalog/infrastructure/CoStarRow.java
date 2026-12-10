package com.sleekydz86.contentmeta.catalog.infrastructure;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "우리 작품에서 함께 출연한 배우 한 명입니다.")
public class CoStarRow {

    @Schema(description = "인물 번호입니다.", example = "301")
    private long personId;
    @Schema(description = "TMDB 인물 번호입니다.", example = "1223786")
    private String tmdbPersonId = "";
    @Schema(description = "이름입니다.", example = "마동석")
    private String personName = "";
    @Schema(description = "TMDB 인물 사진 경로입니다. 없으면 null입니다.", nullable = true)
    private String profilePath;
    @Schema(description = "우리 작품 가운데 함께 출연한 작품 수입니다.", example = "2")
    private int sharedCount;
    @Schema(description = "함께 출연한 작품 제목입니다. 최근 작품부터 줄바꿈으로 이어 붙입니다.", example = "범죄도시 2")
    private String sharedTitles = "";

    public long getPersonId() {
        return personId;
    }

    public void setPersonId(long personId) {
        this.personId = personId;
    }

    public String getTmdbPersonId() {
        return tmdbPersonId;
    }

    public void setTmdbPersonId(String tmdbPersonId) {
        this.tmdbPersonId = tmdbPersonId;
    }

    public String getPersonName() {
        return personName;
    }

    public void setPersonName(String personName) {
        this.personName = personName;
    }

    public String getProfilePath() {
        return profilePath;
    }

    public void setProfilePath(String profilePath) {
        this.profilePath = profilePath;
    }

    public int getSharedCount() {
        return sharedCount;
    }

    public void setSharedCount(int sharedCount) {
        this.sharedCount = sharedCount;
    }

    public String getSharedTitles() {
        return sharedTitles;
    }

    public void setSharedTitles(String sharedTitles) {
        this.sharedTitles = sharedTitles;
    }
}
