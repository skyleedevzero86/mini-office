package com.sleekydz86.contentmeta.catalog.infrastructure;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "같은 회차에 함께 나온 배우 한 명입니다.")
public class EpisodeCoStarRow {

    @Schema(description = "인물 번호입니다.", example = "301")
    private long personId;
    @Schema(description = "TMDB 인물 번호입니다.", example = "1223786")
    private String tmdbPersonId = "";
    @Schema(description = "이름입니다.", example = "유재석")
    private String personName = "";
    @Schema(description = "TMDB 인물 사진 경로입니다. 없으면 null입니다.", nullable = true)
    private String profilePath;
    @Schema(description = "함께 나온 회차 수입니다.", example = "120")
    private int sharedEpisodes;
    @Schema(description = "함께 나온 회차가 들어 있는 작품 수입니다.", example = "2")
    private int sharedTitles;
    @Schema(description = "함께 나온 작품 제목입니다. 줄바꿈으로 이어 붙입니다.", example = "런닝맨")
    private String titleNames = "";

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

    public int getSharedEpisodes() {
        return sharedEpisodes;
    }

    public void setSharedEpisodes(int sharedEpisodes) {
        this.sharedEpisodes = sharedEpisodes;
    }

    public int getSharedTitles() {
        return sharedTitles;
    }

    public void setSharedTitles(int sharedTitles) {
        this.sharedTitles = sharedTitles;
    }

    public String getTitleNames() {
        return titleNames;
    }

    public void setTitleNames(String titleNames) {
        this.titleNames = titleNames;
    }
}
