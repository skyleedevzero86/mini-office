package com.sleekydz86.contentmeta.catalog.infrastructure;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "작품에 저장한 TMDB 출연진이나 제작진 한 줄입니다.")
public class TmdbCreditView {

    @Schema(description = "인물 번호입니다.", example = "300")
    private long personId;
    @Schema(description = "TMDB 인물 번호입니다. 인물 화면 주소에 씁니다.", example = "239019")
    private String tmdbPersonId = "";
    @Schema(description = "인물 이름입니다.", example = "키트 해링턴")
    private String personName = "";
    @Schema(description = "TMDB 인물 사진 경로입니다. 없으면 null입니다.", nullable = true)
    private String profilePath;
    @Schema(description = "맡은 일 묶음입니다. CAST 배우, DIRECTOR 감독, WRITER 작가, CREATOR 기획, CREW 그 밖의 제작진입니다.", example = "CAST")
    private String roleType = "";
    @Schema(description = "TMDB 맡은 일 이름입니다. 배우면 빈 문자열입니다.")
    private String job = "";
    @Schema(description = "배역 이름입니다. 없으면 빈 문자열입니다.", example = "Jon Snow")
    private String characterName = "";
    @Schema(description = "시리즈에서 나온 회차 수입니다. 영화이거나 모르면 null입니다.", nullable = true)
    private Integer episodeCount;
    @Schema(description = "보여 줄 순서입니다. 작을수록 앞입니다.", example = "0")
    private int creditOrder;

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

    public String getRoleType() {
        return roleType;
    }

    public void setRoleType(String roleType) {
        this.roleType = roleType;
    }

    public String getJob() {
        return job;
    }

    public void setJob(String job) {
        this.job = job;
    }

    public String getCharacterName() {
        return characterName;
    }

    public void setCharacterName(String characterName) {
        this.characterName = characterName;
    }

    public Integer getEpisodeCount() {
        return episodeCount;
    }

    public void setEpisodeCount(Integer episodeCount) {
        this.episodeCount = episodeCount;
    }

    public int getCreditOrder() {
        return creditOrder;
    }

    public void setCreditOrder(int creditOrder) {
        this.creditOrder = creditOrder;
    }
}
