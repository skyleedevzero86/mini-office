package com.sleekydz86.contentmeta.catalog.infrastructure;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "예전 자료 인물과 이름이 같은 TMDB 인물 한 쌍입니다.")
public class PersonReviewRow {

    @Schema(description = "예전 자료 인물 번호입니다.", example = "12")
    private long legacyPersonId;
    @Schema(description = "예전 자료 인물 이름입니다.", example = "송강호")
    private String legacyName = "";
    @Schema(description = "예전 자료에서 이 인물이 나온 작품입니다. 다섯 편까지 줄바꿈으로 이어 붙입니다.", nullable = true)
    private String legacyTitles;
    @Schema(description = "TMDB에서 받은 우리 인물 번호입니다.", example = "300")
    private long tmdbPersonId;
    @Schema(description = "TMDB 인물 번호입니다.", example = "20738")
    private String tmdbKey = "";
    @Schema(description = "TMDB 인물 이름입니다.", example = "송강호")
    private String tmdbName = "";
    @Schema(description = "TMDB 인물 원래 이름입니다.", nullable = true)
    private String tmdbOriginalName;
    @Schema(description = "TMDB 인물 사진 경로입니다.", nullable = true)
    private String profilePath;
    @Schema(description = "TMDB 출연진에서 이 인물이 나온 우리 작품입니다. 다섯 편까지 줄바꿈으로 이어 붙입니다.", nullable = true)
    private String tmdbTitles;
    @Schema(description = "두 인물이 함께 나온 우리 작품 수입니다. 많을수록 같은 사람일 가능성이 큽니다.", example = "3")
    private int sharedTitles;
    @Schema(description = "이 이름을 가진 TMDB 인물 수입니다. 둘 이상이면 동명이인이 있습니다.", example = "1")
    private int sameNameCount;
    @Schema(description = "예전 자료 인물에 이미 붙은 TMDB 인물 번호입니다. 없으면 null입니다.", nullable = true)
    private String linkedTmdbKey;
    @Schema(description = "정한 결과입니다. SAME 같은 사람, DIFFERENT 다른 사람, 아직이면 null입니다.", nullable = true)
    private String decision;
    @Schema(description = "정한 사람입니다.", nullable = true)
    private String decidedBy;
    @Schema(description = "정한 때입니다.", nullable = true)
    private LocalDateTime decidedAt;

    public long getLegacyPersonId() {
        return legacyPersonId;
    }

    public void setLegacyPersonId(long legacyPersonId) {
        this.legacyPersonId = legacyPersonId;
    }

    public String getLegacyName() {
        return legacyName;
    }

    public void setLegacyName(String legacyName) {
        this.legacyName = legacyName;
    }

    public String getLegacyTitles() {
        return legacyTitles;
    }

    public void setLegacyTitles(String legacyTitles) {
        this.legacyTitles = legacyTitles;
    }

    public long getTmdbPersonId() {
        return tmdbPersonId;
    }

    public void setTmdbPersonId(long tmdbPersonId) {
        this.tmdbPersonId = tmdbPersonId;
    }

    public String getTmdbKey() {
        return tmdbKey;
    }

    public void setTmdbKey(String tmdbKey) {
        this.tmdbKey = tmdbKey;
    }

    public String getTmdbName() {
        return tmdbName;
    }

    public void setTmdbName(String tmdbName) {
        this.tmdbName = tmdbName;
    }

    public String getTmdbOriginalName() {
        return tmdbOriginalName;
    }

    public void setTmdbOriginalName(String tmdbOriginalName) {
        this.tmdbOriginalName = tmdbOriginalName;
    }

    public String getProfilePath() {
        return profilePath;
    }

    public void setProfilePath(String profilePath) {
        this.profilePath = profilePath;
    }

    public String getTmdbTitles() {
        return tmdbTitles;
    }

    public void setTmdbTitles(String tmdbTitles) {
        this.tmdbTitles = tmdbTitles;
    }

    public int getSharedTitles() {
        return sharedTitles;
    }

    public void setSharedTitles(int sharedTitles) {
        this.sharedTitles = sharedTitles;
    }

    public int getSameNameCount() {
        return sameNameCount;
    }

    public void setSameNameCount(int sameNameCount) {
        this.sameNameCount = sameNameCount;
    }

    public String getLinkedTmdbKey() {
        return linkedTmdbKey;
    }

    public void setLinkedTmdbKey(String linkedTmdbKey) {
        this.linkedTmdbKey = linkedTmdbKey;
    }

    public String getDecision() {
        return decision;
    }

    public void setDecision(String decision) {
        this.decision = decision;
    }

    public String getDecidedBy() {
        return decidedBy;
    }

    public void setDecidedBy(String decidedBy) {
        this.decidedBy = decidedBy;
    }

    public LocalDateTime getDecidedAt() {
        return decidedAt;
    }

    public void setDecidedAt(LocalDateTime decidedAt) {
        this.decidedAt = decidedAt;
    }
}
