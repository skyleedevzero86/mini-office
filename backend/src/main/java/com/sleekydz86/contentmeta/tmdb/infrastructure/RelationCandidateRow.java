package com.sleekydz86.contentmeta.tmdb.infrastructure;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "우리 작품에 없지만 TMDB 관계로 자주 나오는 등록 후보 작품입니다.")
public class RelationCandidateRow {

    @Schema(description = "작품 종류입니다. MOVIE 영화, TV 시리즈입니다.", example = "MOVIE")
    private String targetKind = "";
    @Schema(description = "TMDB 번호입니다.", example = "496243")
    private long targetTmdbId;
    @Schema(description = "제목입니다.", example = "기생충")
    private String targetTitle = "";
    @Schema(description = "원래 제목입니다.", nullable = true)
    private String originalTitle;
    @Schema(description = "TMDB 포스터 경로입니다.", nullable = true)
    private String posterPath;
    @Schema(description = "공개일입니다.", nullable = true)
    private String releaseDate;
    @Schema(description = "이 작품을 비슷하거나 추천 작품으로 가진 우리 작품 수입니다.", example = "4")
    private int referenceCount;
    @Schema(description = "이 작품을 가리킨 우리 작품 제목입니다. 다섯 편까지 줄바꿈으로 이어 붙입니다.", example = "범죄도시 2")
    private String referencedBy = "";

    public String getTargetKind() {
        return targetKind;
    }

    public void setTargetKind(String targetKind) {
        this.targetKind = targetKind;
    }

    public long getTargetTmdbId() {
        return targetTmdbId;
    }

    public void setTargetTmdbId(long targetTmdbId) {
        this.targetTmdbId = targetTmdbId;
    }

    public String getTargetTitle() {
        return targetTitle;
    }

    public void setTargetTitle(String targetTitle) {
        this.targetTitle = targetTitle;
    }

    public String getOriginalTitle() {
        return originalTitle;
    }

    public void setOriginalTitle(String originalTitle) {
        this.originalTitle = originalTitle;
    }

    public String getPosterPath() {
        return posterPath;
    }

    public void setPosterPath(String posterPath) {
        this.posterPath = posterPath;
    }

    public String getReleaseDate() {
        return releaseDate;
    }

    public void setReleaseDate(String releaseDate) {
        this.releaseDate = releaseDate;
    }

    public int getReferenceCount() {
        return referenceCount;
    }

    public void setReferenceCount(int referenceCount) {
        this.referenceCount = referenceCount;
    }

    public String getReferencedBy() {
        return referencedBy;
    }

    public void setReferencedBy(String referencedBy) {
        this.referencedBy = referencedBy;
    }
}
